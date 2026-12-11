package com.aqari.app

import android.app.Application
import android.util.Log
import com.aqari.app.data.DatabaseSeeder
import com.aqari.app.notifications.MonthlyRentReminderWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class AqariApp : Application() {

    @Inject lateinit var seeder: DatabaseSeeder

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        scheduleRentReminders()
        appScope.launch {
            purgeTempFiles()
            try {
                seeder.seedIfNeeded()
            } catch (e: Exception) {
                Log.e("AQARI", "فشل إنشاء العمارة الافتراضية", e)
            }
        }
    }

    private fun scheduleRentReminders() {
        val request = PeriodicWorkRequestBuilder<MonthlyRentReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "aqari_monthly_rent_reminder",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    /** يمسح أي صور كاميرا أو ملفات عرض مؤقتة (غير مشفرة) بقيت من جلسة سابقة. */
    private fun purgeTempFiles() {
        File(cacheDir, "camera").deleteRecursively()
        cacheDir.listFiles()?.filter { it.name.startsWith("view_") }?.forEach { it.delete() }
    }
}
