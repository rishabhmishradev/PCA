package com.example.pca

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onLogout: () -> Unit,
    onSwitchRole: () -> Unit = {},
    onViewWeeklyReport: () -> Unit = {},
    onViewUsageStats: () -> Unit = {},
    onViewLocation: () -> Unit = {},
    onViewSystemTest: () -> Unit = {}
) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    var role by remember { mutableStateOf("loading") }
    val uid = auth.currentUser?.uid

    LaunchedEffect(uid) {
        if (uid != null) {
            db.collection("users").document(uid).get()
                .addOnSuccessListener { document ->
                    role = document.getString("role") ?: "unknown"
                }
                .addOnFailureListener {
                    role = "error"
                }
        }
    }

    when (role) {
        "loading" -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        "parent" -> {
            ParentDashboardScreen(onLogout, onSwitchRole, onViewWeeklyReport, onViewUsageStats, onViewLocation, onViewSystemTest)
        }
        "child" -> {
            ChildDashboardScreen(onLogout, onViewUsageStats, onViewSystemTest)
        }
        else -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Role not found or Error", style = MaterialTheme.typography.headlineSmall)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onSwitchRole) { Text("Select Role") }
                    TextButton(onClick = onLogout) { Text("Logout") }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParentDashboardScreen(
    onLogout: () -> Unit,
    onSwitchRole: () -> Unit,
    onViewWeeklyReport: () -> Unit,
    onViewUsageStats: () -> Unit,
    onViewLocation: () -> Unit,
    onViewSystemTest: () -> Unit
) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    
    var linkingCode by remember { mutableStateOf("") }
    var isLinking by remember { mutableStateOf(false) }
    var linkedChildId by remember { mutableStateOf<String?>(null) }
    var childName by remember { mutableStateOf("Child") }
    var childUsage by remember { mutableStateOf<List<UsageData>>(emptyList()) }
    var micActive by remember { mutableStateOf(false) }

    // Fetch Linked Child Info
    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect
        db.collection("users").document(uid).addSnapshotListener { snapshot, _ ->
            linkedChildId = snapshot?.getString("linkedChildId")
        }
    }

    // Fetch Child Data if linked
    LaunchedEffect(linkedChildId) {
        linkedChildId?.let { id ->
            db.collection("users").document(id).get().addOnSuccessListener { 
                childName = it.getString("email")?.split("@")?.get(0) ?: "Child"
            }
            
            // Listen to mic status
            db.collection("users").document(id).addSnapshotListener { snapshot, _ ->
                micActive = snapshot?.getBoolean("micActive") ?: false
            }
            
            // Listen to child usage
            db.collection("usage").document(id)
                .addSnapshotListener { snapshot, _ ->
                    @Suppress("UNCHECKED_CAST")
                    val apps = snapshot?.get("apps") as? List<Map<String, Any>>
                    childUsage = apps?.map {
                        UsageData(
                            appName = it["n"].toString(),
                            packageName = it["p"].toString(),
                            usageMinutes = (it["m"] as? Long) ?: 0L
                        )
                    }?.sortedByDescending { it.usageMinutes }?.take(3) ?: emptyList()
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Parent Control", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onViewSystemTest) { Icon(Icons.Default.Build, "Test") }
                    IconButton(onClick = onLogout) { Icon(Icons.Default.ExitToApp, "Logout") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(Modifier.height(8.dp)) }

            if (linkedChildId == null) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Link Child Device", fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = linkingCode,
                                onValueChange = { linkingCode = it },
                                label = { Text("6-digit Code") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (linkingCode.length == 6) {
                                        isLinking = true
                                        ConnectionManager.linkChild(linkingCode) { _, msg ->
                                            isLinking = false
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                                enabled = !isLinking
                            ) {
                                if (isLinking) CircularProgressIndicator(Modifier.size(20.dp)) else Text("Link")
                            }
                        }
                    }
                }
            } else {
                item {
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, null)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Monitoring: $childName", fontWeight = FontWeight.Bold)
                                Text("Device: Online", style = MaterialTheme.typography.labelSmall, color = Color(0xFF4CAF50))
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { 
                                val uid = auth.currentUser?.uid
                                if (uid != null) {
                                    db.collection("users").document(uid).update("role", null).addOnSuccessListener {
                                        onSwitchRole()
                                    }
                                }
                            }) { Icon(Icons.Default.Refresh, "Switch Role", tint = MaterialTheme.colorScheme.primary) }
                            
                            // MIC ACTION BUTTON (Fixed Icons)
                            IconButton(onClick = { 
                                linkedChildId?.let { id ->
                                    db.collection("users").document(id).update("micActive", !micActive)
                                }
                            }) { 
                                Icon(
                                    imageVector = if (micActive) Icons.Default.Call else Icons.Default.Phone, 
                                    contentDescription = "Mic", 
                                    tint = if (micActive) Color.Red else MaterialTheme.colorScheme.primary 
                                ) 
                            }
                            
                            IconButton(onClick = onViewLocation) { Icon(Icons.Default.LocationOn, "Map", tint = MaterialTheme.colorScheme.primary) }
                        }
                    }
                }

                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Top Apps (Today)", fontWeight = FontWeight.Bold)
                            if (childUsage.isEmpty()) {
                                Text("No data received yet.", style = MaterialTheme.typography.bodySmall)
                            }
                            childUsage.forEach { app ->
                                val hours = app.usageMinutes / 60
                                val mins = app.usageMinutes % 60
                                val displayTime = if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
                                
                                ListItem(
                                    headlineContent = { Text(app.appName) },
                                    trailingContent = { Text(displayTime, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
                                )
                            }
                            TextButton(onClick = onViewUsageStats, modifier = Modifier.align(Alignment.End)) {
                                Text("View All")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChildDashboardScreen(onLogout: () -> Unit, onViewUsageStats: () -> Unit, onViewSystemTest: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    
    var childCode by remember { mutableStateOf("...") }
    var todayUsage by remember { mutableStateOf(0L) }
    var micActive by remember { mutableStateOf(false) }
    
    var hasUsagePermission by remember { mutableStateOf(UsageStatsHelper.hasPermission(context)) }
    var hasLocationPermission by remember { 
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        ) 
    }

    // Listen to mic status on child side
    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect
        db.collection("users").document(uid).addSnapshotListener { snapshot, _ ->
            micActive = snapshot?.getBoolean("micActive") ?: false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsagePermission = UsageStatsHelper.hasPermission(context)
                hasLocationPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted -> hasLocationPermission = isGranted }
    )

    LaunchedEffect(Unit) {
        ConnectionManager.getOrGenerateChildCode { childCode = it }
        while(true) {
            if (UsageStatsHelper.hasPermission(context)) {
                UsageStatsHelper.syncUsageToFirebase(context)
                val stats = UsageStatsHelper.getRealUsageStats(context)
                todayUsage = stats.sumOf { it.usageMinutes }
            }
            delay(60000)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Child Dashboard", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onViewSystemTest) { Icon(Icons.Default.Build, null) }
                    IconButton(onClick = onLogout) { Icon(Icons.Default.ExitToApp, null) }
                }
            )
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                
                // MIC ACTIVE BANNER (Fixed Icons)
                if (micActive) {
                    Card(colors = CardDefaults.cardColors(containerColor = Color.Red), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Call, null, tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("Microphone is currently ACTIVE", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("This device is monitored by your parent.", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Spacer(Modifier.height(24.dp))

                Text("Your Linking Code", style = MaterialTheme.typography.labelLarge)
                Text(childCode, style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)

                Spacer(Modifier.height(32.dp))

                ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Total Usage Today")
                        Text("${todayUsage / 60}h ${todayUsage % 60}m", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Button(onClick = onViewUsageStats, modifier = Modifier.fillMaxWidth()) {
                    Text("View My Stats")
                }
            }

            if (!hasUsagePermission || !hasLocationPermission) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Black.copy(alpha = 0.7f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.Lock, null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(16.dp))
                                Text("Setup Required", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("Please grant permissions to enable monitoring.", textAlign = TextAlign.Center)
                                Spacer(modifier = Modifier.height(24.dp))

                                if (!hasUsagePermission) {
                                    Button(onClick = { 
                                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                    }, modifier = Modifier.fillMaxWidth()) {
                                        Text("Grant Usage Access")
                                    }
                                }
                                if (!hasUsagePermission && !hasLocationPermission) Spacer(modifier = Modifier.height(12.dp))
                                if (!hasLocationPermission) {
                                    Button(onClick = { 
                                        val intent = android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                        context.startActivity(intent)
                                    }, modifier = Modifier.fillMaxWidth()) {
                                        Text("Grant Location Access")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
