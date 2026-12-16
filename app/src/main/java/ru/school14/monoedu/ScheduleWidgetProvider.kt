package ru.school14.monoedu

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Calendar

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)

            try {
                val cal = Calendar.getInstance()
                var targetDay = cal.get(Calendar.DAY_OF_WEEK)
                val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

                var lessons = ScheduleRepository.getLessonsForDay(targetDay)
                var activeIdx = 0
                var headerLabel = "СЛЕДУЮЩИЙ УРОК"
                var dayLabel = ScheduleRepository.dayGenitive(targetDay)

                if (lessons.isEmpty() || nowMin >= lessons.last().endMin) {
                    targetDay = nextSchoolDay(targetDay)
                    lessons = ScheduleRepository.getLessonsForDay(targetDay)
                    activeIdx = 0
                    headerLabel = "СЛЕДУЮЩИЙ УРОК"
                    dayLabel = ScheduleRepository.dayGenitive(targetDay)
                } else {
                    dayLabel = "Сегодня"
                    val found = lessons.indexOfFirst { nowMin < it.endMin }
                    activeIdx = if (found >= 0) found else 0
                    val current = lessons[activeIdx]
                    headerLabel = if (nowMin in current.startMin until current.endMin) {
                        "СЕЙЧАС ИДЁТ"
                    } else {
                        "СЛЕДУЮЩИЙ УРОК"
                    }
                }

                if (lessons.isNotEmpty()) {
                    val mainLesson = lessons[activeIdx]
                    val roomText = if (mainLesson.room.all { it.isDigit() || it == '/' }) {
                        "каб. ${mainLesson.room}"
                    } else {
                        mainLesson.room
                    }

                    views.setTextViewText(R.id.widget_header, headerLabel)
                    views.setTextViewText(
                        R.id.widget_icon_badge,
                        if (mainLesson.number == 0) "В" else mainLesson.number.toString()
                    )
                    views.setTextViewText(R.id.widget_status, mainLesson.subject)
                    views.setTextViewText(R.id.widget_room, roomText)
                    views.setTextViewText(R.id.widget_timer, mainLesson.timeRange())
                    views.setTextViewText(R.id.widget_subline, dayLabel)

                    val dots = lessons.indices.joinToString(" ") { idx ->
                        if (idx == activeIdx) "●" else "○"
                    }
                    views.setTextViewText(R.id.widget_dots, dots)

                    val nextIds = listOf(
                        Pair(R.id.widget_next_1_title, R.id.widget_next_1_meta),
                        Pair(R.id.widget_next_2_title, R.id.widget_next_2_meta),
                        Pair(R.id.widget_next_3_title, R.id.widget_next_3_meta)
                    )

                    for (offset in 1..3) {
                        val (titleId, metaId) = nextIds[offset - 1]
                        val nextLesson = lessons.getOrNull(activeIdx + offset)
                        if (nextLesson != null) {
                            val r = if (nextLesson.room.all { it.isDigit() || it == '/' }) {
                                "каб. ${nextLesson.room}"
                            } else {
                                nextLesson.room
                            }
                            views.setTextViewText(titleId, nextLesson.subject)
                            views.setTextViewText(metaId, "${nextLesson.startFormatted()} • $r")
                        } else {
                            views.setTextViewText(titleId, "—")
                            views.setTextViewText(metaId, "Уроки окончены")
                        }
                    }
                }
            } catch (e: Exception) {
                views.setTextViewText(R.id.widget_header, "ШКОЛА №14")
                views.setTextViewText(R.id.widget_status, "Открой приложение")
                views.setTextViewText(R.id.widget_timer, "7 А класс")
            }

            val intent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        private fun nextSchoolDay(day: Int): Int = when (day) {
            Calendar.MONDAY -> Calendar.TUESDAY
            Calendar.TUESDAY -> Calendar.WEDNESDAY
            Calendar.WEDNESDAY -> Calendar.THURSDAY
            Calendar.THURSDAY -> Calendar.FRIDAY
            else -> Calendar.MONDAY
        }
    }
}
