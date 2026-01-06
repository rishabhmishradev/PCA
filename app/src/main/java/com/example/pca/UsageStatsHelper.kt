package com.example.pca

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.*

data class UsageData(
    val appName: String,
    val packageName: String,
    val usageMinutes: Long
)

object UsageStatsHelper {

    fun hasPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getRealUsageStats(context: Context): List<UsageData> {
        if (!hasPermission(context)) return emptyList()

        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)

        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            calendar.timeInMillis,
            System.currentTimeMillis()
        )

        val pm = context.packageManager
        return stats.filter { it.totalTimeInForeground > 0 }
            .map {
                val name = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(it.packageName, 0)).toString()
                } catch (_: Exception) {
                    it.packageName
                }
                UsageData(
                    appName = name,
                    packageName = it.packageName,
                    usageMinutes = it.totalTimeInForeground / (1000 * 60)
                )
            }
            .sortedByDescending { it.usageMinutes }
    }

    fun syncUsageToFirebase(context: Context) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (!hasPermission(context)) return

        val usage = getRealUsageStats(context)
        val totalMins = usage.sumOf { it.usageMinutes }
        
        val db = FirebaseFirestore.getInstance()
        val data = mapOf(
            "apps" to usage.take(10).map { mapOf("n" to it.appName, "p" to it.packageName, "m" to it.usageMinutes) },
            "totalMins" to totalMins,
            "lastUpdate" to System.currentTimeMillis()
        )

        db.collection("usage").document(uid).set(data)
    }
}
