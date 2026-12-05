package app.keepwell.focus

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import app.keepwell.MainActivity
import app.keepwell.R
import app.keepwell.core.FocusResult
import app.keepwell.core.FocusSession
import app.keepwell.core.Rules

/**
 * The focus session outside the app: an ongoing countdown notification held by a foreground
 * service, and an alarm at the session's end that says it was held. The game state itself is
 * settled by the view model whenever the app runs; nothing here writes to the save.
 */
object Focus {
    private const val CHANNEL_RUNNING = "focus"
    private const val CHANNEL_DONE = "focus-done"
    internal const val NOTE_RUNNING = 1
    private const val NOTE_DONE = 2
    private const val EXTRA_MINUTES = "minutes"
    private const val EXTRA_STARTED = "started"

    /** True while an activity of this app is started. The end alarm stays quiet then: the app shows the result itself. */
    @Volatile var appVisible = false

    fun start(context: Context, session: FocusSession) {
        channels(context)
        val intent = Intent(context, FocusService::class.java)
            .putExtra(EXTRA_MINUTES, session.minutes).putExtra(EXTRA_STARTED, session.startedAt)
        context.startForegroundService(intent)
        val alarms = context.getSystemService(AlarmManager::class.java)
        val at = session.endsAt
        if (alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, doneIntent(context, session))
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, doneIntent(context, session))
    }

    /** Ends the service and the alarm. Called when the session is settled, held or not. */
    fun stop(context: Context) {
        context.stopService(Intent(context, FocusService::class.java))
        context.getSystemService(AlarmManager::class.java).cancel(doneIntent(context, null))
    }

    internal fun running(context: Context, session: FocusSession): Notification =
        Notification.Builder(context, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("Builders at work")
            .setContentText("${session.minutes} min focus. Switching apps ends it early.")
            // The system counts down by itself, so the app sends no update per second.
            .setWhen(session.endsAt)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_STOPWATCH)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(openApp(context))
            .build()

    internal fun done(context: Context, minutes: Int) {
        val reward = Rules.focusReward(FocusResult(minutes, minutes))
        val note = Notification.Builder(context, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("Session held")
            .setContentText("$minutes min of focus. +$reward embers for your builders.")
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(NOTE_DONE, note)
    }

    internal fun sessionOf(intent: Intent?): FocusSession? {
        val minutes = intent?.getIntExtra(EXTRA_MINUTES, 0) ?: 0
        val started = intent?.getLongExtra(EXTRA_STARTED, 0L) ?: 0L
        return if (minutes > 0 && started > 0) FocusSession(minutes, started) else null
    }

    private fun channels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_RUNNING, "Running focus session", NotificationManager.IMPORTANCE_LOW).apply {
                description = "The countdown while a session runs"
                setShowBadge(false)
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, "Finished focus session", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Says when a session was held to the end"
            },
        )
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    // One request code, so stop() cancels whatever start() scheduled; the extras do not take
    // part in PendingIntent matching.
    private fun doneIntent(context: Context, session: FocusSession?): PendingIntent {
        val intent = Intent(context, FocusDoneReceiver::class.java)
        if (session != null) intent.putExtra(EXTRA_MINUTES, session.minutes).putExtra(EXTRA_STARTED, session.startedAt)
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}

/** Holds the countdown notification while a session runs. It does no timing of its own. */
class FocusService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val session = Focus.sessionOf(intent) ?: run { stopSelf(); return START_NOT_STICKY }
        startForeground(Focus.NOTE_RUNNING, Focus.running(this, session), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        return START_NOT_STICKY
    }

    // Swiping the app away from recents leaves the app: the view model settles the session
    // early on its way out, and the notification must not outlive it.
    override fun onTaskRemoved(rootIntent: Intent?) {
        stopSelf()
    }
}

/** Fires at the session's end. When the app is out of sight it says the session was held. */
class FocusDoneReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val session = Focus.sessionOf(intent) ?: return
        context.stopService(Intent(context, FocusService::class.java))
        if (!Focus.appVisible) Focus.done(context, session.minutes)
    }
}
