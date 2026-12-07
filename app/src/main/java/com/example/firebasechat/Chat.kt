package com.example.firebasechat

data class Chat(
    val uid: String = "",
    val name: String = "",
    val lastMessage: String = "",
    val lastMessageAt: Long = 0L
)