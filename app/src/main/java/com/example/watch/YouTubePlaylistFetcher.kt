package com.example.watch

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "YouTubePlaylistFetcher"

data class FetchedPlaylistEpisode(
    val videoId: String,
    val episodeIndex: Int,
    val title: String,
    val durationText: String = ""
)

object YouTubePlaylistFetcher {

    private const val DESKTOP_CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    suspend fun fetchPlaylistEpisodes(
        playlistId: String,
        fallbackFirstVideoId: String? = null
    ): List<FetchedPlaylistEpisode> = withContext(Dispatchers.IO) {
        val cleanId = playlistId.trim()
        if (cleanId.isEmpty()) return@withContext emptyList()

        // Strategy 1: Fetch full YouTube playlist page HTML and extract ytInitialData JSON
        val htmlResult = runCatching {
            val html = downloadText(
                urlStr = "https://www.youtube.com/playlist?list=$cleanId&hl=en",
                userAgent = DESKTOP_CHROME_UA
            )
            extractJsonFromHtml(html)?.let { json ->
                parseYtInitialDataJson(json)
            }.orEmpty()
        }.onFailure {
            Log.w(TAG, "Playlist HTML extraction failed for $cleanId: ${it.message}")
        }.getOrDefault(emptyList())

        if (htmlResult.isNotEmpty()) {
            return@withContext htmlResult
        }

        // Strategy 2: Fallback to YouTube Atom XML feed (returns latest 15 videos without JS)
        val rssResult = runCatching {
            val xml = downloadText(
                urlStr = "https://www.youtube.com/feeds/videos.xml?playlist_id=$cleanId",
                userAgent = DESKTOP_CHROME_UA
            )
            parseAtomFeedXml(xml)
        }.onFailure {
            Log.w(TAG, "Playlist Atom feed fallback failed for $cleanId: ${it.message}")
        }.getOrDefault(emptyList())

        if (rssResult.isNotEmpty()) {
            return@withContext rssResult
        }

        // Strategy 3: If offline or completely blocked, seed at least the primary video if present
        if (!fallbackFirstVideoId.isNullOrBlank()) {
            return@withContext listOf(
                FetchedPlaylistEpisode(
                    videoId = fallbackFirstVideoId,
                    episodeIndex = 1,
                    title = "Lecture 1",
                    durationText = ""
                )
            )
        }

        emptyList()
    }

    private fun downloadText(urlStr: String, userAgent: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            setRequestProperty("Cookie", "CONSENT=YES+cb; SOCS=CAI")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    internal fun extractJsonFromHtml(html: String): String? {
        val markers = listOf(
            "var ytInitialData = ",
            "window[\"ytInitialData\"] = ",
            "ytInitialData = "
        )
        for (marker in markers) {
            val idx = html.indexOf(marker)
            if (idx >= 0) {
                val jsonStart = html.indexOf('{', startIndex = idx + marker.length)
                if (jsonStart >= 0) {
                    val extracted = extractBalancedObject(html, jsonStart)
                    if (extracted != null) return extracted
                }
            }
        }
        return null
    }

    private fun extractBalancedObject(source: String, startIndex: Int): String? {
        var depth = 0
        var inString = false
        var escape = false
        for (i in startIndex until source.length) {
            val c = source[i]
            if (escape) {
                escape = false
                continue
            }
            if (c == '\\' && inString) {
                escape = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') {
                    depth++
                } else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        return source.substring(startIndex, i + 1)
                    }
                }
            }
        }
        return null
    }

    fun parseYtInitialDataJson(jsonStr: String): List<FetchedPlaylistEpisode> {
        val results = mutableListOf<FetchedPlaylistEpisode>()
        val seenVideoIds = HashSet<String>()
        try {
            val root = JSONObject(jsonStr)
            collectPlaylistRenderers(root, results, seenVideoIds)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse ytInitialData: ${e.message}")
        }
        return results
    }

    private fun collectPlaylistRenderers(
        node: Any?,
        out: MutableList<FetchedPlaylistEpisode>,
        seenIds: MutableSet<String>
    ) {
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("playlistVideoRenderer")
                if (renderer != null) {
                    val videoId = renderer.optString("videoId").trim()
                    if (videoId.isNotEmpty() && seenIds.add(videoId)) {
                        val title = extractYouTubeText(renderer.optJSONObject("title"))
                            .ifBlank { "Lecture ${out.size + 1}" }
                        val duration = extractYouTubeText(renderer.optJSONObject("lengthText"))
                        out.add(
                            FetchedPlaylistEpisode(
                                videoId = videoId,
                                episodeIndex = out.size + 1,
                                title = title,
                                durationText = duration
                            )
                        )
                    }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key != "playlistVideoRenderer") {
                        collectPlaylistRenderers(node.opt(key), out, seenIds)
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    collectPlaylistRenderers(node.opt(i), out, seenIds)
                }
            }
        }
    }

    private fun extractYouTubeText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText").trim()
        if (simple.isNotEmpty()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            val text = runs.optJSONObject(i)?.optString("text").orEmpty()
            sb.append(text)
        }
        return sb.toString().trim()
    }

    fun parseAtomFeedXml(xml: String): List<FetchedPlaylistEpisode> {
        val results = mutableListOf<FetchedPlaylistEpisode>()
        val seenIds = HashSet<String>()
        try {
            val factory = XmlPullParserFactory.newInstance().apply {
                isNamespaceAware = false
            }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var inEntry = false
            var currentTag = ""
            var entryVideoId = ""
            var entryTitle = ""

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name.orEmpty()
                        currentTag = name
                        if (name == "entry") {
                            inEntry = true
                            entryVideoId = ""
                            entryTitle = ""
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inEntry) {
                            val text = parser.text.orEmpty().trim()
                            if (text.isNotEmpty()) {
                                when (currentTag) {
                                    "yt:videoId", "videoId" -> entryVideoId = text
                                    "title" -> if (entryTitle.isEmpty()) entryTitle = text
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val name = parser.name.orEmpty()
                        if (name == "entry" && inEntry) {
                            if (entryVideoId.isNotEmpty() && seenIds.add(entryVideoId)) {
                                results.add(
                                    FetchedPlaylistEpisode(
                                        videoId = entryVideoId,
                                        episodeIndex = results.size + 1,
                                        title = entryTitle.ifBlank { "Lecture ${results.size + 1}" },
                                        durationText = ""
                                    )
                                )
                            }
                            inEntry = false
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse playlist Atom XML: ${e.message}")
        }
        return results
    }
}
