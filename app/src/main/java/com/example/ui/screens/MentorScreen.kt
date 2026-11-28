package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.graphics.scale
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.MentorMessageEntity
import com.example.domain.DateUtils
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.formatPercent
import com.example.ui.state.MentorUiState
import com.example.ui.state.StudyUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max

private data class QuickRoastPrompt(
    val id: String,
    val label: String,
    val prompt: String
)

private val QUICK_PROMPTS = listOf(
    QuickRoastPrompt(
        id = "reality_check",
        label = "🔥 Reality Check",
        prompt = "আমার লাইভ অ্যাপের প্রোগ্রেস দেখে এখনই একটা ব্রুটাল রিয়ালিটি চেক দাও। কোনো মজা না।"
    ),
    QuickRoastPrompt(
        id = "no_focus",
        label = "😴 পড়তে মন বসছে না",
        prompt = "পড়তে মন বসছে না, খালি ফোন চাপি আর সময় নষ্ট করি। আমাকে সোজা লাইনে আনার ডোজ দাও।"
    ),
    QuickRoastPrompt(
        id = "weak_rev",
        label = "⚠️ Weak Topics & Revisions",
        prompt = "আমার Due Revision আর Weak Topics দেখে বলো কোনটা নিয়ে এখনই বসব?"
    ),
    QuickRoastPrompt(
        id = "routine_fix",
        label = "📅 রুটিন শিফট মেরামত",
        prompt = "আমার রুটিনের শিফট আর আজকের টার্গেট দেখে একটা কড়া comeback plan অর্ডার করো।"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MentorScreen(
    uiState: StudyUiState,
    messages: List<MentorMessageEntity>,
    mentorUiState: MentorUiState,
    onSendMessage: (String, Bitmap?) -> Unit,
    onRequestRealityCheck: () -> Unit,
    onRetryLastMessage: () -> Unit = onRequestRealityCheck,
    onClearChat: () -> Unit,
    onDismissError: () -> Unit,
    onSaveGeminiApiKey: (String) -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }

    val isBusy = mentorUiState is MentorUiState.Loading || mentorUiState is MentorUiState.Streaming
    val hasCustomKey = uiState.userGeminiApiKey.isNotBlank()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = withContext(Dispatchers.IO) {
                    decodeScaledBitmap(context, uri, maxDimension = 1024)
                }
                if (decoded != null) {
                    attachedBitmap = decoded
                }
            }
        }
    }

    LaunchedEffect(messages.size, mentorUiState) {
        val lastIdx = when {
            mentorUiState is MentorUiState.Streaming || mentorUiState is MentorUiState.Loading -> messages.size
            messages.isNotEmpty() -> messages.size - 1
            else -> -1
        }
        if (lastIdx >= 0) {
            listState.animateScrollToItem(lastIdx)
        }
    }

    if (showClearDialog) {
        ConfirmActionDialog(
            title = "Clear Chat History?",
            message = "This will delete your local conversation history with Anas Pir.",
            confirmLabel = "Clear",
            isDestructive = true,
            onConfirm = {
                onClearChat()
                showClearDialog = false
            },
            onDismiss = { showClearDialog = false }
        )
    }

    if (showApiKeyDialog) {
        GeminiApiKeyDialog(
            currentKey = uiState.userGeminiApiKey,
            onSave = { newKey ->
                onSaveGeminiApiKey(newKey)
                onDismissError()
                showApiKeyDialog = false
            },
            onDismiss = { showApiKeyDialog = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("mentor_screen")
    ) {
        TopAppBar(
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.errorContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Anas Pir",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (hasCustomKey) "Personal Gemini Key • Direct Mode" else "Zero Excuses • HSC Comeback AI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasCustomKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mentor_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = { showApiKeyDialog = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mentor_api_key_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Key,
                        contentDescription = "Configure Gemini API key",
                        tint = if (hasCustomKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mentor_clear_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Clear chat"
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )

        // Live Progress Strip (synced straight to {{user_progress_data}})
        LiveMentorStatsStrip(uiState = uiState)
        HorizontalDivider()

        // Messages List
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .testTag("mentor_messages_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (messages.isEmpty() && mentorUiState is MentorUiState.Idle) {
                    item {
                        EmptyMentorIntroCard(
                            uiState = uiState,
                            onRequestRealityCheck = onRequestRealityCheck
                        )
                    }
                }

                items(
                    items = messages,
                    key = { "mentor_msg_${it.id}" }
                ) { msg ->
                    MentorMessageBubble(
                        text = msg.text,
                        isFromUser = msg.isFromUser,
                        hasImage = msg.hasImage,
                        isStreaming = false
                    )
                }

                if (mentorUiState is MentorUiState.Loading) {
                    item(key = "mentor_loading") {
                        MentorLoadingBubble()
                    }
                }

                if (mentorUiState is MentorUiState.Streaming) {
                    item(key = "mentor_streaming") {
                        MentorMessageBubble(
                            text = mentorUiState.text,
                            isFromUser = false,
                            hasImage = false,
                            isStreaming = true
                        )
                    }
                }
            }
        }

        // Error Banner (transparent error propagation + direct 1-tap API key option)
        if (mentorUiState is MentorUiState.Error) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("mentor_error_banner"),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = mentorUiState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showApiKeyDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mentor_set_key_from_error_button")
                        ) {
                            Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Set API Key", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                onDismissError()
                                onRetryLastMessage()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mentor_retry_button")
                        ) {
                            Text("Retry", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Quick Roast Prompts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QUICK_PROMPTS.forEach { item ->
                AssistChip(
                    onClick = {
                        if (!isBusy) {
                            onSendMessage(item.prompt, null)
                        }
                    },
                    enabled = !isBusy,
                    label = { Text(item.label, maxLines = 1) },
                    modifier = Modifier.testTag("mentor_chip_${item.id}")
                )
            }
        }

        // Attached Image Preview
        attachedBitmap?.let { bmp ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Attached study problem image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
                Text(
                    text = "Problem image attached",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { attachedBitmap = null },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Remove attached image"
                    )
                }
            }
        }

        HorizontalDivider()

        // Composer Row
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mentor_attach_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = "Attach study problem photo",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Anas Pir-কে বলো বা প্রশ্ন লেখো...") },
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (!isBusy && (inputText.isNotBlank() || attachedBitmap != null)) {
                                val textToSend = inputText
                                val bmpToSend = attachedBitmap
                                inputText = ""
                                attachedBitmap = null
                                onSendMessage(textToSend, bmpToSend)
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mentor_chat_input")
                )

                IconButton(
                    onClick = {
                        val textToSend = inputText
                        val bmpToSend = attachedBitmap
                        inputText = ""
                        attachedBitmap = null
                        onSendMessage(textToSend, bmpToSend)
                    },
                    enabled = !isBusy && (inputText.isNotBlank() || attachedBitmap != null),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(
                            if (!isBusy && (inputText.isNotBlank() || attachedBitmap != null))
                                MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .testTag("mentor_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        tint = if (!isBusy && (inputText.isNotBlank() || attachedBitmap != null))
                            MaterialTheme.colorScheme.onError
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveMentorStatsStrip(uiState: StudyUiState) {
    val d = uiState.dashboard
    val r = uiState.routine
    val lab = uiState.studyLab
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mentor_live_stats_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatPill("Syllabus", formatPercent(d.overallPercentage))
            StatPill("Routine", "${DateUtils.toBnNum(r.completedRoutineDays)}/${DateUtils.toBnNum(r.totalRoutineDays)}")
            StatPill("Streak", "${DateUtils.toBnNum(lab.completionStreakDays)}d")
            StatPill("Shift", "+${DateUtils.toBnNum(r.shiftDays)}d", highlightError = r.shiftDays > 0)
            StatPill("Due Rev", DateUtils.toBnNum(lab.dueRevisions.size), highlightError = lab.dueRevisions.isNotEmpty())
            StatPill("Weak", DateUtils.toBnNum(lab.unresolvedWeakTopicsCount), highlightError = lab.unresolvedWeakTopicsCount > 0)
        }
    }
}

@Composable
private fun StatPill(
    label: String,
    value: String,
    highlightError: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlightError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (highlightError) MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$label:",
                style = MaterialTheme.typography.labelSmall,
                color = if (highlightError) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (highlightError) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun EmptyMentorIntroCard(
    uiState: StudyUiState,
    onRequestRealityCheck: () -> Unit
) {
    val d = uiState.dashboard
    val r = uiState.routine
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.32f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mentor_empty_intro_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalFireDepartment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Anas Pir • Brutal Accountability AI",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "কোনো মজা বা চিনিমাখানো কথা হবে না। তোমার লাইভ ${d.completedChapters}/${d.totalChapters} অধ্যায়, রুটিন Day ${DateUtils.toBnNum(r.activeDaySpec.dayNumber)} (${r.activeDaySpec.chapterTitle}) ও ${r.shiftDays} দিন শিফট-এর ডেটা ধরে এখনই আসল অবস্থা শুনবে?",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Button(
                onClick = onRequestRealityCheck,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mentor_reality_check_cta")
            ) {
                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Get Brutal Reality Check Now")
            }
        }
    }
}

