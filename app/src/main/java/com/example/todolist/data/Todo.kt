package com.example.todolist.data

data class Todo(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val isCompleted: Boolean = false,
    val imagePath: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
