package com.example.firebasechat

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class ConversationsActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: UserAdapter

    private val users = mutableListOf<Chat>()
    private var usersListener: ListenerRegistration? = null
    private var chatsListener: ListenerRegistration? = null

    private val lastMessages = mutableMapOf<String, Pair<String, Long>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_conversations)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val currentUser = auth.currentUser

        if (currentUser == null) {
            goToLogin()
            return
        }

        val recyclerView = findViewById<RecyclerView>(R.id.recyclerUsers)
        val logout = findViewById<Button>(R.id.btnLogout)

        adapter = UserAdapter(users) { selectedUser ->
            val intent = Intent(this, ChatActivity::class.java)
            intent.putExtra("receiverId", selectedUser.uid)
            intent.putExtra("receiverName", selectedUser.name)
            startActivity(intent)
        }

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        logout.setOnClickListener {
            auth.signOut()
            goToLogin()
        }

        listenToUsers(currentUser.uid)
        listenToChats(currentUser.uid)
    }

    private fun listenToUsers(currentUid: String) {
        usersListener = db.collection("users")
            .addSnapshotListener { snapshot, error ->

                if (error != null) {
                    Toast.makeText(this, error.localizedMessage, Toast.LENGTH_LONG).show()
                    return@addSnapshotListener
                }

                if (snapshot == null) return@addSnapshotListener

                users.clear()

                for (document in snapshot.documents) {
                    val user = document.toObject(User::class.java)

                    if (user != null && user.uid != currentUid) {
                        val latest = lastMessages[user.uid]

                        users.add(
                            Chat(
                                uid = user.uid,
                                name = user.name,
                                lastMessage = latest?.first ?: "",
                                lastMessageAt = latest?.second ?: 0L
                            )
                        )
                    }
                }

                sortAndRefresh()
            }
    }

    private fun listenToChats(currentUid: String) {
        chatsListener = db.collection("chats")
            .whereArrayContains("members", currentUid)
            .addSnapshotListener { snapshot, error ->

                if (error != null) {
                    Toast.makeText(this, error.localizedMessage, Toast.LENGTH_LONG).show()
                    return@addSnapshotListener
                }

                if (snapshot == null) return@addSnapshotListener

                lastMessages.clear()

                for (document in snapshot.documents) {
                    val members = document.get("members") as? List<*>
                    val otherUid = members
                        ?.filterIsInstance<String>()
                        ?.firstOrNull { it != currentUid }

                    if (otherUid != null) {
                        val lastMessage = document.getString("lastMessage") ?: ""
                        val lastTime = document.getLong("lastMessageAt") ?: 0L

                        lastMessages[otherUid] = Pair(lastMessage, lastTime)
                    }
                }

                users.forEachIndexed { index, user ->
                    val latest = lastMessages[user.uid]
                    users[index] = user.copy(
                        lastMessage = latest?.first ?: "",
                        lastMessageAt = latest?.second ?: 0L
                    )
                }

                sortAndRefresh()
            }
    }

    private fun sortAndRefresh() {
        users.sortByDescending { it.lastMessageAt }
        adapter.notifyDataSetChanged()
    }

    private fun goToLogin() {
        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        usersListener?.remove()
        chatsListener?.remove()
    }
}