package ru.school14.monoedu

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar
import java.util.Random

class ScheduleWidgetProvider : AppWidgetProvider() {

    private data class AfterSchoolSlot(
        val title: String,
        val startMin: Int,
        val endMin: Int,
        val timeText: String,
        val place: String
    )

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
            action == Intent.ACTION_TIME_CHANGED ||
            action == AppWidgetManager.ACTION_APPWIDGET_UPDATE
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

        private fun slotsForDay(dayOfWeek: Int): List<AfterSchoolSlot> = when (dayOfWeek) {
            Calendar.MONDAY -> listOf(
                AfterSchoolSlot("Английский", 16 * 60, 17 * 60, "16:00–17:00", "Курсы"),
                AfterSchoolSlot("Тренировка", 18 * 60, 20 * 60, "18:00–20:00", "Секция")
            )
            Calendar.TUESDAY -> listOf(
                AfterSchoolSlot("Картинг", 19 * 60 + 30, 20 * 60 + 30, "19:30", "Картодром")
            )
            Calendar.WEDNESDAY -> listOf(
                AfterSchoolSlot("Тренировка", 18 * 60, 19 * 60 + 30, "18:00–19:30", "Секция")
            )
            Calendar.THURSDAY -> listOf(
                AfterSchoolSlot("Английский", 16 * 60, 17 * 60, "16:00", "Курсы")
            )
            Calendar.FRIDAY -> listOf(
                AfterSchoolSlot("Тренировка", 18 * 60, 20 * 60, "18:00–20:00", "Секция")
            )
            else -> emptyList()
        }

        private fun formatMin(totalMin: Int): String {
            val h = (totalMin / 60) % 24
            val m = totalMin % 60
            return String.format("%02d:%02d", h, m)
        }

        private fun isAfterTrainingUntilEight(dayOfWeek: Int, nowMin: Int): Boolean {
            val eightMin = 8 * 60
            val todayTraining = slotsForDay(dayOfWeek).firstOrNull {
                it.title.contains("трениров", ignoreCase = true)
            }
            if (todayTraining != null && nowMin >= todayTraining.endMin) {
                return true
            }

            val prevDay = if (dayOfWeek == Calendar.SUNDAY) Calendar.SATURDAY else dayOfWeek - 1
            val prevTraining = slotsForDay(prevDay).firstOrNull {
                it.title.contains("трениров", ignoreCase = true)
            }
            return prevTraining != null && nowMin < eightMin
        }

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
            for (s in slotsForDay(day)) {
                checkpoints.add(s.startMin)
                checkpoints.add(s.endMin)
            }
            checkpoints.add(8 * 60)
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

        private fun millisUntilMinuteOfDay(targetMin: Int, addDays: Int = 0): Long {
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                if (addDays > 0) add(Calendar.DAY_OF_YEAR, addDays)
                set(Calendar.HOUR_OF_DAY, targetMin / 60)
                set(Calendar.MINUTE, targetMin % 60)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return (target.timeInMillis - now.timeInMillis).coerceAtLeast(1000L)
        }

