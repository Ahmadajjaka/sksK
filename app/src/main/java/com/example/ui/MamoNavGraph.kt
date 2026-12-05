package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.i18n.LocalStrings
import com.example.core.time.DateTimeUtils
import com.example.data.local.entity.ReminderEntity
import com.example.data.local.entity.ReminderSourceType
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
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.LuxuryBackdrop
import com.example.ui.theme.LocalMamoColors
import kotlinx.serialization.Serializable

sealed interface MamoRoute {
    @Serializable data object Dashboard : MamoRoute
    @Serializable data object Tasks : MamoRoute
    @Serializable data object Calendar : MamoRoute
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
    @Serializable data object Settings : MamoRoute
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
    val strings = LocalStrings.current

    val gateStage = when {
        !splashFinished || uiState !is MamoUiState.Ready -> GateStage.SPLASH
        !uiState.settings.onboardingCompleted -> GateStage.ONBOARDING
        uiState.security.pinEnabled && !isUnlocked -> GateStage.LOCK
        else -> GateStage.MAIN
    }

    LaunchedEffect(gateStage) {
        if (gateStage == GateStage.ONBOARDING && uiState is MamoUiState.Ready && !uiState.security.pinEnabled) {
            // Stay on onboarding until completed
        } else if (gateStage == GateStage.MAIN && !isUnlocked) {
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
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    val voiceState by viewModel.voiceAssistant.state.collectAsState()

    var taskEditorSignal by remember { mutableIntStateOf(0) }
    var eventEditorSignal by remember { mutableIntStateOf(0) }
    var noteEditorSignal by remember { mutableIntStateOf(0) }
    var habitEditorSignal by remember { mutableIntStateOf(0) }
    var showReminderDialog by remember { mutableStateOf(false) }

    LaunchedEffect(statusBanner) {
        if (!statusBanner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusBanner)
            viewModel.clearBanner()
        }
    }

    val topLevelTabs = listOf(
        TopTab(MamoRoute.Dashboard, strings.navToday, Icons.Filled.Dashboard, Icons.Outlined.Dashboard, "tab_today"),
        TopTab(MamoRoute.Tasks, strings.navTasks, Icons.Filled.CheckCircle, Icons.Outlined.CheckCircle, "tab_tasks"),
        TopTab(MamoRoute.Calendar, strings.navCalendar, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "tab_calendar"),
        TopTab(MamoRoute.Hub, strings.navHub, Icons.Filled.GridView, Icons.Outlined.GridView, "tab_hub")
    )

    val isTopLevel = topLevelTabs.any { tab ->
        currentDest?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
    }

    LuxuryBackdrop {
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
                        NavigationBar(
                            containerColor = mamo.glassSurfaceElevated,
                            contentColor = mamo.goldBright,
                            tonalElevation = 8.dp
                        ) {
                            topLevelTabs.forEach { tab ->
                                val selected = currentDest?.hierarchy?.any { it.hasRoute(tab.route::class) } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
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
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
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
                                    onOpenTasks = { navController.navigate(MamoRoute.Tasks) },
                                    onOpenCalendar = { navController.navigate(MamoRoute.Calendar) },
                                    onOpenNotes = { navController.navigate(MamoRoute.Notes) },
                                    onOpenHabits = { navController.navigate(MamoRoute.Habits) },
                                    onQuickAdd = { target ->
                                        when (target) {
                                            QuickAddTarget.TASK -> {
                                                taskEditorSignal++
                                                navController.navigate(MamoRoute.Tasks)
                                            }
                                            QuickAddTarget.EVENT -> {
                                                eventEditorSignal++
                                                navController.navigate(MamoRoute.Calendar)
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
                                    onSaveTask = { task, withReminder -> viewModel.saveTask(task, withReminder) },
                                    onToggleTask = { viewModel.toggleTask(it) },
                                    onDeleteTask = { viewModel.deleteTask(it) }
                                )
                            }

                            composable<MamoRoute.Calendar> {
                                CalendarScreen(
                                    state = state,
                                    openEditorSignal = eventEditorSignal,
                                    onSaveEvent = { viewModel.saveEvent(it) },
                                    onDeleteEvent = { viewModel.deleteEvent(it) }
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
                                    onDeleteAlarm = { viewModel.deleteAlarm(it) }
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
                                    onBanner = { viewModel.postBanner(it) }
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

                            composable<MamoRoute.Settings> {
                                SettingsScreen(
                                    state = state,
                                    onUpdateSettings = { viewModel.updateSettings(it) },
                                    onOpenSounds = { navController.navigate(MamoRoute.Sounds) },
                                    onOpenAlarms = { navController.navigate(MamoRoute.Alarms) },
                                    onOpenBackup = { navController.navigate(MamoRoute.Backup) },
                                    onOpenSecurity = { navController.navigate(MamoRoute.Security) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showReminderDialog) {
        QuickReminderDialog(
            onDismiss = { showReminderDialog = false },
            onSave = { title, minsFromNow ->
                val trigger = DateTimeUtils.currentEpochMillis() + minsFromNow * 60_000L
                viewModel.saveReminder(
                    ReminderEntity(
                        title = title,
                        message = title,
                        triggerAtUtc = trigger,
                        sourceType = ReminderSourceType.CUSTOM.name
                    )
                )
                showReminderDialog = false
            }
        )
    }
}

@Composable
private fun QuickReminderDialog(
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit
) {
    val strings = LocalStrings.current
    val mamo = LocalMamoColors.current
    var title by remember { mutableStateOf("") }
    var delayMins by remember { mutableIntStateOf(30) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addReminder, color = mamo.goldBright) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.alarmLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 60, 120).forEach { mins ->
                        FilterChip(
                            selected = delayMins == mins,
                            onClick = { delayMins = mins },
                            label = { Text("+${mins}${strings.minutesShort}") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            GoldPrimaryButton(
                text = strings.save,
                enabled = title.isNotBlank(),
                onClick = { onSave(title.trim(), delayMins) }
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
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
        else -> strings.appName
    }
}
