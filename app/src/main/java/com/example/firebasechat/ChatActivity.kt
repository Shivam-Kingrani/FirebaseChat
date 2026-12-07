package com.example.firebasechat

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query

class ChatActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var messagesAdapter: MessageAdapter

    private val messages = mutableListOf<Message>()

    private var messagesListener: ListenerRegistration? = null

    private lateinit var chatId: String
    private lateinit var currentUid: String
    private lateinit var receiverId: String
    private lateinit var receiverName: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_chat)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val currentUser = auth.currentUser

        if (currentUser == null) {
            finish()
            return
        }

        currentUid = currentUser.uid
        receiverId = intent.getStringExtra("receiverId") ?: ""
        receiverName = intent.getStringExtra("receiverName") ?: "Chat"

        if (receiverId.isEmpty() || receiverId == currentUid) {
            Toast.makeText(this, "Invalid conversation", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        chatId = listOf(currentUid, receiverId).sorted().joinToString("_")

        val title = findViewById<TextView>(R.id.tvChatTitle)
        val recyclerView = findViewById<RecyclerView>(R.id.recyclerMessages)
        val messageInput = findViewById<EditText>(R.id.etMessage)
        val sendButton = findViewById<Button>(R.id.btnSend)

        title.text = receiverName

        messagesAdapter = MessageAdapter(messages)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = messagesAdapter

        createChatIfNeeded()
        listenToMessages()

        sendButton.setOnClickListener {
            val text = messageInput.text.toString().trim()

            if (text.isEmpty()) {
                Toast.makeText(this, "Enter a message", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            sendMessage(text, messageInput)
        }
    }

    private fun createChatIfNeeded() {
        val chatData = hashMapOf(
            "members" to listOf(currentUid, receiverId),
            "lastMessage" to "",
            "lastMessageAt" to 0L
        )

        db.collection("chats")
            .document(chatId)
            .set(chatData, com.google.firebase.firestore.SetOptions.merge())
            .addOnFailureListener { error ->
                Toast.makeText(
                    this,
                    error.localizedMessage ?: "Could not open chat",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun sendMessage(text: String, input: EditText) {
        val timestamp = System.currentTimeMillis()

        val message = Message(
            senderId = currentUid,
            text = text,
            timestamp = timestamp
        )

        val chatRef = db.collection("chats").document(chatId)

        chatRef.collection("messages")
            .add(message)
            .addOnSuccessListener {

                chatRef.update(
                    mapOf(
                        "lastMessage" to text,
                        "lastMessageAt" to timestamp
                    )
                ).addOnFailureListener { error ->
                    Toast.makeText(
                        this,
                        error.localizedMessage ?: "Last message update failed",
                        Toast.LENGTH_LONG
                    ).show()
                }

                input.text.clear()
            }
            .addOnFailureListener { error ->
                Toast.makeText(
                    this,
                    error.localizedMessage ?: "Message sending failed",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun listenToMessages() {
        messagesListener = db.collection("chats")
            .document(chatId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->

                if (error != null) {
                    Toast.makeText(this, error.localizedMessage, Toast.LENGTH_LONG).show()
                    return@addSnapshotListener
                }

                if (snapshot == null) return@addSnapshotListener

                messages.clear()

                for (document in snapshot.documents) {
                    val message = document.toObject(Message::class.java)

                    if (message != null) {
                        messages.add(message)
                    }
                }

                messagesAdapter.notifyDataSetChanged()

                if (messages.isNotEmpty()) {
                    findViewById<RecyclerView>(R.id.recyclerMessages)
                        .scrollToPosition(messages.size - 1)
                }
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        messagesListener?.remove()
    }
}