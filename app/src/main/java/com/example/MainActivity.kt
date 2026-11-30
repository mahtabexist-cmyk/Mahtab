package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.clip
import com.example.ai.configureAppCheck
import com.example.notifications.RevisionReminderScheduler
import com.example.ui.components.AppIntroTourDialog
import com.example.ui.components.LaunchSplashOverlay
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FocusWatchScreen
import com.example.ui.screens.MentorScreen
import com.example.ui.screens.MissionsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyLabScreen
import com.example.ui.screens.SubjectsScreen
import com.example.ui.state.StudyViewModel
import com.example.ui.state.UiEvent
import com.example.ui.theme.AcademyColors
import com.example.ui.theme.HscMissionTheme
import com.example.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.launch

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val SUBJECTS = "subjects"
    const val MISSIONS = "missions"
    const val STUDY_LAB = "study_lab"
    const val SETTINGS = "settings"
    const val MENTOR = "mentor"
    const val WATCH = "watch"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val navTabs = listOf(
    NavTabItem(
        route = AppRoutes.DASHBOARD,
        label = "Today",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    ),
    NavTabItem(
        route = AppRoutes.SUBJECTS,
        label = "Subjects",
        selectedIcon = Icons.Filled.Book,
        unselectedIcon = Icons.Outlined.Book
    ),
    NavTabItem(
        route = AppRoutes.MISSIONS,
        label = "Missions",
        selectedIcon = Icons.Filled.Flag,
        unselectedIcon = Icons.Outlined.Flag
    ),
    NavTabItem(
        route = AppRoutes.STUDY_LAB,
        label = "Study Lab",
        selectedIcon = Icons.Filled.Science,
        unselectedIcon = Icons.Outlined.Science
    ),
    NavTabItem(
        route = AppRoutes.SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure App Check with launch intent before any UI or ViewModel creation.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            HscMissionApp()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }
}

