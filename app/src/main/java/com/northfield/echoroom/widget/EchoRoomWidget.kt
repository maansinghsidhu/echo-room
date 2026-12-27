package com.northfield.echoroom.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.northfield.echoroom.MainActivity
import com.northfield.echoroom.R
import com.northfield.echoroom.data.local.EchoRoomDatabase
import com.northfield.echoroom.domain.OctaveBand
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

class EchoRoomWidget : GlanceAppWidget() {
    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val db = EchoRoomDatabase.getInstance(context)
        val latest = db.measurementDao().observeRecent().first().firstOrNull()
        val roomName = latest?.roomName ?: context.getString(R.string.widget_default_room)
        val rt60 =
            latest?.toDomain(Json { ignoreUnknownKeys = true })
                ?.bandMetrics
                ?.firstOrNull { it.band == OctaveBand.HZ_500 }
                ?.rt60Seconds
                ?: latest?.averageRt60Seconds
                ?: 0.36f
        val grade = latest?.modalGrade ?: "A"
        val header = context.getString(R.string.widget_header)
        val rt60Label = context.getString(R.string.widget_rt60_label)
        val gradeLabel = context.getString(R.string.widget_grade_label)

        provideContent {
            GlanceTheme {
                EchoRoomWidgetContent(
                    roomName = roomName,
                    rt60 = rt60,
                    grade = grade,
                    header = header,
                    rt60Label = rt60Label,
                    gradeLabel = gradeLabel,
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun EchoRoomWidgetContent(
    roomName: String,
    rt60: Float,
    grade: String,
    header: String,
    rt60Label: String,
    gradeLabel: String,
) {
    Column(
        modifier =
            GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0xFFF4F2ED)))
                .clickable(actionStartActivity<MainActivity>())
                .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = header,
            style =
                TextStyle(
                    color = ColorProvider(Color(0xFFB94422)),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
        )
        Spacer(modifier = GlanceModifier.height(4.dp))
        Text(
            text = roomName,
            maxLines = 1,
            style =
                TextStyle(
                    color = ColorProvider(Color(0xFF191C19)),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                ),
        )
        Spacer(modifier = GlanceModifier.height(8.dp))
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = rt60Label,
                    style = TextStyle(color = ColorProvider(Color(0xFF464C46)), fontSize = 11.sp),
                )
                Text(
                    text = String.format(Locale.US, "%.2fs", rt60),
                    style =
                        TextStyle(
                            color = ColorProvider(Color(0xFF3A6B5C)),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = gradeLabel,
                    style = TextStyle(color = ColorProvider(Color(0xFF464C46)), fontSize = 11.sp),
                )
                Text(
                    text = grade,
                    style =
                        TextStyle(
                            color = ColorProvider(Color(0xFF191C19)),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                )
            }
        }
    }
}

class EchoRoomWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = EchoRoomWidget()
}
