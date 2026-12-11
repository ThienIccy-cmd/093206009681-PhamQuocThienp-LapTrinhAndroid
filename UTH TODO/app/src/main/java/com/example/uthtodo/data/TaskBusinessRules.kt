package com.example.uthtodo.data

import com.example.uthtodo.model.TodoTask
import com.example.uthtodo.model.WeeklyStat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class TaskClock(private val injectedReferenceDate: String = "") {
    private val standardDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)

    fun today(): String {
        if (injectedReferenceDate.isNotBlank()) {
            return injectedReferenceDate
        }
        return standardDateFormat.format(Date())
    }

    fun greetingDate(): String {
        val currentDate = runCatching { standardDateFormat.parse(today()) }.getOrNull() ?: Date()
        val vietnameseLocale = Locale.forLanguageTag("vi-VN")
        val formatter = SimpleDateFormat("EEEE, d 'tháng' M", vietnameseLocale)
        val formattedStr = formatter.format(currentDate)
        return formattedStr.replaceFirstChar { char -> char.titlecase(vietnameseLocale) }
    }

    fun dueLabel(date: String): String {
        val todayStr = today()
        if (date == todayStr) {
            return "Hôm nay"
        }

        val strictFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
            isLenient = false
        }

        val dueDate = runCatching { strictFormat.parse(date) }.getOrNull() ?: return date
        val todayDate = runCatching { strictFormat.parse(todayStr) }.getOrNull() ?: return date

        val tomorrowCal = Calendar.getInstance().apply {
            setTime(todayDate)
            add(Calendar.DAY_OF_MONTH, 1)
        }
        if (strictFormat.format(tomorrowCal.time) == date) {
            return "Ngày mai"
        }

        val endOfWeekCal = Calendar.getInstance().apply {
            setTime(todayDate)
            val currentDayOfWeek = (get(Calendar.DAY_OF_WEEK) + 5) % 7
            val remainingDays = 7 - currentDayOfWeek
            add(Calendar.DAY_OF_MONTH, remainingDays)
        }

        val isBeforeEndOfWeek = dueDate.after(todayDate) && dueDate.before(endOfWeekCal.time)
        if (isBeforeEndOfWeek) {
            return "Tuần này"
        }

        return SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(dueDate)
    }
}

object TaskRules {
    fun weeklyStats(tasks: List<TodoTask>, today: String): List<WeeklyStat> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
        val calendar = Calendar.getInstance()
        val parsedDate = runCatching { dateFormat.parse(today) }.getOrNull() ?: Date()
        calendar.time = parsedDate

        val currentDayIndex = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
        calendar.add(Calendar.DAY_OF_MONTH, -currentDayIndex)

        val statCounts = mutableListOf<Int>()
        for (day in 0..6) {
            val formattedDate = dateFormat.format(calendar.time)
            calendar.add(Calendar.DAY_OF_MONTH, 1)

            var doneCount = 0
            for (task in tasks) {
                if (task.isCompleted && task.date == formattedDate) {
                    doneCount++
                }
            }
            statCounts.add(doneCount)
        }

        val maxRecorded = (statCounts.maxOrNull() ?: 1).coerceAtLeast(1)
        val weeklyResult = mutableListOf<WeeklyStat>()

        for (idx in statCounts.indices) {
            val count = statCounts[idx]
            val label = if (idx == 6) "CN" else "T${idx + 2}"
            val isCurrentDay = (idx == currentDayIndex)
            weeklyResult.add(WeeklyStat(label, count, maxRecorded, isCurrentDay))
        }

        return weeklyResult
    }

    fun today(tasks: List<TodoTask>, date: String): List<TodoTask> {
        return tasks.filter { it.date == date }
    }

    fun percent(tasks: List<TodoTask>): Int {
        if (tasks.isEmpty()) return 0
        var completedCount = 0
        for (task in tasks) {
            if (task.isCompleted) completedCount++
        }
        return (completedCount * 100) / tasks.size
    }

    fun filter(tasks: List<TodoTask>, query: String, category: String): List<TodoTask> {
        val trimmedQuery = query.trim()
        val filteredList = mutableListOf<TodoTask>()

        for (task in tasks) {
            val matchesCategory = (category == "all" || task.category == category)
            val matchesQuery = task.title.contains(trimmedQuery, ignoreCase = true)
            if (matchesCategory && matchesQuery) {
                filteredList.add(task)
            }
        }
        return filteredList
    }

    fun valid(task: TodoTask): Boolean {
        val cleanTitle = task.title.trim()
        val isTitleValid = cleanTitle.length in 1..200
        val isCategoryValid = task.category in listOf("Học tập", "Cuộc sống")
        val isTimeValid = Regex("([01][0-9]|2[0-3]):[0-5][0-9]").matches(task.time)

        val isDateValid = runCatching {
            val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
                isLenient = false
            }
            val parsed = formatter.parse(task.date)
            parsed != null && formatter.format(parsed) == task.date
        }.getOrDefault(false)

        return isTitleValid && isCategoryValid && isTimeValid && isDateValid
    }
}
