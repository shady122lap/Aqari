package com.aqari.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.room.Room
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.aqari.app.MainActivity
import com.aqari.app.data.db.AqariDatabase
import com.aqari.app.data.db.MIGRATION_1_2
import com.aqari.app.data.db.MIGRATION_2_3
import com.aqari.app.data.db.MIGRATION_3_4
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Sends one monthly reminder from the 5th onward, without altering lease/payment records. */
class MonthlyRentReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val today = Calendar.getInstance()
        if (today.get(Calendar.DAY_OF_MONTH) < DUE_DAY) return Result.success()

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()

        val month = SimpleDateFormat("yyyy-MM", Locale.US).format(today.time)
        val preferences = applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
        if (preferences.getString(LAST_NOTIFIED_MONTH, null) == month) return Result.success()

        val db = Room.databaseBuilder(applicationContext, AqariDatabase::class.java, "aqari.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()
        return try {
            val activeDues = db.cashTransactionDao().observeMonthlyDues(month).first()
                .filter { it.active && it.due > 0L }
            if (activeDues.isEmpty()) return Result.success()

            val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "تذكير استحقاق الإيجار", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "تنبيه شهري بوجود إيجارات مستحقة بعد يوم 5"
                    }
                )
            }

            val openApp = PendingIntent.getActivity(
                applicationContext,
                501,
                Intent(applicationContext, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("موعد استحقاق الإيجار")
                .setContentText("يوجد ${activeDues.size} مستأجر لديهم مبالغ إيجار مستحقة. افتح الخزنة لمراجعة المتأخرات.")
                .setStyle(NotificationCompat.BigTextStyle().bigText("يوجد ${activeDues.size} مستأجر لديهم مبالغ إيجار مستحقة بعد يوم 5. افتح شاشة الخزنة لمراجعة المبالغ وتسجيل التحصيل."))
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
            preferences.edit().putString(LAST_NOTIFIED_MONTH, month).apply()
            Result.success()
        } catch (e: SecurityException) {
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        } finally {
            db.close()
        }
    }

    companion object {
        const val DUE_DAY = 5
        private const val CHANNEL_ID = "aqari_rent_due"
        private const val NOTIFICATION_ID = 505
        private const val PREFERENCES = "aqari_rent_reminders"
        private const val LAST_NOTIFIED_MONTH = "last_notified_month"
    }
}
