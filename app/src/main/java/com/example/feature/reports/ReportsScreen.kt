package com.example.feature.reports

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.core.i18n.LocalStrings
import com.example.core.report.PdfReportExporter
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.TaskStatus
import com.example.ui.MamoUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.theme.LocalMamoColors

@Composable
fun ReportsScreen(
    state: MamoUiState.Ready,
    onBanner: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    val completedTasks = state.tasks.count { it.status == TaskStatus.COMPLETED.name }
    val overdueTasks = state.tasks.count { it.status == TaskStatus.OVERDUE.name }
    val todayStats = state.dailyStatistics.firstOrNull()
    val weeklyAvg = remember(state.dailyStatistics) {
        val recent = state.dailyStatistics.take(7)
        if (recent.isEmpty()) 0 else recent.map { it.focusScore }.average().toInt()
    }
    val monthlyAvg = remember(state.dailyStatistics) {
        val recent = state.dailyStatistics.take(30)
        if (recent.isEmpty()) 0 else recent.map { it.focusScore }.average().toInt()
    }

    val pdfCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
        onResult = { uri ->
            if (uri != null) {
                val ok = PdfReportExporter.generateReportToUri(
                    context = context,
                    uri = uri,
                    isArabic = strings.isArabic,
                    userName = state.settings.userName,
                    tasks = state.tasks,
                    habits = state.habits,
                    goals = state.goals,
                    stats = state.dailyStatistics
                )
                if (ok) onBanner(strings.pdfExportedMsg)
            }
        }
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.reportsTitle, style = MaterialTheme.typography.headlineMedium, color = mamo.textPrimary)
        }

        // Summary KPI Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReportMetricCard(
                    title = strings.navToday,
                    value = "${todayStats?.focusScore ?: 0}%",
                    modifier = Modifier.weight(1f)
                )
                ReportMetricCard(
                    title = strings.weekView,
                    value = "$weeklyAvg%",
                    modifier = Modifier.weight(1f)
                )
                ReportMetricCard(
                    title = strings.monthView,
                    value = "$monthlyAvg%",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ReportMetricCard(
                    title = strings.statusCompleted,
                    value = completedTasks.toString(),
                    modifier = Modifier.weight(1f)
                )
                ReportMetricCard(
                    title = strings.statusOverdue,
                    value = overdueTasks.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Native Weekly Productivity Bar Chart
        item {
            GlassCard(cornerRadius = 20.dp) {
                Text(strings.achievementHistoryTitle, style = MaterialTheme.typography.titleMedium, color = mamo.goldBright)
                Spacer(modifier = Modifier.height(12.dp))
                val chartPoints = state.dailyStatistics.take(7).reversed()
                if (chartPoints.isEmpty()) {
                    Text(strings.noTasksToday, style = MaterialTheme.typography.bodyMedium, color = mamo.textSecondary)
                } else {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    ) {
                        val gap = 12.dp.toPx()
                        val barW = ((size.width - gap * (chartPoints.size - 1)) / chartPoints.size).coerceAtLeast(10f)
                        chartPoints.forEachIndexed { idx, stat ->
                            val frac = (stat.focusScore / 100f).coerceIn(0.05f, 1f)
                            val barH = size.height * 0.88f * frac
                            val x = idx * (barW + gap)
                            val y = size.height - barH
                            drawRoundRect(
                                color = mamo.goldBright,
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    chartPoints.forEach { stat ->
                        Text(
                            text = "${DateTimeUtils.formatShortDate(DateTimeUtils.startOfEpochDayMillis(stat.epochDay), strings.isArabic)}: ${stat.focusScore}% (${stat.tasksCompleted}/${stat.tasksTotal})",
                            style = MaterialTheme.typography.labelMedium,
                            color = mamo.textSecondary
                        )
                    }
                }
            }
        }

        // Top Habits
        item {
            GlassCard(cornerRadius = 20.dp) {
                Text(strings.topHabitsTitle, style = MaterialTheme.typography.titleMedium, color = mamo.goldBright)
                Spacer(modifier = Modifier.height(8.dp))
                if (state.habits.isEmpty()) {
                    Text(strings.presetHabitsTitle, style = MaterialTheme.typography.bodyMedium, color = mamo.textSecondary)
                } else {
                    state.habits.sortedByDescending { it.currentStreak }.take(4).forEach { habit ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(habit.title, style = MaterialTheme.typography.bodyMedium, color = mamo.textPrimary)
                            Text("${habit.currentStreak} ${strings.daysUnit}", style = MaterialTheme.typography.labelLarge, color = mamo.goldAccent)
                        }
                    }
                }
            }
        }

        // Advancing Goals
        item {
            GlassCard(cornerRadius = 20.dp) {
                Text(strings.advancingGoalsTitle, style = MaterialTheme.typography.titleMedium, color = mamo.goldBright)
                Spacer(modifier = Modifier.height(8.dp))
                if (state.goals.isEmpty()) {
                    Text(strings.addGoal, style = MaterialTheme.typography.bodyMedium, color = mamo.textSecondary)
                } else {
                    state.goals.take(4).forEach { goal ->
                        Text("${goal.title} (${goal.progressPercent}%)", style = MaterialTheme.typography.bodyMedium, color = mamo.textPrimary)
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (goal.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = mamo.goldBright
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }

        // Offline PDF Export Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GoldPrimaryButton(
                    text = strings.exportPdfBtn,
                    icon = Icons.Default.PictureAsPdf,
                    onClick = { pdfCreateLauncher.launch("MAMO_LIFE_Report.pdf") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("export_pdf_button")
                )
                OutlinedButton(
                    onClick = {
                        val file = PdfReportExporter.generateReportToFile(
                            context = context,
                            isArabic = strings.isArabic,
                            userName = state.settings.userName,
                            tasks = state.tasks,
                            habits = state.habits,
                            goals = state.goals,
                            stats = state.dailyStatistics
                        )
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/pdf"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, strings.exportPdfBtn))
                        onBanner(strings.pdfExportedMsg)
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = strings.exportPdfBtn)
                }
            }
        }
    }
}

@Composable
private fun ReportMetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    val mamo = LocalMamoColors.current
    GlassCard(modifier = modifier, cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
        Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = mamo.goldBright)
        Text(title, style = MaterialTheme.typography.labelMedium, color = mamo.textSecondary)
    }
}
