package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.R

object AlarmAndReminderHelper {
    private const val CHANNEL_REMINDERS = "study_planner_reminders"
    private const val CHANNEL_ALARM = "study_planner_alarms"

    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                "Study Slot Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "10-minute alerts before scheduled study blocks"
            }
            val alarmChannel = NotificationChannel(
                CHANNEL_ALARM,
                "Session End Alarms",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a Focus Lock session completes"
            }
            nm.createNotificationChannel(reminderChannel)
            nm.createNotificationChannel(alarmChannel)
        }
    }

    fun showSessionReminderNotification(context: Context, title: String, message: String, id: Int = 1001) {
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        try {
            nm.notify(id, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted; ignored gracefully
        }
    }

    fun startCompletionAlarm(context: Context, soundEnabled: Boolean, topicTitle: String) {
        stopAlarm()
        showSessionReminderNotification(
            context = context,
            title = "Study session finished!",
            message = "Tap Stop Alarm to log what you covered in $topicTitle.",
            id = 2002
        )

        if (soundEnabled) {
            try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(context, uri)
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    isLooping = true
                    prepare()
                    start()
                }
            } catch (_: Exception) {
                // Fallback gracefully if audio device unavailable
            }
        }

        try {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator = vib
            if (vib != null && vib.hasVibrator()) {
                val pattern = longArrayOf(0L, 450L, 350L)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(pattern, 0)
                }
            }
        } catch (_: Exception) {
        }
    }

    fun stopAlarm() {
        try {
            mediaPlayer?.apply {
                if (isPlaying) stop()
                release()
            }
        } catch (_: Exception) {
        } finally {
            mediaPlayer = null
        }
        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        } finally {
            vibrator = null
        }
    }
}
