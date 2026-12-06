package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.i18n.LocalStrings
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.ReminderSourceType
import com.example.system.NotificationHelper
import com.example.feature.alarms.AlarmsScreen
import com.example.feature.backup.BackupScreen
import com.example.feature.calendar.CalendarScreen
import com.example.feature.dashboard.DashboardScreen
import com.example.feature.dashboard.QuickAddTarget
import com.example.feature.goals.GoalsScreen
import com.example.feature.habits.HabitsScreen
import com.example.feature.hub.HubDestination
import com.example.feature.hub.ModulesHubScreen
import com.example.feature.notes.NotesScreen
import com.example.feature.reports.ReportsScreen
import com.example.feature.security.FirstLaunchOnboardingScreen
import com.example.feature.security.LockScreen
import com.example.feature.security.SecuritySettingsScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.sounds.SoundsScreen
import com.example.feature.splash.CinematicSplashScreen
import com.example.feature.tasks.TasksScreen
import com.example.feature.voice.VoiceAssistantScreen
import com.example.ui.components.AlertDurationChipRow
import com.example.ui.components.BotanicalLeafDivider
import com.example.ui.components.DatePillButton
import com.example.ui.components.GlassCard
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryBackdrop
import com.example.ui.components.MamoDatePickerDialog
import com.example.ui.components.MamoTimePickerDialog
import com.example.ui.components.TimePillButton
import com.example.ui.theme.LocalMamoColors
import kotlinx.serialization.Serializable
import java.util.Calendar

sealed interface MamoRoute {
    @Serializable data object Dashboard : MamoRoute
    @Serializable data object Tasks : MamoRoute
    @Serializable data object Calendar : MamoRoute
    @Serializable data object Settings : MamoRoute
    @Serializable data object Hub : MamoRoute
    @Serializable data object Notes : MamoRoute
    @Serializable data object Alarms : MamoRoute
    @Serializable data object Habits : MamoRoute
    @Serializable data object Goals : MamoRoute
    @Serializable data object Voice : MamoRoute
    @Serializable data object Sounds : MamoRoute
    @Serializable data object Reports : MamoRoute
    @Serializable data object Backup : MamoRoute
    @Serializable data object Security : MamoRoute
}

private enum class GateStage { SPLASH, ONBOARDING, LOCK, MAIN }

