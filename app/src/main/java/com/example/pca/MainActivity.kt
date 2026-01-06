package com.example.pca

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.pca.ui.theme.PCATheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging

sealed class Screen {
    object Loading : Screen()
    object Login : Screen()
    object RoleSelection : Screen()
    object Permissions : Screen()
    object Dashboard : Screen()
    object WeeklyReport : Screen()
    object UsageStats : Screen()
    object Location : Screen()
    object SystemTest : Screen()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PCATheme {
                val auth = FirebaseAuth.getInstance()
                val db = FirebaseFirestore.getInstance()

                var currentScreen by remember { mutableStateOf<Screen>(Screen.Loading) }

                fun checkUserStatus() {
                    val currentUser = auth.currentUser
                    if (currentUser == null) {
                        currentScreen = Screen.Login
                    } else {
                        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                            db.collection("users").document(currentUser.uid).update("fcmToken", token)
                        }

                        db.collection("users").document(currentUser.uid).get()
                            .addOnSuccessListener { document ->
                                val role = document.getString("role")
                                if (role == "parent" || role == "child") {
                                    currentScreen = Screen.Permissions
                                } else {
                                    currentScreen = Screen.RoleSelection
                                }
                            }
                            .addOnFailureListener { currentScreen = Screen.Login }
                    }
                }

                LaunchedEffect(Unit) {
                    checkUserStatus()
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                        when (currentScreen) {
                            is Screen.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                            
                            is Screen.Login -> LoginScreen(onLoginSuccess = { checkUserStatus() })

                            is Screen.RoleSelection -> RoleSelectScreen(onRoleSaved = { checkUserStatus() })

                            is Screen.Permissions -> PermissionScreen(onAllPermissionsGranted = { currentScreen = Screen.Dashboard })

                            is Screen.Dashboard -> DashboardScreen(
                                onLogout = {
                                    auth.signOut()
                                    currentScreen = Screen.Login
                                },
                                onSwitchRole = {
                                    checkUserStatus()
                                },
                                onViewWeeklyReport = { currentScreen = Screen.WeeklyReport },
                                onViewUsageStats = { currentScreen = Screen.UsageStats },
                                onViewLocation = { currentScreen = Screen.Location },
                                onViewSystemTest = { currentScreen = Screen.SystemTest }
                            )

                            is Screen.WeeklyReport -> WeeklyReportScreen(onBack = { currentScreen = Screen.Dashboard })
                            is Screen.UsageStats -> UsageStatsScreen(onBack = { currentScreen = Screen.Dashboard })
                            is Screen.Location -> LocationScreen(onBack = { currentScreen = Screen.Dashboard })
                            is Screen.SystemTest -> SystemTestScreen(onBack = { currentScreen = Screen.Dashboard })
                        }
                    }
                }
            }
        }
    }
}
