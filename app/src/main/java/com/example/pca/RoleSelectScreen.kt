package com.example.pca

import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

@Composable
fun RoleSelectScreen(onRoleSaved: () -> Unit = {}) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Select Your Role",
            style = MaterialTheme.typography.headlineMedium
        )

        Spacer(modifier = Modifier.height(32.dp))

        if (isLoading) {
            CircularProgressIndicator()
        } else {
            // Parent Button
            Button(
                onClick = {
                    val uid = auth.currentUser?.uid
                    if (uid != null) {
                        isLoading = true
                        val data = mapOf("role" to "parent")
                        db.collection("users").document(uid)
                            .set(data, SetOptions.merge())
                            .addOnCompleteListener { task ->
                                isLoading = false
                                if (task.isSuccessful) {
                                    Toast.makeText(context, "Role saved: Parent", Toast.LENGTH_SHORT).show()
                                    onRoleSaved()
                                } else {
                                    val error = task.exception?.message ?: "Unknown error"
                                    Log.e("FirestoreError", error)
                                    Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                                }
                            }
                    } else {
                        Toast.makeText(context, "User not logged in", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
            ) {
                Text(text = "I am Parent")
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Child Button
            Button(
                onClick = {
                    val uid = auth.currentUser?.uid
                    if (uid != null) {
                        isLoading = true
                        val data = mapOf("role" to "child")
                        db.collection("users").document(uid)
                            .set(data, SetOptions.merge())
                            .addOnCompleteListener { task ->
                                isLoading = false
                                if (task.isSuccessful) {
                                    Toast.makeText(context, "Role saved: Child", Toast.LENGTH_SHORT).show()
                                    onRoleSaved()
                                } else {
                                    val error = task.exception?.message ?: "Unknown error"
                                    Log.e("FirestoreError", error)
                                    Toast.makeText(context, "Error: $error", Toast.LENGTH_LONG).show()
                                }
                            }
                    } else {
                        Toast.makeText(context, "User not logged in", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
            ) {
                Text(text = "I am Child")
            }
        }
    }
}
