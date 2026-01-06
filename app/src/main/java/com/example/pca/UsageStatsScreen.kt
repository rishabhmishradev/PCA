package com.example.pca

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsageStatsScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    
    var hasPermission by remember { mutableStateOf(UsageStatsHelper.hasPermission(context)) }
    var usageStats by remember { mutableStateOf(emptyList<UsageData>()) }
    var isLoading by remember { mutableStateOf(true) }
    var userRole by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect
        db.collection("users").document(uid).get().addOnSuccessListener { 
            userRole = it.getString("role") ?: ""
            hasPermission = UsageStatsHelper.hasPermission(context)
            
            if (userRole == "child" && hasPermission) {
                usageStats = UsageStatsHelper.getRealUsageStats(context)
                UsageStatsHelper.syncUsageToFirebase(context) 
            } else if (userRole == "parent") {
                db.collection("usage").document(uid).get() // In a real app, fetch linked child UID
                    .addOnSuccessListener { usageDoc ->
                        val apps = usageDoc.get("apps") as? List<Map<String, Any>>
                        usageStats = apps?.map {
                            UsageData(
                                appName = it["n"].toString(),
                                packageName = it["p"].toString(),
                                usageMinutes = (it["m"] as? Long) ?: 0L
                            )
                        } ?: emptyList()
                    }
            }
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if(userRole == "parent") "Child's Usage" else "My Usage", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (userRole == "child" && !hasPermission) {
                PermissionDisclosureScreen(onOpenSettings = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) })
            } else {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    if (userRole == "child") {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Usage is being shared with your parent.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(usageStats) { data ->
                            UsageItem(data)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UsageItem(data: UsageData) {
    Card(modifier = Modifier.fillMaxWidth()) {
        ListItem(
            leadingContent = {
                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(40.dp))
            },
            headlineContent = { Text(data.appName, fontWeight = FontWeight.SemiBold) },
            supportingContent = { Text(data.packageName, style = MaterialTheme.typography.labelSmall) },
            trailingContent = {
                Text("${data.usageMinutes}m", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
        )
    }
}

@Composable
fun PermissionDisclosureScreen(onOpenSettings: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(80.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(24.dp))
        Text("Usage Access Required", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("To track usage, please enable 'Usage Access' in settings.", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Open Settings")
        }
    }
}
