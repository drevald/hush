package com.flumine.hush.widget

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.flumine.hush.R
import com.flumine.hush.domain.SessionManager
import com.flumine.hush.domain.model.DndSession
import com.flumine.hush.domain.model.SessionDuration
import com.flumine.hush.domain.model.StopReason
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Home screen widget: the four duration buttons plus a session indicator.
 *
 * The widget never keeps its own state. It reads the session from [SessionManager]
 * when it is drawn, and every action goes through the same manager; after each
 * action the widget asks to be redrawn again.
 */
class HushWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val session = runCatching {
            SessionManager.get(context).activeSession.first()
        }.getOrNull()

        provideContent {
            HushWidgetContent(session)
        }
    }
}

class HushWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HushWidget()
}

// Glance 1.1.1 ships a wrong @RestrictTo annotation on the ColorProvider factories:
// the functions are public API and work at runtime, but lint reports them as restricted.
@SuppressLint("RestrictedApi")
@Composable
private fun HushWidgetContent(session: DndSession?) {
    val context = LocalContext.current
    val statusText = if (session == null) {
        context.getString(R.string.widget_idle)
    } else {
        val end = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(session.endTime))
        context.getString(R.string.widget_active_until, end)
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(R.color.widget_background))
            .padding(12.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
        horizontalAlignment = Alignment.Horizontal.CenterHorizontally
    ) {
        Text(
            text = statusText,
            style = TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = ColorProvider(R.color.widget_ink)
            )
        )

        Spacer(GlanceModifier.height(8.dp))

        Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
            DurationChip("5", actionRunCallback<StartFiveAction>())
            Spacer(GlanceModifier.width(6.dp))
            DurationChip("15", actionRunCallback<StartFifteenAction>())
            Spacer(GlanceModifier.width(6.dp))
            DurationChip("30", actionRunCallback<StartThirtyAction>())
            Spacer(GlanceModifier.width(6.dp))
            DurationChip("60", actionRunCallback<StartSixtyAction>())
        }

        if (session != null) {
            Spacer(GlanceModifier.height(8.dp))
            Text(
                text = context.getString(R.string.widget_stop),
                modifier = GlanceModifier
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .background(ColorProvider(R.color.widget_stop))
                    .clickable(actionRunCallback<StopSessionAction>()),
                style = TextStyle(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = ColorProvider(R.color.widget_stop_ink)
                )
            )
        }
    }
}

@SuppressLint("RestrictedApi")
@Composable
private fun DurationChip(label: String, action: Action) {
    Text(
        text = label,
        modifier = GlanceModifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .background(ColorProvider(R.color.widget_chip))
            .clickable(action),
        style = TextStyle(
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = ColorProvider(R.color.widget_chip_ink)
        )
    )
}

/**
 * Starts a session with a fixed duration. Each duration needs its own class because
 * Glance instantiates callbacks by name, without constructor arguments.
 */
abstract class StartSessionAction(private val duration: SessionDuration) : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        SessionManager.get(context).start(duration)
        HushWidget().updateAll(context)
    }
}

class StartFiveAction : StartSessionAction(SessionDuration.FIVE)
class StartFifteenAction : StartSessionAction(SessionDuration.FIFTEEN)
class StartThirtyAction : StartSessionAction(SessionDuration.THIRTY)
class StartSixtyAction : StartSessionAction(SessionDuration.SIXTY)

class StopSessionAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        SessionManager.get(context).stop(StopReason.CANCELLED)
        HushWidget().updateAll(context)
    }
}
