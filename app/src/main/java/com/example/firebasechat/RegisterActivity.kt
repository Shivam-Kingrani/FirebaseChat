package com.example.firebasechat

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class RegisterActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val name = findViewById<EditText>(R.id.etName)
        val email = findViewById<EditText>(R.id.etEmail)
        val password = findViewById<EditText>(R.id.etPassword)
        val confirmPassword = findViewById<EditText>(R.id.etConfirmPassword)
        val register = findViewById<Button>(R.id.btnRegister)
        val login = findViewById<TextView>(R.id.tvLogin)

        register.setOnClickListener {

            val fullName = name.text.toString().trim()
            val userEmail = email.text.toString().trim()
            val userPassword = password.text.toString()
            val confirm = confirmPassword.text.toString()

            if (fullName.isEmpty() || userEmail.isEmpty() ||
                userPassword.isEmpty() || confirm.isEmpty()
            ) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(userEmail).matches()) {
                Toast.makeText(this, "Invalid email format", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (userPassword.length < 6) {
                Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (userPassword != confirm) {
                Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            auth.createUserWithEmailAndPassword(userEmail, userPassword)
                .addOnSuccessListener { result ->

                    val firebaseUser = result.user

                    if (firebaseUser == null) {
                        Toast.makeText(this, "Account created but user unavailable", Toast.LENGTH_LONG).show()
                        return@addOnSuccessListener
                    }

                    val user = User(
                        uid = firebaseUser.uid,
                        name = fullName,
                        email = userEmail
                    )

                    db.collection("users")
                        .document(firebaseUser.uid)
                        .set(user)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Registration successful", Toast.LENGTH_SHORT).show()

                            startActivity(
                                Intent(this, ConversationsActivity::class.java)
                            )
                            finish()
                        }
                        .addOnFailureListener { error ->
                            Toast.makeText(
                                this,
                                error.localizedMessage ?: "Profile save failed",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                }
                .addOnFailureListener { error ->
                    Toast.makeText(
                        this,
                        error.localizedMessage ?: "Registration failed",
                        Toast.LENGTH_LONG
                    ).show()
                }
        }

        login.setOnClickListener {
            finish()
        }
    }
}