@Composable
fun MamoRootApp(
    viewModel: MainViewModel,
    uiState: MamoUiState,
    splashFinished: Boolean,
    isUnlocked: Boolean,
    statusBanner: String?
) {
    val gateStage = when {
        !splashFinished || uiState !is MamoUiState.Ready -> GateStage.SPLASH
        !uiState.settings.onboardingCompleted -> GateStage.ONBOARDING
        uiState.security.pinEnabled && !isUnlocked -> GateStage.LOCK
        else -> GateStage.MAIN
    }

    LaunchedEffect(gateStage) {
        if (gateStage == GateStage.MAIN && !isUnlocked) {
            viewModel.unlockNoPin()
        }
    }

    AnimatedContent(
        targetState = gateStage,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "gateStageTransition"
    ) { stage ->
        when (stage) {
            GateStage.SPLASH -> {
                val muted = (uiState as? MamoUiState.Ready)?.settings?.splashSoundMuted ?: false
                CinematicSplashScreen(
                    soundMuted = muted,
                    onSplashFinished = { viewModel.onSplashComplete() }
                )
            }

            GateStage.ONBOARDING -> {
                FirstLaunchOnboardingScreen(
                    onComplete = { name, pin, bio ->
                        viewModel.completeOnboarding(name, pin, bio)
                    }
                )
            }

            GateStage.LOCK -> {
                val ready = uiState as MamoUiState.Ready
                LockScreen(
                    userName = ready.settings.userName,
                    security = ready.security,
                    onVerifyPin = { pin -> viewModel.verifyPinAndUnlock(pin) },
                    onBiometricSuccess = { viewModel.unlockViaBiometrics() }
                )
            }

            GateStage.MAIN -> {
                val ready = uiState as MamoUiState.Ready
                MainShellScaffold(
                    viewModel = viewModel,
                    state = ready,
                    statusBanner = statusBanner
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShellScaffold(
    viewModel: MainViewModel,
    state: MamoUiState.Ready,
    statusBanner: String?
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    val voiceState by viewModel.voiceAssistant.state.collectAsState()
    val showDesignerWelcome by viewModel.showDesignerWelcome.collectAsStateWithLifecycle()

    var taskEditorSignal by remember { mutableIntStateOf(0) }
    var eventEditorSignal by remember { mutableIntStateOf(0) }
    var noteEditorSignal by remember { mutableIntStateOf(0) }
    var habitEditorSignal by remember { mutableIntStateOf(0) }
    var showReminderDialog by remember { mutableStateOf(false) }

    val autoNotificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )
    var askedNotificationOnce by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!askedNotificationOnce &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            askedNotificationOnce = true
            try {
                autoNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } catch (_: Exception) {
            }
        }
    }

    fun navigateToTopTab(route: MamoRoute) {
        if (route == MamoRoute.Dashboard) {
            val popped = navController.popBackStack<MamoRoute.Dashboard>(inclusive = false)
            if (!popped) {
                navController.navigate(MamoRoute.Dashboard) {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        } else {
            navController.navigate(route) {
                popUpTo<MamoRoute.Dashboard> {
                    inclusive = false
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(statusBanner) {
        if (!statusBanner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusBanner)
            viewModel.clearBanner()
        }
    }

    // 4 Bottom Tabs matching Mockups 1, 2, 5, 6, 8: Home, Tasks, Calendar, Settings
    val topLevelTabs = listOf(
        TopTab(MamoRoute.Dashboard, strings.navToday, Icons.Filled.Home, Icons.Outlined.Home, "tab_today"),
        TopTab(MamoRoute.Tasks, strings.navTasks, Icons.Filled.CheckBox, Icons.Outlined.CheckBox, "tab_tasks"),
        TopTab(MamoRoute.Calendar, strings.navCalendar, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "tab_calendar"),
        TopTab(MamoRoute.Settings, strings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings, "tab_settings")
    )

    val isTopLevel = topLevelTabs.any { tab ->
        currentDest?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
    }

    LuxuryBackdrop(galaxyEnabled = state.settings.galaxyMotionEnabled) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 680.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (!isTopLevel) {
                        TopAppBar(
                            title = { Text(secondaryTitleForDest(currentDest, strings), color = mamo.textPrimary) },
                            navigationIcon = {
                                IconButton(onClick = { navController.popBackStack() }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = mamo.goldBright
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && isTopLevel) {
                        Surface(
                            color = mamo.glassSurfaceElevated,
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                            border = BorderStroke(1.dp, mamo.glassBorder),
                            tonalElevation = 6.dp
                        ) {
                            NavigationBar(
                                containerColor = Color.Transparent,
                                contentColor = mamo.goldBright,
                                tonalElevation = 0.dp
                            ) {
                                topLevelTabs.forEach { tab ->
                                    val selected = currentDest?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTopTab(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = mamo.goldBright,
                                            selectedTextColor = mamo.goldBright,
                                            unselectedIconColor = mamo.textSecondary,
                                            unselectedTextColor = mamo.textSecondary,
                                            indicatorColor = mamo.softMintBg
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && isTopLevel) {
                        NavigationRail(containerColor = mamo.glassSurfaceElevated) {
                            Spacer(modifier = Modifier.height(16.dp))
                            topLevelTabs.forEach { tab ->
                                val selected = currentDest?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTopTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) }
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = MamoRoute.Dashboard
                        ) {
                            composable<MamoRoute.Dashboard> {
                                DashboardScreen(
                                    state = state,
                                    isSpeaking = voiceState.isSpeaking,
                                    onVoiceBriefingClick = {
                                        if (voiceState.isSpeaking) {
                                            viewModel.voiceAssistant.stop()
                                        } else {
                                            val briefing = viewModel.voiceAssistant.buildDailyBriefing(
                                                isArabic = strings.isArabic,
                                                userName = state.settings.userName,
                                                tasks = state.tasks,
                                                events = state.events,
                                                reminders = state.reminders
                                            )
                                            viewModel.voiceAssistant.speak(briefing, strings.isArabic, state.musicSettings.masterVolume)
                                        }
                                    },
                                    onToggleTask = { viewModel.toggleTask(it) },
                                    onToggleHabitToday = { viewModel.toggleHabitToday(it) },
                                    onToggleGalaxyTheme = {
                                        viewModel.updateSettings { current ->
                                            val nextMode = if (current.themeMode == "DARK") "LIGHT" else "DARK"
                                            current.copy(
                                                themeMode = nextMode,
                                                galaxyMotionEnabled = true
                                            )
                                        }
                                    },
                                    onOpenProfileSettings = { navigateToTopTab(MamoRoute.Settings) },
                                    onOpenTasks = { navigateToTopTab(MamoRoute.Tasks) },
                                    onOpenCalendar = { navigateToTopTab(MamoRoute.Calendar) },
                                    onOpenNotes = { navController.navigate(MamoRoute.Notes) },
                                    onOpenHabits = { navController.navigate(MamoRoute.Habits) },
                                    onQuickAdd = { target ->
                                        when (target) {
                                            QuickAddTarget.TASK -> {
                                                taskEditorSignal++
                                                navigateToTopTab(MamoRoute.Tasks)
                                            }
                                            QuickAddTarget.EVENT -> {
                                                eventEditorSignal++
                                                navigateToTopTab(MamoRoute.Calendar)
                                            }
                                            QuickAddTarget.NOTE -> {
                                                noteEditorSignal++
                                                navController.navigate(MamoRoute.Notes)
                                            }
                                            QuickAddTarget.HABIT -> {
                                                habitEditorSignal++
                                                navController.navigate(MamoRoute.Habits)
                                            }
                                            QuickAddTarget.REMINDER -> {
                                                showReminderDialog = true
                                            }
                                        }
                                    }
                                )
                            }

                            composable<MamoRoute.Tasks> {
                                TasksScreen(
                                    state = state,
                                    openEditorSignal = taskEditorSignal,
                                    onSaveTask = { task, withReminder, durationSec ->
                                        viewModel.saveTask(task, withReminder, durationSec)
                                    },
                                    onToggleTask = { viewModel.toggleTask(it) },
                                    onDeleteTask = { viewModel.deleteTask(it) },
                                    onEditorSignalConsumed = { taskEditorSignal = 0 }
                                )
                            }

                            composable<MamoRoute.Calendar> {
                                CalendarScreen(
                                    state = state,
                                    openEditorSignal = eventEditorSignal,
                                    onSaveEvent = { viewModel.saveEvent(it) },
                                    onDeleteEvent = { viewModel.deleteEvent(it) },
                                    onOpenProfileSettings = { navigateToTopTab(MamoRoute.Settings) },
                                    onEditorSignalConsumed = { eventEditorSignal = 0 }
                                )
                            }

                            composable<MamoRoute.Settings> {
                                SettingsScreen(
                                    state = state,
                                    onUpdateSettings = { viewModel.updateSettings(it) },
                                    onOpenSounds = { navController.navigate(MamoRoute.Sounds) },
                                    onOpenAlarms = { navController.navigate(MamoRoute.Alarms) },
                                    onOpenBackup = { navController.navigate(MamoRoute.Backup) },
                                    onOpenSecurity = { navController.navigate(MamoRoute.Security) },
                                    onOpenHub = { navController.navigate(MamoRoute.Hub) },
                                    onOpenVoice = { navController.navigate(MamoRoute.Voice) },
                                    onBanner = { viewModel.postBanner(it) }
                                )
                            }

                            composable<MamoRoute.Hub> {
                                ModulesHubScreen(
                                    state = state,
                                    onSelectModule = { dest ->
                                        when (dest) {
                                            HubDestination.NOTES -> navController.navigate(MamoRoute.Notes)
                                            HubDestination.ALARMS -> navController.navigate(MamoRoute.Alarms)
                                            HubDestination.HABITS -> navController.navigate(MamoRoute.Habits)
                                            HubDestination.GOALS -> navController.navigate(MamoRoute.Goals)
                                            HubDestination.VOICE -> navController.navigate(MamoRoute.Voice)
                                            HubDestination.SOUNDS -> navController.navigate(MamoRoute.Sounds)
                                            HubDestination.REPORTS -> navController.navigate(MamoRoute.Reports)
                                            HubDestination.BACKUP -> navController.navigate(MamoRoute.Backup)
                                            HubDestination.SECURITY -> navController.navigate(MamoRoute.Security)
                                            HubDestination.SETTINGS -> navController.navigate(MamoRoute.Settings)
                                        }
                                    }
                                )
                            }

                            composable<MamoRoute.Notes> {
                                NotesScreen(
                                    state = state,
                                    openEditorSignal = noteEditorSignal,
                                    onSaveNote = { viewModel.saveNote(it) },
                                    onDeleteNote = { viewModel.deleteNote(it) }
                                )
                            }

                            composable<MamoRoute.Alarms> {
                                AlarmsScreen(
                                    state = state,
                                    onSaveAlarm = { viewModel.saveAlarm(it) },
                                    onToggleAlarm = { viewModel.toggleAlarm(it) },
                                    onDeleteAlarm = { viewModel.deleteAlarm(it) },
                                    onBeforeExternalPicker = { viewModel.suppressNextAutoLockOnce() },
                                    onBanner = { viewModel.postBanner(it) }
                                )
                            }

                            composable<MamoRoute.Habits> {
                                HabitsScreen(
                                    state = state,
                                    openEditorSignal = habitEditorSignal,
                                    onSaveHabit = { viewModel.saveHabit(it) },
                                    onToggleHabitToday = { viewModel.toggleHabitToday(it) },
                                    onDeleteHabit = { viewModel.deleteHabit(it) }
                                )
                            }

                            composable<MamoRoute.Goals> {
                                GoalsScreen(
                                    state = state,
                                    onSaveGoal = { viewModel.saveGoal(it) },
                                    onDeleteGoal = { viewModel.deleteGoal(it) }
                                )
                            }

                            composable<MamoRoute.Voice> {
                                VoiceAssistantScreen(
                                    state = state,
                                    voiceAssistant = viewModel.voiceAssistant
                                )
                            }

                            composable<MamoRoute.Sounds> {
                                SoundsScreen(
                                    state = state,
                                    mediaPlayer = viewModel.mediaPlayer,
                                    onUpdateMusic = { viewModel.updateMusicSettings(it) },
                                    onUpdateSettings = { viewModel.updateSettings(it) },
                                    onBanner = { viewModel.postBanner(it) },
                                    onBeforeExternalPicker = { viewModel.suppressNextAutoLockOnce() }
                                )
                            }

                            composable<MamoRoute.Reports> {
                                ReportsScreen(
                                    state = state,
                                    onBanner = { viewModel.postBanner(it) }
                                )
                            }

                            composable<MamoRoute.Backup> {
                                BackupScreen(
                                    state = state,
                                    onCreateBackup = { pwd, cb -> viewModel.createManualBackup(pwd, cb) },
                                    onRestoreHistory = { entry, pwd, cb -> viewModel.restoreFromHistoryEntry(entry, pwd, cb) },
                                    onRestoreUri = { uri, pwd, cb -> viewModel.restoreFromSafUri(uri, pwd, cb) },
                                    onUpdateSettings = { viewModel.updateSettings(it) },
                                    onBanner = { viewModel.postBanner(it) }
                                )
                            }

                            composable<MamoRoute.Security> {
                                SecuritySettingsScreen(
                                    state = state,
                                    onSetPin = { pin, bio -> viewModel.setPin(pin, bio) },
                                    onDisablePin = { pin, cb -> viewModel.disablePinAfterVerification(pin, cb) },
                                    onUpdateOptions = { bio, lockSec, hide ->
                                        viewModel.updateSecurityOptions(bio, lockSec, hide)
                                    },
                                    onBanner = { viewModel.postBanner(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDesignerWelcome) {
        DesignerWelcomeDialog(
            userName = state.settings.userName,
            onDismiss = { viewModel.dismissDesignerWelcome() }
        )
    }

    if (showReminderDialog) {
        QuickReminderDialog(
            defaultDurationSeconds = state.settings.defaultAlertDurationSeconds,
            onDismiss = { showReminderDialog = false },
            onSave = { title, triggerAtUtc, durationSec ->
                viewModel.saveReminder(
                    ReminderEntity(
                        title = title,
                        message = title,
                        triggerAtUtc = triggerAtUtc,
                        sourceType = ReminderSourceType.CUSTOM.name,
                        durationSeconds = durationSec
                    )
                )
                showReminderDialog = false
            }
        )
    }
}

@Composable
private fun DesignerWelcomeDialog(
    userName: String,
    onDismiss: () -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("designer_welcome_dialog"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Floating 3-leaf emerald sprig above the welcome card (Mockup 7)
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(mamo.glassSurfaceElevated)
                    .border(1.dp, mamo.glassBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Spa,
                    contentDescription = null,
                    tint = mamo.goldBright,
                    modifier = Modifier.size(30.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            GlassCard(
                cornerRadius = 28.dp,
                elevated = true,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (userName.isNotBlank()) {
                            "${strings.designerWelcomeTitle}، $userName"
                        } else {
                            strings.designerWelcomeTitle
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = mamo.goldBright,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    BotanicalLeafDivider()
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = strings.designerWelcomeBody,
                        style = MaterialTheme.typography.bodyLarge,
                        color = mamo.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = strings.designerSignature,
                        style = MaterialTheme.typography.titleMedium,
                        color = mamo.goldBright,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(22.dp))

                    GoldPrimaryButton(
                        text = strings.startYourDayBtn,
                        icon = Icons.Default.Spa,
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dismiss_designer_welcome_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickReminderDialog(
    defaultDurationSeconds: Int,
    onDismiss: () -> Unit,
    onSave: (String, Long, Int) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    var title by remember { mutableStateOf("") }

    val initCal = remember {
        Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1) }
    }
    var year by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) }
    var dayOfMonth by remember { mutableIntStateOf(initCal.get(Calendar.DAY_OF_MONTH)) }
    var hour by remember { mutableIntStateOf(initCal.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableIntStateOf(initCal.get(Calendar.MINUTE)) }
    var durationSeconds by remember { mutableIntStateOf(defaultDurationSeconds) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addReminder, color = mamo.goldBright) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.alarmLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_reminder_title_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DatePillButton(
                        year = year,
                        month = month,
                        dayOfMonth = dayOfMonth,
                        onClick = { showDatePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reminder_date_picker_btn")
                    )
                    TimePillButton(
                        hour = hour,
                        minute = minute,
                        onClick = { showTimePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reminder_time_picker_btn")
                    )
                }
                AlertDurationChipRow(
                    selectedSeconds = durationSeconds,
                    onSelect = { durationSeconds = it }
                )
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = strings.save,
                enabled = title.isNotBlank(),
                onClick = {
                    val cal = Calendar.getInstance().apply {
                        set(year, month, dayOfMonth, hour, minute, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onSave(title.trim(), cal.timeInMillis, durationSeconds)
                },
                modifier = Modifier.testTag("save_quick_reminder_btn")
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )

    if (showDatePicker) {
        MamoDatePickerDialog(
            initialYear = year,
            initialMonth = month,
            initialDayOfMonth = dayOfMonth,
            onDismiss = { showDatePicker = false },
            onDateSelected = { y, m, d ->
                year = y
                month = m
                dayOfMonth = d
                showDatePicker = false
            }
        )
    }
    if (showTimePicker) {
        MamoTimePickerDialog(
            initialHour = hour,
            initialMinute = minute,
            onDismiss = { showTimePicker = false },
            onTimeSelected = { h, min ->
                hour = h
                minute = min
                showTimePicker = false
            }
        )
    }
}

private data class TopTab(
    val route: MamoRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private fun secondaryTitleForDest(
    dest: androidx.navigation.NavDestination?,
    strings: com.example.core.i18n.AppStrings
): String {
    return when {
        dest?.hasRoute<MamoRoute.Hub>() == true -> strings.navHub
        dest?.hasRoute<MamoRoute.Notes>() == true -> strings.moduleNotes
        dest?.hasRoute<MamoRoute.Alarms>() == true -> strings.moduleAlarms
        dest?.hasRoute<MamoRoute.Habits>() == true -> strings.moduleHabits
        dest?.hasRoute<MamoRoute.Goals>() == true -> strings.moduleGoals
        dest?.hasRoute<MamoRoute.Voice>() == true -> strings.moduleVoice
        dest?.hasRoute<MamoRoute.Sounds>() == true -> strings.moduleSounds
        dest?.hasRoute<MamoRoute.Reports>() == true -> strings.moduleReports
        dest?.hasRoute<MamoRoute.Backup>() == true -> strings.moduleBackup
        dest?.hasRoute<MamoRoute.Security>() == true -> strings.moduleSecurity
        dest?.hasRoute<MamoRoute.Settings>() == true -> strings.moduleSettings
        else -> strings.brandHeader
    }
}
