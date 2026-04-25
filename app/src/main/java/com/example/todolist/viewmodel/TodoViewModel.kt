package com.example.todolist.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.todolist.data.Todo
import com.example.todolist.data.TodoDatabaseHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

/**
 * ViewModel yang mengelola state daftar tugas dan logika kamera.
 */
class TodoViewModel(application: Application) : AndroidViewModel(application) {

    private val dbHelper = TodoDatabaseHelper(application)

    private val _todos = MutableStateFlow<List<Todo>>(emptyList())
    val todos: StateFlow<List<Todo>> = _todos.asStateFlow()

    // URI foto sementara sebelum disimpan
    private val _tempImageUri = MutableStateFlow<Uri?>(null)
    val tempImageUri: StateFlow<Uri?> = _tempImageUri.asStateFlow()

    private var _tempImagePath: String? = null

    init { loadTodos() }

    private fun loadTodos() {
        viewModelScope.launch(Dispatchers.IO) {
            _todos.value = dbHelper.getAllTodos()
        }
    }

    // ── CRUD ─────────────────────────────────────────────────────────────────

    fun addTodo(title: String, description: String) {
        if (title.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dbHelper.insertTodo(
                Todo(title = title.trim(), description = description.trim(), imagePath = _tempImagePath)
            )
            _tempImagePath = null
            _tempImageUri.value = null
            loadTodos()
        }
    }

    fun updateTodo(todo: Todo) {
        viewModelScope.launch(Dispatchers.IO) {
            dbHelper.updateTodo(todo)
            _tempImagePath = null
            _tempImageUri.value = null
            loadTodos()
        }
    }

    fun deleteTodo(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            dbHelper.deleteTodo(id)
            loadTodos()
        }
    }

    fun toggleTodo(todo: Todo) = updateTodo(todo.copy(isCompleted = !todo.isCompleted))

    // ── CAMERA ───────────────────────────────────────────────────────────────

    /**
     * Membuat URI file foto sementara dan menyiapkan FileProvider.
     * Dipanggil sebelum meluncurkan kamera.
     */
    fun prepareImageUri(context: Context): Uri {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val imageFile = File(context.getExternalFilesDir("Pictures"), "TODO_$stamp.jpg")
        _tempImagePath = imageFile.absolutePath
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", imageFile
        )
        _tempImageUri.value = uri
        return uri
    }

    /** Dipanggil setelah kamera selesai. Jika gagal, URI dibersihkan. */
    fun onPhotoCaptured(success: Boolean) {
        if (!success) {
            _tempImagePath = null
            _tempImageUri.value = null
        }
    }

    fun clearTempImage() {
        _tempImagePath = null
        _tempImageUri.value = null
    }

    /**
     * Mengembalikan path gambar efektif:
     * jika ada foto baru pakai yang baru, jika tidak pakai yang lama.
     */
    fun getEffectiveImagePath(existingPath: String?): String? =
        _tempImagePath ?: existingPath
}
