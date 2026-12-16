package ru.school14.monoedu

import java.util.Calendar

data class LessonItem(
    val number: Int,
    val subject: String,
    val room: String,
    val startMin: Int,
    val endMin: Int,
    val isExtraCurricular: Boolean = false
) {
    fun timeRange(): String = "${fmt(startMin)} – ${fmt(endMin)}"
    fun startFormatted(): String = fmt(startMin)

    companion object {
        fun fmt(totalMin: Int): String {
            val h = totalMin / 60
            val m = totalMin % 60
            return "%d:%02d".format(h, m)
        }
    }
}

data class ClubItem(
    val title: String,
    val startMin: Int,
    val place: String
) {
    fun startFormatted(): String = LessonItem.fmt(startMin)
}

object ScheduleRepository {

    private val BELLS = listOf(
        Pair(8 * 60 + 30, 9 * 60 + 10),
        Pair(9 * 60 + 15, 9 * 60 + 55),
        Pair(10 * 60 + 15, 10 * 60 + 55),
        Pair(11 * 60 + 15, 11 * 60 + 55),
        Pair(12 * 60 + 5, 12 * 60 + 45),
        Pair(12 * 60 + 55, 13 * 60 + 35),
        Pair(13 * 60 + 45, 14 * 60 + 25)
    )

    fun getLessonsForDay(dayOfWeek: Int): List<LessonItem> {
        val raw: List<Triple<Int, String, String>> = when (dayOfWeek) {
            Calendar.MONDAY -> listOf(
                Triple(0, "Разговоры о важном", "39"),
                Triple(1, "Вероятность и статистика", "36"),
                Triple(2, "История", "27"),
                Triple(3, "Ин.яз.(англ.)", "9"),
                Triple(4, "Русский язык", "33"),
                Triple(5, "Алгебра", "36"),
                Triple(6, "География", "31"),
                Triple(7, "Физ.культура", "Спортзал")
            )
            Calendar.TUESDAY -> listOf(
                Triple(0, "Алгоритмика", "9"),
                Triple(1, "Геометрия", "36"),
                Triple(2, "История", "27"),
                Triple(3, "Литература", "33"),
                Triple(4, "Физика", "18"),
                Triple(5, "Информатика", "21"),
                Triple(6, "Мир химии", "38")
            )
            Calendar.WEDNESDAY -> listOf(
                Triple(0, "Обучение служением. Первые", "27"),
                Triple(1, "Ин.яз.(англ.)", "27"),
                Triple(2, "Русский язык", "33"),
                Triple(3, "Биология", "31"),
                Triple(4, "История", "27"),
                Triple(5, "Алгебра", "36"),
                Triple(6, "Труд (технология)", "35"),
                Triple(7, "Труд (технология)", "35/39")
            )
            Calendar.THURSDAY -> listOf(
                Triple(0, "Россия - мои горизонты", "39"),
                Triple(1, "ИЗО", "14"),
                Triple(2, "Физика", "18"),
                Triple(3, "Русский язык", "33"),
                Triple(4, "Ин.яз.(англ.)", "9"),
                Triple(5, "Геометрия", "36"),
                Triple(6, "Физ.культура", "Спортзал")
            )
            Calendar.FRIDAY -> listOf(
                Triple(0, "Функциональная грамотность", "35"),
                Triple(1, "Физ.культура", "Спортзал"),
                Triple(2, "География", "31"),
                Triple(3, "Русский язык", "33"),
                Triple(4, "Музыка", "28"),
                Triple(5, "Литература", "33"),
                Triple(6, "Алгебра", "36")
            )
            else -> emptyList()
        }

        return raw.map { (num, subj, room) ->
            if (num == 0) {
                LessonItem(0, subj, room, 7 * 60 + 45, 8 * 60 + 25, isExtraCurricular = true)
            } else {
                val (s, e) = BELLS[num - 1]
                LessonItem(num, subj, room, s, e, isExtraCurricular = false)
            }
        }
    }

    fun getClubsForDay(dayOfWeek: Int): List<ClubItem> = when (dayOfWeek) {
        Calendar.MONDAY -> listOf(
            ClubItem("Английский", 16 * 60, "Курсы"),
            ClubItem("Тренировка", 18 * 60, "Секция")
        )
        Calendar.TUESDAY -> listOf(
            ClubItem("Картинг", 19 * 60 + 30, "Картодром")
        )
        Calendar.WEDNESDAY -> listOf(
            ClubItem("Тренировка", 18 * 60, "Секция")
        )
        Calendar.THURSDAY -> listOf(
            ClubItem("Английский", 16 * 60, "Курсы")
        )
        Calendar.FRIDAY -> listOf(
            ClubItem("Тренировка", 18 * 60, "Секция")
        )
        else -> emptyList()
    }

    fun dayGenitive(dayOfWeek: Int): String = when (dayOfWeek) {
        Calendar.MONDAY -> "В понедельник"
        Calendar.TUESDAY -> "Во вторник"
        Calendar.WEDNESDAY -> "В среду"
        Calendar.THURSDAY -> "В четверг"
        Calendar.FRIDAY -> "В пятницу"
        else -> "В понедельник"
    }
}
