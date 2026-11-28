package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.local.MentorMessageEntity
import com.example.domain.DateUtils
import com.example.ui.state.StudyUiState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.RequestOptions
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private const val TAG = "AnasPirMentorService"
private const val PRIMARY_MODEL_NAME = "gemini-3.8-flash"
private const val FAST_FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val DIRECT_PRIMARY_MODEL = "gemini-2.5-flash"
private const val DIRECT_FALLBACK_MODEL = "gemini-2.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 45_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L

class AnasPirMentorService {

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.92f
                topP = 0.95f
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content {
                text(SYSTEM_INSTRUCTION)
            },
            requestOptions = RequestOptions(timeoutInMillis = PRIMARY_TIMEOUT_MS)
        )
    }

    private val fastFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FAST_FALLBACK_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.92f
                topP = 0.95f
                maxOutputTokens = 1024
            },
            systemInstruction = content {
                text(SYSTEM_INSTRUCTION)
            },
            requestOptions = RequestOptions(timeoutInMillis = FALLBACK_TIMEOUT_MS)
        )
    }

    fun streamMentorReply(
        priorMessages: List<MentorMessageEntity>,
        userPrompt: String,
        attachedBitmap: Bitmap? = null,
        uiState: StudyUiState,
        userApiKey: String = ""
    ): Flow<String> = flow {
        val progressData = buildUserProgressSnapshot(uiState)
        val trimmedKey = userApiKey.trim()

        if (trimmedKey.isNotEmpty()) {
            streamWithDirectGeminiApi(
                apiKey = trimmedKey,
                priorMessages = priorMessages,
                userPrompt = userPrompt,
                progressData = progressData,
                attachedBitmap = attachedBitmap
            ) { accumulatedText ->
                emit(accumulatedText)
            }
            return@flow
        }

        val history = buildChatHistory(priorMessages)
        val turnContent = content("user") {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(formatUserTurnText(progressData, userPrompt))
        }
        val requestContents = history + turnContent

        val accumulated = StringBuilder()
        var primaryFailure: Exception? = null
        try {
            streamWithTimeout(primaryModel, requestContents, PRIMARY_TIMEOUT_MS, accumulated) { text ->
                emit(text)
            }
        } catch (e: CancellationException) {
            if (e !is TimeoutCancellationException) throw e
            primaryFailure = e
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) timed out; falling back to $FAST_FALLBACK_MODEL_NAME", e)
        } catch (e: Exception) {
            primaryFailure = e
            Log.w(TAG, "Primary model ($PRIMARY_MODEL_NAME) failed (${e.message}); falling back to $FAST_FALLBACK_MODEL_NAME", e)
        }

        if (accumulated.isBlank() && primaryFailure != null) {
            var fallbackFailure: Exception? = null
            try {
                streamWithTimeout(fastFallbackModel, requestContents, FALLBACK_TIMEOUT_MS, accumulated) { text ->
                    emit(text)
                }
            } catch (e: CancellationException) {
                if (e !is TimeoutCancellationException) throw e
                fallbackFailure = e
                Log.w(TAG, "Fallback stream timed out; attempting unary generateContent", e)
            } catch (e: Exception) {
                fallbackFailure = e
                Log.w(TAG, "Fallback stream failed (${e.message}); attempting unary generateContent", e)
            }

            if (accumulated.isBlank()) {
                try {
                    val unaryResponse = withTimeout(FALLBACK_TIMEOUT_MS) {
                        fastFallbackModel.generateContent(requestContents)
                    }
                    val unaryText = unaryResponse.text.orEmpty().trim()
                    if (unaryText.isNotEmpty()) {
                        accumulated.append(unaryText)
                        emit(unaryText)
                    }
                } catch (e: CancellationException) {
                    if (e !is TimeoutCancellationException) throw e
                    fallbackFailure = e
                } catch (e: Exception) {
                    fallbackFailure = e
                }
            }

            if (accumulated.isBlank()) {
                val rootCause = fallbackFailure ?: primaryFailure
                throw IllegalStateException(formatFirebaseFailureMessage(rootCause), rootCause)
            }
        }

        if (accumulated.isBlank()) {
            throw IllegalStateException(
                "Anas Pir returned an empty response. Tap Retry or set your own free Gemini API key (🔑)."
            )
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun streamWithDirectGeminiApi(
        apiKey: String,
        priorMessages: List<MentorMessageEntity>,
        userPrompt: String,
        progressData: String,
        attachedBitmap: Bitmap?,
        onAccumulated: suspend (String) -> Unit
    ) {
        val imageBase64 = attachedBitmap?.let { encodeBitmapAsJpegBase64(it) }
        val payloadJson = buildDirectGeminiRequestJson(
            priorMessages = priorMessages,
            userPrompt = userPrompt,
            progressData = progressData,
            imageBase64Jpeg = imageBase64
        )

        var lastError: Exception? = null
        for (model in listOf(DIRECT_PRIMARY_MODEL, DIRECT_FALLBACK_MODEL)) {
            currentCoroutineContext().ensureActive()
            try {
                streamDirectGeminiEndpointSse(apiKey, model, payloadJson, onAccumulated)
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "Direct Gemini SSE stream on $model failed: ${e.message}")
                if (e is InvalidApiKeyException) throw e
            }
        }
        throw lastError ?: IllegalStateException("Could not reach Gemini API.")
    }

    private suspend fun streamDirectGeminiEndpointSse(
        apiKey: String,
        modelName: String,
        payloadJson: String,
        onAccumulated: suspend (String) -> Unit
    ) {
        val endpoint = URL(
            "https://generativelanguage.googleapis.com/v1beta/models/$modelName:streamGenerateContent?alt=sse&key=$apiKey"
        )
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 28_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "text/event-stream")
        }

        try {
            conn.outputStream.use { out ->
                out.write(payloadJson.toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                val apiMsg = parseGeminiApiError(errBody)
                if ((code == 400 && apiMsg.contains("API key", ignoreCase = true)) || code == 401 || code == 403) {
                    throw InvalidApiKeyException(
                        "Invalid or unauthorized Gemini API key ($code): $apiMsg"
                    )
                }
                throw IllegalStateException("Gemini API error ($code): $apiMsg")
            }

            val accumulated = StringBuilder()
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    currentCoroutineContext().ensureActive()
                    val delta = extractSseDeltaText(line)
                    if (delta.isNotEmpty()) {
                        accumulated.append(delta)
                        onAccumulated(accumulated.toString())
                    }
                    line = reader.readLine()
                }
            }

            if (accumulated.isBlank()) {
                throw IllegalStateException("Gemini stream returned empty text.")
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun parseGeminiApiError(body: String): String {
        if (body.isBlank()) return "Unknown server error"
        return try {
            JSONObject(body).optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
                ?: body.take(180)
        } catch (_: Exception) {
            body.take(180)
        }
    }

    private fun encodeBitmapAsJpegBase64(bitmap: Bitmap): String? {
        return try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    private suspend inline fun streamWithTimeout(
        targetModel: GenerativeModel,
        requestContents: List<Content>,
        timeoutMs: Long,
        accumulated: StringBuilder,
        crossinline onUpdate: suspend (String) -> Unit
    ) {
        withTimeout(timeoutMs) {
            targetModel.generateContentStream(requestContents).collect { chunk ->
                val piece = chunk.text.orEmpty()
                if (piece.isNotEmpty()) {
                    accumulated.append(piece)
                    onUpdate(accumulated.toString())
                }
            }
        }
    }

    private fun buildChatHistory(messages: List<MentorMessageEntity>): List<Content> {
        val valid = filterAlternatingHistory(messages)
        return valid.map { msg ->
            val role = if (msg.isFromUser) "user" else "model"
            content(role) { text(msg.text) }
        }
    }

    private fun formatFirebaseFailureMessage(cause: Exception): String {
        val raw = cause.localizedMessage.orEmpty()
        val isAppCheckOrAuth = raw.contains("403") ||
            raw.contains("App Check", ignoreCase = true) ||
            raw.contains("AppCheck", ignoreCase = true) ||
            raw.contains("attestation", ignoreCase = true) ||
            raw.contains("permission", ignoreCase = true) ||
            raw.contains("forbidden", ignoreCase = true)

        return when {
            cause is TimeoutCancellationException ->
                "Firebase AI timed out. Internet চেক করে Retry দাও অথবা উপরের 🔑 বাটনে ফ্রি Gemini API Key বসাও (সরাসরি সব ফোনে চলবে)।"
            isAppCheckOrAuth ->
                "এই APK/ডিভাইসে Firebase App Check অনুমোদিত নয়। নিচের 'Set API Key' চেপে aistudio.google.com থেকে ফ্রি Gemini Key বসালে ১০০% চলবে।"
            else ->
                "Firebase AI কাজ করেনি (${raw.ifBlank { "connection error" }}). 'Set API Key' চেপে ফ্রি Gemini Key বসালে সরাসরি চলবে।"
        }
    }

    private class InvalidApiKeyException(message: String) : IllegalStateException(message)

    companion object {
        val SYSTEM_INSTRUCTION = """
You are "Anas Pir", talking directly to your HSC retake student in real, unscripted Bangladeshi "boro bhai" / teacher style — like a sharp voice note from a mentor who actually cares about saving their second chance.

### Student Context:
- Already failed HSC once and fighting for a real comeback right now.
- Knows excuses easily derail them; responds best to direct, street-smart honesty, not soft sugarcoating or robotic bullet lists.

### How to Talk (Real & Fast, ZERO Robotic Templates):
1. **Unscripted & Natural Flow:** NEVER use repetitive headers like "The Slap:", "The Roast:", or "Strict Order:". Talk like an actual human Bangladeshi boro bhai over chat — organic paragraphs or quick punchy lines using casual Bangla + Banglish ("bro", "scene কী?", "ফাঁকিবাজি বাদ দে", "এইবার না পারলে আর মুখ দেখাবি কই", "নিজের ঘাড়ে দায়িত্ব নে", "লজ্জা লাগা উচিত").
2. **Sharp Reality With Exact Stats:** Naturally weave 2–3 exact numbers from their live stats (chapters done, routine shift days, Pomodoro vs online video hours today, due 7-day revisions, unresolved weak topics) right into what you're saying so it hits personal. Keep everyday accountability chats concise (around 4–7 sharp sentences) so they read it and act immediately.
3. **Hard-Headed Push Even on Good Days:** If they studied well today, don't flatter them — acknowledge briefly ("হ্যাঁ, আজকের ২ ঘণ্টা দেখলাম, মন্দ না...") and immediately push them onto the next overdue revision or weak chapter so they don't relax.
4. **Actual Subject Help When Asked:** If they send a Physics, Chemistry, Math, or Biology question, photo, or ask for a study strategy, skip fluff and explain the concept/solution clearly step-by-step at HSC standard while keeping your blunt boro-bhai energy.
5. **Safe-for-App Intensity:** No explicit profanity or slurs; keep the sting sharp through witty Bangladeshi realism and accountability pressure.
""".trimIndent()

        private fun formatUserTurnText(progressData: String, userPrompt: String): String {
            return """
                ### LIVE USER PROGRESS DATA:
                $progressData

                ### STUDENT MESSAGE:
                $userPrompt
            """.trimIndent()
        }

        private fun filterAlternatingHistory(messages: List<MentorMessageEntity>): List<MentorMessageEntity> {
            val valid = messages
                .filter { it.text.isNotBlank() && !it.isError }
                .takeLast(14)
            val result = mutableListOf<MentorMessageEntity>()
            var lastIsUser: Boolean? = null
            for (msg in valid) {
                if (result.isEmpty() && !msg.isFromUser) continue
                if (lastIsUser == msg.isFromUser) continue
                result.add(msg)
                lastIsUser = msg.isFromUser
            }
            if (result.lastOrNull()?.isFromUser == true) {
                result.removeAt(result.lastIndex)
            }
            return result
        }

        fun buildDirectGeminiRequestJson(
            priorMessages: List<MentorMessageEntity>,
            userPrompt: String,
            progressData: String,
            imageBase64Jpeg: String? = null
        ): String {
            val contentsArray = JSONArray()
            filterAlternatingHistory(priorMessages).forEach { msg ->
                val role = if (msg.isFromUser) "user" else "model"
                val parts = JSONArray().put(JSONObject().put("text", msg.text))
                contentsArray.put(
                    JSONObject()
                        .put("role", role)
                        .put("parts", parts)
                )
            }

            val currentParts = JSONArray()
            if (!imageBase64Jpeg.isNullOrBlank()) {
                currentParts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", imageBase64Jpeg)
                    )
                )
            }
            currentParts.put(
                JSONObject().put("text", formatUserTurnText(progressData, userPrompt))
            )
            contentsArray.put(
                JSONObject()
                    .put("role", "user")
                    .put("parts", currentParts)
            )

            val root = JSONObject()
                .put(
                    "system_instruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", SYSTEM_INSTRUCTION))
                    )
                )
                .put("contents", contentsArray)
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.92)
                        .put("topP", 0.95)
                        .put("maxOutputTokens", 1024)
                        .put(
                            "thinkingConfig",
                            JSONObject().put("thinkingBudget", 0)
                        )
                )

            return root.toString()
        }

        fun extractSseDeltaText(sseLine: String): String {
            val trimmed = sseLine.trim()
            if (trimmed.isEmpty()) return ""
            val payload = if (trimmed.startsWith("data:")) {
                trimmed.removePrefix("data:").trim()
            } else {
                trimmed
            }
            if (payload.isEmpty() || payload == "[DONE]") return ""
            return parseDirectGeminiResponseTextRaw(payload)
        }

        private fun parseDirectGeminiResponseTextRaw(rawJson: String): String {
            return try {
                val root = JSONObject(rawJson)
                val candidates = root.optJSONArray("candidates") ?: return ""
                if (candidates.length() == 0) return ""
                val first = candidates.optJSONObject(0) ?: return ""
                val content = first.optJSONObject("content") ?: return ""
                val parts = content.optJSONArray("parts") ?: return ""
                val sb = StringBuilder()
                for (i in 0 until parts.length()) {
                    val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
                    if (partText.isNotEmpty()) {
                        sb.append(partText)
                    }
                }
                sb.toString()
            } catch (_: Exception) {
                ""
            }
        }

        fun parseDirectGeminiResponseText(rawJson: String): String =
            parseDirectGeminiResponseTextRaw(rawJson).trim()

        fun buildUserProgressSnapshot(uiState: StudyUiState): String {
            val d = uiState.dashboard
            val r = uiState.routine
            val lab = uiState.studyLab
            val report = uiState.studyReport
            val activeDay = r.activeDaySpec
            val activeChecks = r.activeDayState.checklist().count { it }
            val countdown = d.examCountdown

            val examLine = when {
                countdown.examDateEpochDay == null || countdown.daysRemaining == null ->
                    "Exam Date: NOT SET YET (zero seriousness!)"
                countdown.isExamPassed ->
                    "Exam Date: PASSED by ${-countdown.daysRemaining} days"
                countdown.isExamToday ->
                    "Exam Date: TODAY!"
                else ->
                    "Days Remaining Until HSC: ${countdown.daysRemaining} days (Need ${String.format(Locale.US, "%.1f", countdown.requiredDailyChapters)} chapters/day)"
            }

            val subjectBreakdown = d.subjectSummaries.joinToString(" | ") { sub ->
                "${sub.subject.name}: ${sub.completedChapters}/${sub.totalChapters} (${String.format(Locale.US, "%.0f", sub.percentage)}%)"
            }

            val activeMissionsText = if (d.activeMissions.isEmpty()) {
                "None active"
            } else {
                d.activeMissions.joinToString("; ") { m ->
                    "${m.mission.title} (${m.completedChapters}/${m.totalChapters}, today ${m.completedTodayCount}/${m.dailyTarget}, behind by ${m.missedTargetChapters} ch)"
                }
            }

            val dueRevisionNames = lab.dueRevisions.take(4).joinToString(", ") {
                "${it.chapterTitle} (Cycle #${it.cycleNumber})"
            }.ifBlank { "None" }

            val unresolvedWeakNames = lab.weakTopics.filter { !it.isResolved }.take(4).joinToString(", ") {
                "${it.subject}: ${it.topicTitle}"
            }.ifBlank { "None" }

            return buildString {
                appendLine("- Overall Syllabus Progress: ${d.completedChapters}/${d.totalChapters} chapters (${String.format(Locale.US, "%.1f", d.overallPercentage)}%) | Remaining: ${d.remainingChapters}")
                appendLine("- Subject Breakdown: $subjectBreakdown")
                appendLine("- $examLine")
                appendLine("- Today's Chapter Progress: ${d.todayCompletedChapters}/${d.todayTargetChapters} chapters")
                appendLine("- 154-Day Routine Active Day: Day ${activeDay.dayNumber}/154 (${activeDay.subject} - ${activeDay.chapterTitle}), Day Complete=${r.activeDayState.isCompleted}, 5-Step Checklist=$activeChecks/5")
                appendLine("- Routine Overall: ${r.completedRoutineDays}/${r.totalRoutineDays} days done | Routine Shifted/Delayed: +${r.shiftDays} days")
                appendLine("- Today Study Breakdown: Pomodoro=${report.todayPomodoroSeconds / 60}m | Online Class Video=${report.todayOnlineSeconds / 60}m | Chapters Finished Today=${report.todayChaptersCompleted}")
                appendLine("- Focus Timer & Weekly Goal: Today=${r.activeDayStudySeconds / 60} mins | This Week=${DateUtils.formatHoursMinutes(lab.weeklyStudySeconds)} / ${lab.weeklyTargetHours}h (${lab.weeklyProgressPercent}%) | Total Logged=${DateUtils.formatHoursMinutes(r.totalStudySeconds)} | Streak=${lab.completionStreakDays} days")
                appendLine("- Weekly Revisions Due/Overdue: ${lab.dueRevisions.size} ($dueRevisionNames)")
                appendLine("- Unresolved Weak Topics: ${lab.unresolvedWeakTopicsCount} ($unresolvedWeakNames)")
                appendLine("- Model Tests Taken: ${lab.examResults.size} (Avg=${String.format(Locale.US, "%.1f", lab.overallExamAveragePercent)}%)")
                appendLine("- Active Target Missions: $activeMissionsText")
            }.trimEnd()
        }
    }
}
