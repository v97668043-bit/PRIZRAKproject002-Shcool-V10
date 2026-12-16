package ru.school14.monoedu

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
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
        scheduleNextBellTick(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (action == ACTION_BELL_TICK ||
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED
        ) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScheduleWidgetProvider::class.java))
            for (id in ids) {
                updateAppWidget(context, mgr, id)
            }
            scheduleNextBellTick(context)
        }
    }

    companion object {
        const val ACTION_BELL_TICK = "ru.school14.monoedu.ACTION_BELL_TICK"

        fun scheduleNextBellTick(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val now = Calendar.getInstance()
            val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            val day = now.get(Calendar.DAY_OF_WEEK)

            val checkpoints = mutableListOf<Int>()
            for (l in ScheduleRepository.getLessonsForDay(day)) {
                checkpoints.add(l.startMin)
                checkpoints.add(l.endMin)
            }
            for (c in ScheduleRepository.getClubsForDay(day)) {
                checkpoints.add(c.startMin)
                checkpoints.add(c.startMin + 60)
            }
            checkpoints.sort()

            val nextMin = checkpoints.firstOrNull { it > nowMin }
            val targetCal = Calendar.getInstance().apply {
                set(Calendar.SECOND, 1)
                set(Calendar.MILLISECOND, 0)
                if (nextMin != null) {
                    set(Calendar.HOUR_OF_DAY, nextMin / 60)
                    set(Calendar.MINUTE, nextMin % 60)
                } else {
                    add(Calendar.DAY_OF_YEAR, 1)
                    set(Calendar.HOUR_OF_DAY, 7)
                    set(Calendar.MINUTE, 45)
                }
            }

            val intent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                action = ACTION_BELL_TICK
            }
            val pi = PendingIntent.getBroadcast(
                context,
                9001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetCal.timeInMillis, pi)
                } else {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, targetCal.timeInMillis, pi)
                }
            } catch (_: Exception) {
                alarmManager.set(AlarmManager.RTC_WAKEUP, targetCal.timeInMillis, pi)
            }
        }

        private fun millisUntilMinuteOfDay(targetMin: Int): Long {
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, targetMin / 60)
                set(Calendar.MINUTE, targetMin % 60)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return (target.timeInMillis - now.timeInMillis).coerceAtLeast(0L)
        }

        private fun clubGenitivePrefix(title: String): String {
            val lower = title.lowercase()
            return when {
                lower.contains("трениров") -> "До тренировки: %s"
                lower.contains("англий") -> "До английского: %s"
                lower.contains("картинг") -> "До картинга: %s"
                else -> "До секции: %s"
            }
        }

        private fun applyWidgetTheme(views: RemoteViews, theme: String, isConfetti: Boolean, isBreak: Boolean) {
            if (isConfetti) {
                views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_confetti)
                views.setInt(R.id.widget_icon_badge, "setBackgroundResource", R.drawable.badge_bg_dark)
                views.setInt(R.id.widget_room, "setBackgroundResource", R.drawable.badge_bg_dark)
                views.setInt(R.id.widget_right_panel, "setBackgroundResource", R.drawable.badge_bg_dark)
                setAllTextColors(views, Color.parseColor("#38BDF8"), Color.WHITE, Color.parseColor("#BAE6FD"))
                return
            }

            when (theme) {
                "light" -> {
                    views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_light)
                    views.setInt(R.id.widget_icon_badge, "setBackgroundResource", R.drawable.badge_bg_light)
                    views.setInt(R.id.widget_room, "setBackgroundResource", R.drawable.badge_bg_light)
                    views.setInt(R.id.widget_right_panel, "setBackgroundResource", R.drawable.badge_bg_light)
                    setAllTextColors(
                        views,
                        if (isBreak) Color.parseColor("#111111") else Color.parseColor("#52525B"),
                        Color.parseColor("#111111"),
                        Color.parseColor("#52525B")
                    )
                }
                "sky" -> {
                    views.setInt(R.id.widget_root, "setBackgroundResource", R.drawable.widget_bg_sky)
                    views.setInt(R.id.widget_icon_badge, "setBackgroundResource", R.drawable.badge_bg_sky)
                    views.setInt(R.id.widget_room, "setBackgroundResource", R.drawable.badge_bg_sky)
                    views.setInt(R.id.widget_right_panel, "setBackgroundResource", R.drawable.badge_bg_sky)
                    setAllTextColors(
                        views,
                        Color.parseColor("#0284C7"),
                        Color.parseColor("#0C2D48"),
                        Color.parseColor("#4B7799")
                    )
                }
                else -> {
                    views.setInt(
                        R.id.widget_root,
                        "setBackgroundResource",
                        if (isBreak) R.drawable.widget_bg_bell else R.drawable.widget_bg_dark
                    )
                    views.setInt(R.id.widget_icon_badge, "setBackgroundResource", R.drawable.badge_bg_dark)
                    views.setInt(R.id.widget_room, "setBackgroundResource", R.drawable.badge_bg_dark)
                    views.setInt(R.id.widget_right_panel, "setBackgroundResource", R.drawable.badge_bg_dark)
                    setAllTextColors(
                        views,
                        if (isBreak) Color.WHITE else Color.parseColor("#A0A0A0"),
                        Color.WHITE,
                        Color.parseColor("#9E9E9E")
                    )
                }
            }
        }

        private fun setAllTextColors(views: RemoteViews, accentColor: Int, primaryColor: Int, mutedColor: Int) {
            views.setTextColor(R.id.widget_header, accentColor)
            views.setTextColor(R.id.widget_icon_badge, primaryColor)
            views.setTextColor(R.id.widget_status, primaryColor)
            views.setTextColor(R.id.widget_room, primaryColor)
            views.setTextColor(R.id.widget_timer, primaryColor)
            views.setTextColor(R.id.widget_subline, mutedColor)
            views.setTextColor(R.id.widget_dots, primaryColor)
            views.setTextColor(R.id.widget_next_header, accentColor)
            views.setTextColor(R.id.widget_next_1_title, primaryColor)
            views.setTextColor(R.id.widget_next_1_meta, mutedColor)
            views.setTextColor(R.id.widget_next_2_title, primaryColor)
            views.setTextColor(R.id.widget_next_2_meta, mutedColor)
            views.setTextColor(R.id.widget_next_3_title, primaryColor)
            views.setTextColor(R.id.widget_next_3_meta, mutedColor)
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)
            var launchEffect = "none"
            val currentTheme = context.getSharedPreferences("mono_edu_prefs", Context.MODE_PRIVATE)
                .getString("app_theme", "dark") ?: "dark"

            try {
                val cal = Calendar.getInstance()
                val today = cal.get(Calendar.DAY_OF_WEEK)
                val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                val todayLessons = ScheduleRepository.getLessonsForDay(today)
                val todayClubs = ScheduleRepository.getClubsForDay(today)

                if (todayLessons.isNotEmpty() && nowMin >= todayLessons.last().endMin) {
                    launchEffect = "confetti"
                    applyWidgetTheme(views, currentTheme, isConfetti = true, isBreak = false)

                    val upcomingClub = todayClubs.firstOrNull { nowMin < it.startMin }
                    val activeClub = todayClubs.firstOrNull { nowMin in it.startMin until (it.startMin + 60) }

                    views.setTextViewText(R.id.widget_header, "🎉 УРОКИ ОКОНЧЕНЫ")
                    views.setTextViewText(R.id.widget_icon_badge, "🎉")

                    if (upcomingClub != null) {
                        val remainMs = millisUntilMinuteOfDay(upcomingClub.startMin)
                        val baseElapsed = SystemClock.elapsedRealtime() + remainMs
                        views.setTextViewText(R.id.widget_status, upcomingClub.title)
                        views.setTextViewText(R.id.widget_room, "${upcomingClub.place} • ${upcomingClub.startFormatted()}")
                        views.setChronometer(
                            R.id.widget_timer,
                            baseElapsed,
                            clubGenitivePrefix(upcomingClub.title),
                            true
                        )
                        views.setTextViewText(R.id.widget_subline, "✨ Конфетти! Нажми для салюта")
                    } else if (activeClub != null) {
                        val remainMs = millisUntilMinuteOfDay(activeClub.startMin + 60)
                        val baseElapsed = SystemClock.elapsedRealtime() + remainMs
                        views.setTextViewText(R.id.widget_status, "Идёт: ${activeClub.title}")
                        views.setTextViewText(R.id.widget_room, activeClub.place)
                        views.setChronometer(R.id.widget_timer, baseElapsed, "До конца: %s", true)
                        views.setTextViewText(R.id.widget_subline, "🎉 Уроки сданы!")
                    } else {
                        val nextDay = nextSchoolDay(today)
                        val nextLessons = ScheduleRepository.getLessonsForDay(nextDay)
                        val firstNext = nextLessons.firstOrNull()
                        views.setTextViewText(R.id.widget_status, "Все дела на сегодня выполнены!")
                        views.setTextViewText(R.id.widget_room, "7 А класс")
                        views.setChronometer(R.id.widget_timer, SystemClock.elapsedRealtime(), "🎉 Отдых!", false)
                        views.setTextViewText(
                            R.id.widget_subline,
                            if (firstNext != null) "${ScheduleRepository.dayGenitive(nextDay)} в ${firstNext.startFormatted()}" else "Нажми для конфетти"
                        )
                    }

                    views.setTextViewText(R.id.widget_dots, "✨ ● ● ● ● ● ● ✨")

                    val nextIds = listOf(
                        Pair(R.id.widget_next_1_title, R.id.widget_next_1_meta),
                        Pair(R.id.widget_next_2_title, R.id.widget_next_2_meta),
                        Pair(R.id.widget_next_3_title, R.id.widget_next_3_meta)
                    )
                    val remainingClubs = todayClubs.filter { nowMin < it.startMin }
                    if (remainingClubs.isNotEmpty()) {
                        for (i in 0..2) {
                            val (tId, mId) = nextIds[i]
                            val club = remainingClubs.getOrNull(i)
                            if (club != null) {
                                views.setTextViewText(tId, club.title)
                                views.setTextViewText(mId, "${club.startFormatted()} • ${club.place}")
                            } else {
                                views.setTextViewText(tId, "—")
                                views.setTextViewText(mId, if (i == remainingClubs.size) "Свободное время" else "")
                            }
                        }
                    } else {
                        val nextDay = nextSchoolDay(today)
                        val nextLessons = ScheduleRepository.getLessonsForDay(nextDay)
                        for (i in 0..2) {
                            val (tId, mId) = nextIds[i]
                            val nl = nextLessons.getOrNull(i)
                            if (nl != null) {
                                val r = if (nl.room.all { it.isDigit() || it == '/' }) "каб. ${nl.room}" else nl.room
                                views.setTextViewText(tId, nl.subject)
                                views.setTextViewText(mId, "${nl.startFormatted()} • $r")
                            } else {
                                views.setTextViewText(tId, "—")
                                views.setTextViewText(mId, "")
                            }
                        }
                    }
                } else {
                    var targetDay = today
                    var lessons = todayLessons
                    var activeIdx = 0
                    var headerLabel = "СЛЕДУЮЩИЙ УРОК"
                    var dayLabel = ScheduleRepository.dayGenitive(targetDay)
                    var isBreakNow = false
                    var isLessonNow = false

                    if (lessons.isEmpty()) {
                        targetDay = nextSchoolDay(today)
                        lessons = ScheduleRepository.getLessonsForDay(targetDay)
                        dayLabel = ScheduleRepository.dayGenitive(targetDay)
                    } else {
                        val found = lessons.indexOfFirst { nowMin < it.endMin }
                        activeIdx = if (found >= 0) found else 0
                        val current = lessons[activeIdx]
                        if (nowMin in current.startMin until current.endMin) {
                            isLessonNow = true
                            headerLabel = "СЕЙЧАС ИДЁТ"
                            dayLabel = current.timeRange()
                        } else if (activeIdx > 0 && nowMin >= lessons[activeIdx - 1].endMin) {
                            isBreakNow = true
                            launchEffect = "bell"
                            headerLabel = "🔔 ЗВОНОК • ПЕРЕМЕНА"
                            dayLabel = "След. в ${current.startFormatted()}"
                        } else {
                            headerLabel = "СЛЕДУЮЩИЙ УРОК"
                            dayLabel = "Сегодня • ${current.timeRange()}"
                        }
                    }

                    applyWidgetTheme(views, currentTheme, isConfetti = false, isBreak = isBreakNow)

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
                            if (isBreakNow) "🔔" else if (mainLesson.number == 0) "В" else mainLesson.number.toString()
                        )
                        views.setTextViewText(R.id.widget_status, mainLesson.subject)
                        views.setTextViewText(R.id.widget_room, roomText)
                        views.setTextViewText(R.id.widget_subline, dayLabel)

                        if (todayLessons.isNotEmpty()) {
                            val targetMin = if (isLessonNow) mainLesson.endMin else mainLesson.startMin
                            val remainMs = millisUntilMinuteOfDay(targetMin)
                            val baseElapsed = SystemClock.elapsedRealtime() + remainMs
                            val prefix = if (isLessonNow) "До звонка: %s" else "До урока: %s"
                            views.setChronometer(R.id.widget_timer, baseElapsed, prefix, true)
                        } else {
                            views.setChronometer(
                                R.id.widget_timer,
                                SystemClock.elapsedRealtime(),
                                mainLesson.timeRange(),
                                false
                            )
                        }

                        val dots = lessons.indices.joinToString(" ") { idx ->
                            if (idx == activeIdx) "●" else "○"
                        }
                        views.setTextViewText(R.id.widget_dots, dots)

                        val nextIds = listOf(
                            Pair(R.id.widget_next_1_title, R.id.widget_next_1_meta),
                            Pair(R.id.widget_next_2_title, R.id.widget_next_2_meta),
                            Pair(R.id.widget_next_3_title, R.id.widget_next_3_meta)
                        )

                        var shownEndBanner = false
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
                                val firstClub = todayClubs.firstOrNull()
                                if (!shownEndBanner && firstClub != null) {
                                    shownEndBanner = true
                                    views.setTextViewText(titleId, firstClub.title)
                                    views.setTextViewText(metaId, "${firstClub.startFormatted()} • ${firstClub.place}")
                                } else if (!shownEndBanner) {
                                    shownEndBanner = true
                                    views.setTextViewText(titleId, "—")
                                    views.setTextViewText(metaId, "Уроки окончены")
                                } else {
                                    views.setTextViewText(titleId, "")
                                    views.setTextViewText(metaId, "")
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                views.setTextViewText(R.id.widget_header, "ШКОЛА №14")
                views.setTextViewText(R.id.widget_status, "Открой приложение")
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra("effect", launchEffect)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                101,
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
