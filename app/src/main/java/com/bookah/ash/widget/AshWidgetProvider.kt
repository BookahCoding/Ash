package com.bookah.ash.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.bookah.ash.MainActivity
import com.bookah.ash.R
import com.bookah.ash.data.PlanStore
import com.bookah.ash.data.SmokeStore
import com.bookah.ash.data.WidgetState
import com.bookah.ash.data.WidgetStateMath
import java.time.ZoneId

/**
 * Home-screen widget: live "since last" timer, next smoke time with a live countdown,
 * today's count against the plan's limit, a note, a tip and a + Log button.
 * Classic RemoteViews so the timers tick on their own without waking the app.
 */
class AshWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        refresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_LOG -> {
                val now = System.currentTimeMillis()
                // Ignore double taps, like the app's own button.
                if (now - lastLogTap > 700) {
                    lastLogTap = now
                    SmokeStore.get(context).logAt(now)
                }
                refresh(context)
            }
            ACTION_REFRESH, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> refresh(context)
        }
    }

    override fun onDisabled(context: Context) {
        alarms(context).cancel(refreshIntent(context))
    }

    companion object {
        private const val ACTION_LOG = "com.bookah.ash.widget.LOG"
        private const val ACTION_REFRESH = "com.bookah.ash.widget.REFRESH"
        @Volatile private var lastLogTap = 0L

        /** Redraws every Ash widget from the current data. Safe to call any time. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, AshWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val dayEnd = context.getSharedPreferences("ash-settings", Context.MODE_PRIVATE).getInt("day-end-hour", 23)
            val now = System.currentTimeMillis()
            val state = WidgetStateMath.build(
                smokes = SmokeStore.get(context).smokes.value,
                plan = PlanStore.get(context).plan.value,
                dayEndHour = dayEnd,
                now = now,
                zone = ZoneId.systemDefault(),
            )
            manager.updateAppWidget(ids, views(context, state, now))
            schedule(context, state.refreshAt)
        }

        private fun views(context: Context, s: WidgetState, now: Long): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.widget_ash)
            val bootNow = SystemClock.elapsedRealtime()

            v.setTextViewText(R.id.timer_label, s.timerLabel)
            if (s.countFrom != null) {
                v.setViewVisibility(R.id.timer, View.VISIBLE)
                v.setViewVisibility(R.id.timer_empty, View.GONE)
                v.setChronometer(R.id.timer, bootNow - (now - s.countFrom), null, true)
            } else {
                v.setViewVisibility(R.id.timer, View.GONE)
                v.setViewVisibility(R.id.timer_empty, View.VISIBLE)
            }

            v.setTextViewText(R.id.today, s.today)
            v.setTextViewText(R.id.next, s.next ?: "")
            v.setViewVisibility(R.id.next, if (s.next == null) View.GONE else View.VISIBLE)
            if (s.countdownTo != null && s.countdownTo > now) {
                v.setViewVisibility(R.id.countdown, View.VISIBLE)
                v.setChronometerCountDown(R.id.countdown, true)
                v.setChronometer(R.id.countdown, bootNow + (s.countdownTo - now), "in %s", true)
            } else {
                v.setViewVisibility(R.id.countdown, View.GONE)
            }

            v.setTextViewText(R.id.note, s.note ?: "")
            v.setViewVisibility(R.id.note, if (s.note == null) View.GONE else View.VISIBLE)
            v.setTextViewText(R.id.tip, "Tip: ${s.tip}")

            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            v.setOnClickPendingIntent(R.id.widget_root, open)
            val log = PendingIntent.getBroadcast(
                context, 1, Intent(context, AshWidgetProvider::class.java).setAction(ACTION_LOG),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            v.setOnClickPendingIntent(R.id.log_button, log)
            return v
        }

        private fun alarms(context: Context) = context.getSystemService(AlarmManager::class.java)

        private fun refreshIntent(context: Context) = PendingIntent.getBroadcast(
            context, 2, Intent(context, AshWidgetProvider::class.java).setAction(ACTION_REFRESH),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /** Redraw around [at] (when the countdown ends, at midnight…). Inexact, so no special permission. */
        private fun schedule(context: Context, at: Long) {
            val delay = (at - System.currentTimeMillis()).coerceAtLeast(30_000L)
            alarms(context).setWindow(AlarmManager.RTC, System.currentTimeMillis() + delay, 60_000L, refreshIntent(context))
        }
    }
}