@Composable
private fun MentorMessageBubble(
    text: String,
    isFromUser: Boolean,
    hasImage: Boolean,
    isStreaming: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isFromUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 540.dp),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isFromUser) 16.dp else 4.dp,
                bottomEnd = if (isFromUser) 4.dp else 16.dp
            ),
            color = if (isFromUser) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surface,
            border = if (isFromUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isFromUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isStreaming) "Anas Pir (typing...)" else "Anas Pir",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else if (hasImage) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Photo attached",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isFromUser) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun MentorLoadingBubble() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = "Anas Pir তোমার ডেটা চেক করছে...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun decodeScaledBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
    return try {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val largest = max(info.size.width, info.size.height)
                if (largest > maxDimension) {
                    val scale = maxDimension.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
                decoder.isMutableRequired = true
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } ?: return null

        val largest = max(raw.width, raw.height)
        if (largest <= maxDimension) return raw
        val ratio = maxDimension.toFloat() / largest.toFloat()
        raw.scale(
            (raw.width * ratio).toInt().coerceAtLeast(1),
            (raw.height * ratio).toInt().coerceAtLeast(1)
        )
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun GeminiApiKeyDialog(
    currentKey: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var keyDraft by remember(currentKey) { mutableStateOf(currentKey) }
    var revealKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("mentor_api_key_dialog"),
        title = { Text("Anas Pir AI Key (Direct Mode)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "যদি APK সরাসরি ফোনে ইনস্টল করে Firebase AI কাজ না করে, তাহলে aistudio.google.com/apikey থেকে তোমার ফ্রি Gemini API Key এনে এখানে সেভ করো। এটি শুধু তোমার ফোনে লোকালি সেভ থাকবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = keyDraft,
                    onValueChange = { keyDraft = it },
                    label = { Text("Gemini API Key (AIza...)") },
                    placeholder = { Text("AIzaSy...") },
                    singleLine = true,
                    visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { revealKey = !revealKey }) {
                            Text(if (revealKey) "Hide" else "Show")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mentor_api_key_input")
                )
                if (currentKey.isNotBlank()) {
                    TextButton(
                        onClick = { onSave("") },
                        modifier = Modifier.testTag("mentor_api_key_clear_button")
                    ) {
                        Text("Clear saved key (use Firebase default)")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(keyDraft.trim()) },
                modifier = Modifier.testTag("mentor_api_key_save_button")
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
