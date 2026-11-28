package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.core.graphics.toColorInt
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.data.local.PlaylistEpisodeEntity
import com.example.data.local.StudyVideoEntity
import com.example.data.local.WatchPlaybackMode
import com.example.domain.DateUtils
import com.example.domain.YouTubeUrlParser
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.watch.CustomTabsPlaybackHelper
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private val WATCH_SUBJECTS = listOf(
    "Physics",
    "Chemistry",
    "Math",
    "Biology",
    "Bangla",
    "English",
    "ICT",
    "Other"
)

private val WATCH_FILTERS = listOf("All", "Playlists") + WATCH_SUBJECTS
private val SPEED_STEPS = listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

private class HscPlayerJsBridge(
    private val onReady: () -> Unit,
    private val onState: (Int) -> Unit,
    private val onError: (Int) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onPlayerReady() {
        mainHandler.post { onReady() }
    }

    @JavascriptInterface
    fun onPlayerState(state: Int) {
        mainHandler.post { onState(state) }
    }

    @JavascriptInterface
    fun onPlayerError(code: Int) {
        mainHandler.post { onError(code) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusWatchScreen(
    videos: List<StudyVideoEntity>,
    episodesByCourse: Map<Long, List<PlaylistEpisodeEntity>>,
    refreshingCourseId: Long?,
    globalMode: WatchPlaybackMode,
    soundBoostPercent: Int,
    onSetGlobalMode: (WatchPlaybackMode) -> Unit,
    onSetSoundBoostPercent: (Int) -> Unit,
    onRefreshEpisodes: (courseId: Long) -> Unit,
    onToggleEpisodeWatched: (episodeId: Long, watched: Boolean) -> Unit,
    onMarkEpisodePlayed: (courseId: Long, videoId: String) -> Unit,
    onAddOnlineStudySeconds: (Long) -> Unit,
    onAddVideo: (
        title: String,
        url: String,
        subjectLabel: String,
        preferInAppEmbed: Boolean?,
        onDone: (String?) -> Unit
    ) -> Unit,
    onToggleWatched: (id: Long, watched: Boolean) -> Unit,
    onSetVideoMode: (id: Long, preferInAppEmbed: Boolean?) -> Unit,
    onDeleteVideo: (id: Long) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val activity = context as? Activity
    val toolbarColorArgb = MaterialTheme.colorScheme.surface.toArgb()

    var selectedFilter by rememberSaveable { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDeleteVideo by remember { mutableStateOf<StudyVideoEntity?>(null) }

    // Course Detail selection (Udemy / ACS style)
    var selectedCourseId by rememberSaveable { mutableStateOf<Long?>(null) }
    var activeEpisodeVideoId by rememberSaveable { mutableStateOf<String?>(null) }
    var isLandscapeFullscreen by rememberSaveable { mutableStateOf(false) }
    var forceCustomTabView by rememberSaveable { mutableStateOf(false) }

    val selectedCourse = remember(videos, selectedCourseId) {
        selectedCourseId?.let { id -> videos.firstOrNull { it.id == id } }
    }
    val selectedCourseEpisodes = remember(episodesByCourse, selectedCourse?.id) {
        selectedCourse?.let { episodesByCourse[it.id].orEmpty() }.orEmpty()
    }

    var fullscreenCustomView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    // Track Custom Tabs study duration when returning from default browser sheet
    var customTabStartedAtMs by remember { mutableLongStateOf(0L) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (customTabStartedAtMs > 0L) {
            val elapsedSec = ((System.currentTimeMillis() - customTabStartedAtMs) / 1000L)
            customTabStartedAtMs = 0L
            if (elapsedSec in 3L..7200L) {
                onAddOnlineStudySeconds(elapsedSec)
            }
        }
    }

    // Safe AudioManager Media Boost (100%..200%) without AudioEffect(session=0) AudioFlinger errors
    val audioManager = remember(context) {
        runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    }
    var baselineMusicVolume by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(soundBoostPercent, audioManager) {
        val am = audioManager ?: return@LaunchedEffect
        runCatching {
            if (am.isVolumeFixed) return@runCatching
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (maxVol <= 0) return@runCatching
            if (soundBoostPercent > 100) {
                if (baselineMusicVolume == null) {
                    baselineMusicVolume = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                }
                val base = baselineMusicVolume ?: am.getStreamVolume(AudioManager.STREAM_MUSIC)
                val boostFraction = (soundBoostPercent - 100).coerceIn(0, 100) / 100f
                val targetVol = (base + ((maxVol - base) * boostFraction).roundToInt()).coerceIn(base, maxVol)
                if (am.getStreamVolume(AudioManager.STREAM_MUSIC) != targetVol) {
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                }
            } else {
                val savedBase = baselineMusicVolume
                if (savedBase != null) {
                    baselineMusicVolume = null
                    if (am.getStreamVolume(AudioManager.STREAM_MUSIC) > savedBase) {
                        am.setStreamVolume(AudioManager.STREAM_MUSIC, savedBase.coerceIn(0, maxVol), 0)
                    }
                }
            }
        }
    }

    // Orientation + immersive bar sync
    LaunchedEffect(isLandscapeFullscreen, selectedCourse != null) {
        if (activity != null) {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, hostView)
            if (selectedCourse != null && isLandscapeFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Always restore orientation & system bars when leaving Focus Watch
    DisposableEffect(Unit) {
        onDispose {
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(activity.window, hostView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Auto-extract playlist episodes when entering a playlist course with empty curriculum
    LaunchedEffect(selectedCourse?.id) {
        val course = selectedCourse ?: return@LaunchedEffect
        val eps = episodesByCourse[course.id].orEmpty()
        if (course.isPlaylist && eps.isEmpty()) {
            onRefreshEpisodes(course.id)
        }
        if (activeEpisodeVideoId.isNullOrBlank()) {
            activeEpisodeVideoId = course.lastWatchedVideoId
                ?: eps.firstOrNull()?.videoId
                ?: course.videoId
        }
    }

    BackHandler {
        when {
            fullscreenCustomView != null -> {
                runCatching { fullscreenCallback?.onCustomViewHidden() }
                fullscreenCustomView = null
                fullscreenCallback = null
            }
            isLandscapeFullscreen -> {
                isLandscapeFullscreen = false
            }
            selectedCourse != null -> {
                selectedCourseId = null
                activeEpisodeVideoId = null
                forceCustomTabView = false
            }
            else -> onBack()
        }
    }

    if (showAddDialog) {
        AddStudyVideoDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, url, subject, preferInApp, onDone ->
                onAddVideo(title, url, subject, preferInApp, onDone)
            }
        )
    }

    pendingDeleteVideo?.let { target ->
        ConfirmActionDialog(
            title = "Remove Saved Class?",
            message = "Delete \"${target.title}\" from Focus Watch?",
            confirmLabel = "Delete",
            isDestructive = true,
            onConfirm = {
                if (selectedCourseId == target.id) {
                    selectedCourseId = null
                    activeEpisodeVideoId = null
                    isLandscapeFullscreen = false
                }
                onDeleteVideo(target.id)
                pendingDeleteVideo = null
            },
            onDismiss = { pendingDeleteVideo = null }
        )
    }

    if (fullscreenCustomView != null) {
        Dialog(
            onDismissRequest = {
                runCatching { fullscreenCallback?.onCustomViewHidden() }
                fullscreenCustomView = null
                fullscreenCallback = null
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            val view = fullscreenCustomView
                            if (view != null) {
                                (view.parent as? ViewGroup)?.removeView(view)
                                addView(
                                    view,
                                    ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    val filteredVideos = remember(videos, selectedFilter) {
        when (selectedFilter) {
            "All" -> videos
            "Playlists" -> videos.filter { it.isPlaylist }
            else -> videos.filter { it.subjectLabel.equals(selectedFilter, ignoreCase = true) }
        }
    }

    fun openCourseDetail(video: StudyVideoEntity, preferBrowser: Boolean = false) {
        val eps = episodesByCourse[video.id].orEmpty()
        val initialEp = video.lastWatchedVideoId
            ?: eps.firstOrNull { !it.isWatched }?.videoId
            ?: eps.firstOrNull()?.videoId
            ?: video.videoId
        activeEpisodeVideoId = initialEp
        forceCustomTabView = preferBrowser
        selectedCourseId = video.id
    }

    fun launchInDefaultBrowser(video: StudyVideoEntity, episodeVideoId: String?) {
        val parsed = YouTubeUrlParser.parse(video.originalUrl)
        if (parsed == null) {
            onShowMessage("Invalid YouTube URL for \"${video.title}\".")
            return
        }
        val targetUrl = parsed.buildCleanWatchUrl(episodeVideoId = episodeVideoId)
        customTabStartedAtMs = System.currentTimeMillis()
        val res = CustomTabsPlaybackHelper.launchInCustomTab(
            context = context,
            url = targetUrl,
            toolbarColorArgb = toolbarColorArgb,
            preferAnchoredSheet = true
        )
        res.onFailure { err ->
            customTabStartedAtMs = 0L
            onShowMessage(err.message ?: "Could not open browser tab.")
        }
    }

    if (selectedCourse != null) {
        CoursePlayerAndCurriculumView(
            course = selectedCourse,
            episodes = selectedCourseEpisodes,
            isRefreshing = refreshingCourseId == selectedCourse.id,
            activeEpisodeVideoId = activeEpisodeVideoId,
            globalMode = globalMode,
            forceCustomTabView = forceCustomTabView,
            soundBoostPercent = soundBoostPercent,
            isLandscapeFullscreen = isLandscapeFullscreen,
            onToggleLandscape = { isLandscapeFullscreen = !isLandscapeFullscreen },
            onSetForceCustomTab = { forceCustomTabView = it },
            onSetSoundBoostPercent = onSetSoundBoostPercent,
            onSelectEpisode = { ep ->
                activeEpisodeVideoId = ep.videoId
                onMarkEpisodePlayed(selectedCourse.id, ep.videoId)
            },
            onToggleEpisodeWatched = onToggleEpisodeWatched,
            onRefreshEpisodes = { onRefreshEpisodes(selectedCourse.id) },
            onAddOnlineStudySeconds = onAddOnlineStudySeconds,
            onLaunchDefaultBrowser = { epId ->
                launchInDefaultBrowser(selectedCourse, epId)
            },
            onEnterWebFullscreen = { view, cb ->
                fullscreenCustomView = view
                fullscreenCallback = cb
            },
            onExitWebFullscreen = {
                fullscreenCustomView = null
                fullscreenCallback = null
            },
            onBackToLibrary = {
                if (isLandscapeFullscreen) {
                    isLandscapeFullscreen = false
                } else {
                    selectedCourseId = null
                    activeEpisodeVideoId = null
                    forceCustomTabView = false
                }
            },
            modifier = modifier
        )
        return
    }

    // View A: Udemy / ACS Style Course Library
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("focus_watch_screen"),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("watch_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Focus Watch",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Udemy-style YouTube classes & playlists",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    FilledTonalIconButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("watch_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Add class or playlist"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .testTag("watch_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    PlaybackModeCard(
                        globalMode = globalMode,
                        totalSaved = videos.size,
                        unwatchedCount = videos.count { !it.isWatched },
                        onSelectMode = onSetGlobalMode
                    )
                }

                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(WATCH_FILTERS) { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter) },
                                modifier = Modifier.testTag("watch_filter_$filter")
                            )
                        }
                    }
                }

                if (filteredVideos.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.PlayCircle,
                            title = if (videos.isEmpty()) "কোনো ক্লাস বা প্লেলিস্ট সেভ করা নেই" else "এই ফিল্টারে কোনো ক্লাস নেই",
                            subtitle = if (videos.isEmpty()) {
                                "তোমার নির্বাচিত YouTube ক্লাস বা সম্পূর্ণ playlist লিংক যোগ করো। সব লেকচার সিরিয়াল অনুযায়ী প্লে হবে।"
                            } else {
                                "\"All\" ফিল্টার চাপো অথবা এই বিষয়ের নতুন ক্লাস যোগ করো।"
                            },
                            actionLabel = if (videos.isEmpty()) "Add Class / Playlist" else null,
                            onAction = if (videos.isEmpty()) ({ showAddDialog = true }) else null,
                            modifier = Modifier.testTag("watch_empty_card")
                        )
                    }
                } else {
                    items(
                        items = filteredVideos,
                        key = { "watch_video_${it.id}" }
                    ) { video ->
                        val eps = episodesByCourse[video.id].orEmpty()
                        StudyVideoCard(
                            video = video,
                            episodes = eps,
                            globalMode = globalMode,
                            onOpenCourse = { openCourseDetail(video, preferBrowser = false) },
                            onLaunchBrowser = {
                                val targetEp = video.lastWatchedVideoId ?: eps.firstOrNull()?.videoId
                                launchInDefaultBrowser(video, targetEp)
                            },
                            onCycleItemMode = {
                                val currentlyInApp =
                                    video.preferInAppEmbed ?: (globalMode == WatchPlaybackMode.IN_APP_EMBED)
                                onSetVideoMode(video.id, !currentlyInApp)
                            },
                            onToggleWatched = { onToggleWatched(video.id, !video.isWatched) },
                            onDelete = { pendingDeleteVideo = video }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CoursePlayerAndCurriculumView(
    course: StudyVideoEntity,
    episodes: List<PlaylistEpisodeEntity>,
    isRefreshing: Boolean,
    activeEpisodeVideoId: String?,
    globalMode: WatchPlaybackMode,
    forceCustomTabView: Boolean,
    soundBoostPercent: Int,
    isLandscapeFullscreen: Boolean,
    onToggleLandscape: () -> Unit,
    onSetForceCustomTab: (Boolean) -> Unit,
    onSetSoundBoostPercent: (Int) -> Unit,
    onSelectEpisode: (PlaylistEpisodeEntity) -> Unit,
    onToggleEpisodeWatched: (Long, Boolean) -> Unit,
    onRefreshEpisodes: () -> Unit,
    onAddOnlineStudySeconds: (Long) -> Unit,
    onLaunchDefaultBrowser: (String?) -> Unit,
    onEnterWebFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitWebFullscreen: () -> Unit,
    onBackToLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val parsed = remember(course.originalUrl) { YouTubeUrlParser.parse(course.originalUrl) }
    val activeIndex = remember(episodes, activeEpisodeVideoId) {
        val idx = episodes.indexOfFirst { it.videoId == activeEpisodeVideoId }
        if (idx >= 0) idx else 0
    }
    val activeEpisode = episodes.getOrNull(activeIndex)
    val effectiveVideoId = activeEpisodeVideoId ?: activeEpisode?.videoId ?: course.videoId

    val useInAppPlayer = remember(course.preferInAppEmbed, globalMode, forceCustomTabView) {
        !forceCustomTabView && (course.preferInAppEmbed ?: (globalMode == WatchPlaybackMode.IN_APP_EMBED))
    }

    // Sticky per-course Direct Watch mode (m.youtube.com/watch?v=...) automatically kicks in
    // whenever a channel restricts embedding (Error 101/150/152/153) or embed stalls, so all
    // episodes of restricted playlists (e.g., Udvash-Unmesh) play smoothly inside the app.
    var useDirectWatchMode by rememberSaveable(course.id) { mutableStateOf(false) }

    var isVideoPlaying by remember(course.id, effectiveVideoId, useInAppPlayer, useDirectWatchMode) {
        mutableStateOf(false)
    }
    var isPlayerLoading by remember(course.id, effectiveVideoId, useInAppPlayer, useDirectWatchMode) {
        mutableStateOf(true)
    }
    var hasPlayerReportedReady by remember(course.id, effectiveVideoId, useInAppPlayer, useDirectWatchMode) {
        mutableStateOf(false)
    }
    var webInitError by remember(course.id, effectiveVideoId, useInAppPlayer, useDirectWatchMode) {
        mutableStateOf<String?>(null)
    }
    var speedIndex by rememberSaveable { mutableIntStateOf(0) }
    val playbackSpeed = SPEED_STEPS[speedIndex]
    var showSoundBoostPanel by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val latestEffectiveVideoId by rememberUpdatedState(effectiveVideoId)
    val latestPlaybackSpeed by rememberUpdatedState(playbackSpeed)
    val latestDirectWatchMode by rememberUpdatedState(useDirectWatchMode)
    val latestParsed by rememberUpdatedState(parsed)
    val latestActiveEpisode by rememberUpdatedState(activeEpisode)
    val latestOnAddOnlineStudySeconds by rememberUpdatedState(onAddOnlineStudySeconds)
    val latestOnToggleEpisodeWatched by rememberUpdatedState(onToggleEpisodeWatched)
    val latestOnLaunchDefaultBrowser by rememberUpdatedState(onLaunchDefaultBrowser)

    // Auto-switch from IFrame Embed to Direct Watch if embed stalls (>5.5s) without firing onReady
    LaunchedEffect(course.id, effectiveVideoId, useInAppPlayer, useDirectWatchMode, webInitError) {
        if (useInAppPlayer && !useDirectWatchMode && webInitError == null && parsed != null) {
            delay(5500L)
            if (!hasPlayerReportedReady) {
                useDirectWatchMode = true
            }
        }
    }

    LaunchedEffect(soundBoostPercent, isPlayerLoading) {
        if (soundBoostPercent > 100 && !isPlayerLoading) {
            webViewRef?.evaluateJavascript("window.hscEnsureMaxVolume && window.hscEnsureMaxVolume();", null)
        }
    }

    // Pause / resume WebView safely with lifecycle so audio never leaks in background
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        isVideoPlaying = false
        runCatching { webViewRef?.onPause() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        runCatching { webViewRef?.onResume() }
    }

    // Accumulate active online class watch seconds smoothly (every 15s + remainder on exit)
    var accumulatedWatchSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isVideoPlaying) {
        while (isVideoPlaying) {
            delay(1000L)
            accumulatedWatchSec += 1L
            if (accumulatedWatchSec >= 15L) {
                val flush = accumulatedWatchSec
                accumulatedWatchSec = 0L
                latestOnAddOnlineStudySeconds(flush)
            }
        }
    }

    DisposableEffect(course.id) {
        onDispose {
            if (accumulatedWatchSec > 0L) {
                latestOnAddOnlineStudySeconds(accumulatedWatchSec)
                accumulatedWatchSec = 0L
            }
        }
    }

    val theaterHtml = remember(course.id, effectiveVideoId, parsed?.playlistId) {
        parsed?.buildTheaterPlayerHtml(
            episodeVideoId = effectiveVideoId,
            initialSpeed = playbackSpeed
        ).orEmpty()
    }
    val directWatchUrl = remember(course.id, effectiveVideoId, parsed?.playlistId) {
        parsed?.buildCleanWatchUrl(episodeVideoId = effectiveVideoId).orEmpty()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("focus_watch_screen"),
        topBar = {
            if (!isLandscapeFullscreen) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(
                            onClick = onBackToLibrary,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("watch_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to courses")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = course.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeEpisode?.title?.let { "Lecture ${activeEpisode.episodeIndex}: $it" }
                                    ?: course.subjectLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = { onLaunchDefaultBrowser(effectiveVideoId) },
                            modifier = Modifier.testTag("watch_player_open_browser")
                        ) {
                            Icon(
                                Icons.Outlined.OpenInBrowser,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.size(4.dp))
                            Text("Browser", maxLines = 1)
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // PINNED NON-SCROLLING TOP CINEMA PLAYER (never inside LazyColumn or AnimatedVisibility!)
            Box(
                modifier = if (isLandscapeFullscreen) {
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0B0E14))
                        .testTag("watch_inline_player")
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(Color(0xFF0B0E14))
                        .testTag("watch_inline_player")
                }
            ) {
                val canLoadInApp = useInAppPlayer &&
                    parsed != null &&
                    webInitError == null &&
                    (if (useDirectWatchMode) directWatchUrl.isNotEmpty() else theaterHtml.isNotEmpty())

                if (!canLoadInApp) {
                    // Default Browser mode or true WebView / network failure fallback
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = webInitError ?: (activeEpisode?.title ?: course.title),
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (webInitError != null) {
                                "Internet চেক করে Retry দাও অথবা Default Browser শিটে চালাও।"
                            } else {
                                "Default Browser Mode active — watch distraction-free and auto-log study time."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB8C1D1),
                            maxLines = 2
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onLaunchDefaultBrowser(effectiveVideoId) },
                                modifier = Modifier.testTag("watch_browser_cinema_play")
                            ) {
                                Icon(Icons.Outlined.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Play in Default Browser")
                            }
                            OutlinedButton(
                                onClick = {
                                    webInitError = null
                                    onSetForceCustomTab(false)
                                }
                            ) {
                                Text(
                                    if (webInitError != null) "Retry In-App" else "App Player",
                                    color = Color.White
                                )
                            }
                        }
                    }
                } else {
                    val targetKey = "${course.id}_${effectiveVideoId.orEmpty()}_direct_$useDirectWatchMode"

                    // Destroy WebView ONLY when exiting the in-app player (never on episode changes!)
                    DisposableEffect(Unit) {
                        onDispose {
                            webViewRef?.apply {
                                runCatching {
                                    stopLoading()
                                    loadUrl("about:blank")
                                    onPause()
                                    (parent as? ViewGroup)?.removeView(this)
                                    destroy()
                                }
                            }
                            webViewRef = null
                        }
                    }

                    AndroidView(
                        factory = { ctx ->
                            try {
                                WebView(ctx).apply {
                                    val wv = this
                                    setBackgroundColor("#0B0E14".toColorInt())
                                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                                    runCatching {
                                        CookieManager.getInstance().apply {
                                            setAcceptCookie(true)
                                            setAcceptThirdPartyCookies(wv, true)
                                            setCookie("https://m.youtube.com", "CONSENT=YES+cb; Path=/")
                                            setCookie("https://www.youtube.com", "CONSENT=YES+cb; Path=/")
                                            setCookie("https://m.youtube.com", "PREF=f6=40000000&hl=en; Path=/")
                                        }
                                    }
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        allowContentAccess = true
                                        mediaPlaybackRequiresUserGesture = false
                                        loadWithOverviewMode = true
                                        useWideViewPort = true
                                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                        userAgentString = userAgentString.replace("; wv", "")
                                    }
                                    addJavascriptInterface(
                                        HscPlayerJsBridge(
                                            onReady = {
                                                hasPlayerReportedReady = true
                                                isPlayerLoading = false
                                            },
                                            onState = { state ->
                                                // YT.PlayerState.PLAYING == 1, ENDED == 0
                                                isVideoPlaying = (state == 1)
                                                if (state == 0) {
                                                    val ep = latestActiveEpisode
                                                    if (ep != null && !ep.isWatched) {
                                                        latestOnToggleEpisodeWatched(ep.id, true)
                                                    }
                                                }
                                            },
                                            onError = { code ->
                                                isVideoPlaying = false
                                                if (!latestDirectWatchMode &&
                                                    (code == 100 || code == 101 || code == 150 || code == 152 || code == 153)
                                                ) {
                                                    // Channel blocks embedding -> auto-bypass using Direct Watch inside WebView!
                                                    isPlayerLoading = true
                                                    useDirectWatchMode = true
                                                } else {
                                                    isPlayerLoading = false
                                                }
                                            }
                                        ),
                                        "HscPlayerBridge"
                                    )
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            if (latestDirectWatchMode && newProgress >= 65) {
                                                val script = latestParsed?.buildDirectWatchFocusScript(latestPlaybackSpeed)
                                                if (!script.isNullOrBlank()) {
                                                    view?.evaluateJavascript(script, null)
                                                }
                                            }
                                            if (newProgress >= 90) {
                                                isPlayerLoading = false
                                            }
                                        }

                                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                            if (view != null && callback != null) {
                                                onEnterWebFullscreen(view, callback)
                                            }
                                        }

                                        override fun onHideCustomView() {
                                            onExitWebFullscreen()
                                        }
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageCommitVisible(view: WebView?, url: String?) {
                                            super.onPageCommitVisible(view, url)
                                            if (latestDirectWatchMode || url?.contains("m.youtube.com/watch") == true) {
                                                val script = latestParsed?.buildDirectWatchFocusScript(latestPlaybackSpeed)
                                                if (!script.isNullOrBlank()) {
                                                    view?.evaluateJavascript(script, null)
                                                }
                                            }
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            super.onPageFinished(view, url)
                                            if (latestDirectWatchMode || url?.contains("m.youtube.com/watch") == true) {
                                                val script = latestParsed?.buildDirectWatchFocusScript(latestPlaybackSpeed)
                                                if (!script.isNullOrBlank()) {
                                                    view?.evaluateJavascript(script, null)
                                                }
                                                hasPlayerReportedReady = true
                                            }
                                            isPlayerLoading = false
                                        }

                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            error: WebResourceError?
                                        ) {
                                            super.onReceivedError(view, request, error)
                                            if (request?.isForMainFrame == true) {
                                                isPlayerLoading = false
                                                isVideoPlaying = false
                                                webInitError = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                                    ?: "Network error loading video."
                                            }
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val reqUri = request?.url ?: return false
                                            val urlStr = reqUri.toString()
                                            val host = reqUri.host?.lowercase().orEmpty()
                                            val path = reqUri.path?.lowercase().orEmpty()

                                            if (urlStr.startsWith("https://www.youtube.com/embed") ||
                                                urlStr.startsWith("https://www.youtube-nocookie.com/embed")
                                            ) {
                                                return false
                                            }

                                            val isYouTubeHost = host == "m.youtube.com" ||
                                                host == "www.youtube.com" ||
                                                host == "youtube.com" ||
                                                host == "youtu.be"

                                            if (isYouTubeHost) {
                                                // If user tapped "Watch on YouTube" inside Embed, switch seamlessly to Direct Watch!
                                                if (path.startsWith("/watch")) {
                                                    if (!latestDirectWatchMode) {
                                                        useDirectWatchMode = true
                                                        return true
                                                    }
                                                    return false
                                                }
                                                // Block Shorts/Home/Feed distractions inside Focus Watch
                                                return true
                                            }

                                            if (urlStr.startsWith("http://") || urlStr.startsWith("https://")) {
                                                latestOnLaunchDefaultBrowser(latestEffectiveVideoId)
                                            }
                                            return true
                                        }
                                    }
                                    tag = targetKey
                                    if (useDirectWatchMode) {
                                        loadUrl(directWatchUrl)
                                    } else {
                                        loadDataWithBaseURL(
                                            "https://hscmission.app",
                                            theaterHtml,
                                            "text/html",
                                            "UTF-8",
                                            "https://hscmission.app"
                                        )
                                    }
                                    webViewRef = this
                                }
                            } catch (e: Exception) {
                                webInitError = e.localizedMessage ?: "In-app WebView could not initialize."
                                FrameLayout(ctx)
                            }
                        },
                        update = { view ->
                            val wv = view as? WebView ?: return@AndroidView
                            if (wv.tag != targetKey) {
                                wv.tag = targetKey
                                isPlayerLoading = true
                                hasPlayerReportedReady = false
                                webInitError = null
                                if (useDirectWatchMode) {
                                    wv.loadUrl(directWatchUrl)
                                } else {
                                    wv.loadDataWithBaseURL(
                                        "https://hscmission.app",
                                        theaterHtml,
                                        "text/html",
                                        "UTF-8",
                                        "https://hscmission.app"
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    if (isPlayerLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Floating Rotate Exit button when in Landscape Fullscreen
                if (isLandscapeFullscreen) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        ) {
                            IconButton(
                                onClick = { showSoundBoostPanel = !showSoundBoostPanel },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Sound Boost",
                                    tint = Color.White
                                )
                            }
                            IconButton(
                                onClick = onToggleLandscape,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_rotate_button")
                            ) {
                                Icon(
                                    Icons.Filled.FullscreenExit,
                                    contentDescription = "Exit landscape",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }
            }

            if (!isLandscapeFullscreen) {
                // Udemy-Style Player Control Strip
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        // Row 1: Primary Playback Transport Controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                enabled = activeIndex > 0,
                                onClick = {
                                    episodes.getOrNull(activeIndex - 1)?.let(onSelectEpisode)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous lecture")
                            }
                            IconButton(
                                enabled = useInAppPlayer && webViewRef != null,
                                onClick = {
                                    webViewRef?.evaluateJavascript("window.hscSeekDelta(-10);", null)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10s")
                            }
                            FilledTonalIconButton(
                                enabled = useInAppPlayer && webViewRef != null,
                                onClick = {
                                    if (isVideoPlaying) {
                                        webViewRef?.evaluateJavascript("window.hscPause();", null)
                                        isVideoPlaying = false
                                    } else {
                                        webViewRef?.evaluateJavascript("window.hscPlay();", null)
                                        isVideoPlaying = true
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (isVideoPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isVideoPlaying) "Pause" else "Play"
                                )
                            }
                            IconButton(
                                enabled = useInAppPlayer && webViewRef != null,
                                onClick = {
                                    webViewRef?.evaluateJavascript("window.hscSeekDelta(10);", null)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Forward10, contentDescription = "Forward 10s")
                            }
                            IconButton(
                                enabled = activeIndex in 0 until episodes.lastIndex,
                                onClick = {
                                    episodes.getOrNull(activeIndex + 1)?.let(onSelectEpisode)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.SkipNext, contentDescription = "Next lecture")
                            }
                        }

                        // Row 2: Speed, Sound Boost (100-200%), and Rotate Fullscreen
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    speedIndex = (speedIndex + 1) % SPEED_STEPS.size
                                    val nextRate = SPEED_STEPS[speedIndex]
                                    webViewRef?.evaluateJavascript("window.hscSetSpeed($nextRate);", null)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_speed_button")
                            ) {
                                Icon(Icons.Outlined.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("${playbackSpeed}x", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }

                            TextButton(
                                onClick = { showSoundBoostPanel = !showSoundBoostPanel },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_sound_boost_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Sound Boost $soundBoostPercent%",
                                    tint = if (soundBoostPercent > 100) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(4.dp))
                                Text(
                                    text = "$soundBoostPercent%",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }

                            TextButton(
                                onClick = onToggleLandscape,
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_rotate_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Fullscreen,
                                    contentDescription = "Rotate landscape fullscreen",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.size(4.dp))
                                Text("Rotate", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }

                        // Expandable 100-200% Sound Boost Slider Panel
                        if (showSoundBoostPanel || soundBoostPercent > 100) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Sound Boost",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Slider(
                                    value = soundBoostPercent.toFloat(),
                                    onValueChange = { onSetSoundBoostPercent(it.roundToInt()) },
                                    valueRange = 100f..200f,
                                    steps = 19,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("watch_sound_boost_slider")
                                )
                                Surface(
                                    color = if (soundBoostPercent > 100) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "$soundBoostPercent%",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Udemy / Udvash / ACS Curriculum LazyColumn below player
                val watchedCount = remember(episodes) { episodes.count { it.isWatched } }
                val totalEpisodes = episodes.size
                val completionFraction = if (totalEpisodes == 0) 0f else watchedCount.toFloat() / totalEpisodes.toFloat()
                val nextContinueEpisode = remember(episodes, activeEpisode) {
                    episodes.firstOrNull { !it.isWatched } ?: activeEpisode ?: episodes.firstOrNull()
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("watch_curriculum_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Course Progress Header
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Course Curriculum",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (totalEpisodes > 0) {
                                                "${DateUtils.toBnNum(watchedCount)}/${DateUtils.toBnNum(totalEpisodes)} Lectures সম্পন্ন"
                                            } else {
                                                "Playlist lectures লোড হচ্ছে..."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = onRefreshEpisodes,
                                        enabled = !isRefreshing,
                                        modifier = Modifier.testTag("watch_refresh_playlist_button")
                                    ) {
                                        if (isRefreshing) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(Modifier.size(4.dp))
                                        Text("Refresh")
                                    }
                                }

                                if (totalEpisodes > 0) {
                                    LinearProgressIndicator(
                                        progress = { completionFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (nextContinueEpisode != null) {
                                        Button(
                                            onClick = { onSelectEpisode(nextContinueEpisode) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("watch_course_continue_button")
                                        ) {
                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.size(4.dp))
                                            Text(
                                                text = "Continue Lecture ${nextContinueEpisode.episodeIndex}",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (useInAppPlayer) {
                                        OutlinedButton(
                                            onClick = { useDirectWatchMode = !useDirectWatchMode },
                                            modifier = Modifier.testTag("watch_toggle_direct_engine")
                                        ) {
                                            Text(
                                                if (useDirectWatchMode) "Direct ON" else "Direct Fix",
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = { onSetForceCustomTab(!forceCustomTabView) }
                                    ) {
                                        Text(
                                            if (useInAppPlayer) "Browser" else "App Player",
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (episodes.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                title = if (isRefreshing) "লেকচার লিস্ট লোড হচ্ছে..." else "কোনো লেকচার পাওয়া যায়নি",
                                subtitle = "ইন্টারনেট অন রেখে Refresh চাপো অথবা \"Browser\" বাটনে ক্লিক করে ডিফল্ট ব্রাউজার শিটে সরাসরি পুরো প্লেলিস্ট চালাও।",
                                actionLabel = "Play in Default Browser",
                                onAction = { onLaunchDefaultBrowser(effectiveVideoId) }
                            )
                        }
                    } else {
                        items(
                            items = episodes,
                            key = { "episode_${it.id}_${it.videoId}" }
                        ) { ep ->
                            val isCurrent = ep.videoId == effectiveVideoId
                            EpisodeCurriculumRow(
                                episode = ep,
                                isPlaying = isCurrent,
                                onPlayEpisode = { onSelectEpisode(ep) },
                                onToggleWatched = { onToggleEpisodeWatched(ep.id, !ep.isWatched) }
                            )
                        }
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun EpisodeCurriculumRow(
    episode: PlaylistEpisodeEntity,
    isPlaying: Boolean,
    onPlayEpisode: () -> Unit,
    onToggleWatched: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onPlayEpisode)
            .testTag("watch_episode_item_${episode.episodeIndex}"),
        shape = MaterialTheme.shapes.medium,
        color = if (isPlaying) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isPlaying) 1.5.dp else 1.dp,
            color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isPlaying) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = "Now playing",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = String.format(Locale.US, "%02d", episode.episodeIndex),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (episode.isWatched) TextDecoration.LineThrough else TextDecoration.None
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isPlaying) {
                        Text(
                            text = "Now Playing",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (episode.durationText.isNotBlank()) {
                        Text(
                            text = episode.durationText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleWatched,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("watch_episode_check_${episode.episodeIndex}")
            ) {
                Icon(
                    imageVector = if (episode.isWatched) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                    contentDescription = if (episode.isWatched) "Mark lecture unwatched" else "Mark lecture watched",
                    tint = if (episode.isWatched) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PlaybackModeCard(
    globalMode: WatchPlaybackMode,
    totalSaved: Int,
    unwatchedCount: Int,
    onSelectMode: (WatchPlaybackMode) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Playback Mode",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$unwatchedCount pending · $totalSaved saved",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = globalMode == WatchPlaybackMode.CUSTOM_TABS,
                    onClick = { onSelectMode(WatchPlaybackMode.CUSTOM_TABS) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("watch_mode_custom_tabs")
                ) {
                    Text("Default Browser", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = globalMode == WatchPlaybackMode.IN_APP_EMBED,
                    onClick = { onSelectMode(WatchPlaybackMode.IN_APP_EMBED) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("watch_mode_in_app")
                ) {
                    Text("App Theater", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Text(
                text = if (globalMode == WatchPlaybackMode.CUSTOM_TABS) {
                    "ডিফল্ট ব্রাউজার শিট-এ সব ভিডিও ও প্লেলিস্ট ১০০% প্লে হবে এবং পড়া শেষ করে ব্যাক করলেই সময় লগ হবে।"
                } else {
                    "Udemy/ACS স্টাইলের App Theater প্লেয়ারে প্লেলিস্টের সব লেকচার, Rotate ও 200% Sound Boost-সহ প্লে হবে।"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StudyVideoCard(
    video: StudyVideoEntity,
    episodes: List<PlaylistEpisodeEntity>,
    globalMode: WatchPlaybackMode,
    onOpenCourse: () -> Unit,
    onLaunchBrowser: () -> Unit,
    onCycleItemMode: () -> Unit,
    onToggleWatched: () -> Unit,
    onDelete: () -> Unit
) {
    val useInApp = video.preferInAppEmbed ?: (globalMode == WatchPlaybackMode.IN_APP_EMBED)
    val modeLabel = when (video.preferInAppEmbed) {
        true -> "Theater"
        false -> "Browser"
        null -> if (globalMode == WatchPlaybackMode.IN_APP_EMBED) "Theater (Auto)" else "Browser (Auto)"
    }
    val watchedEpCount = remember(episodes) { episodes.count { it.isWatched } }
    val epCount = episodes.size

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onOpenCourse)
            .testTag("watch_item_${video.id}"),
        shape = MaterialTheme.shapes.medium,
        color = if (video.isWatched) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = video.subjectLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Surface(
                    color = if (video.isPlaylist) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (video.isPlaylist) Icons.AutoMirrored.Filled.PlaylistPlay else Icons.Outlined.SmartDisplay,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = if (video.isPlaylist) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when {
                                epCount > 0 -> "${DateUtils.toBnNum(watchedEpCount)}/${DateUtils.toBnNum(epCount)} Lectures"
                                video.isPlaylist -> "Playlist Course"
                                else -> "Single Lecture"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (video.isPlaylist) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = modeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = video.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (video.isWatched) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (video.isWatched) TextDecoration.LineThrough else TextDecoration.None
            )

            if (epCount > 0) {
                LinearProgressIndicator(
                    progress = { watchedEpCount.toFloat() / epCount.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenCourse,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("watch_play_${video.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        text = if (epCount > 0 || video.isPlaylist) "Open Course" else "Play Class",
                        maxLines = 1
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onLaunchBrowser,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInBrowser,
                            contentDescription = "Open in default browser",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(
                        onClick = onCycleItemMode,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("watch_toggle_mode_${video.id}")
                    ) {
                        Icon(
                            imageVector = if (useInApp) Icons.Outlined.SmartDisplay else Icons.Outlined.OpenInBrowser,
                            contentDescription = "Switch playback mode for ${video.title}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onToggleWatched,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("watch_watched_${video.id}")
                    ) {
                        Icon(
                            imageVector = if (video.isWatched) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                            contentDescription = if (video.isWatched) "Mark unwatched" else "Mark watched",
                            tint = if (video.isWatched) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("watch_delete_${video.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete ${video.title}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AddStudyVideoDialog(
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        url: String,
        subjectLabel: String,
        preferInAppEmbed: Boolean?,
        onDone: (String?) -> Unit
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("Physics") }
    var preferInAppEmbed by remember { mutableStateOf<Boolean?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    val parsedPreview = remember(url) { YouTubeUrlParser.parse(url) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("watch_add_dialog"),
        title = {
            Text("Add Class or Playlist", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorText = null
                    },
                    label = { Text("Class / Playlist Title") },
                    placeholder = { Text("e.g., Vector Full Playlist - Apar") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("watch_add_title_input")
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        errorText = null
                    },
                    label = { Text("YouTube Video or Playlist Link") },
                    placeholder = { Text("https://youtube.com/playlist?list=...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("watch_add_url_input")
                )

                if (url.isNotBlank()) {
                    val statusColor = if (parsedPreview != null) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                    val statusText = when {
                        parsedPreview == null -> "Valid YouTube video বা playlist লিংক দিন"
                        parsedPreview.isPlaylist -> "Playlist detected — সব লেকচার সিরিয়াল করে অ্যাপে সাজানো হবে"
                        else -> "Single lecture video detected"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor
                    )
                }

                Text(
                    text = "Subject",
                    style = MaterialTheme.typography.labelLarge
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WATCH_SUBJECTS) { subject ->
                        FilterChip(
                            selected = selectedSubject == subject,
                            onClick = { selectedSubject = subject },
                            label = { Text(subject) },
                            modifier = Modifier.testTag("watch_add_subject_$subject")
                        )
                    }
                }

                Text(
                    text = "Playback Preference",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        null to "Auto",
                        true to "App Theater",
                        false to "Browser"
                    ).forEach { (pref, label) ->
                        val selected = preferInAppEmbed == pref
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { preferInAppEmbed = pref },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    isSaving = true
                    onSave(title, url, selectedSubject, preferInAppEmbed) { err ->
                        isSaving = false
                        if (err != null) {
                            errorText = err
                        } else {
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("watch_add_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
