package com.example.data

import com.example.model.HealthRecord
import com.example.model.HealthRecordType
import com.example.model.HealthScheduleTask
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class SanitaryCalendarCell(
    val dayOfMonth: Int?,
    val dayKey: String?,
    val isToday: Boolean = false
)

object SanitaryCalendarHelper {

    private val dayFmt = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    private val monthTitleFmt = ThreadLocal.withInitial {
        SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("pt-BR"))
    }

    fun toDayKey(millis: Long): String =
        dayFmt.get()?.format(Date(millis)) ?: ""

    fun startOfDayMillis(millis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun monthTitle(year: Int, monthZeroBased: Int): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return (monthTitleFmt.get()?.format(cal.time) ?: "")
            .replaceFirstChar { it.uppercase() }
    }

    fun buildMonthGrid(
        year: Int,
        monthZeroBased: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SanitaryCalendarCell> {
        val todayKey = toDayKey(nowMillis)
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val leadingBlanks = cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val cells = mutableListOf<SanitaryCalendarCell>()
        repeat(leadingBlanks) {
            cells += SanitaryCalendarCell(dayOfMonth = null, dayKey = null)
        }
        for (day in 1..daysInMonth) {
            cal.set(Calendar.DAY_OF_MONTH, day)
            val key = toDayKey(cal.timeInMillis)
            cells += SanitaryCalendarCell(
                dayOfMonth = day,
                dayKey = key,
                isToday = key == todayKey
            )
        }
        while (cells.size % 7 != 0) {
            cells += SanitaryCalendarCell(dayOfMonth = null, dayKey = null)
        }
        return cells
    }

    fun extractScheduleTasks(
        records: List<HealthRecord>,
        onlyVaccineAndDeworming: Boolean = true,
        nowMillis: Long = System.currentTimeMillis()
    ): List<HealthScheduleTask> {
        val todayStart = startOfDayMillis(nowMillis)
        val tasks = mutableListOf<HealthScheduleTask>()

        records.forEach { rec ->
            val type = HealthRecordType.fromRaw(rec.recordType)
            if (onlyVaccineAndDeworming &&
                type != HealthRecordType.VACINA &&
                type != HealthRecordType.VERMIFUGO
            ) {
                return@forEach
            }

            val dueMillis = rec.nextDueDateMillis
            if (!rec.completed) {
                val targetMillis = dueMillis ?: rec.appliedDateMillis
                if (targetMillis > 0L) {
                    tasks += HealthScheduleTask(
                        record = rec,
                        scheduledMillis = targetMillis,
                        dayKey = toDayKey(targetMillis),
                        isCompleted = false,
                        isOverdue = targetMillis < todayStart
                    )
                }
            } else {
                // Completed dose without future due date shows as completed on appliedDateMillis
                // Completed dose WITH future nextDueDateMillis creates a pending scheduled task on nextDueDateMillis
                if (dueMillis != null && dueMillis > 0L) {
                    tasks += HealthScheduleTask(
                        record = rec,
                        scheduledMillis = dueMillis,
                        dayKey = toDayKey(dueMillis),
                        isCompleted = false,
                        isOverdue = dueMillis < todayStart
                    )
                } else if (rec.appliedDateMillis > 0L) {
                    tasks += HealthScheduleTask(
                        record = rec,
                        scheduledMillis = rec.appliedDateMillis,
                        dayKey = toDayKey(rec.appliedDateMillis),
                        isCompleted = true,
                        isOverdue = false
                    )
                }
            }
        }

        return tasks.sortedWith(
            compareBy<HealthScheduleTask> { it.isCompleted }
                .thenBy { it.scheduledMillis }
                .thenBy { it.record.horseName }
        )
    }

    fun daysUntil(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val targetStart = startOfDayMillis(targetMillis)
        val todayStart = startOfDayMillis(nowMillis)
        return ((targetStart - todayStart) / 86_400_000L).toInt()
    }
}