        private fun startLiveCountdown(views: RemoteViews, remainMs: Long) {
            val safeRemain = remainMs.coerceAtLeast(1000L)
            val baseElapsed = SystemClock.elapsedRealtime() + safeRemain
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                views.setChronometerCountDown(R.id.widget_timer, true)
            }
            views.setChronometer(R.id.widget_timer, baseElapsed, null, true)
        }

        private fun stopChronometer(views: RemoteViews, text: String) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                views.setChronometerCountDown(R.id.widget_timer, false)
            }
            views.setChronometer(R.id.widget_timer, SystemClock.elapsedRealtime(), text, false)
        }

        /**
         * Рисует космический фон с Млечным Путем и россыпью звёзд как на референсе,
         * автоматически меняя цветовую палитру под выбранную тему ("dark", "light", "sky").
         */
        private fun buildCosmicBackgroundBitmap(width: Int, height: Int, theme: String): Bitmap {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val clipPath = Path().apply {
                addRoundRect(
                    RectF(0f, 0f, width.toFloat(), height.toFloat()),
                    36f,
                    36f,
                    Path.Direction.CW
                )
            }
            canvas.clipPath(clipPath)

            val (topColor, midColor, bottomColor, nebulaCore, starColor) = when (theme) {
                "light" -> arrayOf(
                    Color.parseColor("#DBEAFE"),
                    Color.parseColor("#EFF6FF"),
                    Color.parseColor("#F8FAFC"),
                    Color.parseColor("#6693C5FD"),
                    Color.parseColor("#0284C7")
                )
                "dark" -> arrayOf(
                    Color.parseColor("#02040A"),
                    Color.parseColor("#091124"),
                    Color.parseColor("#0F1D3A"),
                    Color.parseColor("#5538BDF8"),
                    Color.parseColor("#FFFFFF")
                )
                else -> arrayOf(
                    // Тема "sky" — глубокий синий космос и Млечный Путь как на фото-референсе
                    Color.parseColor("#03132B"),
                    Color.parseColor("#0A346B"),
                    Color.parseColor("#1D63B8"),
                    Color.parseColor("#88BAE6FD"),
                    Color.parseColor("#FFFFFF")
                )
            }

            // 1. Базовый космический градиент неба
            val skyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    width * 0.15f,
                    height.toFloat(),
                    intArrayOf(topColor, midColor, bottomColor),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), skyPaint)

            // 2. Свечение Млечного Пути (вертикально-диагональная полоса туманности)
            val nebulaPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val bandSteps = 9
            for (i in 0..bandSteps) {
                val t = i.toFloat() / bandSteps
                val cx = width * (0.44f + (t - 0.5f) * 0.08f)
                val cy = height * t
                val radius = width * (0.24f + 0.06f * (i % 3))
                nebulaPaint.shader = RadialGradient(
                    cx,
                    cy,
                    radius,
                    intArrayOf(nebulaCore, Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, radius, nebulaPaint)
            }

            // 3. Россыпь мелких и ярких звёзд с повышенной плотностью вдоль Млечного Пути
            val rng = Random(14072026L)
            val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = starColor
                style = Paint.Style.FILL
            }

            for (i in 0 until 260) {
                val inBand = rng.nextFloat() < 0.55f
                val x = if (inBand) {
                    val spread = (rng.nextGaussian() * 0.11).toFloat()
                    (width * (0.44f + spread)).coerceIn(4f, width - 4f)
                } else {
                    rng.nextFloat() * width
                }
                val y = rng.nextFloat() * height
                val radius = if (rng.nextFloat() < 0.14f) {
                    1.6f + rng.nextFloat() * 1.1f
                } else {
                    0.6f + rng.nextFloat() * 0.9f
                }
                starPaint.alpha = if (inBand) 130 + rng.nextInt(125) else 90 + rng.nextInt(140)
                canvas.drawCircle(x, y, radius, starPaint)
            }

            return bitmap
        }

        private fun applyThemeStyle(context: Context, views: RemoteViews) {
            val prefs = context.getSharedPreferences("mono_edu_prefs", Context.MODE_PRIVATE)
            val theme = prefs.getString("app_theme", "sky") ?: "sky"

            val (bgRes, badgeRes, timerColor, primaryTextColor, secondaryTextColor) = when (theme) {
                "light" -> listOf(
                    R.drawable.widget_bg_light,
                    R.drawable.badge_bg_light,
                    Color.parseColor("#0284C7"),
                    Color.parseColor("#0F172A"),
                    Color.parseColor("#334155")
                )
                "dark" -> listOf(
                    R.drawable.widget_bg_dark,
                    R.drawable.badge_bg_dark,
                    Color.parseColor("#38BDF8"),
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#CBD5E1")
                )
                else -> listOf(
                    R.drawable.widget_bg_sky,
                    R.drawable.badge_bg_sky,
                    Color.parseColor("#38BDF8"),
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#E0F2FE")
                )
            }

            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes as Int)
            views.setInt(R.id.widget_icon_badge, "setBackgroundResource", badgeRes as Int)
            views.setInt(R.id.widget_room, "setBackgroundResource", badgeRes)
            views.setInt(R.id.widget_right_panel, "setBackgroundResource", badgeRes)

            views.setImageViewBitmap(
                R.id.widget_stars_bg,
                buildCosmicBackgroundBitmap(520, 260, theme)
            )
            views.setViewVisibility(R.id.widget_stars_bg, View.VISIBLE)

            val tColor = timerColor as Int
            val pColor = primaryTextColor as Int
            val sColor = secondaryTextColor as Int

            views.setTextColor(R.id.widget_timer, tColor)
            views.setTextColor(R.id.widget_header, pColor)
            views.setTextColor(R.id.widget_icon_badge, pColor)
            views.setTextColor(R.id.widget_status, pColor)
            views.setTextColor(R.id.widget_room, pColor)
            views.setTextColor(R.id.widget_subline, pColor)
            views.setTextColor(R.id.widget_dots, sColor)
            views.setTextColor(R.id.widget_next_header, pColor)
            views.setTextColor(R.id.widget_next_1_title, pColor)
            views.setTextColor(R.id.widget_next_1_meta, sColor)
            views.setTextColor(R.id.widget_next_2_title, pColor)
            views.setTextColor(R.id.widget_next_2_meta, sColor)
            views.setTextColor(R.id.widget_next_3_title, pColor)
            views.setTextColor(R.id.widget_next_3_meta, sColor)
        }

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_schedule)
            var launchEffect = "none"

            applyThemeStyle(context, views)

            try {
                val cal = Calendar.getInstance()
                val today = cal.get(Calendar.DAY_OF_WEEK)
                val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
                val todayLessons = ScheduleRepository.getLessonsForDay(today)
                val todaySlots = slotsForDay(today)
                val afterTraining = isAfterTrainingUntilEight(today, nowMin)

                if (todayLessons.isNotEmpty() && nowMin >= todayLessons.last().endMin) {
                    views.setViewVisibility(R.id.widget_right_panel, View.GONE)

                    val upcomingSlot = todaySlots.firstOrNull { nowMin < it.startMin }
                    val activeSlot = todaySlots.firstOrNull { nowMin in it.startMin until it.endMin }

                    if (upcomingSlot != null) {
                        views.setViewVisibility(R.id.widget_icon_badge, View.VISIBLE)
                        views.setViewVisibility(R.id.widget_status, View.VISIBLE)
                        views.setViewVisibility(R.id.widget_room, View.VISIBLE)

                        val remainMs = millisUntilMinuteOfDay(upcomingSlot.startMin)
                        views.setTextViewText(R.id.widget_header, "ДО НАЧАЛА ДОП. ЗАНЯТИЯ")
                        startLiveCountdown(views, remainMs)
                        views.setTextViewText(R.id.widget_subline, "Начало в ${formatMin(upcomingSlot.startMin)}")
                        views.setTextViewText(R.id.widget_icon_badge, "★")
                        views.setTextViewText(R.id.widget_status, upcomingSlot.title)
                        views.setTextViewText(R.id.widget_room, upcomingSlot.place)
                        views.setTextViewText(R.id.widget_dots, upcomingSlot.timeText)
                    } else if (activeSlot != null) {
                        views.setViewVisibility(R.id.widget_icon_badge, View.VISIBLE)
                        views.setViewVisibility(R.id.widget_status, View.VISIBLE)
                        views.setViewVisibility(R.id.widget_room, View.VISIBLE)

                        val remainMs = millisUntilMinuteOfDay(activeSlot.endMin)
                        views.setTextViewText(R.id.widget_header, "ИДЁТ ДОП. ЗАНЯТИЕ")
                        startLiveCountdown(views, remainMs)
                        views.setTextViewText(R.id.widget_subline, "Окончание в ${formatMin(activeSlot.endMin)}")
                        views.setTextViewText(R.id.widget_icon_badge, "★")
                        views.setTextViewText(R.id.widget_status, activeSlot.title)
                        views.setTextViewText(R.id.widget_room, activeSlot.place)
                        views.setTextViewText(R.id.widget_dots, activeSlot.timeText)
                    } else if (afterTraining) {
                        views.setViewVisibility(R.id.widget_icon_badge, View.GONE)
                        views.setViewVisibility(R.id.widget_room, View.GONE)
                        views.setViewVisibility(R.id.widget_status, View.VISIBLE)

                        val addDays = if (nowMin >= 8 * 60) 1 else 0
                        val remainMs = millisUntilMinuteOfDay(8 * 60, addDays)
                        views.setTextViewText(R.id.widget_header, "ПОСЛЕ ТРЕНИРОВКИ")
                        startLiveCountdown(views, remainMs)
                        views.setTextViewText(R.id.widget_subline, "Уроки начало в 8:00")
                        views.setTextViewText(R.id.widget_status, "Отдых после тренировки")
                        views.setTextViewText(R.id.widget_dots, "Школа №14 • 7 А")
                    } else {
                        views.setViewVisibility(R.id.widget_icon_badge, View.GONE)
                        views.setViewVisibility(R.id.widget_room, View.GONE)
                        views.setViewVisibility(R.id.widget_status, View.VISIBLE)

                        val daysAhead = if (today == Calendar.FRIDAY) 3 else 1
                        val nextDay = nextSchoolDay(today)
                        val nextLessons = ScheduleRepository.getLessonsForDay(nextDay)
                        val firstNext = nextLessons.firstOrNull()
                        val startMin = firstNext?.startMin ?: (7 * 60 + 45)
                        val remainMs = millisUntilMinuteOfDay(startMin, daysAhead)

                        views.setTextViewText(R.id.widget_header, "ДО НАЧАЛА УРОКОВ")
                        startLiveCountdown(views, remainMs)
                        views.setTextViewText(R.id.widget_subline, "Начало в ${formatMin(startMin)}")
                        views.setTextViewText(
                            R.id.widget_status,
                            firstNext?.subject ?: "Уроки начало в 8:00"
                        )
                        views.setTextViewText(R.id.widget_dots, ScheduleRepository.dayGenitive(nextDay))
                    }
                } else {
                    views.setViewVisibility(R.id.widget_right_panel, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_icon_badge, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_room, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_status, View.VISIBLE)

                    var targetDay = today
                    var lessons = todayLessons
                    var activeIdx = 0
                    var headerLabel = "ДО НАЧАЛА УРОКА"
                    var sublineText = "Начало в 07:45"
                    var isBreakNow = false
                    var isLessonNow = false

                    if (lessons.isEmpty()) {
                        targetDay = nextSchoolDay(today)
                        lessons = ScheduleRepository.getLessonsForDay(targetDay)
                        val first = lessons.firstOrNull()
                        headerLabel = "ДО НАЧАЛА УРОКОВ"
                        sublineText = "Начало в ${first?.startFormatted() ?: "08:00"} (${ScheduleRepository.dayGenitive(targetDay)})"
                    } else {
                        val found = lessons.indexOfFirst { nowMin < it.endMin }
                        activeIdx = if (found >= 0) found else 0
                        val current = lessons[activeIdx]
                        if (nowMin in current.startMin until current.endMin) {
                            isLessonNow = true
                            headerLabel = "ДО КОНЦА УРОКА"
                            sublineText = "Идёт: ${current.timeRange()}"
                        } else if (activeIdx > 0 && nowMin >= lessons[activeIdx - 1].endMin) {
                            isBreakNow = true
                            launchEffect = "bell"
                            headerLabel = "🔔 ПЕРЕМЕНА • ДО УРОКА"
                            sublineText = "Начало в ${current.startFormatted()}"
                        } else {
                            headerLabel = "ДО НАЧАЛА УРОКА"
                            sublineText = "Начало в ${current.startFormatted()}"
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
                        views.setTextViewText(R.id.widget_subline, sublineText)
                        views.setTextViewText(
                            R.id.widget_icon_badge,
                            if (isBreakNow) "🔔" else if (mainLesson.number == 0) "В" else mainLesson.number.toString()
                        )
                        views.setTextViewText(R.id.widget_status, mainLesson.subject)
                        views.setTextViewText(R.id.widget_room, roomText)

                        if (todayLessons.isNotEmpty()) {
                            val targetMin = if (isLessonNow) mainLesson.endMin else mainLesson.startMin
                            val remainMs = millisUntilMinuteOfDay(targetMin)
                            startLiveCountdown(views, remainMs)
                        } else {
                            val daysAhead = if (today == Calendar.SATURDAY) 2 else 1
                            val remainMs = millisUntilMinuteOfDay(mainLesson.startMin, daysAhead)
                            startLiveCountdown(views, remainMs)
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
                                views.setTextViewText(metaId, "Начало в ${nextLesson.startFormatted()} • $r")
                            } else {
                                val firstSlot = todaySlots.firstOrNull()
                                if (!shownEndBanner && firstSlot != null) {
                                    shownEndBanner = true
                                    views.setTextViewText(titleId, firstSlot.title)
                                    views.setTextViewText(metaId, "Начало в ${formatMin(firstSlot.startMin)} • ${firstSlot.place}")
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
                stopChronometer(views, "--:--")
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
