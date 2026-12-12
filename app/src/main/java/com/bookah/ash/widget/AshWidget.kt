package com.bookah.ash.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.bookah.ash.MainActivity
import com.bookah.ash.data.PlanStore
import com.bookah.ash.data.SmokeStore
import com.bookah.ash.data.WidgetMath
import com.bookah.ash.data.WidgetText
import java.time.ZoneId

private val Paper = ColorProvider(Color(0xFFF3F1EC))
private val Ink = ColorProvider(Color(0xFF1C1B19))
private val Muted = ColorProvider(Color(0xFF5C574F))
private val Accent = Color(0xFF243140)
private val AccentFg = ColorProvider(Color(0xFFF6F3EE))

/**
 * Home-screen widget: today's count against the plan's limit, spacing and next time,
 * a quitting tip, and a Log button. Tapping elsewhere opens Ash.
 */
class AshWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val text = WidgetMath.build(
            smokes = SmokeStore.get(context).smokes.value,
            plan = PlanStore.get(context).plan.value,
            now = System.currentTimeMillis(),
            zone = ZoneId.systemDefault(),
        )
        provideContent { Content(text) }
    }

    @Composable
    private fun Content(text: WidgetText) {
        Column(
            GlanceModifier
                .fillMaxSize()
                .background(Paper)
                .cornerRadius(20.dp)
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
        ) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Text(
                        text.headline,
                        style = TextStyle(color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Medium),
                        maxLines = 1,
                    )
                    text.detail?.let {
                        Text(it, style = TextStyle(color = Muted, fontSize = 13.sp), maxLines = 2)
                    }
                }
                Spacer(GlanceModifier.width(8.dp))
                Box(
                    GlanceModifier
                        .background(Accent)
                        .cornerRadius(14.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .clickable(actionRunCallback<LogSmokeAction>()),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+ Log", style = TextStyle(color = AccentFg, fontSize = 14.sp, fontWeight = FontWeight.Medium))
                }
            }
            Spacer(GlanceModifier.height(10.dp))
            Text(text.tip, style = TextStyle(color = Ink, fontSize = 13.sp), maxLines = 3)
        }
    }
}

class AshWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AshWidget()
}

/** "+ Log" on the widget: logs a smoke for now, then refreshes. */
class LogSmokeAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        SmokeStore.get(context).logAt(System.currentTimeMillis())
        AshWidget().updateAll(context)
    }
}

/** Refreshes every Ash widget (after a change in the app). */
suspend fun refreshWidgets(context: Context) {
    try {
        AshWidget().updateAll(context)
    } catch (e: Exception) {
        // No widget placed, or the host is busy; nothing to do.
    }
}