@Composable
fun HscMissionApp(
    viewModel: StudyViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppRoutes.DASHBOARD

    var selectedSubjectId by rememberSaveable { mutableStateOf<Long?>(null) }
    var openMissionCreateDialog by rememberSaveable { mutableStateOf(false) }
    var showLaunchSplash by rememberSaveable { mutableStateOf(true) }
    var showIntroTour by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.setRevisionReminder(true)
        } else {
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Notification permission denied — enable it in Android Settings for alerts.")
            }
        }
    }

    fun handleReminderToggle(enabled: Boolean) {
        if (!enabled) {
            viewModel.setRevisionReminder(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !RevisionReminderScheduler.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setRevisionReminder(true)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.attemptAutoGoogleSignIn(context)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short
                    )
                }
                is UiEvent.ShowUndoChapterToggle -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val statusWord = if (event.wasCompleted) "incomplete" else "completed"
                    val result = snackbarHostState.showSnackbar(
                        message = "Marked \"${event.chapterTitle}\" $statusWord",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoChapterToggle(event.chapterId, event.wasCompleted)
                    }
                }
            }
        }
    }

    fun navigateToTab(route: String) {
        if (route == AppRoutes.SUBJECTS && currentRoute == AppRoutes.SUBJECTS) {
            selectedSubjectId = null
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    HscMissionTheme(themeMode = uiState.themeMode) {
        val isDark = LocalIsDarkTheme.current
        if (showIntroTour) {
            AppIntroTourDialog(onDismiss = { showIntroTour = false })
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(AcademyColors.backdropBrush(isDark))
        ) {
            val showChrome = currentRoute != AppRoutes.MENTOR && currentRoute != AppRoutes.WATCH
            val useNavRail = showChrome && maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = if (showChrome) WindowInsets.safeDrawing else WindowInsets(0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (showChrome && !useNavRail) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 18.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier
                                    .widthIn(max = 420.dp)
                                    .fillMaxWidth(),
                                shape = RoundedCornerShape(34.dp),
                                color = AcademyColors.navBarContainer(isDark),
                                tonalElevation = 4.dp,
                                shadowElevation = 10.dp,
                                border = BorderStroke(1.dp, AcademyColors.glassBorderColor(isDark))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    navTabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        val pillColor = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                                        }
                                        val iconTint = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        Surface(
                                            onClick = { navigateToTab(tab.route) },
                                            shape = CircleShape,
                                            color = pillColor,
                                            border = if (selected) null else BorderStroke(
                                                1.dp,
                                                AcademyColors.glassBorderColor(isDark)
                                            ),
                                            modifier = Modifier
                                                .size(48.dp)
                                                .minimumInteractiveComponentSize()
                                                .testTag("nav_${tab.route}")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                    tint = iconTint,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }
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
                        .consumeWindowInsets(innerPadding)
                ) {
                    if (useNavRail) {
                        val isDark = LocalIsDarkTheme.current
                        NavigationRail(
                            containerColor = AcademyColors.navBarContainer(isDark)
                        ) {
                            navTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            color = AcademyColors.glassBorderColor(isDark)
                        )
                    }

                    if (uiState.isLoading) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    } else {
                        NavHost(
                            navController = navController,
                            startDestination = AppRoutes.DASHBOARD,
                            modifier = Modifier.weight(1f)
                        ) {
                            composable(AppRoutes.DASHBOARD) {
                                val studyVideosCount = remember(uiState.studyVideos) { uiState.studyVideos.size }
                                val unwatchedVideosCount = remember(uiState.studyVideos) {
                                    uiState.studyVideos.count { !it.isWatched }
                                }
                                DashboardScreen(
                                    dashboard = uiState.dashboard,
                                    routine = uiState.routine,
                                    onToggleChapter = { chapter, completed ->
                                        viewModel.toggleChapterCompletion(chapter, completed)
                                    },
                                    onSetExamDeadline = { epochDay ->
                                        viewModel.setExamDeadline(epochDay)
                                    },
                                    onOpenSubject = { subjectId ->
                                        selectedSubjectId = subjectId
                                        navigateToTab(AppRoutes.SUBJECTS)
                                    },
                                    onOpenMissions = {
                                        navigateToTab(AppRoutes.MISSIONS)
                                    },
                                    onCreateMissionClick = {
                                        openMissionCreateDialog = true
                                        navigateToTab(AppRoutes.MISSIONS)
                                    },
                                    onNavigateRoutineDay = { delta ->
                                        viewModel.navigateRoutineDay(delta)
                                    },
                                    onSelectRoutineDay = { dayIndex ->
                                        viewModel.selectRoutineDay(dayIndex)
                                    },
                                    onJumpToChapter = { chapterId ->
                                        viewModel.jumpToChapter(chapterId)
                                    },
                                    onJumpToDayNumber = { dayNumber ->
                                        viewModel.jumpToDayNumber(dayNumber)
                                    },
                                    onToggleRoutineDayComplete = { dayIndex ->
                                        viewModel.toggleRoutineDayComplete(dayIndex)
                                    },
                                    onToggleChecklistItem = { dayIndex, itemIndex ->
                                        viewModel.toggleRoutineChecklistItem(dayIndex, itemIndex)
                                    },
                                    onSaveDailyNote = { dayIndex, note ->
                                        viewModel.saveDailyNote(dayIndex, note)
                                    },
                                    onShiftRoutinePlusOne = {
                                        viewModel.shiftRoutinePlusOne()
                                    },
                                    onOpenTimerTab = {
                                        navigateToTab(AppRoutes.STUDY_LAB)
                                    },
                                    onOpenMentor = {
                                        navController.navigate(AppRoutes.MENTOR) {
                                            launchSingleTop = true
                                        }
                                    },
                                    studyVideosCount = studyVideosCount,
                                    unwatchedVideosCount = unwatchedVideosCount,
                                    onOpenWatch = {
                                        navController.navigate(AppRoutes.WATCH) {
                                            launchSingleTop = true
                                        }
                                    },
                                    studyReport = uiState.studyReport,
                                    dueRevisions = uiState.studyLab.dueRevisions,
                                    onOpenStudyLab = {
                                        navigateToTab(AppRoutes.STUDY_LAB)
                                    },
                                    onCompleteDueRevision = { revId ->
                                        viewModel.completeRevisionTask(revId)
                                    },
                                    onOpenIntroTour = { showIntroTour = true }
                                )
                            }

                            composable(AppRoutes.SUBJECTS) {
                                SubjectsScreen(
                                    subjectSummaries = uiState.dashboard.subjectSummaries,
                                    selectedSubjectId = selectedSubjectId,
                                    onSelectSubject = { selectedSubjectId = it },
                                    onAddSubject = { name, color, onDone ->
                                        viewModel.addSubject(name, color, onDone)
                                    },
                                    onUpdateSubject = { subject, name, color, onDone ->
                                        viewModel.updateSubject(subject, name, color, onDone)
                                    },
                                    onDeleteSubject = { subject ->
                                        viewModel.deleteSubject(subject)
                                    },
                                    onAddChapter = { subjectId, paperNum, title, onDone ->
                                        viewModel.addChapter(subjectId, paperNum, title, onDone)
                                    },
                                    onUpdateChapter = { chapter, newTitle, newPaper, onDone ->
                                        viewModel.updateChapter(chapter, newTitle, newPaper, onDone)
                                    },
                                    onDeleteChapter = { chapter ->
                                        viewModel.deleteChapter(chapter)
                                    },
                                    onToggleChapter = { chapter, completed ->
                                        viewModel.toggleChapterCompletion(chapter, completed)
                                    }
                                )
                            }

                            composable(AppRoutes.MISSIONS) {
                                MissionsScreen(
                                    missions = uiState.allMissions,
                                    subjectsWithChapters = uiState.subjectsWithChapters,
                                    routine = uiState.routine,
                                    openCreateDialogImmediately = openMissionCreateDialog,
                                    onConsumeCreateDialogFlag = { openMissionCreateDialog = false },
                                    onSaveMission = { missionId, title, start, end, target, daily, chIds, onDone ->
                                        viewModel.saveMission(
                                            missionId = missionId,
                                            title = title,
                                            startEpochDay = start,
                                            endEpochDay = end,
                                            targetChapterCount = target,
                                            dailyTargetCount = daily,
                                            chapterIds = chIds,
                                            onDone = onDone
                                        )
                                    },
                                    onDeleteMission = { mission ->
                                        viewModel.deleteMission(mission)
                                    },
                                    onToggleChapter = { chapter, completed ->
                                        viewModel.toggleChapterCompletion(chapter, completed)
                                    },
                                    onAddExtraMission = { dayIndex, title ->
                                        viewModel.addExtraMission(dayIndex, title)
                                    },
                                    onToggleExtraMission = { id, isDone ->
                                        viewModel.toggleExtraMission(id, isDone)
                                    },
                                    onDeleteExtraMission = { id ->
                                        viewModel.deleteExtraMission(id)
                                    }
                                )
                            }

                            composable(AppRoutes.STUDY_LAB) {
                                val timerState by viewModel.timerState.collectAsStateWithLifecycle()
                                StudyLabScreen(
                                    routine = uiState.routine,
                                    studyLab = uiState.studyLab,
                                    studyReport = uiState.studyReport,
                                    revisionScheduleMode = uiState.revisionScheduleMode,
                                    revisionReminderEnabled = uiState.revisionReminderEnabled,
                                    revisionReminderTime = uiState.revisionReminderTime,
                                    timerState = timerState,
                                    onSelectTimerPreset = { minutes -> viewModel.setTimerPreset(minutes) },
                                    onToggleTimer = { viewModel.toggleTimer() },
                                    onResetTimer = { viewModel.resetTimer() },
                                    onSetWeeklyTargetHours = { hours -> viewModel.setWeeklyTargetHours(hours) },
                                    onAddManualStudyMinutes = { mins -> viewModel.addManualStudyMinutes(mins) },
                                    onExportDailyReportCsv = { viewModel.exportDailyStudyReportCsv() },
                                    onSetRevisionScheduleMode = { mode -> viewModel.setRevisionScheduleMode(mode) },
                                    onToggleRevisionReminder = { enabled -> handleReminderToggle(enabled) },
                                    onSetRevisionReminderTime = { h, m ->
                                        viewModel.setRevisionReminder(enabled = true, hour = h, minute = m)
                                    },
                                    onTestRevisionNotification = { viewModel.sendTestRevisionNotification() },
                                    onAddRevisionForActiveDay = { viewModel.addRevisionPlanForActiveDay() },
                                    onCompleteRevision = { id -> viewModel.completeRevisionTask(id) },
                                    onDeleteRevision = { id -> viewModel.deleteRevisionTask(id) },
                                    onAddExamResult = { examName, subject, date, obtained, total, onDone ->
                                        viewModel.addExamResult(examName, subject, date, obtained, total, onDone)
                                    },
                                    onDeleteExamResult = { id -> viewModel.deleteExamResult(id) },
                                    onExportExamResultsCsv = { viewModel.exportExamResultsCsv() },
                                    onAddWeakTopic = { subject, topic, note, onDone ->
                                        viewModel.addWeakTopic(subject, topic, note, onDone)
                                    },
                                    onToggleWeakTopic = { id, resolved -> viewModel.toggleWeakTopic(id, resolved) },
                                    onDeleteWeakTopic = { id -> viewModel.deleteWeakTopic(id) },
                                    onShowMessage = { msg ->
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    },
                                    onOpenMentor = {
                                        navController.navigate(AppRoutes.MENTOR) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenWatch = {
                                        navController.navigate(AppRoutes.WATCH) {
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }

                            composable(AppRoutes.SETTINGS) {
                                val keyVerificationState by viewModel.geminiKeyVerification.collectAsStateWithLifecycle()
                                val cloudSyncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
                                SettingsScreen(
                                    themeMode = uiState.themeMode,
                                    examSettings = uiState.examSettings,
                                    onSetThemeMode = { viewModel.setThemeMode(it) },
                                    onSetExamDeadline = { epochDay, examTitle ->
                                        viewModel.setExamDeadline(epochDay, examTitle)
                                    },
                                    onSetRoutineStartDate = { epochDay ->
                                        viewModel.setRoutineStartDate(epochDay)
                                    },
                                    onUndoShiftDay = { viewModel.undoShiftDay() },
                                    onResetRoutineAndLab = { viewModel.resetRoutineAndLab() },
                                    onExportBackupJson = { viewModel.exportBackupJson() },
                                    onValidateBackupJson = { json -> viewModel.validateBackupJson(json) },
                                    onRestoreBackup = { payload, onDone ->
                                        viewModel.restoreFromPayload(payload, onDone)
                                    },
                                    onResetToDefaults = { viewModel.resetToDefaultSyllabus() },
                                    onShowMessage = { msg ->
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar(msg)
                                        }
                                    },
                                    userGeminiApiKey = uiState.userGeminiApiKey,
                                    keyVerificationState = keyVerificationState,
                                    onVerifyAndSaveGeminiApiKey = { key ->
                                        viewModel.verifyAndSaveGeminiApiKey(key)
                                    },
                                    cloudSyncState = cloudSyncState,
                                    onSignInWithGoogle = { viewModel.signInWithGoogle(context) },
                                    onSignOutFromGoogle = { viewModel.signOutFromGoogle(context) },
                                    onSyncWithCloudNow = {
                                        viewModel.syncWithCloudNow(forcePullMerge = true, showToast = true)
                                    },
                                    revisionScheduleMode = uiState.revisionScheduleMode,
                                    revisionReminderEnabled = uiState.revisionReminderEnabled,
                                    revisionReminderTime = uiState.revisionReminderTime,
                                    onSetRevisionScheduleMode = { mode -> viewModel.setRevisionScheduleMode(mode) },
                                    onToggleRevisionReminder = { enabled -> handleReminderToggle(enabled) },
                                    onSetRevisionReminderTime = { h, m ->
                                        viewModel.setRevisionReminder(enabled = true, hour = h, minute = m)
                                    },
                                    onTestRevisionNotification = { viewModel.sendTestRevisionNotification() },
                                    onOpenIntroTour = { showIntroTour = true }
                                )
                            }

                            composable(AppRoutes.MENTOR) {
                                val mentorMessages by viewModel.mentorMessages.collectAsStateWithLifecycle()
                                val mentorConversations by viewModel.mentorConversations.collectAsStateWithLifecycle()
                                val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
                                val mentorMemories by viewModel.mentorMemories.collectAsStateWithLifecycle()
                                val mentorUiState by viewModel.mentorUiState.collectAsStateWithLifecycle()
                                val keyVerificationState by viewModel.geminiKeyVerification.collectAsStateWithLifecycle()
                                MentorScreen(
                                    uiState = uiState,
                                    messages = mentorMessages,
                                    mentorUiState = mentorUiState,
                                    conversations = mentorConversations,
                                    activeConversation = activeConversation,
                                    memories = mentorMemories,
                                    keyVerificationState = keyVerificationState,
                                    onSendMessage = { prompt, bmp ->
                                        viewModel.sendMentorMessage(prompt, bmp)
                                    },
                                    onRequestRealityCheck = {
                                        viewModel.requestAutoRealityCheck()
                                    },
                                    onRetryLastMessage = {
                                        viewModel.retryLastMentorMessage()
                                    },
                                    onClearChat = {
                                        viewModel.clearMentorChat()
                                    },
                                    onNewChat = {
                                        viewModel.createNewMentorChat()
                                    },
                                    onSelectConversation = { convId ->
                                        viewModel.selectMentorConversation(convId)
                                    },
                                    onDeleteConversation = { convId ->
                                        viewModel.deleteMentorConversation(convId)
                                    },
                                    onAddManualMemory = { category, content ->
                                        viewModel.addManualMentorMemory(category, content)
                                    },
                                    onDeleteMemory = { memId ->
                                        viewModel.deleteMentorMemory(memId)
                                    },
                                    onDismissError = {
                                        viewModel.dismissMentorError()
                                    },
                                    onVerifyAndSaveGeminiApiKey = { key, onDone ->
                                        viewModel.verifyAndSaveGeminiApiKey(key, onDone)
                                    },
                                    onResetKeyVerification = {
                                        viewModel.resetGeminiKeyVerification()
                                    },
                                    onBack = {
                                        if (navController.currentBackStackEntry?.destination?.route == AppRoutes.MENTOR) {
                                            navController.popBackStack()
                                        }
                                    }
                                )
                            }

                            composable(AppRoutes.WATCH) {
                                val refreshingCourseId by viewModel.refreshingCourseId.collectAsStateWithLifecycle()
                                val watchPlaybackPositions by viewModel.watchPlaybackPositions.collectAsStateWithLifecycle()
                                FocusWatchScreen(
                                    videos = uiState.studyVideos,
                                    episodesByCourse = uiState.playlistEpisodesByCourse,
                                    refreshingCourseId = refreshingCourseId,
                                    soundBoostPercent = uiState.soundBoostPercent,
                                    onSetSoundBoostPercent = { pct -> viewModel.setSoundBoostPercent(pct) },
                                    onRefreshEpisodes = { courseId -> viewModel.refreshPlaylistEpisodes(courseId) },
                                    onToggleEpisodeWatched = { epId, watched ->
                                        viewModel.togglePlaylistEpisodeWatched(epId, watched)
                                    },
                                    onMarkEpisodePlayed = { courseId, vidId ->
                                        viewModel.markPlaylistEpisodePlayed(courseId, vidId)
                                    },
                                    onAddOnlineStudySeconds = { secs -> viewModel.addOnlineStudySeconds(secs) },
                                    onAddVideo = { title, url, subject, onDone ->
                                        viewModel.addStudyVideo(title, url, subject, onDone)
                                    },
                                    onToggleWatched = { id, watched ->
                                        viewModel.toggleStudyVideoWatched(id, watched)
                                    },
                                    onDeleteVideo = { id ->
                                        viewModel.deleteStudyVideo(id)
                                    },
                                    onBack = {
                                        if (navController.currentBackStackEntry?.destination?.route == AppRoutes.WATCH) {
                                            navController.popBackStack()
                                        }
                                    },
                                    initialCourseId = uiState.lastWatchCourseId,
                                    playbackPositions = watchPlaybackPositions,
                                    onActiveCourseChanged = { courseId ->
                                        viewModel.setActiveWatchCourseId(courseId)
                                    },
                                    onSavePlaybackPosition = { videoId, sec ->
                                        viewModel.saveVideoPlaybackPosition(videoId, sec, forceFlush = false)
                                    },
                                    onFlushPlaybackPosition = { videoId, sec ->
                                        viewModel.saveVideoPlaybackPosition(videoId, sec, forceFlush = true)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            LaunchSplashOverlay(
                visible = showLaunchSplash,
                onFinished = { showLaunchSplash = false }
            )
        }
    }
}
