
package com.example.todolist.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.todolist.data.Todo
import com.example.todolist.viewmodel.TodoViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

// ═══════════════════════════════════════════════════════════════
//  TodoScreen – Layar utama aplikasi
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(viewModel: TodoViewModel) {

    val context = LocalContext.current
    val todos by viewModel.todos.collectAsStateWithLifecycle()
    val tempImageUri by viewModel.tempImageUri.collectAsStateWithLifecycle()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingTodo   by remember { mutableStateOf<Todo?>(null) }

    // ── Permission state ─────────────────────────────────────────
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success -> viewModel.onPhotoCaptured(success) }

    // ── Scaffold ─────────────────────────────────────────────────
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text       = "📝 To-Do List",
                        style      = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick        = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah Tugas")
            }
        }
    ) { paddingValues ->

        if (todos.isEmpty()) {
            EmptyState(Modifier.padding(paddingValues))
        } else {
            LazyColumn(
                modifier            = Modifier.fillMaxSize().padding(paddingValues),
                contentPadding      = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // ── Summary Card ──────────────────────────────────────────
                item {
                    val done = todos.count { it.isCompleted }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors   = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Row(
                            modifier              = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Total: ${todos.size} tugas",
                                style = MaterialTheme.typography.bodyMedium)
                            Text("Selesai: $done/${todos.size}",
                                style      = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // ── Todo Items (FIXED: gunakan items bukan count) ─────────
                items(todos, key = { it.id }) { todo ->
                    TodoItemCard(
                        todo     = todo,
                        onToggle = { viewModel.toggleTodo(todo) },
                        onEdit   = { editingTodo = todo },
                        onDelete = { viewModel.deleteTodo(todo.id) }
                    )
                }

                item { Spacer(Modifier.height(88.dp)) }
            }
        }
    }

    // ── Add Dialog ───────────────────────────────────────────────
    if (showAddDialog) {
        AddEditTodoDialog(
            dialogTitle         = "Tambah Tugas Baru",
            initialTitle        = "",
            initialDescription  = "",
            existingImagePath   = null,
            tempImageUri        = tempImageUri,
            hasCameraPermission = hasCameraPermission,
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onTakePhoto         = {
                val uri = viewModel.prepareImageUri(context)
                cameraLauncher.launch(uri)
            },
            onClearImage        = viewModel::clearTempImage,
            onDismiss           = { showAddDialog = false; viewModel.clearTempImage() },
            onConfirm           = { title, desc ->
                viewModel.addTodo(title, desc)
                showAddDialog = false
            }
        )
    }

    // ── Edit Dialog ──────────────────────────────────────────────
    editingTodo?.let { todo ->
        AddEditTodoDialog(
            dialogTitle         = "Edit Tugas",
            initialTitle        = todo.title,
            initialDescription  = todo.description,
            existingImagePath   = todo.imagePath,
            tempImageUri        = tempImageUri,
            hasCameraPermission = hasCameraPermission,
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onTakePhoto         = {
                val uri = viewModel.prepareImageUri(context)
                cameraLauncher.launch(uri)
            },
            onClearImage        = viewModel::clearTempImage,
            onDismiss           = { editingTodo = null; viewModel.clearTempImage() },
            onConfirm           = { title, desc ->
                viewModel.updateTodo(
                    todo.copy(
                        title       = title,
                        description = desc,
                        imagePath   = viewModel.getEffectiveImagePath(todo.imagePath)
                    )
                )
                editingTodo = null
            }
        )
    }
}

// ═══════════════════════════════════════════════════════════════
//  TodoItemCard – Kartu item tugas
// ═══════════════════════════════════════════════════════════════
@Composable
fun TodoItemCard(
    todo: Todo,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dateStr = remember(todo.createdAt) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))
            .format(Date(todo.createdAt))
    }

    Card(
        modifier  = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors    = CardDefaults.cardColors(
            containerColor = if (todo.isCompleted)
                MaterialTheme.colorScheme.surfaceVariant
            else
                MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {

            // ── Header row ────────────────────────────────────────
            Row(
                modifier          = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = todo.isCompleted, onCheckedChange = { onToggle() })

                Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(
                        text           = todo.title,
                        style          = MaterialTheme.typography.titleSmall,
                        fontWeight     = FontWeight.SemiBold,
                        textDecoration = if (todo.isCompleted) TextDecoration.LineThrough else null,
                        color          = if (todo.isCompleted)
                            MaterialTheme.colorScheme.outline
                        else
                            MaterialTheme.colorScheme.onSurface
                    )
                    if (todo.description.isNotBlank()) {
                        Text(
                            text     = todo.description,
                            style    = MaterialTheme.typography.bodySmall,
                            color    = MaterialTheme.colorScheme.outline,
                            maxLines = 2
                        )
                    }
                    Text(
                        text  = dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }

                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector        = Icons.Default.Edit,
                            contentDescription = "Edit",
                            tint               = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector        = Icons.Default.Delete,
                            contentDescription = "Hapus",
                            tint               = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // ── Foto lampiran ─────────────────────────────────────
            todo.imagePath?.let { path ->
                val file = File(path)
                if (file.exists()) {
                    Spacer(Modifier.height(8.dp))
                    AsyncImage(
                        model              = file,
                        contentDescription = "Foto lampiran",
                        modifier           = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(MaterialTheme.shapes.medium),
                        contentScale       = ContentScale.Crop
                    )
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════
//  AddEditTodoDialog – Dialog tambah / edit tugas
// ═══════════════════════════════════════════════════════════════
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditTodoDialog(
    dialogTitle: String,
    initialTitle: String,
    initialDescription: String,
    existingImagePath: String?,
    tempImageUri: Uri?,
    hasCameraPermission: Boolean,
    onRequestPermission: () -> Unit,
    onTakePhoto: () -> Unit,
    onClearImage: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var title      by remember { mutableStateOf(initialTitle) }
    var description by remember { mutableStateOf(initialDescription) }
    var titleError  by remember { mutableStateOf(false) }

    val displayUri: Any? = tempImageUri
        ?: existingImagePath?.let { p -> File(p).takeIf { it.exists() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title  = { Text(dialogTitle, fontWeight = FontWeight.Bold) },
        text   = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                // ── Input Judul ───────────────────────────────────
                OutlinedTextField(
                    value          = title,
                    onValueChange  = { title = it; titleError = false },
                    label          = { Text("Judul Tugas *") },
                    isError        = titleError,
                    supportingText = if (titleError) {{ Text("Judul tidak boleh kosong!") }} else null,
                    modifier       = Modifier.fillMaxWidth(),
                    singleLine     = true
                )

                // ── Input Deskripsi ───────────────────────────────
                OutlinedTextField(
                    value         = description,
                    onValueChange = { description = it },
                    label         = { Text("Deskripsi (opsional)") },
                    modifier      = Modifier.fillMaxWidth(),
                    maxLines      = 3
                )

                HorizontalDivider()

                // ── Kamera / Foto ─────────────────────────────────
                Text(
                    text  = "Lampiran Foto",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline
                )

                if (displayUri != null) {
                    Box(Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model              = displayUri,
                            contentDescription = "Preview foto",
                            modifier           = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(MaterialTheme.shapes.medium),
                            contentScale       = ContentScale.Crop
                        )
                        IconButton(
                            onClick  = onClearImage,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = CircleShape
                                )
                                .size(32.dp)
                        ) {
                            Icon(
                                imageVector        = Icons.Default.Close,
                                contentDescription = "Hapus foto",
                                tint               = MaterialTheme.colorScheme.onErrorContainer,
                                modifier           = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick  = { if (hasCameraPermission) onTakePhoto() else onRequestPermission() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CameraAlt, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (hasCameraPermission) "Ambil Foto dengan Kamera"
                            else "Minta Izin Kamera"
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) titleError = true
                else onConfirm(title.trim(), description.trim())
            }) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

// ═══════════════════════════════════════════════════════════════
//  EmptyState – Tampilan saat belum ada tugas
// ═══════════════════════════════════════════════════════════════
@Composable
fun EmptyState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector        = Icons.Default.CheckCircle,
                contentDescription = null,
                modifier           = Modifier.size(80.dp),
                tint               = MaterialTheme.colorScheme.outline
            )
            Text(
                text  = "Belum ada tugas",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.outline
            )
            Text(
                text  = "Ketuk tombol + untuk menambah tugas baru",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}