package com.example.todolist.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * SQLiteOpenHelper untuk operasi CRUD tugas (todo).
 * Menyimpan data secara lokal menggunakan SQLite.
 */
class TodoDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "todo_database.db"
        private const val DATABASE_VERSION = 1

        const val TABLE_NAME      = "todos"
        const val COL_ID          = "id"
        const val COL_TITLE       = "title"
        const val COL_DESCRIPTION = "description"
        const val COL_COMPLETED   = "is_completed"
        const val COL_IMAGE_PATH  = "image_path"
        const val COL_CREATED_AT  = "created_at"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_NAME (
                $COL_ID          INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TITLE       TEXT    NOT NULL,
                $COL_DESCRIPTION TEXT    DEFAULT '',
                $COL_COMPLETED   INTEGER DEFAULT 0,
                $COL_IMAGE_PATH  TEXT,
                $COL_CREATED_AT  INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    // ── CREATE ──────────────────────────────────────────────────────────────
    fun insertTodo(todo: Todo): Long {
        val values = ContentValues().apply {
            put(COL_TITLE,       todo.title)
            put(COL_DESCRIPTION, todo.description)
            put(COL_COMPLETED,   if (todo.isCompleted) 1 else 0)
            put(COL_IMAGE_PATH,  todo.imagePath)
            put(COL_CREATED_AT,  todo.createdAt)
        }
        return writableDatabase.insert(TABLE_NAME, null, values)
    }

    // ── READ ─────────────────────────────────────────────────────────────────
    fun getAllTodos(): List<Todo> {
        val result = mutableListOf<Todo>()
        val cursor = readableDatabase.query(
            TABLE_NAME, null, null, null, null, null, "$COL_CREATED_AT DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                result += Todo(
                    id          = it.getLong(it.getColumnIndexOrThrow(COL_ID)),
                    title       = it.getString(it.getColumnIndexOrThrow(COL_TITLE)),
                    description = it.getString(it.getColumnIndexOrThrow(COL_DESCRIPTION)) ?: "",
                    isCompleted = it.getInt(it.getColumnIndexOrThrow(COL_COMPLETED)) == 1,
                    imagePath   = it.getString(it.getColumnIndexOrThrow(COL_IMAGE_PATH)),
                    createdAt   = it.getLong(it.getColumnIndexOrThrow(COL_CREATED_AT))
                )
            }
        }
        return result
    }

    // ── UPDATE ───────────────────────────────────────────────────────────────
    fun updateTodo(todo: Todo): Int {
        val values = ContentValues().apply {
            put(COL_TITLE,       todo.title)
            put(COL_DESCRIPTION, todo.description)
            put(COL_COMPLETED,   if (todo.isCompleted) 1 else 0)
            put(COL_IMAGE_PATH,  todo.imagePath)
        }
        return writableDatabase.update(
            TABLE_NAME, values, "$COL_ID = ?", arrayOf(todo.id.toString())
        )
    }

    // ── DELETE ───────────────────────────────────────────────────────────────
    fun deleteTodo(id: Long): Int =
        writableDatabase.delete(TABLE_NAME, "$COL_ID = ?", arrayOf(id.toString()))
}
