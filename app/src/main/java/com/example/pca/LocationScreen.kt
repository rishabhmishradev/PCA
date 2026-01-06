package com.example.pca

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.os.BatteryManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    var userRole by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val uid = auth.currentUser?.uid ?: return@LaunchedEffect
        db.collection("users").document(uid).get().addOnSuccessListener { 
            userRole = it.getString("role") ?: ""
        }
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            hasLocationPermission = isGranted
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (userRole == "parent") "Track Child" else "My Location", fontWeight = FontWeight.Bold) },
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
            if (userRole == "child" && !hasLocationPermission) {
                LocationPermissionDisclosure(onRequestPermission = {
                    launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                })
            } else if (userRole != "") {
                LocationAddressView(userRole)
            } else {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun LocationAddressView(role: String) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    
    var address by remember { mutableStateOf("Fetching address...") }
    var lastUpdateTime by remember { mutableStateOf("") }
    
    // Device Info States
    var batteryLevel by remember { mutableStateOf<Int?>(null) }
    var deviceModel by remember { mutableStateOf("") }

    fun updateAddressText(lat: Double, lng: Double) {
        try {
            val geocoder = Geocoder(context, Locale.getDefault())
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lng, 1)
            if (!addresses.isNullOrEmpty()) {
                address = addresses[0].getAddressLine(0)
                lastUpdateTime = java.text.SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
            } else {
                address = "Latitude: $lat, Longitude: $lng"
            }
        } catch (_: Exception) {
            address = "Coordinates: $lat, $lng"
        }
    }

    // CHILD SIDE: Live Push Location + Device Info
    if (role == "child") {
        DisposableEffect(Unit) {
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 30000).build()
            val locationCallback = object : LocationCallback() {
                override fun onLocationResult(res: LocationResult) {
                    res.lastLocation?.let { loc ->
                        updateAddressText(loc.latitude, loc.longitude)
                        val uid = auth.currentUser?.uid ?: return
                        
                        // Get device info
                        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                        val battery = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                        val model = "${Build.MANUFACTURER} ${Build.MODEL}"
                        
                        batteryLevel = battery
                        deviceModel = model

                        db.collection("users").document(uid).set(
                            mapOf(
                                "lastLocation" to mapOf("lat" to loc.latitude, "lng" to loc.longitude, "time" to System.currentTimeMillis()),
                                "deviceInfo" to mapOf("battery" to battery, "model" to model)
                            ),
                            SetOptions.merge()
                        )
                    }
                }
            }
            fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, context.mainLooper)
            onDispose { fusedLocationClient.removeLocationUpdates(locationCallback) }
        }
    }

    // PARENT SIDE: Live Listen to Location + Device Info
    if (role == "parent") {
        LaunchedEffect(Unit) {
            val uid = auth.currentUser?.uid ?: return@LaunchedEffect
            db.collection("users").document(uid).get().addOnSuccessListener { pDoc ->
                val childId = pDoc.getString("linkedChildId")
                if (childId != null) {
                    db.collection("users").document(childId).addSnapshotListener { snapshot, _ ->
                        // Update Location
                        val locMap = snapshot?.get("lastLocation") as? Map<*, *>
                        if (locMap != null) {
                            val lat = locMap["lat"] as Double
                            val lng = locMap["lng"] as Double
                            updateAddressText(lat, lng)
                        }
                        
                        // Update Device Info
                        val devMap = snapshot?.get("deviceInfo") as? Map<*, *>
                        if (devMap != null) {
                            deviceModel = devMap["model"] as? String ?: "Unknown"
                            batteryLevel = (devMap["battery"] as? Long)?.toInt()
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.LocationOn,
            contentDescription = null,
            modifier = Modifier.size(100.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = if (role == "parent") "Child's Current Address" else "Your Current Address",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = address,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium
                )
                
                if (lastUpdateTime.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Last updated at $lastUpdateTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }
            }
        }

        // --- NEW DEVICE INFO SECTION ---
        if (deviceModel.isNotEmpty() || batteryLevel != null) {
            Spacer(modifier = Modifier.height(24.dp))
            Divider(modifier = Modifier.padding(horizontal = 32.dp), thickness = 1.dp, color = Color.LightGray)
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Device Information",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Model Info
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(text = "Model", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        Text(text = deviceModel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }

                    // Battery Info
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if ((batteryLevel ?: 0) < 20) Icons.Default.Warning else Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if ((batteryLevel ?: 0) < 20) Color.Red else Color(0xFF4CAF50)
                        )
                        Text(text = "Battery", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                        Text(text = "${batteryLevel ?: "--"}%", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        if (role == "child") {
            Text(
                "Your parent is receiving real-time location and device status updates.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
        } else {
            Button(
                onClick = { /* Refresh logic already handled by SnapshotListener */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Refresh Status")
            }
        }
    }
}

@Composable
fun LocationPermissionDisclosure(onRequestPermission: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.LocationOn, null, modifier = Modifier.size(80.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(24.dp))
        Text("Location Access", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("We need location access to share your live address with your parent for safety.", textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text("Grant Access")
        }
    }
}
