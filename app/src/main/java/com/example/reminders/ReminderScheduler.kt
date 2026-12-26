package com.example.reminders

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
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.ReminderSchedule
import com.example.data.ReminderType
import com.example.util.PersianFormatters
import java.util.Calendar
import java.util.concurrent.TimeUnit

const val REMINDER_CHANNEL_ID = "cheshmeh_reminders_channel"

class ReminderNotificationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getString(KEY_REMINDER_ID) ?: return Result.success()
        val title = inputData.getString(KEY_TITLE) ?: applicationContext.getString(R.string.app_name)
        val typeRaw = inputData.getString(KEY_TYPE) ?: ReminderType.HYDRATION.name
        val activeDays = inputData.getLongArray(KEY_ACTIVE_DAYS)?.toList()
            ?: listOf(1L, 2L, 3L, 4L, 5L, 6L, 7L)
        val hour = inputData.getInt(KEY_HOUR, 9)
        val minute = inputData.getInt(KEY_MINUTE, 0)
        val repeatHours = inputData.getInt(KEY_REPEAT_HOURS, 0)
        val isOneTimeTest = inputData.getBoolean(KEY_IS_TEST, false)

        val todayPersianIndex = PersianFormatters.persianDayOfWeekIndex(Calendar.getInstance()).toLong()
        if (isOneTimeTest || activeDays.contains(todayPersianIndex)) {
            ReminderNotificationHelper.showNotification(
                context = applicationContext,
                notificationId = reminderId.hashCode(),
                title = title,
                type = ReminderType.fromRaw(typeRaw),
            )
        }

        // If this was a daily one-shot reminder (repeatHours == 0), schedule the next day's run
        if (!isOneTimeTest && repeatHours == 0) {
            ReminderScheduler.scheduleDailyNext(
                context = applicationContext,
                reminderId = reminderId,
                title = title,
                typeRaw = typeRaw,
                hour = hour,
                minute = minute,
                activeDays = activeDays,
            )
        }
        return Result.success()
    }

    companion object {
        const val KEY_REMINDER_ID = "reminder_id"
        const val KEY_TITLE = "title"
        const val KEY_TYPE = "type"
        const val KEY_ACTIVE_DAYS = "active_days"
        const val KEY_HOUR = "hour"
        const val KEY_MINUTE = "minute"
        const val KEY_REPEAT_HOURS = "repeat_hours"
        const val KEY_IS_TEST = "is_test"
    }
}

object ReminderNotificationHelper {
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.reminder_channel_desc)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        type: ReminderType,
    ) {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val bodyText = when (type) {
            ReminderType.HYDRATION -> "یک لیوان آب بنوشید و در چشمه ثبت کنید."
            ReminderType.HABIT -> "با یک لمس عادت امروز خود را ثبت کنید و استمرارتان را حفظ کنید."
        }

        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(bodyText)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }
}

class ReminderScheduler(private val appContext: Context) {

    fun syncSchedules(reminders: List<ReminderSchedule>) {
        ReminderNotificationHelper.ensureChannel(appContext)
        val wm = WorkManager.getInstance(appContext)
        reminders.forEach { reminder ->
            if (reminder.id.isBlank()) return@forEach
            val uniqueName = workName(reminder.id)
            if (!reminder.enabled) {
                wm.cancelUniqueWork(uniqueName)
                return@forEach
            }

            val data = Data.Builder()
                .putString(ReminderNotificationWorker.KEY_REMINDER_ID, reminder.id)
                .putString(ReminderNotificationWorker.KEY_TITLE, reminder.title)
                .putString(ReminderNotificationWorker.KEY_TYPE, reminder.reminderType)
                .putLongArray(ReminderNotificationWorker.KEY_ACTIVE_DAYS, reminder.activeDays.toLongArray())
                .putInt(ReminderNotificationWorker.KEY_HOUR, reminder.hour.toInt())
                .putInt(ReminderNotificationWorker.KEY_MINUTE, reminder.minute.toInt())
                .putInt(ReminderNotificationWorker.KEY_REPEAT_HOURS, reminder.repeatIntervalHours.toInt())
                .putBoolean(ReminderNotificationWorker.KEY_IS_TEST, false)
                .build()

            val delayMillis = computeInitialDelayMillis(reminder.hour.toInt(), reminder.minute.toInt())

            if (reminder.repeatIntervalHours > 0L) {
                val request = PeriodicWorkRequestBuilder<ReminderNotificationWorker>(
                    reminder.repeatIntervalHours,
                    TimeUnit.HOURS,
                )
                    .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                    .setInputData(data)
                    .addTag(TAG_REMINDER_WORK)
                    .build()
                wm.enqueueUniquePeriodicWork(
                    uniqueName,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request,
                )
            } else {
                val request = OneTimeWorkRequestBuilder<ReminderNotificationWorker>()
                    .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                    .setInputData(data)
                    .addTag(TAG_REMINDER_WORK)
                    .build()
                wm.enqueueUniqueWork(
                    uniqueName,
                    ExistingWorkPolicy.REPLACE,
                    request,
                )
            }
        }
    }

    fun cancelReminder(reminderId: String) {
        if (reminderId.isBlank()) return
        WorkManager.getInstance(appContext).cancelUniqueWork(workName(reminderId))
    }

    fun sendTestNotification(title: String, type: ReminderType) {
        ReminderNotificationHelper.showNotification(
            context = appContext,
            notificationId = 9001,
            title = title.ifBlank { "وقت نوشیدن آب و ثبت عادت!" },
            type = type,
        )
    }

    companion object {
        private const val TAG_REMINDER_WORK = "cheshmeh_reminder"

        private fun workName(reminderId: String) = "cheshmeh_reminder_$reminderId"

        fun scheduleDailyNext(
            context: Context,
            reminderId: String,
            title: String,
            typeRaw: String,
            hour: Int,
            minute: Int,
            activeDays: List<Long>,
        ) {
            val delayMillis = computeInitialDelayMillis(hour, minute, forceTomorrow = true)
            val data = Data.Builder()
                .putString(ReminderNotificationWorker.KEY_REMINDER_ID, reminderId)
                .putString(ReminderNotificationWorker.KEY_TITLE, title)
                .putString(ReminderNotificationWorker.KEY_TYPE, typeRaw)
                .putLongArray(ReminderNotificationWorker.KEY_ACTIVE_DAYS, activeDays.toLongArray())
                .putInt(ReminderNotificationWorker.KEY_HOUR, hour)
                .putInt(ReminderNotificationWorker.KEY_MINUTE, minute)
                .putInt(ReminderNotificationWorker.KEY_REPEAT_HOURS, 0)
                .putBoolean(ReminderNotificationWorker.KEY_IS_TEST, false)
                .build()

            val request = OneTimeWorkRequestBuilder<ReminderNotificationWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(data)
                .addTag(TAG_REMINDER_WORK)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                workName(reminderId),
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        fun computeInitialDelayMillis(
            hour: Int,
            minute: Int,
            forceTomorrow: Boolean = false,
        ): Long {
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (forceTomorrow || !target.after(now)) {
                target.add(Calendar.DAY_OF_YEAR, 1)
            }
            return (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
        }
    }
}
