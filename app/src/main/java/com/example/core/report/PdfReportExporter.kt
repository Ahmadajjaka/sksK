package com.example.core.report

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.DailyStatisticsEntity
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.TaskEntity
import com.example.data.local.entity.TaskStatus
import java.io.File
import java.io.OutputStream

object PdfReportExporter {

    fun generateReportToFile(
        context: Context,
        isArabic: Boolean,
        userName: String,
        tasks: List<TaskEntity>,
        habits: List<HabitEntity>,
        goals: List<GoalEntity>,
        stats: List<DailyStatisticsEntity>
    ): File {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val file = File(dir, "MAMO_LIFE_Report_${System.currentTimeMillis()}.pdf")
        file.outputStream().use { out ->
            writePdf(out, isArabic, userName, tasks, habits, goals, stats)
        }
        return file
    }

    fun generateReportToUri(
        context: Context,
        uri: Uri,
        isArabic: Boolean,
        userName: String,
        tasks: List<TaskEntity>,
        habits: List<HabitEntity>,
        goals: List<GoalEntity>,
        stats: List<DailyStatisticsEntity>
    ): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                writePdf(out, isArabic, userName, tasks, habits, goals, stats)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun writePdf(
        outputStream: OutputStream,
        isArabic: Boolean,
        userName: String,
        tasks: List<TaskEntity>,
        habits: List<HabitEntity>,
        goals: List<GoalEntity>,
        stats: List<DailyStatisticsEntity>
    ) {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val bgPaint = Paint().apply { color = Color.parseColor("#101827") }
        val goldPaint = Paint().apply {
            color = Color.parseColor("#C8A96B")
            textSize = 22f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = Color.parseColor("#F7F4ED")
            textSize = 15f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#D1D5DB")
            textSize = 12f
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.parseColor("#C8A96B")
            strokeWidth = 1.5f
        }

        // Luxury Midnight Navy header banner
        canvas.drawRect(0f, 0f, 595f, 110f, bgPaint)
        canvas.drawText("MAMO LIFE — YOUR LIFE. ORGANIZED.", 40f, 48f, goldPaint)
        val subtitle = if (isArabic) {
            "التقرير الشخصي الشامل • $userName • ${DateTimeUtils.formatDateHeader(System.currentTimeMillis(), true)}"
        } else {
            "Personal Productivity Report • $userName • ${DateTimeUtils.formatDateHeader(System.currentTimeMillis(), false)}"
        }
        canvas.drawText(subtitle, 40f, 80f, bodyPaint)

        // Body background
        val lightBg = Paint().apply { color = Color.parseColor("#17243A") }
        canvas.drawRect(0f, 110f, 595f, 842f, lightBg)

        var y = 150f
        val completed = tasks.count { it.status == TaskStatus.COMPLETED.name }
        val overdue = tasks.count { it.status == TaskStatus.OVERDUE.name }
        val pending = tasks.size - completed

        canvas.drawText(if (isArabic) "ملخص المهام" else "Tasks Overview", 40f, y, goldPaint.apply { textSize = 16f })
        y += 10f
        canvas.drawLine(40f, y, 555f, y, dividerPaint)
        y += 24f
        canvas.drawText(
            if (isArabic) "الإجمالي: ${tasks.size} | المكتملة: $completed | المتبقية: $pending | المتأخرة: $overdue"
            else "Total: ${tasks.size} | Completed: $completed | Pending: $pending | Overdue: $overdue",
            40f, y, titlePaint
        )
        y += 32f

        canvas.drawText(if (isArabic) "أفضل العادات" else "Top Habits", 40f, y, goldPaint)
        y += 10f
        canvas.drawLine(40f, y, 555f, y, dividerPaint)
        y += 22f
        if (habits.isEmpty()) {
            canvas.drawText(if (isArabic) "لا توجد عادات مسجلة" else "No habits recorded", 40f, y, bodyPaint)
            y += 20f
        } else {
            habits.take(6).forEach { habit ->
                canvas.drawText("• ${habit.title} — Streak: ${habit.currentStreak} (Best: ${habit.bestStreak})", 48f, y, bodyPaint)
                y += 18f
            }
        }
        y += 16f

        canvas.drawText(if (isArabic) "تقدم الأهداف" else "Goals Progress", 40f, y, goldPaint)
        y += 10f
        canvas.drawLine(40f, y, 555f, y, dividerPaint)
        y += 22f
        if (goals.isEmpty()) {
            canvas.drawText(if (isArabic) "لا توجد أهداف مسجلة" else "No goals recorded", 40f, y, bodyPaint)
            y += 20f
        } else {
            goals.take(6).forEach { goal ->
                canvas.drawText("• ${goal.title} [${goal.horizon}] — ${goal.progressPercent}%", 48f, y, bodyPaint)
                y += 18f
            }
        }
        y += 16f

        canvas.drawText(if (isArabic) "سجل الإنجاز اليومي" else "Recent Daily Scores", 40f, y, goldPaint)
        y += 10f
        canvas.drawLine(40f, y, 555f, y, dividerPaint)
        y += 22f
        stats.take(7).forEach { stat ->
            val dateStr = DateTimeUtils.formatShortDate(DateTimeUtils.startOfEpochDayMillis(stat.epochDay), isArabic)
            canvas.drawText("• $dateStr — Focus: ${stat.focusScore}% (${stat.tasksCompleted}/${stat.tasksTotal} tasks)", 48f, y, bodyPaint)
            y += 18f
        }

        pdf.finishPage(page)
        pdf.writeTo(outputStream)
        pdf.close()
    }
}
