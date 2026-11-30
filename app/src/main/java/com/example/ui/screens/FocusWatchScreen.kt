package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.ActivityInfo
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
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.core.graphics.toColorInt
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.R
import com.example.data.local.PlaylistEpisodeEntity
import com.example.data.local.StudyVideoEntity
import com.example.domain.DateUtils
import com.example.domain.YouTubeUrlParser
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HeroBannerScrimCard
import com.example.ui.components.SmoothProgressBar
import com.example.ui.theme.AcademyColors
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.tabularMono
import com.example.watch.SoundBoostProfile
import com.example.watch.WatchAudioBoostController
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

private fun formatPlaybackTime(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

private class HscPlayerJsBridge(
    private val onReady: () -> Unit,
    private val onState: (Int) -> Unit,
    private val onError: (Int) -> Unit,
    private val onPlaybackTime: (String, Int) -> Unit,
    private val onPlaybackProgress: (String, Int, Int) -> Unit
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

    @JavascriptInterface
    fun onPlaybackTime(videoId: String?, seconds: Int) {
        val cleanId = videoId?.trim().orEmpty()
        if (cleanId.isNotEmpty() && seconds >= 0) {
            mainHandler.post { onPlaybackTime(cleanId, seconds) }
        }
    }

    @JavascriptInterface
    fun onPlaybackProgress(videoId: String?, seconds: Int, duration: Int) {
        val cleanId = videoId?.trim().orEmpty()
        if (cleanId.isNotEmpty() && seconds >= 0) {
            mainHandler.post { onPlaybackProgress(cleanId, seconds, duration.coerceAtLeast(0)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusWatchScreen(
    videos: List<StudyVideoEntity>,
    episodesByCourse: Map<Long, List<PlaylistEpisodeEntity>>,
    refreshingCourseId: Long?,
    soundBoostPercent: Int,
    onSetSoundBoostPercent: (Int) -> Unit,
    onRefreshEpisodes: (courseId: Long) -> Unit,
    onToggleEpisodeWatched: (episodeId: Long, watched: Boolean) -> Unit,
    onMarkEpisodePlayed: (courseId: Long, videoId: String) -> Unit,
    onAddOnlineStudySeconds: (Long) -> Unit,
    onAddVideo: (
        title: String,
        url: String,
        subjectLabel: String,
        onDone: (String?) -> Unit
    ) -> Unit,
    onToggleWatched: (id: Long, watched: Boolean) -> Unit,
    onDeleteVideo: (id: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialCourseId: Long? = null,
    playbackPositions: Map<String, Int> = emptyMap(),
    onActiveCourseChanged: (Long?) -> Unit = {},
    onSavePlaybackPosition: (videoId: String, positionSeconds: Int) -> Unit = { _, _ -> },
    onFlushPlaybackPosition: (videoId: String, positionSeconds: Int) -> Unit = onSavePlaybackPosition
) {
    val context = LocalContext.current
    val hostView = LocalView.current
    val activity = context as? Activity
    val boostScope = rememberCoroutineScope()

    var selectedFilter by rememberSaveable { mutableStateOf("All") }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDeleteVideo by remember { mutableStateOf<StudyVideoEntity?>(null) }

    var selectedCourseId by rememberSaveable { mutableStateOf(initialCourseId) }
    var hasManuallyExitedCourse by rememberSaveable { mutableStateOf(false) }
    var activeEpisodeVideoId by rememberSaveable { mutableStateOf<String?>(null) }
    var isLandscapeFullscreen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(initialCourseId, videos) {
        if (selectedCourseId == null && !hasManuallyExitedCourse && initialCourseId != null) {
            if (videos.any { it.id == initialCourseId }) {
                selectedCourseId = initialCourseId
            }
        }
    }

    val selectedCourse = remember(videos, selectedCourseId) {
        selectedCourseId?.let { id -> videos.firstOrNull { it.id == id } }
    }
    val selectedCourseEpisodes = remember(episodesByCourse, selectedCourse?.id) {
        selectedCourse?.let { episodesByCourse[it.id].orEmpty() }.orEmpty()
    }

    var fullscreenCustomView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    var soundBoostProfile by rememberSaveable { mutableStateOf(SoundBoostProfile.VOICE_CLARITY) }

    // Real multi-stage DynamicsProcessing DSP + Media AudioFocus + safe STREAM_MUSIC boost (100%..200%)
    val audioBoostController = remember(context) {
        WatchAudioBoostController(context, boostScope)
    }
    LaunchedEffect(soundBoostPercent, audioBoostController) {
        audioBoostController.applyBoostPercent(soundBoostPercent)
    }
    LaunchedEffect(soundBoostProfile, audioBoostController) {
        audioBoostController.setProfile(soundBoostProfile)
    }
    DisposableEffect(audioBoostController) {
        onDispose {
            audioBoostController.release()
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

    DisposableEffect(Unit) {
        onDispose {
            if (activity != null) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(activity.window, hostView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val autoRefreshedSmallPlaylistIds = remember { mutableSetOf<Long>() }
    LaunchedEffect(selectedCourse?.id, selectedCourseEpisodes.size) {
        val course = selectedCourse ?: return@LaunchedEffect
        val eps = episodesByCourse[course.id].orEmpty()
        if (course.isPlaylist && (eps.isEmpty() || (eps.size == 15 && autoRefreshedSmallPlaylistIds.add(course.id)))) {
            onRefreshEpisodes(course.id)
        }
        if (activeEpisodeVideoId.isNullOrBlank()) {
            activeEpisodeVideoId = course.lastWatchedVideoId
                ?: eps.firstOrNull { !it.isWatched }?.videoId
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
                hasManuallyExitedCourse = true
                selectedCourseId = null
                activeEpisodeVideoId = null
                onActiveCourseChanged(null)
            }
            else -> onBack()
        }
    }

    if (showAddDialog) {
        AddStudyVideoDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, url, subject, onDone ->
                onAddVideo(title, url, subject, onDone)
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

    fun openCourseDetail(video: StudyVideoEntity) {
        val eps = episodesByCourse[video.id].orEmpty()
        val initialEp = video.lastWatchedVideoId
            ?: eps.firstOrNull { !it.isWatched }?.videoId
            ?: eps.firstOrNull()?.videoId
            ?: video.videoId
        hasManuallyExitedCourse = false
        activeEpisodeVideoId = initialEp
        selectedCourseId = video.id
        onActiveCourseChanged(video.id)
    }

    if (selectedCourse != null) {
        CoursePlayerAndCurriculumView(
            course = selectedCourse,
            episodes = selectedCourseEpisodes,
            isRefreshing = refreshingCourseId == selectedCourse.id,
            activeEpisodeVideoId = activeEpisodeVideoId,
            playbackPositions = playbackPositions,
            soundBoostPercent = soundBoostPercent,
            soundBoostProfile = soundBoostProfile,
            isLandscapeFullscreen = isLandscapeFullscreen,
            onToggleLandscape = { isLandscapeFullscreen = !isLandscapeFullscreen },
            onPreviewSoundBoost = { pct, immediate ->
                audioBoostController.applyBoostPercent(pct, immediate = immediate)
            },
            onSelectSoundBoostProfile = { profile ->
                soundBoostProfile = profile
                audioBoostController.setProfile(profile)
            },
            onSetSoundBoostPercent = onSetSoundBoostPercent,
            onPlaybackAudioActiveChanged = { playing ->
                if (playing) {
                    audioBoostController.requestPlaybackFocus()
                } else {
                    audioBoostController.abandonPlaybackFocus()
                }
            },
            onSelectEpisode = { ep ->
                activeEpisodeVideoId = ep.videoId
                onMarkEpisodePlayed(selectedCourse.id, ep.videoId)
            },
            onSavePlaybackPosition = onSavePlaybackPosition,
            onFlushPlaybackPosition = onFlushPlaybackPosition,
            onToggleEpisodeWatched = onToggleEpisodeWatched,
            onRefreshEpisodes = { onRefreshEpisodes(selectedCourse.id) },
            onAddOnlineStudySeconds = onAddOnlineStudySeconds,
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
                    hasManuallyExitedCourse = true
                    selectedCourseId = null
                    activeEpisodeVideoId = null
                    onActiveCourseChanged(null)
                }
            },
            modifier = modifier
        )
        return
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("focus_watch_screen"),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = AcademyColors.glassElevatedSurface()
                ),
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
                            text = "Distraction-free courses & playlists",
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
                    CourseHubSummaryCard(
                        totalSaved = videos.size,
                        unwatchedCount = videos.count { !it.isWatched },
                        playlistCount = videos.count { it.isPlaylist }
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
                                "তোমার নির্বাচিত YouTube ক্লাস বা সম্পূর্ণ playlist লিংক যোগ করো। সব লেকচার সিরিয়াল অনুযায়ী ইন-অ্যাপ প্লেয়ারে প্লে হবে।"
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
                            onOpenCourse = { openCourseDetail(video) },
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
    playbackPositions: Map<String, Int>,
    soundBoostPercent: Int,
    soundBoostProfile: SoundBoostProfile,
    isLandscapeFullscreen: Boolean,
    onToggleLandscape: () -> Unit,
    onPreviewSoundBoost: (Int, Boolean) -> Unit,
    onSelectSoundBoostProfile: (SoundBoostProfile) -> Unit,
    onSetSoundBoostPercent: (Int) -> Unit,
    onPlaybackAudioActiveChanged: (Boolean) -> Unit,
    onSelectEpisode: (PlaylistEpisodeEntity) -> Unit,
    onSavePlaybackPosition: (String, Int) -> Unit,
    onFlushPlaybackPosition: (String, Int) -> Unit,
    onToggleEpisodeWatched: (Long, Boolean) -> Unit,
    onRefreshEpisodes: () -> Unit,
    onAddOnlineStudySeconds: (Long) -> Unit,
    onEnterWebFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitWebFullscreen: () -> Unit,
    onBackToLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val parsed = remember(course.originalUrl) { YouTubeUrlParser.parse(course.originalUrl) }
    val activeIndex = remember(episodes, activeEpisodeVideoId) {
        val idx = episodes.indexOfFirst { it.videoId == activeEpisodeVideoId }
        if (idx >= 0) idx else 0
    }
    val activeEpisode = episodes.getOrNull(activeIndex)
    val effectiveVideoId = activeEpisodeVideoId ?: activeEpisode?.videoId ?: course.videoId
    val initialStartSeconds = remember(course.id, effectiveVideoId) {
        effectiveVideoId?.let { playbackPositions[it] } ?: 0
    }

    var isVideoPlaying by remember(course.id) { mutableStateOf(false) }
    var isPlayerLoading by remember(course.id) { mutableStateOf(true) }
    var isEmbedIframeReady by remember(course.id) { mutableStateOf(false) }
    var playerErrorMessage by remember(course.id, effectiveVideoId) { mutableStateOf<String?>(null) }
    var useInAppBrowserMode by rememberSaveable(course.id) { mutableStateOf(false) }
    var autoFallbackTriggeredForVideo by remember(course.id, effectiveVideoId) { mutableStateOf(false) }
    var fallbackNotice by remember(course.id, effectiveVideoId) { mutableStateOf<String?>(null) }
    var reloadNonce by remember(course.id) { mutableIntStateOf(0) }
    var speedIndex by rememberSaveable { mutableIntStateOf(0) }
    val playbackSpeed = SPEED_STEPS[speedIndex]
    var isVideoFillMode by rememberSaveable(course.id) { mutableStateOf(false) }
    var currentPositionSec by remember(course.id, effectiveVideoId) { mutableIntStateOf(initialStartSeconds) }
    var durationSec by remember(course.id, effectiveVideoId) { mutableIntStateOf(0) }
    var isScrubbingTimeline by remember(course.id, effectiveVideoId) { mutableStateOf(false) }
    var scrubPreviewSec by remember(course.id, effectiveVideoId) { mutableFloatStateOf(initialStartSeconds.toFloat()) }

    var showSoundBoostPanel by remember { mutableStateOf(false) }
    var showLandscapeHud by remember(isLandscapeFullscreen) { mutableStateOf(true) }
    LaunchedEffect(isLandscapeFullscreen) {
        showSoundBoostPanel = false
        if (isLandscapeFullscreen) {
            showLandscapeHud = true
        }
    }
    DisposableEffect(isLandscapeFullscreen, showLandscapeHud, showSoundBoostPanel, isScrubbingTimeline) {
        if (isLandscapeFullscreen && showLandscapeHud && !showSoundBoostPanel && !isScrubbingTimeline) {
            val handler = Handler(Looper.getMainLooper())
            val hideRunnable = Runnable { showLandscapeHud = false }
            handler.postDelayed(hideRunnable, 4500L)
            onDispose { handler.removeCallbacks(hideRunnable) }
        } else {
            onDispose { }
        }
    }
    var sliderBoostPercent by remember { mutableIntStateOf(soundBoostPercent.coerceIn(100, 200)) }
    LaunchedEffect(soundBoostPercent) {
        sliderBoostPercent = soundBoostPercent.coerceIn(100, 200)
    }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    LaunchedEffect(isVideoFillMode, isPlayerLoading, useInAppBrowserMode) {
        if (!isPlayerLoading) {
            val mode = if (isVideoFillMode) "cover" else "contain"
            webViewRef?.evaluateJavascript("window.hscSetFitMode && window.hscSetFitMode('$mode');", null)
        }
    }

    val latestPlaybackSpeed by rememberUpdatedState(playbackSpeed)
    val latestActiveEpisode by rememberUpdatedState(activeEpisode)
    val latestEffectiveVideoId by rememberUpdatedState(effectiveVideoId)
    val latestPlaybackPositions by rememberUpdatedState(playbackPositions)
    val latestUseInAppBrowser by rememberUpdatedState(useInAppBrowserMode)
    val latestAutoFallbackTriggered by rememberUpdatedState(autoFallbackTriggeredForVideo)
    val latestOnAddOnlineStudySeconds by rememberUpdatedState(onAddOnlineStudySeconds)
    val latestOnToggleEpisodeWatched by rememberUpdatedState(onToggleEpisodeWatched)
    val latestOnSavePlaybackPosition by rememberUpdatedState(onSavePlaybackPosition)
    val latestOnFlushPlaybackPosition by rememberUpdatedState(onFlushPlaybackPosition)
    val latestOnPlaybackAudioActiveChanged by rememberUpdatedState(onPlaybackAudioActiveChanged)

    LaunchedEffect(isVideoPlaying) {
        latestOnPlaybackAudioActiveChanged(isVideoPlaying)
    }

    fun flushCurrentPlaybackPosition() {
        val vid = latestEffectiveVideoId ?: return
        val wv = webViewRef ?: return
        runCatching {
            wv.evaluateJavascript("window.hscGetCurrentTime && window.hscGetCurrentTime();") { result ->
                val sec = result?.trim()?.toDoubleOrNull()?.toInt() ?: -1
                if (sec > 0) {
                    latestOnFlushPlaybackPosition(vid, sec)
                }
            }
        }
    }

    fun selectEpisodeSafely(ep: PlaylistEpisodeEntity) {
        flushCurrentPlaybackPosition()
        playerErrorMessage = null
        isPlayerLoading = true
        onSelectEpisode(ep)
    }

    fun toggleBrowserMode(notice: String? = null) {
        flushCurrentPlaybackPosition()
        useInAppBrowserMode = !useInAppBrowserMode
        isEmbedIframeReady = false
        playerErrorMessage = null
        isPlayerLoading = true
        fallbackNotice = notice
        reloadNonce++
    }

    LaunchedEffect(sliderBoostPercent, isPlayerLoading) {
        if (sliderBoostPercent > 100 && !isPlayerLoading) {
            webViewRef?.evaluateJavascript("window.hscEnsureMaxVolume && window.hscEnsureMaxVolume();", null)
        }
    }

    // Automatic In-App Browser fallback if embedded iframe stalls during initial bootstrap (>12s)
    LaunchedEffect(course.id, effectiveVideoId, useInAppBrowserMode, reloadNonce) {
        if (!useInAppBrowserMode && isPlayerLoading && !isEmbedIframeReady && !autoFallbackTriggeredForVideo && parsed != null) {
            delay(12_000L)
            if (!useInAppBrowserMode && isPlayerLoading && !isEmbedIframeReady && playerErrorMessage == null && !autoFallbackTriggeredForVideo) {
                autoFallbackTriggeredForVideo = true
                useInAppBrowserMode = true
                isEmbedIframeReady = false
                isPlayerLoading = true
                fallbackNotice = "Switched to In-App Browser for reliable playback"
                reloadNonce++
            }
        }
    }

    // Pause / resume WebView only on real Android lifecycle pause/resume
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        flushCurrentPlaybackPosition()
        isVideoPlaying = false
        runCatching { webViewRef?.onPause() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        runCatching { webViewRef?.onResume() }
    }

    // Accumulate active online class watch seconds smoothly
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
            latestOnPlaybackAudioActiveChanged(false)
            flushCurrentPlaybackPosition()
            if (accumulatedWatchSec > 0L) {
                latestOnAddOnlineStudySeconds(accumulatedWatchSec)
                accumulatedWatchSec = 0L
            }
        }
    }

    val initialTheaterHtml = remember(course.id, reloadNonce, useInAppBrowserMode) {
        if (useInAppBrowserMode) {
            ""
        } else {
            parsed?.buildTheaterPlayerHtml(
                episodeVideoId = effectiveVideoId,
                initialSpeed = playbackSpeed,
                startSeconds = initialStartSeconds
            ).orEmpty()
        }
    }

    val inAppBrowserUrl = remember(course.id, effectiveVideoId, useInAppBrowserMode, reloadNonce) {
        if (useInAppBrowserMode) {
            parsed?.buildInAppBrowserUrl(episodeVideoId = effectiveVideoId).orEmpty()
        } else {
            ""
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("focus_watch_screen"),
        containerColor = if (isLandscapeFullscreen) Color.Black else Color.Transparent,
        contentWindowInsets = if (isLandscapeFullscreen) WindowInsets(0) else ScaffoldDefaults.contentWindowInsets,
        topBar = {
            if (!isLandscapeFullscreen) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = AcademyColors.glassElevatedSurface(isDark)
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                flushCurrentPlaybackPosition()
                                onBackToLibrary()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("watch_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to courses")
                        }
                    },
                    title = {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = course.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = activeEpisode?.title?.let { "Lecture ${activeEpisode.episodeIndex}: $it" }
                                        ?: course.subjectLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (useInAppBrowserMode && playerErrorMessage == null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                        modifier = Modifier.testTag("watch_inapp_browser_badge")
                                    ) {
                                        Text(
                                            text = "Browser",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = { toggleBrowserMode() },
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("watch_topbar_browser_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.OpenInBrowser,
                                contentDescription = if (useInAppBrowserMode) "Switch to Embed Player" else "Open in In-App Browser",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(4.dp))
                            Text(
                                text = if (useInAppBrowserMode) "Embed" else "Browser",
                                maxLines = 1
                            )
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
            Box(
                modifier = if (isLandscapeFullscreen) {
                    Modifier
                        .fillMaxSize()
                        .background(AcademyColors.studioBezelDark)
                        .testTag("watch_inline_player")
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .background(AcademyColors.studioBezelDark)
                        .testTag("watch_inline_player")
                }
            ) {
                if (parsed == null || (!useInAppBrowserMode && initialTheaterHtml.isEmpty()) || (useInAppBrowserMode && inAppBrowserUrl.isEmpty())) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Invalid video link for this course.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }
                } else {
                    DisposableEffect(course.id) {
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

                    var lastSentVideoId by remember(course.id, reloadNonce, useInAppBrowserMode) {
                        mutableStateOf(effectiveVideoId)
                    }
                    val playerPageKey = if (useInAppBrowserMode) {
                        "${course.id}_browser_${effectiveVideoId.orEmpty()}_$reloadNonce"
                    } else {
                        "${course.id}_embed_$reloadNonce"
                    }

                    AndroidView(
                        factory = { ctx ->
                            try {
                                WebView(ctx).apply {
                                    val wv = this
                                    setBackgroundColor("#000000".toColorInt())
                                    setInitialScale(0)
                                    isHorizontalScrollBarEnabled = false
                                    isVerticalScrollBarEnabled = false
                                    overScrollMode = View.OVER_SCROLL_NEVER
                                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                                    runCatching {
                                        CookieManager.getInstance().apply {
                                            setAcceptCookie(true)
                                            setAcceptThirdPartyCookies(wv, true)
                                            setCookie("https://www.youtube.com", "CONSENT=YES+cb.20210328-17-p0.en+FX+999; Domain=.youtube.com; Path=/")
                                            setCookie("https://www.youtube.com", "SOCS=CAESEwgDEgk0ODE3Nzk3MjQaAmVuIAEaBgiA_LyaBg; Domain=.youtube.com; Path=/")
                                            setCookie("https://m.youtube.com", "PREF=hl=en&f6=40000000; Domain=.youtube.com; Path=/")
                                        }
                                    }
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        allowContentAccess = true
                                        mediaPlaybackRequiresUserGesture = false
                                        loadWithOverviewMode = false
                                        useWideViewPort = true
                                        layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
                                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                        userAgentString = userAgentString.replace("; wv", "")
                                    }
                                    addJavascriptInterface(
                                        HscPlayerJsBridge(
                                            onReady = {
                                                isEmbedIframeReady = true
                                                isPlayerLoading = false
                                                playerErrorMessage = null
                                                val fitMode = if (isVideoFillMode) "cover" else "contain"
                                                wv.evaluateJavascript("window.hscSetFitMode && window.hscSetFitMode('$fitMode');", null)
                                            },
                                            onState = { state ->
                                                isVideoPlaying = (state == 1)
                                                if (state == 1 || state == 2 || state == 3 || state == 5 || state == 0 ||
                                                    (state == -1 && isEmbedIframeReady)
                                                ) {
                                                    isPlayerLoading = false
                                                }
                                                if (state == 0) {
                                                    val vid = latestEffectiveVideoId
                                                    if (!vid.isNullOrBlank()) {
                                                        latestOnFlushPlaybackPosition(vid, 0)
                                                    }
                                                    val ep = latestActiveEpisode
                                                    if (ep != null && !ep.isWatched) {
                                                        latestOnToggleEpisodeWatched(ep.id, true)
                                                    }
                                                }
                                            },
                                            onError = { code ->
                                                isVideoPlaying = false
                                                val isEmbedBlocked = code == 101 || code == 150 || code == 152 || code == 153
                                                if (!latestUseInAppBrowser && isEmbedBlocked && !latestAutoFallbackTriggered) {
                                                    autoFallbackTriggeredForVideo = true
                                                    useInAppBrowserMode = true
                                                    isEmbedIframeReady = false
                                                    isPlayerLoading = true
                                                    playerErrorMessage = null
                                                    fallbackNotice = "Embed blocked (error $code) — playing via In-App Browser"
                                                    reloadNonce++
                                                } else {
                                                    isPlayerLoading = false
                                                    playerErrorMessage = formatYouTubePlayerError(code)
                                                }
                                            },
                                            onPlaybackTime = { vid, sec ->
                                                latestOnSavePlaybackPosition(vid, sec)
                                            },
                                            onPlaybackProgress = { vid, sec, dur ->
                                                if (vid == latestEffectiveVideoId) {
                                                    if (!isScrubbingTimeline) {
                                                        currentPositionSec = sec
                                                    }
                                                    if (dur > 0) {
                                                        durationSec = dur
                                                    }
                                                }
                                            }
                                        ),
                                        "HscPlayerBridge"
                                    )
                                    webChromeClient = object : WebChromeClient() {
                                        private var lastEarlyInjectBucket = -1

                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            if (latestUseInAppBrowser && view != null && newProgress in 25..94) {
                                                val bucket = newProgress / 25
                                                if (bucket != lastEarlyInjectBucket) {
                                                    lastEarlyInjectBucket = bucket
                                                    val vid = latestEffectiveVideoId
                                                    val startSec = vid?.let { latestPlaybackPositions[it] } ?: 0
                                                    val shimJs = parsed.buildInAppBrowserShimJs(
                                                        episodeVideoId = vid,
                                                        initialSpeed = latestPlaybackSpeed,
                                                        startSeconds = startSec
                                                    )
                                                    view.evaluateJavascript(shimJs, null)
                                                }
                                            }
                                            if (newProgress >= 95) {
                                                lastEarlyInjectBucket = -1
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
                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            super.onPageFinished(view, url)
                                            isPlayerLoading = false
                                            if (latestUseInAppBrowser && view != null) {
                                                val vid = latestEffectiveVideoId
                                                val startSec = vid?.let { latestPlaybackPositions[it] } ?: 0
                                                val shimJs = parsed.buildInAppBrowserShimJs(
                                                    episodeVideoId = vid,
                                                    initialSpeed = latestPlaybackSpeed,
                                                    startSeconds = startSec
                                                )
                                                view.evaluateJavascript(shimJs, null)
                                                val fitMode = if (isVideoFillMode) "cover" else "contain"
                                                view.evaluateJavascript("window.hscSetFitMode && window.hscSetFitMode('$fitMode');", null)
                                            }
                                        }

                                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                            super.doUpdateVisitedHistory(view, url, isReload)
                                            if (latestUseInAppBrowser && view != null) {
                                                val vid = latestEffectiveVideoId
                                                val startSec = vid?.let { latestPlaybackPositions[it] } ?: 0
                                                val shimJs = parsed.buildInAppBrowserShimJs(
                                                    episodeVideoId = vid,
                                                    initialSpeed = latestPlaybackSpeed,
                                                    startSeconds = startSec
                                                )
                                                view.evaluateJavascript(shimJs, null)
                                            }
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
                                                playerErrorMessage = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                                    ?: "Network error loading video."
                                            }
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val urlStr = request?.url?.toString().orEmpty()
                                            val lower = urlStr.lowercase()
                                            // Keep all HTTP/HTTPS navigation strictly inside the in-app WebView;
                                            // block intent://, vnd.youtube://, market://, etc. so external apps NEVER open.
                                            return !(lower.startsWith("https://") ||
                                                lower.startsWith("http://") ||
                                                lower == "about:blank")
                                        }
                                    }
                                    tag = playerPageKey
                                    if (useInAppBrowserMode) {
                                        loadUrl(inAppBrowserUrl)
                                    } else {
                                        loadDataWithBaseURL(
                                            "https://www.youtube.com",
                                            initialTheaterHtml,
                                            "text/html",
                                            "UTF-8",
                                            "https://www.youtube.com"
                                        )
                                    }
                                    webViewRef = this
                                }
                            } catch (e: Exception) {
                                playerErrorMessage = e.localizedMessage ?: "In-app WebView could not initialize."
                                FrameLayout(ctx)
                            }
                        },
                        update = { view ->
                            val wv = view as? WebView ?: return@AndroidView
                            if (wv.tag != playerPageKey) {
                                wv.tag = playerPageKey
                                lastSentVideoId = effectiveVideoId
                                isEmbedIframeReady = false
                                isPlayerLoading = true
                                playerErrorMessage = null
                                if (useInAppBrowserMode) {
                                    wv.loadUrl(inAppBrowserUrl)
                                } else {
                                    wv.loadDataWithBaseURL(
                                        "https://www.youtube.com",
                                        initialTheaterHtml,
                                        "text/html",
                                        "UTF-8",
                                        "https://www.youtube.com"
                                    )
                                }
                            } else if (!useInAppBrowserMode && !effectiveVideoId.isNullOrBlank() && lastSentVideoId != effectiveVideoId) {
                                lastSentVideoId = effectiveVideoId
                                playerErrorMessage = null
                                val safeVid = effectiveVideoId.replace("'", "")
                                val nextStartSec = latestPlaybackPositions[effectiveVideoId] ?: 0
                                wv.evaluateJavascript(
                                    "window.hscLoadVideo && window.hscLoadVideo('$safeVid', $latestPlaybackSpeed, $nextStartSec);",
                                    null
                                )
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

                    playerErrorMessage?.let { errMsg ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xE60B0E14))
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = Color(0xFFFF8A80),
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = errMsg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    maxLines = 2
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            playerErrorMessage = null
                                            isPlayerLoading = true
                                            reloadNonce++
                                        },
                                        modifier = Modifier.testTag("watch_player_retry_button")
                                    ) {
                                        Text("Retry")
                                    }
                                    OutlinedButton(
                                        onClick = { toggleBrowserMode() },
                                        modifier = Modifier.testTag("watch_error_switch_browser_button")
                                    ) {
                                        Text(
                                            text = if (useInAppBrowserMode) "Embed Player" else "In-App Browser",
                                            color = Color.White
                                        )
                                    }
                                    if (activeIndex in 0 until episodes.lastIndex) {
                                        OutlinedButton(
                                            onClick = {
                                                episodes.getOrNull(activeIndex + 1)?.let(::selectEpisodeSafely)
                                            }
                                        ) {
                                            Text("Next", color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLandscapeFullscreen) {
                    val tapInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.55f)
                            .fillMaxHeight(0.55f)
                            .clickable(
                                interactionSource = tapInteraction,
                                indication = null
                            ) {
                                showLandscapeHud = !showLandscapeHud
                            }
                    )

                    if (!showLandscapeHud) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.45f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .windowInsetsPadding(WindowInsets.displayCutout)
                                .padding(12.dp)
                        ) {
                            IconButton(
                                onClick = { showLandscapeHud = true },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = "Show theater controls",
                                    tint = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showLandscapeHud,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // Top Cinema HUD Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Black.copy(alpha = 0.80f), Color.Transparent)
                                        )
                                    )
                                    .windowInsetsPadding(WindowInsets.displayCutout)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp)
                                ) {
                                    Text(
                                        text = course.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    activeEpisode?.let { ep ->
                                        Text(
                                            text = "Lecture ${ep.episodeIndex}: ${ep.title}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    color = Color.Black.copy(alpha = 0.68f),
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    ) {
                                        TextButton(
                                            onClick = {
                                                isVideoFillMode = !isVideoFillMode
                                                showLandscapeHud = true
                                                val mode = if (isVideoFillMode) "cover" else "contain"
                                                webViewRef?.evaluateJavascript("window.hscSetFitMode && window.hscSetFitMode('$mode');", null)
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AspectRatio,
                                                contentDescription = if (isVideoFillMode) "Fit video" else "Fill screen",
                                                tint = if (isVideoFillMode) MaterialTheme.colorScheme.primary else Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.size(4.dp))
                                            Text(
                                                text = if (isVideoFillMode) "Fill" else "Fit",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                        TextButton(
                                            onClick = { toggleBrowserMode() },
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Text(
                                                text = if (useInAppBrowserMode) "Embed" else "Browser",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White
                                            )
                                        }
                                        IconButton(
                                            onClick = { showSoundBoostPanel = !showSoundBoostPanel },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("watch_landscape_sound_boost_toggle")
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = "Sound Boost $sliderBoostPercent%",
                                                tint = if (sliderBoostPercent > 100) MaterialTheme.colorScheme.primary else Color.White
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

                            // Bottom Cinema Seekbar + Transport HUD
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                                        )
                                    )
                                    .windowInsetsPadding(WindowInsets.displayCutout)
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val displayedSec = if (isScrubbingTimeline) scrubPreviewSec.roundToInt() else currentPositionSec
                                val maxSlider = durationSec.coerceAtLeast(displayedSec).coerceAtLeast(1)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = formatPlaybackTime(displayedSec),
                                        style = MaterialTheme.typography.labelSmall.tabularMono(),
                                        color = Color.White
                                    )
                                    Slider(
                                        value = displayedSec.toFloat().coerceIn(0f, maxSlider.toFloat()),
                                        enabled = durationSec > 0,
                                        onValueChange = { raw ->
                                            isScrubbingTimeline = true
                                            scrubPreviewSec = raw
                                            showLandscapeHud = true
                                        },
                                        onValueChangeFinished = {
                                            val target = scrubPreviewSec.roundToInt().coerceAtLeast(0)
                                            currentPositionSec = target
                                            isScrubbingTimeline = false
                                            webViewRef?.evaluateJavascript("window.hscSeekTo && window.hscSeekTo($target);", null)
                                        },
                                        valueRange = 0f..maxSlider.toFloat(),
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.primary,
                                            activeTrackColor = MaterialTheme.colorScheme.primary,
                                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (durationSec > 0) formatPlaybackTime(durationSec) else "--:--",
                                        style = MaterialTheme.typography.labelSmall.tabularMono(),
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        IconButton(
                                            enabled = activeIndex > 0,
                                            onClick = { episodes.getOrNull(activeIndex - 1)?.let(::selectEpisodeSafely) }
                                        ) {
                                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = Color.White)
                                        }
                                        IconButton(
                                            enabled = webViewRef != null,
                                            onClick = {
                                                webViewRef?.evaluateJavascript("window.hscSeekDelta && window.hscSeekDelta(-10);", null)
                                            }
                                        ) {
                                            Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10s", tint = Color.White)
                                        }
                                        FilledTonalIconButton(
                                            enabled = webViewRef != null,
                                            onClick = {
                                                if (isVideoPlaying) {
                                                    webViewRef?.evaluateJavascript("window.hscPause && window.hscPause();", null)
                                                    isVideoPlaying = false
                                                } else {
                                                    webViewRef?.evaluateJavascript("window.hscPlay && window.hscPlay();", null)
                                                    isVideoPlaying = true
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (isVideoPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                contentDescription = if (isVideoPlaying) "Pause" else "Play"
                                            )
                                        }
                                        IconButton(
                                            enabled = webViewRef != null,
                                            onClick = {
                                                webViewRef?.evaluateJavascript("window.hscSeekDelta && window.hscSeekDelta(10);", null)
                                            }
                                        ) {
                                            Icon(Icons.Filled.Forward10, contentDescription = "Forward 10s", tint = Color.White)
                                        }
                                        IconButton(
                                            enabled = activeIndex in 0 until episodes.lastIndex,
                                            onClick = { episodes.getOrNull(activeIndex + 1)?.let(::selectEpisodeSafely) }
                                        ) {
                                            Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = Color.White)
                                        }
                                    }

                                    TextButton(
                                        onClick = {
                                            speedIndex = (speedIndex + 1) % SPEED_STEPS.size
                                            val nextRate = SPEED_STEPS[speedIndex]
                                            webViewRef?.evaluateJavascript("window.hscSetSpeed && window.hscSetSpeed($nextRate);", null)
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Speed, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(4.dp))
                                        Text(
                                            text = "${playbackSpeed}x",
                                            style = MaterialTheme.typography.labelMedium.tabularMono(),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showSoundBoostPanel) {
                        Surface(
                            color = Color(0xEC0C1510),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .windowInsetsPadding(WindowInsets.displayCutout)
                                .padding(top = 68.dp, end = 12.dp)
                                .widthIn(max = 360.dp)
                                .testTag("watch_landscape_sound_boost_panel")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "DSP Sound Boost · $sliderBoostPercent%",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    IconButton(
                                        onClick = { showSoundBoostPanel = false },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Close sound boost",
                                            tint = Color.White
                                        )
                                    }
                                }
                                Slider(
                                    value = sliderBoostPercent.toFloat(),
                                    onValueChange = { raw ->
                                        val next = raw.roundToInt().coerceIn(100, 200)
                                        sliderBoostPercent = next
                                        onPreviewSoundBoost(next, true)
                                    },
                                    onValueChangeFinished = {
                                        onSetSoundBoostPercent(sliderBoostPercent)
                                    },
                                    valueRange = 100f..200f,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("watch_landscape_sound_boost_slider")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(100, 125, 150, 200).forEach { preset ->
                                        FilterChip(
                                            selected = sliderBoostPercent == preset,
                                            onClick = {
                                                sliderBoostPercent = preset
                                                onPreviewSoundBoost(preset, false)
                                                onSetSoundBoostPercent(preset)
                                            },
                                            label = { Text("${preset}%") }
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SoundBoostProfile.entries.forEach { profile ->
                                        FilterChip(
                                            selected = soundBoostProfile == profile,
                                            onClick = { onSelectSoundBoostProfile(profile) },
                                            label = { Text(profile.shortLabel) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isLandscapeFullscreen) {
                Surface(
                    color = AcademyColors.glassCardSurface(isDark),
                    border = BorderStroke(1.dp, AcademyColors.glassBorderColor(isDark)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        val displayedSec = if (isScrubbingTimeline) scrubPreviewSec.roundToInt() else currentPositionSec
                        val maxSlider = durationSec.coerceAtLeast(displayedSec).coerceAtLeast(1)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = formatPlaybackTime(displayedSec),
                                style = MaterialTheme.typography.labelSmall.tabularMono(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                value = displayedSec.toFloat().coerceIn(0f, maxSlider.toFloat()),
                                enabled = durationSec > 0,
                                onValueChange = { raw ->
                                    isScrubbingTimeline = true
                                    scrubPreviewSec = raw
                                },
                                onValueChangeFinished = {
                                    val target = scrubPreviewSec.roundToInt().coerceAtLeast(0)
                                    currentPositionSec = target
                                    isScrubbingTimeline = false
                                    webViewRef?.evaluateJavascript("window.hscSeekTo && window.hscSeekTo($target);", null)
                                },
                                valueRange = 0f..maxSlider.toFloat(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("watch_timeline_slider")
                            )
                            Text(
                                text = if (durationSec > 0) formatPlaybackTime(durationSec) else "--:--",
                                style = MaterialTheme.typography.labelSmall.tabularMono(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                enabled = activeIndex > 0,
                                onClick = {
                                    episodes.getOrNull(activeIndex - 1)?.let(::selectEpisodeSafely)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_prev_lecture_button")
                            ) {
                                Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous lecture")
                            }
                            IconButton(
                                enabled = webViewRef != null,
                                onClick = {
                                    webViewRef?.evaluateJavascript("window.hscSeekDelta && window.hscSeekDelta(-10);", null)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_rewind_button")
                            ) {
                                Icon(Icons.Filled.Replay10, contentDescription = "Rewind 10s")
                            }
                            FilledTonalIconButton(
                                enabled = webViewRef != null,
                                onClick = {
                                    if (isVideoPlaying) {
                                        webViewRef?.evaluateJavascript("window.hscPause && window.hscPause();", null)
                                        isVideoPlaying = false
                                    } else {
                                        webViewRef?.evaluateJavascript("window.hscPlay && window.hscPlay();", null)
                                        isVideoPlaying = true
                                    }
                                },
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isVideoPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isVideoPlaying) "Pause" else "Play"
                                )
                            }
                            IconButton(
                                enabled = webViewRef != null,
                                onClick = {
                                    webViewRef?.evaluateJavascript("window.hscSeekDelta && window.hscSeekDelta(10);", null)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_forward_button")
                            ) {
                                Icon(Icons.Filled.Forward10, contentDescription = "Forward 10s")
                            }
                            IconButton(
                                enabled = activeIndex in 0 until episodes.lastIndex,
                                onClick = {
                                    episodes.getOrNull(activeIndex + 1)?.let(::selectEpisodeSafely)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_next_lecture_button")
                            ) {
                                Icon(Icons.Filled.SkipNext, contentDescription = "Next lecture")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    speedIndex = (speedIndex + 1) % SPEED_STEPS.size
                                    val nextRate = SPEED_STEPS[speedIndex]
                                    webViewRef?.evaluateJavascript("window.hscSetSpeed && window.hscSetSpeed($nextRate);", null)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_speed_button")
                            ) {
                                Icon(Icons.Outlined.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(4.dp))
                                Text("${playbackSpeed}x", style = MaterialTheme.typography.labelMedium.tabularMono(), maxLines = 1)
                            }

                            TextButton(
                                onClick = { showSoundBoostPanel = !showSoundBoostPanel },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_sound_boost_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Sound Boost $sliderBoostPercent%",
                                    tint = if (sliderBoostPercent > 100) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.size(4.dp))
                                Text(
                                    text = "$sliderBoostPercent%",
                                    style = MaterialTheme.typography.labelMedium.tabularMono(),
                                    fontWeight = if (sliderBoostPercent > 100) FontWeight.Bold else FontWeight.Medium,
                                    color = if (sliderBoostPercent > 100) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }

                            TextButton(
                                onClick = {
                                    isVideoFillMode = !isVideoFillMode
                                    val mode = if (isVideoFillMode) "cover" else "contain"
                                    webViewRef?.evaluateJavascript("window.hscSetFitMode && window.hscSetFitMode('$mode');", null)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("watch_fit_fill_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AspectRatio,
                                    contentDescription = if (isVideoFillMode) "Fill screen" else "Fit video",
                                    tint = if (isVideoFillMode) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.size(4.dp))
                                Text(
                                    text = if (isVideoFillMode) "Fill" else "Fit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isVideoFillMode) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }

                            TextButton(
                                onClick = onToggleLandscape,
                                contentPadding = PaddingValues(horizontal = 8.dp),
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
                    }
                }
                HorizontalDivider(color = AcademyColors.glassBorderColor(isDark))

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
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item(key = "curriculum_header") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = AcademyColors.glassCardSurface(isDark),
                            border = BorderStroke(1.dp, AcademyColors.glassBorderColor(isDark)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                            } else if (isRefreshing) {
                                                "Playlist lectures লোড হচ্ছে..."
                                            } else {
                                                "প্লেলিস্ট লেকচার এখনো লোড হয়নি"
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
                                    SmoothProgressBar(
                                        progress = completionFraction,
                                        color = MaterialTheme.colorScheme.primary,
                                        secondaryColor = MaterialTheme.colorScheme.secondary,
                                        height = 6.dp
                                    )
                                }
                            }
                        }
                    }

                    item(key = "curriculum_actions") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = AcademyColors.glassCardSurface(isDark),
                            border = BorderStroke(1.dp, AcademyColors.glassBorderColor(isDark)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (nextContinueEpisode != null) {
                                    Button(
                                        onClick = { selectEpisodeSafely(nextContinueEpisode) },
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
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                                androidx.compose.material3.FilledTonalButton(
                                    onClick = { toggleBrowserMode() },
                                    modifier = Modifier.testTag("watch_curriculum_browser_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.OpenInBrowser,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.size(4.dp))
                                    Text(
                                        text = if (useInAppBrowserMode) "Embed" else "Browser",
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (episodes.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.AutoMirrored.Filled.PlaylistPlay,
                                title = if (isRefreshing) "লেকচার লিস্ট লোড হচ্ছে..." else "কোনো লেকচার পাওয়া যায়নি",
                                subtitle = "ইন্টারনেট অন রেখে Refresh চাপো যেন প্লেলিস্টের সব লেকচার সিরিয়াল অনুযায়ী লোড হয়।",
                                actionLabel = if (!isRefreshing) "Refresh Playlist" else null,
                                onAction = if (!isRefreshing) onRefreshEpisodes else null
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
                                onPlayEpisode = { selectEpisodeSafely(ep) },
                                onToggleWatched = { onToggleEpisodeWatched(ep.id, !ep.isWatched) }
                            )
                        }
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }

            if (!isLandscapeFullscreen && showSoundBoostPanel) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { showSoundBoostPanel = false },
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        border = BorderStroke(1.dp, AcademyColors.glassBorderColor(isDark)),
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 420.dp)
                            .padding(horizontal = 16.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {}
                            .testTag("watch_sound_boost_panel")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Sound Boost · $sliderBoostPercent%",
                                    style = MaterialTheme.typography.titleSmall.tabularMono(),
                                    fontWeight = FontWeight.Bold,
                                    color = if (sliderBoostPercent > 100) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(
                                    onClick = { showSoundBoostPanel = false },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Close sound boost"
                                    )
                                }
                            }
                            Slider(
                                value = sliderBoostPercent.toFloat(),
                                onValueChange = { raw ->
                                    val next = raw.roundToInt().coerceIn(100, 200)
                                    sliderBoostPercent = next
                                    onPreviewSoundBoost(next, true)
                                },
                                onValueChangeFinished = {
                                    onSetSoundBoostPercent(sliderBoostPercent)
                                },
                                valueRange = 100f..200f,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("watch_sound_boost_slider")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                listOf(100, 125, 150, 200).forEach { preset ->
                                    FilterChip(
                                        selected = sliderBoostPercent == preset,
                                        onClick = {
                                            sliderBoostPercent = preset
                                            onPreviewSoundBoost(preset, false)
                                            onSetSoundBoostPercent(preset)
                                        },
                                        label = {
                                            Text(
                                                text = if (preset == 100) "Normal" else "${preset}%",
                                                style = MaterialTheme.typography.labelSmall.tabularMono()
                                            )
                                        },
                                        modifier = Modifier.testTag("watch_sound_boost_preset_$preset")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "DSP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SoundBoostProfile.entries.forEach { profile ->
                                    FilterChip(
                                        selected = soundBoostProfile == profile,
                                        onClick = { onSelectSoundBoostProfile(profile) },
                                        label = {
                                            Text(
                                                text = profile.shortLabel,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        modifier = Modifier.testTag("watch_sound_profile_${profile.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatYouTubePlayerError(code: Int): String = when (code) {
    2 -> "Invalid video parameter or network interruption."
    5 -> "Player encountered a playback error on this video."
    100 -> "This lecture video was removed or marked private."
    101, 150, 152, 153 -> "This channel restricts embedded playback (error $code)."
    else -> "Video could not play inside the player (error $code)."
}

@Composable
private fun EpisodeCurriculumRow(
    episode: PlaylistEpisodeEntity,
    isPlaying: Boolean,
    onPlayEpisode: () -> Unit,
    onToggleWatched: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val checkScale by animateFloatAsState(
        targetValue = if (episode.isWatched) 1.1f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "episode_check_scale"
    )
    val rowShape = RoundedCornerShape(18.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .clickable(onClick = onPlayEpisode)
            .testTag("watch_episode_item_${episode.episodeIndex}"),
        shape = rowShape,
        color = if (isPlaying) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.56f)
        } else {
            AcademyColors.glassCardSurface(isDark)
        },
        border = BorderStroke(
            width = if (isPlaying) 1.5.dp else 1.dp,
            color = if (isPlaying) MaterialTheme.colorScheme.primary else AcademyColors.glassBorderColor(isDark)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(38.dp)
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
                            style = MaterialTheme.typography.labelLarge.tabularMono(),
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
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = "Now Playing",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (episode.durationText.isNotBlank()) {
                        Text(
                            text = episode.durationText,
                            style = MaterialTheme.typography.labelSmall.tabularMono(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleWatched,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .scale(checkScale)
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
private fun CourseHubSummaryCard(
    totalSaved: Int,
    unwatchedCount: Int,
    playlistCount: Int
) {
    HeroBannerScrimCard(
        imageRes = R.drawable.img_focus_watch_banner,
        contentDescription = "Focus Watch Anime Study Cinema",
        modifier = Modifier.testTag("watch_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ANIME STUDY CINEMA",
                        style = MaterialTheme.typography.labelSmall,
                        color = AcademyColors.cyanElectric,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Course Hub",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Surface(
                    color = Color(0xCC0B1222),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                ) {
                    Text(
                        text = "$unwatchedCount pending · $totalSaved saved · $playlistCount playlists",
                        style = MaterialTheme.typography.labelMedium.tabularMono(),
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "সব লেকচার ও প্লেলিস্ট সিরিয়াল অনুযায়ী ইন-অ্যাপ প্লেয়ারে প্লে হবে এবং পড়া শেষ করলেই ওয়াচ টাইম সেভ হবে।",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFCBD5E1)
            )
        }
    }
}

@Composable
private fun StudyVideoCard(
    video: StudyVideoEntity,
    episodes: List<PlaylistEpisodeEntity>,
    onOpenCourse: () -> Unit,
    onToggleWatched: () -> Unit,
    onDelete: () -> Unit
) {
    val watchedEpCount = remember(episodes) { episodes.count { it.isWatched } }
    val epCount = episodes.size
    val isDark = LocalIsDarkTheme.current

    val cardShape = RoundedCornerShape(20.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable(onClick = onOpenCourse)
            .testTag("watch_item_${video.id}"),
        shape = cardShape,
        color = if (video.isWatched) {
            AcademyColors.glassElevatedSurface(isDark).copy(alpha = 0.62f)
        } else {
            AcademyColors.glassCardSurface(isDark)
        },
        border = BorderStroke(1.dp, AcademyColors.glassBorderColor(isDark))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(
                        if (video.isWatched) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.outlineVariant,
                                    MaterialTheme.colorScheme.outlineVariant
                                )
                            )
                        } else {
                            AcademyColors.accentStripeBrush(isDark)
                        }
                    )
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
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
                                style = MaterialTheme.typography.labelSmall.tabularMono(),
                                color = if (video.isPlaylist) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                    SmoothProgressBar(
                        progress = watchedEpCount.toFloat() / epCount.toFloat(),
                        color = MaterialTheme.colorScheme.primary,
                        secondaryColor = MaterialTheme.colorScheme.secondary,
                        height = 5.dp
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
}

@Composable
private fun AddStudyVideoDialog(
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        url: String,
        subjectLabel: String,
        onDone: (String?) -> Unit
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf("Physics") }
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
                    onSave(title, url, selectedSubject) { err ->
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
