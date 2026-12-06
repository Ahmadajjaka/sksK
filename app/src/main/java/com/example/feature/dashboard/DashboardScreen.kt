package com.example.feature.dashboard

import android.Manifest
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.*
import com.example.system.NotificationHelper
import com.example.ui.MamoUiState
import com.example.ui.components.BotanicalLeafDivider
import com.example.ui.components.CircularGlassIconButton
import com.example.ui.components.EmptyLuxuryState
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.MyDayTopHeader
import com.example.ui.components.SectionHeader
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.sin

enum class QuickAddTarget { TASK, NOTE, EVENT, REMINDER, HABIT }

@Composable
fun DashboardScreen(
    state: MamoUiState.Ready,
    isSpeaking: Boolean,
    onVoiceBriefingClick: () -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onToggleHabitToday: (Long) -> Unit,
    onToggleGalaxyTheme: () -> Unit,
    onOpenProfileSettings: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenHabits: () -> Unit,
    onQuickAdd: (QuickAddTarget) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val is24Hour = DateFormat.is24HourFormat(context)

    var hasNotificationPerm by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    var canFullScreen by remember { mutableStateOf(NotificationHelper.canUseFullScreenIntent(context)) }
    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasNotificationPerm = granted
            if (!granted) {
                NotificationHelper.openNotificationSettingsSafely(context)
            }
        }
    )

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPerm = NotificationHelper.hasNotificationPermission(context)
                canFullScreen = NotificationHelper.canUseFullScreenIntent(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var currentMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    val todayEpochDay = DateTimeUtils.currentEpochDay()
    val startToday = DateTimeUtils.startOfEpochDayMillis(todayEpochDay)
    val endToday = DateTimeUtils.endOfEpochDayMillis(todayEpochDay)

    val activeTasks = remember(state.tasks) {
        state.tasks.filter { task ->
            val due = task.dueAtUtc
            (due != null && due in startToday..endToday) ||
                task.status != TaskStatus.COMPLETED.name
        }
    }
    val completedCount = remember(state.tasks) {
        state.tasks.count { it.status == TaskStatus.COMPLETED.name }
    }
    val totalCount = state.tasks.size
    val completionFraction = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = completionFraction,
        animationSpec = tween(700),
        label = "dashboardProgress"
    )

    val greeting = when {
        DateTimeUtils.isMorning(currentMillis) -> strings.goodMorning
        DateTimeUtils.isAfternoon(currentMillis) -> strings.goodAfternoon
        else -> strings.goodEvening
    }
    val greetingTitle = if (state.settings.userName.isNotBlank()) {
        "$greeting، ${state.settings.userName}"
    } else {
        greeting
    }

    val isMilkyWayDark = mamo.isDark

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Centered MY Day Brand Header with Profile + Milky Way Sparkle Toggle
        item {
            MyDayTopHeader(
                leadingAction = {
                    CircularGlassIconButton(
                        icon = Icons.Default.Person,
                        contentDescription = strings.myAccountLabel,
                        onClick = onOpenProfileSettings,
                        modifier = Modifier.testTag("home_profile_btn")
                    )
                },
                trailingAction = {
                    CircularGlassIconButton(
                        icon = Icons.Default.AutoAwesome,
                        contentDescription = strings.milkyWayModeTitle,
                        onClick = onToggleGalaxyTheme,
                        modifier = Modifier.testTag("home_galaxy_toggle_icon")
                    )
                }
            )
        }

        // 2. Hero Greeting + Subtitle + Botanical Leaf Divider + Date Pill (Mockups 2 & 6)
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = greetingTitle,
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                    color = mamo.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isMilkyWayDark) strings.milkyWaySubtitle else strings.homeSubtitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = mamo.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                BotanicalLeafDivider()
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = mamo.glassSurface,
                        border = BorderStroke(1.dp, mamo.glassBorder),
                        shadowElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarMonth,
                                contentDescription = null,
                                tint = mamo.goldBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = DateTimeUtils.formatDateHeader(currentMillis, strings.isArabic),
                                style = MaterialTheme.typography.labelLarge,
                                color = mamo.textPrimary
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = mamo.softMintBg,
                        border = BorderStroke(1.dp, mamo.goldBright.copy(alpha = 0.45f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier.testTag("dashboard_live_clock")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = mamo.goldBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = DateTimeUtils.formatLiveClock(currentMillis, strings.isArabic, is24Hour),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = mamo.goldBright
                            )
                        }
                    }
                }
            }
        }

        // Permission prompts if needed (auto-requested on entry; safe non-crashing fallbacks)
        if (!hasNotificationPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                GlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.notificationPermWarning,
                            style = MaterialTheme.typography.bodyMedium,
                            color = mamo.warning,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                try {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } catch (_: Exception) {
                                    NotificationHelper.openNotificationSettingsSafely(context)
                                }
                            },
                            modifier = Modifier.testTag("dashboard_grant_notif_btn")
                        ) {
                            Text(strings.grantNotificationPerm)
                        }
                    }
                }
            }
        }

        if (!canFullScreen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            item {
                GlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.fullScreenPermWarning,
                            style = MaterialTheme.typography.bodyMedium,
                            color = mamo.goldBright,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                NotificationHelper.openFullScreenIntentSettingsSafely(context)
                            },
                            modifier = Modifier.testTag("dashboard_grant_fullscreen_btn")
                        ) {
                            Text(strings.grantFullScreenPerm)
                        }
                    }
                }
            }
        }

        // 3. Today's Progress Ring Card (Mockups 2 & 6)
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("my_day_hero_card"),
                cornerRadius = 24.dp,
                elevated = true
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isMilkyWayDark) Icons.Default.TrackChanges else Icons.Default.Eco,
                                contentDescription = null,
                                tint = mamo.goldBright,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = strings.todayProgressTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = mamo.textPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = String.format(strings.tasksOfFormat, completedCount, totalCount),
                            style = MaterialTheme.typography.bodyLarge,
                            color = mamo.textSecondary
                        )
                    }

                    // Circular Gradient Progress Ring
                    Box(
                        modifier = Modifier.size(92.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val ringStart = mamo.goldBright
                        val ringEnd = mamo.ringSecondaryAccent
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 9.dp.toPx()
                            drawArc(
                                color = mamo.glassBorder.copy(alpha = 0.35f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = Brush.sweepGradient(listOf(ringStart, ringEnd, ringStart)),
                                startAngle = -90f,
                                sweepAngle = 360f * animatedProgress,
                                useCenter = false,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = "${(completionFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = mamo.textPrimary
                        )
                    }
                }
            }
        }

        // 4. Milky Way Galaxy Mode Toggle Card (Mockup 6)
        item {
            MilkyWayModeToggleCard(
                isMilkyWayActive = isMilkyWayDark,
                title = strings.milkyWayModeTitle,
                statusText = if (isMilkyWayDark) strings.enabledBadge else strings.disabledBadge,
                onClick = onToggleGalaxyTheme
            )
        }

        // 5. Voice Briefing Card with Play Button & Animated Waveform (Mockups 2 & 6)
        item {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_voice_briefing_btn"),
                cornerRadius = 24.dp,
                elevated = true,
                onClick = onVoiceBriefingClick
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(mamo.goldBright, mamo.ringSecondaryAccent)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = strings.voiceBriefingBtn,
                            tint = if (isMilkyWayDark) Color(0xFF061B1A) else Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.voiceBriefingBtn,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = mamo.textPrimary
                        )
                        Text(
                            text = strings.voiceBriefingSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = mamo.textSecondary
                        )
                    }

                    VoiceWaveformVisualizer(
                        active = isSpeaking,
                        primaryColor = mamo.goldBright,
                        secondaryColor = mamo.ringSecondaryAccent
                    )
                }
            }
        }

        // 6. My Tasks Preview Header + Cards (Mockups 2 & 6)
        item {
            SectionHeader(
                title = strings.myTasksSection,
                actionLabel = strings.viewAllLabel,
                onActionClick = onOpenTasks
            )
        }

        if (activeTasks.isEmpty()) {
            item {
                EmptyLuxuryState(
                    icon = Icons.Default.TaskAlt,
                    title = strings.myTasksSection,
                    subtitle = strings.noTasksToday
                )
            }
        } else {
            items(activeTasks.take(3), key = { it.id }) { task ->
                val isDone = task.status == TaskStatus.COMPLETED.name
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    onClick = onOpenTasks
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Circular Completion Toggle
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isDone) mamo.goldBright else Color.Transparent
                                )
                                .border(
                                    width = 1.8.dp,
                                    color = if (isDone) mamo.goldBright else mamo.textSecondary.copy(alpha = 0.55f),
                                    shape = CircleShape
                                )
                                .clickable { onToggleTask(task) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isDone) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = strings.statusCompleted,
                                    tint = if (isMilkyWayDark) Color(0xFF061B1A) else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDone) mamo.textSecondary else mamo.textPrimary,
                                textDecoration = if (isDone) TextDecoration.LineThrough else null,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (task.dueAtUtc != null) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = mamo.textSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = DateTimeUtils.formatTime(task.dueAtUtc, strings.isArabic, is24Hour),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (task.status == TaskStatus.OVERDUE.name) mamo.danger else mamo.textSecondary
                                    )
                                }
                            }
                        }

                        Icon(
                            imageVector = if (strings.isArabic) Icons.AutoMirrored.Filled.KeyboardArrowLeft else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = mamo.textSecondary
                        )
                    }
                }
            }
        }

        // 7. Primary Bottom CTA: Add New Task + Quick Tool Pills (Mockup 2)
        item {
            Spacer(modifier = Modifier.height(2.dp))
            GoldPrimaryButton(
                text = strings.addNewTaskBtn,
                icon = Icons.Default.Add,
                onClick = { onQuickAdd(QuickAddTarget.TASK) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_quick_add_fab")
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickShortcutChip(
                    label = strings.addReminder,
                    icon = Icons.Default.NotificationsActive,
                    onClick = { onQuickAdd(QuickAddTarget.REMINDER) },
                    modifier = Modifier.weight(1f)
                )
                QuickShortcutChip(
                    label = strings.moduleHabits,
                    icon = Icons.Default.LocalFireDepartment,
                    onClick = onOpenHabits,
                    modifier = Modifier.weight(1f)
                )
                QuickShortcutChip(
                    label = strings.moduleNotes,
                    icon = Icons.Default.NoteAlt,
                    onClick = onOpenNotes,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MilkyWayModeToggleCard(
    isMilkyWayActive: Boolean,
    title: String,
    statusText: String,
    onClick: () -> Unit
) {
    val mamo = LocalMamoColors.current
    GlassCard(
        cornerRadius = 24.dp,
        elevated = isMilkyWayActive,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("milky_way_mode_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (isMilkyWayActive) CyanMintAccent.copy(alpha = 0.16f) else mamo.softMintBg
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = title,
                    tint = if (isMilkyWayActive) CyanMintAccent else mamo.goldBright,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = mamo.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isMilkyWayActive) CyanMintAccent.copy(alpha = 0.20f) else mamo.softMintBg,
                    border = BorderStroke(
                        1.dp,
                        if (isMilkyWayActive) CyanMintAccent.copy(alpha = 0.55f) else mamo.glassBorder
                    )
                ) {
                    Text(
                        text = if (isMilkyWayActive) "$statusText ✦" else statusText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isMilkyWayActive) CyanMintAccent else mamo.goldBright,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Mini Spiral Milky Way Canvas Artwork (Mockup 6)
            Canvas(
                modifier = Modifier
                    .width(86.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0A1432), Color(0xFF1F2B63), Color(0xFF0E1B3E))
                        )
                    )
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                rotate(-22f, pivot = Offset(cx, cy)) {
                    drawOval(
                        brush = Brush.radialGradient(
                            listOf(
                                Color(0xFFFDF2D6).copy(alpha = 0.85f),
                                LavenderBlueAccent.copy(alpha = 0.55f),
                                CyanMintAccent.copy(alpha = 0.25f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = size.width * 0.45f
                        ),
                        topLeft = Offset(cx - size.width * 0.44f, cy - size.height * 0.28f),
                        size = Size(size.width * 0.88f, size.height * 0.56f)
                    )
                }
                listOf(
                    Offset(size.width * 0.18f, size.height * 0.25f),
                    Offset(size.width * 0.82f, size.height * 0.22f),
                    Offset(size.width * 0.74f, size.height * 0.78f),
                    Offset(size.width * 0.26f, size.height * 0.76f)
                ).forEach { pt ->
                    drawCircle(Color.White.copy(alpha = 0.8f), radius = 1.4.dp.toPx(), center = pt)
                }
            }
        }
    }
}

@Composable
private fun VoiceWaveformVisualizer(
    active: Boolean,
    primaryColor: Color,
    secondaryColor: Color
) {
    val transition = rememberInfiniteTransition(label = "voiceWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val baseHeights = remember { listOf(0.28f, 0.52f, 0.38f, 0.86f, 0.62f, 0.96f, 0.54f, 0.78f, 0.40f, 0.26f) }

    Canvas(
        modifier = Modifier
            .width(86.dp)
            .height(34.dp)
    ) {
        val barW = 3.dp.toPx()
        val gap = (size.width - barW * baseHeights.size) / (baseHeights.size - 1)
        baseHeights.forEachIndexed { idx, hFrac ->
            val animatedFrac = if (active) {
                (hFrac * (0.55f + 0.45f * sin(phase + idx * 0.7f))).coerceIn(0.18f, 1f)
            } else {
                hFrac
            }
            val barH = size.height * animatedFrac
            val x = idx * (barW + gap)
            val y = (size.height - barH) / 2f
            val color = if (idx % 2 == 0) primaryColor else secondaryColor
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
private fun QuickShortcutChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mamo = LocalMamoColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = mamo.glassSurface,
        border = BorderStroke(1.dp, mamo.glassBorder),
        modifier = modifier.defaultMinSize(minHeight = 44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = mamo.goldBright,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = mamo.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PriorityChip(priority: String) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val (label, color) = when (priority) {
        TaskPriority.URGENT.name -> strings.priorityUrgent to mamo.danger
        TaskPriority.HIGH.name -> strings.priorityHigh to mamo.warning
        TaskPriority.LOW.name -> strings.priorityLow to mamo.success
        else -> strings.priorityMedium to mamo.goldAccent
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
