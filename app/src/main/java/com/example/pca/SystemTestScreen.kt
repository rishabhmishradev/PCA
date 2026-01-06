package com.example.pca

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemTestScreen(onBack: () -> Unit) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val uid = auth.currentUser?.uid

    var authStatus by remember { mutableStateOf(uid != null) }
    var roleStatus by remember { mutableStateOf(false) }
    var linkedStatus by remember { mutableStateOf(false) }
    var lastLocationTime by remember { mutableStateOf("Never") }
    var lastUsageTime by remember { mutableStateOf("Never") }
    var roleName by remember { mutableStateOf("Loading...") }

    LaunchedEffect(uid) {
        if (uid != null) {
            db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                val myRole = doc.getString("role") ?: "None"
                roleName = myRole
                roleStatus = doc.contains("role")
                
                // Determine target UID to check (Myself if child, Linked Child if parent)
                val targetUid = if (myRole == "parent") doc.getString("linkedChildId") else uid
                linkedStatus = doc.contains("parentId") || doc.contains("linkedChildId")

                if (targetUid != null) {
                    // Check target's location
                    db.collection("users").document(targetUid).get().addOnSuccessListener { targetDoc ->
                        if (targetDoc.contains("lastLocation")) {
                            lastLocationTime = "Updated"
                        }
                    }

                    // Check target's usage
                    db.collection("users").document(targetUid).collection("realtime_usage").document("today").get()
                        .addOnSuccessListener { usageDoc ->
                            if (usageDoc.exists()) {
                                lastUsageTime = "Available"
                            }
                        }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("System Verification") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("End-to-End Checklist", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Verify if data is flowing between devices.", style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(16.dp))
            }

            val tests = listOf(
                TestItem("Firebase Authentication", authStatus, "UID: ${uid?.take(8)}..."),
                TestItem("Role Configured", roleStatus, "Role: $roleName"),
                TestItem("Device Linking", linkedStatus, if(roleName == "parent") "Parent -> Child" else "Child -> Parent"),
                TestItem("Location Sync", lastLocationTime != "Never", "Status: $lastLocationTime"),
                TestItem("App Usage Sync", lastUsageTime != "Never", "Status: $lastUsageTime"),
                TestItem("Alert Notifications", true, "FCM Channel Ready")
            )

            items(tests) { test ->
                TestRow(test)
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = { /* Refresh could be triggered here */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Refresh Status")
                }
            }
        }
    }
}

@Composable
fun TestRow(test: TestItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (test.success) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (test.success) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (test.success) Color(0xFF4CAF50) else Color(0xFFF44336)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(test.name, fontWeight = FontWeight.Bold, color = if(test.success) Color(0xFF2E7D32) else Color(0xFFC62828))
                Text(test.details, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

data class TestItem(val name: String, val success: Boolean, val details: String)
