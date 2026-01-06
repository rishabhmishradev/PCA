package com.example.pca

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

object ConnectionManager {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    /**
     * CHILD SIDE: Fetch or Generate a fixed 6-digit linking code.
     */
    fun getOrGenerateChildCode(onSuccess: (String) -> Unit) {
        val uid = auth.currentUser?.uid ?: return
        
        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val existingCode = doc.getString("childCode")
                if (existingCode != null) {
                    onSuccess(existingCode)
                } else {
                    val newCode = (100000..999999).random().toString()
                    db.collection("users").document(uid)
                        .update("childCode", newCode)
                        .addOnSuccessListener {
                            Log.d("ConnManager", "New fixed child code generated: $newCode")
                            onSuccess(newCode)
                        }
                }
            }
    }

    /**
     * PARENT SIDE: Link a child using their code and lock them together.
     */
    fun linkChild(code: String, onResult: (Boolean, String) -> Unit) {
        val parentUid = auth.currentUser?.uid ?: return
        
        db.collection("users")
            .whereEqualTo("childCode", code)
            .get()
            .addOnSuccessListener { documents ->
                if (documents.isEmpty) {
                    onResult(false, "Invalid Code. Please check again.")
                } else {
                    val childDoc = documents.documents[0]
                    val childUid = childDoc.id
                    
                    // Link Parent to Child
                    db.collection("users").document(childUid)
                        .update("parentId", parentUid)
                        .addOnSuccessListener {
                            // Link Child to Parent (Locking them)
                            db.collection("users").document(parentUid)
                                .update("linkedChildId", childUid)
                                .addOnSuccessListener {
                                    onResult(true, "Successfully linked and locked with child!")
                                }
                        }
                }
            }
            .addOnFailureListener { e ->
                onResult(false, "Error: ${e.message}")
            }
    }

    /**
     * SIMULATE ALERT: Trigger an alert from Child to Parent.
     */
    fun triggerRestrictedAppAlert(appName: String) {
        val childUid = auth.currentUser?.uid ?: return
        
        db.collection("users").document(childUid).get()
            .addOnSuccessListener { doc ->
                val parentId = doc.getString("parentId")
                if (parentId != null) {
                    val alert = mapOf(
                        "childId" to childUid,
                        "parentId" to parentId,
                        "appName" to appName,
                        "timestamp" to System.currentTimeMillis()
                    )
                    db.collection("alerts").add(alert)
                }
            }
    }
}
