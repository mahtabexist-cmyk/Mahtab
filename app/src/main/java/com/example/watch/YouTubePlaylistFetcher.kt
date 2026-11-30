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
private const val MAX_CONTINUATION_PAGES = 100

data class FetchedPlaylistEpisode(
    val videoId: String,
    val episodeIndex: Int,
    val title: String,
    val durationText: String = ""
)

enum class PlaylistFetchFailureReason {
    INVALID_PLAYLIST_ID,
    PRIVATE_OR_UNAVAILABLE,
    NETWORK_ERROR,
    PARSE_ERROR
}

sealed class PlaylistFetchResult {
    data class Success(
        val episodes: List<FetchedPlaylistEpisode>,
        val playlistTitle: String? = null
    ) : PlaylistFetchResult()

    data class Failure(
        val reason: PlaylistFetchFailureReason,
        val message: String
    ) : PlaylistFetchResult()
}

internal data class ParsedPlaylistPage(
    val episodes: List<FetchedPlaylistEpisode>,
    val continuationToken: String?,
    val playlistTitle: String? = null,
    val unavailableMessage: String? = null
)

object YouTubePlaylistFetcher {

    private const val DESKTOP_CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    private const val MOBILE_CHROME_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    private const val ANDROID_YT_UA =
        "com.google.android.youtube/19.29.37 (Linux; U; Android 14) gzip"
    private const val DEFAULT_INNERTUBE_CLIENT_VERSION = "2.20250101.00.00"
    private const val ANDROID_CLIENT_VERSION = "19.29.37"
    private const val CONSENT_COOKIES =
        "CONSENT=YES+cb.20210328-17-p0.en+FX+999; SOCS=CAESEwgDEgk0ODE3Nzk3MjQaAmVuIAEaBgiA_LyaBg; PREF=hl=en&gl=US"

    private val INNERTUBE_KEY_REGEX = Regex("\"INNERTUBE_API_KEY\"\\s*:\\s*\"([^\"]+)\"")
    private val CLIENT_VERSION_REGEX = Regex("\"INNERTUBE_CLIENT_VERSION\"\\s*:\\s*\"([^\"]+)\"")
    private val YT_INITIAL_DATA_OBJECT_REGEX = Regex(
        "(?:var\\s+|window\\s*\\[\\s*['\"]ytInitialData['\"]\\s*\\]\\s*=\\s*|ytInitialData\\s*=\\s*)\\{"
    )
    private val YT_INITIAL_DATA_JSON_PARSE_REGEX = Regex(
        "(?:var\\s+|window\\s*\\[\\s*['\"]ytInitialData['\"]\\s*\\]\\s*=\\s*|ytInitialData\\s*=\\s*)JSON\\.parse\\(\\s*(['\"])"
    )

    suspend fun fetchPlaylistEpisodes(
        playlistId: String,
        fallbackFirstVideoId: String? = null
    ): List<FetchedPlaylistEpisode> {
        return when (val result = fetchPlaylistResult(playlistId, fallbackFirstVideoId)) {
            is PlaylistFetchResult.Success -> result.episodes
            is PlaylistFetchResult.Failure -> emptyList()
        }
    }

    suspend fun fetchPlaylistResult(
        playlistId: String,
        fallbackFirstVideoId: String? = null
    ): PlaylistFetchResult = withContext(Dispatchers.IO) {
        val cleanId = playlistId.trim()
        if (cleanId.isEmpty()) {
            return@withContext PlaylistFetchResult.Failure(
                reason = PlaylistFetchFailureReason.INVALID_PLAYLIST_ID,
                message = "Invalid playlist ID."
            )
        }

        var networkFailure: Throwable? = null
        var bestEpisodes: List<FetchedPlaylistEpisode> = emptyList()
        var bestTitle: String? = null
        var unavailableMessage: String? = null

        fun considerCandidate(episodes: List<FetchedPlaylistEpisode>, title: String?) {
            if (episodes.size > bestEpisodes.size) {
                bestEpisodes = episodes
                if (!title.isNullOrBlank()) {
                    bestTitle = title
                }
            } else if (bestTitle.isNullOrBlank() && !title.isNullOrBlank()) {
                bestTitle = title
            }
        }

        // Strategy 1A: Fetch Desktop YouTube playlist HTML + paginate via youtubei/v1/browse
        val htmlText = runCatching {
            downloadText(
                urlStr = "https://www.youtube.com/playlist?list=$cleanId&hl=en&persist_hl=1",
                userAgent = DESKTOP_CHROME_UA
            )
        }.onFailure {
            networkFailure = it
            Log.w(TAG, "Playlist HTML download failed for $cleanId: ${it.message}")
        }.getOrNull()

        var resolvedConfig = htmlText?.let { extractInnertubeConfig(it) }

        if (htmlText != null) {
            val initialJson = extractJsonFromHtml(htmlText)
            if (initialJson != null) {
                val (episodes, title, unavailable) = collectPaginatedFromJson(
                    initialJson = initialJson,
                    playlistId = cleanId,
                    apiKey = resolvedConfig?.first,
                    clientVersion = resolvedConfig?.second ?: DEFAULT_INNERTUBE_CLIENT_VERSION,
                    useAndroidClient = false
                )
                if (unavailable != null && episodes.isEmpty()) {
                    unavailableMessage = unavailable
                }
                considerCandidate(episodes, title)
            }
        }

        // Strategy 1B: Try Mobile playlist HTML (`m.youtube.com`) if desktop HTML missed or consent-blocked
        if (bestEpisodes.size <= 15) {
            val mobileHtml = runCatching {
                downloadText(
                    urlStr = "https://m.youtube.com/playlist?list=$cleanId&hl=en&persist_hl=1",
                    userAgent = MOBILE_CHROME_UA
                )
            }.onFailure {
                if (networkFailure == null) networkFailure = it
                Log.w(TAG, "Mobile playlist HTML failed for $cleanId: ${it.message}")
            }.getOrNull()

            if (mobileHtml != null) {
                if (resolvedConfig == null) {
                    resolvedConfig = extractInnertubeConfig(mobileHtml)
                }
                val mobileJson = extractJsonFromHtml(mobileHtml)
                if (mobileJson != null) {
                    val (episodes, title, unavailable) = collectPaginatedFromJson(
                        initialJson = mobileJson,
                        playlistId = cleanId,
                        apiKey = resolvedConfig?.first,
                        clientVersion = resolvedConfig?.second ?: DEFAULT_INNERTUBE_CLIENT_VERSION,
                        useAndroidClient = false
                    )
                    if (unavailable != null && episodes.isEmpty()) {
                        unavailableMessage = unavailable
                    }
                    considerCandidate(episodes, title)
                }
            }
        }

        // Strategy 1C: Direct InnerTube youtubei/v1/browse ("VL$cleanId") with WEB + ANDROID clients
        if (bestEpisodes.size <= 15) {
            if (resolvedConfig == null) {
                resolvedConfig = fetchHomepageInnertubeConfig()
                    ?: fetchEmbedInnertubeConfig(fallbackFirstVideoId)
            }
            val webBrowseResult = runCatching {
                fetchViaInnertubeBrowse(
                    playlistId = cleanId,
                    apiKey = resolvedConfig?.first,
                    clientVersion = resolvedConfig?.second ?: DEFAULT_INNERTUBE_CLIENT_VERSION,
                    useAndroidClient = false
                )
            }.onFailure {
                if (networkFailure == null) networkFailure = it
                Log.w(TAG, "WEB InnerTube browse failed for $cleanId: ${it.message}")
            }.getOrNull()

            if (webBrowseResult != null) {
                if (webBrowseResult.unavailableMessage != null && webBrowseResult.episodes.isEmpty()) {
                    unavailableMessage = webBrowseResult.unavailableMessage
                }
                considerCandidate(webBrowseResult.episodes, webBrowseResult.playlistTitle)
            }

            if (bestEpisodes.size <= 15) {
                val androidBrowseResult = runCatching {
                    fetchViaInnertubeBrowse(
                        playlistId = cleanId,
                        apiKey = resolvedConfig?.first,
                        clientVersion = ANDROID_CLIENT_VERSION,
                        useAndroidClient = true
                    )
                }.onFailure {
                    Log.w(TAG, "ANDROID InnerTube browse failed for $cleanId: ${it.message}")
                }.getOrNull()

                if (androidBrowseResult != null) {
                    considerCandidate(androidBrowseResult.episodes, androidBrowseResult.playlistTitle)
                }
            }
        }

        if (bestEpisodes.size > 15) {
            return@withContext PlaylistFetchResult.Success(
                episodes = bestEpisodes,
                playlistTitle = bestTitle
            )
        }

        // Strategy 2: Atom XML feed (returns up to 15 entries; also provides a seed videoId for watch-page/next API!)
        val rssResult = runCatching {
            val xml = downloadText(
                urlStr = "https://www.youtube.com/feeds/videos.xml?playlist_id=$cleanId",
                userAgent = DESKTOP_CHROME_UA
            )
            parseAtomFeedXml(xml)
        }.onFailure {
            if (networkFailure == null) networkFailure = it
            Log.w(TAG, "Playlist Atom feed fallback failed for $cleanId: ${it.message}")
        }.getOrDefault(emptyList())

        considerCandidate(rssResult, null)

        // Strategy 3: Watch page & InnerTube /youtubei/v1/next (returns playlistPanelRenderer with 200+ items + continuations)
        val seedVideoId = bestEpisodes.firstOrNull()?.videoId
            ?: rssResult.firstOrNull()?.videoId
            ?: fallbackFirstVideoId?.takeIf { it.isNotBlank() }

        if (seedVideoId != null && bestEpisodes.size <= 15) {
            if (resolvedConfig == null) {
                resolvedConfig = fetchEmbedInnertubeConfig(seedVideoId)
            }

            val nextApiResult = runCatching {
                fetchViaInnertubeNext(
                    playlistId = cleanId,
                    seedVideoId = seedVideoId,
                    apiKey = resolvedConfig?.first,
                    clientVersion = resolvedConfig?.second ?: DEFAULT_INNERTUBE_CLIENT_VERSION,
                    useAndroidClient = false
                )
            }.onFailure {
                Log.w(TAG, "WEB InnerTube /next failed for $cleanId: ${it.message}")
            }.getOrNull()

            if (nextApiResult != null) {
                considerCandidate(nextApiResult.episodes, nextApiResult.playlistTitle)
            }

            if (bestEpisodes.size <= 15) {
                val androidNextResult = runCatching {
                    fetchViaInnertubeNext(
                        playlistId = cleanId,
                        seedVideoId = seedVideoId,
                        apiKey = resolvedConfig?.first,
                        clientVersion = ANDROID_CLIENT_VERSION,
                        useAndroidClient = true
                    )
                }.onFailure {
                    Log.w(TAG, "ANDROID InnerTube /next failed for $cleanId: ${it.message}")
                }.getOrNull()

                if (androidNextResult != null) {
                    considerCandidate(androidNextResult.episodes, androidNextResult.playlistTitle)
                }
            }

            if (bestEpisodes.size <= 15) {
                val watchEpisodes = runCatching {
                    fetchViaWatchPage(
                        playlistId = cleanId,
                        seedVideoId = seedVideoId,
                        apiKey = resolvedConfig?.first,
                        clientVersion = resolvedConfig?.second ?: DEFAULT_INNERTUBE_CLIENT_VERSION
                    )
                }.onFailure {
                    Log.w(TAG, "Watch page playlist panel fallback failed for $cleanId: ${it.message}")
                }.getOrDefault(emptyList())
                considerCandidate(watchEpisodes, null)
            }
        }

        if (bestEpisodes.isNotEmpty()) {
            return@withContext PlaylistFetchResult.Success(
                episodes = bestEpisodes,
                playlistTitle = bestTitle
            )
        }

        if (unavailableMessage != null) {
            return@withContext PlaylistFetchResult.Failure(
                reason = PlaylistFetchFailureReason.PRIVATE_OR_UNAVAILABLE,
                message = unavailableMessage
            )
        }

        // Strategy 4: If caller provided an explicit fallback video ID during transient failure, keep 1 playable lecture
        if (!fallbackFirstVideoId.isNullOrBlank() && networkFailure != null) {
            return@withContext PlaylistFetchResult.Success(
                episodes = listOf(
                    FetchedPlaylistEpisode(
                        videoId = fallbackFirstVideoId,
                        episodeIndex = 1,
                        title = "Lecture 1",
                        durationText = ""
                    )
                )
            )
        }

        if (networkFailure != null) {
            PlaylistFetchResult.Failure(
                reason = PlaylistFetchFailureReason.NETWORK_ERROR,
                message = "Could not connect to YouTube to load playlist (${networkFailure.message ?: "network error"})."
            )
        } else {
            PlaylistFetchResult.Failure(
                reason = PlaylistFetchFailureReason.PRIVATE_OR_UNAVAILABLE,
                message = "Playlist has no playable public videos or is private/unavailable."
            )
        }
    }

    private fun collectPaginatedFromJson(
        initialJson: String,
        playlistId: String,
        apiKey: String?,
        clientVersion: String,
        useAndroidClient: Boolean,
        endpoint: String = "browse"
    ): Triple<List<FetchedPlaylistEpisode>, String?, String?> {
        val allEpisodes = mutableListOf<FetchedPlaylistEpisode>()
        val seenVideoIds = HashSet<String>()
        val firstPage = parsePlaylistJsonPage(
            jsonStr = initialJson,
            seenVideoIds = seenVideoIds,
            startIndex = 1
        )

        if (firstPage.unavailableMessage != null && firstPage.episodes.isEmpty()) {
            return Triple(emptyList(), firstPage.playlistTitle, firstPage.unavailableMessage)
        }

        allEpisodes.addAll(firstPage.episodes)

        var token = firstPage.continuationToken
        val seenTokens = HashSet<String>()
        var pagesFetched = 0

        while (!token.isNullOrBlank() &&
            seenTokens.add(token) &&
            pagesFetched < MAX_CONTINUATION_PAGES
        ) {
            pagesFetched++
            val nextJson = runCatching {
                postInnertubeRequest(
                    endpoint = endpoint,
                    playlistId = playlistId,
                    apiKey = apiKey,
                    clientVersion = clientVersion,
                    browseId = null,
                    videoId = null,
                    continuationToken = token,
                    useAndroidClient = useAndroidClient
                )
            }.onFailure {
                Log.w(TAG, "Continuation page $pagesFetched ($endpoint) failed for $playlistId: ${it.message}")
            }.getOrNull() ?: break

            val nextPage = parsePlaylistJsonPage(
                jsonStr = nextJson,
                seenVideoIds = seenVideoIds,
                startIndex = allEpisodes.size + 1
            )
            if (nextPage.episodes.isEmpty() && nextPage.continuationToken == null) {
                break
            }
            allEpisodes.addAll(nextPage.episodes)
            token = nextPage.continuationToken
        }

        return Triple(allEpisodes, firstPage.playlistTitle, firstPage.unavailableMessage)
    }

    private fun fetchViaInnertubeBrowse(
        playlistId: String,
        apiKey: String?,
        clientVersion: String,
        useAndroidClient: Boolean
    ): ParsedPlaylistPage? {
        val initialJson = postInnertubeRequest(
            endpoint = "browse",
            playlistId = playlistId,
            apiKey = apiKey,
            clientVersion = clientVersion,
            browseId = "VL$playlistId",
            videoId = null,
            continuationToken = null,
            useAndroidClient = useAndroidClient
        )
        val (episodes, title, unavailable) = collectPaginatedFromJson(
            initialJson = initialJson,
            playlistId = playlistId,
            apiKey = apiKey,
            clientVersion = clientVersion,
            useAndroidClient = useAndroidClient,
            endpoint = "browse"
        )
        return ParsedPlaylistPage(
            episodes = episodes,
            continuationToken = null,
            playlistTitle = title,
            unavailableMessage = unavailable
        )
    }

    private fun fetchViaInnertubeNext(
        playlistId: String,
        seedVideoId: String,
        apiKey: String?,
        clientVersion: String,
        useAndroidClient: Boolean
    ): ParsedPlaylistPage? {
        val initialJson = postInnertubeRequest(
            endpoint = "next",
            playlistId = playlistId,
            apiKey = apiKey,
            clientVersion = clientVersion,
            browseId = null,
            videoId = seedVideoId,
            continuationToken = null,
            useAndroidClient = useAndroidClient
        )
        val (episodes, title, unavailable) = collectPaginatedFromJson(
            initialJson = initialJson,
            playlistId = playlistId,
            apiKey = apiKey,
            clientVersion = clientVersion,
            useAndroidClient = useAndroidClient,
            endpoint = "next"
        )
        return ParsedPlaylistPage(
            episodes = episodes,
            continuationToken = null,
            playlistTitle = title,
            unavailableMessage = unavailable
        )
    }

    private fun fetchViaWatchPage(
        playlistId: String,
        seedVideoId: String,
        apiKey: String?,
        clientVersion: String
    ): List<FetchedPlaylistEpisode> {
        val html = downloadText(
            urlStr = "https://www.youtube.com/watch?v=$seedVideoId&list=$playlistId&hl=en&persist_hl=1",
            userAgent = DESKTOP_CHROME_UA
        )
        val watchConfig = extractInnertubeConfig(html)
        val json = extractJsonFromHtml(html) ?: return emptyList()
        val (episodes, _, _) = collectPaginatedFromJson(
            initialJson = json,
            playlistId = playlistId,
            apiKey = watchConfig?.first ?: apiKey,
            clientVersion = watchConfig?.second ?: clientVersion,
            useAndroidClient = false,
            endpoint = "next"
        )
        return episodes
    }

    private fun fetchHomepageInnertubeConfig(): Pair<String, String>? {
        return runCatching {
            val html = downloadText(
                urlStr = "https://www.youtube.com/?hl=en&persist_hl=1",
                userAgent = DESKTOP_CHROME_UA
            )
            extractInnertubeConfig(html)
        }.getOrNull()
    }

    private fun fetchEmbedInnertubeConfig(seedVideoId: String?): Pair<String, String>? {
        val vid = seedVideoId?.takeIf { it.isNotBlank() } ?: "dQw4w9WgXcQ"
        return runCatching {
            val html = downloadText(
                urlStr = "https://www.youtube.com/embed/$vid?hl=en",
                userAgent = DESKTOP_CHROME_UA
            )
            extractInnertubeConfig(html)
        }.getOrNull()
    }

    private fun downloadText(urlStr: String, userAgent: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 14_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            setRequestProperty("Cookie", CONSENT_COOKIES)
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

    private fun postInnertubeRequest(
        endpoint: String,
        playlistId: String,
        apiKey: String?,
        clientVersion: String,
        browseId: String?,
        videoId: String?,
        continuationToken: String?,
        useAndroidClient: Boolean
    ): String {
        val keyParam = apiKey?.takeIf { it.isNotBlank() }?.let { "key=$it&" } ?: ""
        val url = URL("https://www.youtube.com/youtubei/v1/$endpoint?${keyParam}prettyPrint=false")
        val clientObj = JSONObject()
            .put("hl", "en")
            .put("gl", "US")
        if (useAndroidClient) {
            clientObj
                .put("clientName", "ANDROID")
                .put("clientVersion", clientVersion)
                .put("androidSdkVersion", 34)
        } else {
            clientObj
                .put("clientName", "WEB")
                .put("clientVersion", clientVersion)
        }

        val bodyObj = JSONObject()
            .put("context", JSONObject().put("client", clientObj))
        if (!browseId.isNullOrBlank()) {
            bodyObj.put("browseId", browseId)
        }
        if (endpoint == "next" && continuationToken.isNullOrBlank()) {
            bodyObj.put("playlistId", playlistId)
            if (!videoId.isNullOrBlank()) {
                bodyObj.put("videoId", videoId)
            }
        }
        if (!continuationToken.isNullOrBlank()) {
            bodyObj.put("continuation", continuationToken)
        }
        val bodyJson = bodyObj.toString()

        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 14_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("User-Agent", if (useAndroidClient) ANDROID_YT_UA else DESKTOP_CHROME_UA)
            setRequestProperty("Origin", "https://www.youtube.com")
            setRequestProperty("Referer", "https://www.youtube.com/playlist?list=$playlistId")
            setRequestProperty("X-YouTube-Client-Name", if (useAndroidClient) "3" else "1")
            setRequestProperty("X-YouTube-Client-Version", clientVersion)
            setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            setRequestProperty("Cookie", CONSENT_COOKIES)
        }
        return try {
            conn.outputStream.use { it.write(bodyJson.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("$endpoint HTTP $code")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    internal fun extractInnertubeConfig(html: String): Pair<String, String>? {
        val apiKey = INNERTUBE_KEY_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.isNotEmpty() } ?: return null
        val clientVersion = CLIENT_VERSION_REGEX.find(html)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { it.isNotEmpty() } ?: DEFAULT_INNERTUBE_CLIENT_VERSION
        return apiKey to clientVersion
    }

    internal fun extractJsonFromHtml(html: String): String? {
        for (match in YT_INITIAL_DATA_OBJECT_REGEX.findAll(html)) {
            val braceIdx = match.range.last
            if (braceIdx in html.indices && html[braceIdx] == '{') {
                val extracted = extractBalancedObject(html, braceIdx)
                if (extracted != null) return extracted
            }
        }
        for (match in YT_INITIAL_DATA_JSON_PARSE_REGEX.findAll(html)) {
            val quoteChar = match.groupValues.getOrNull(1)?.firstOrNull() ?: continue
            val contentStart = match.range.last + 1
            val rawEscaped = extractJsStringLiteralContent(html, contentStart, quoteChar) ?: continue
            val unescaped = unescapeJsStringLiteral(rawEscaped)
            if (unescaped.trimStart().startsWith("{")) {
                return unescaped
            }
        }
        return null
    }

    private fun extractJsStringLiteralContent(source: String, contentStart: Int, quoteChar: Char): String? {
        var i = contentStart
        var escape = false
        while (i < source.length) {
            val c = source[i]
            if (escape) {
                escape = false
            } else if (c == '\\') {
                escape = true
            } else if (c == quoteChar) {
                return source.substring(contentStart, i)
            }
            i++
        }
        return null
    }

    private fun unescapeJsStringLiteral(raw: String): String {
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c == '\\' && i + 1 < raw.length) {
                val next = raw[i + 1]
                when (next) {
                    '\\' -> { sb.append('\\'); i += 2 }
                    '\'' -> { sb.append('\''); i += 2 }
                    '"' -> { sb.append('"'); i += 2 }
                    'n' -> { sb.append('\n'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'x' -> {
                        if (i + 3 < raw.length) {
                            val code = raw.substring(i + 2, i + 4).toIntOrNull(16)
                            if (code != null) {
                                sb.append(code.toChar())
                                i += 4
                                continue
                            }
                        }
                        sb.append(next); i += 2
                    }
                    'u' -> {
                        if (i + 5 < raw.length) {
                            val code = raw.substring(i + 2, i + 6).toIntOrNull(16)
                            if (code != null) {
                                sb.append(code.toChar())
                                i += 6
                                continue
                            }
                        }
                        sb.append(next); i += 2
                    }
                    else -> { sb.append(next); i += 2 }
                }
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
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
        val seenVideoIds = HashSet<String>()
        return parsePlaylistJsonPage(jsonStr, seenVideoIds, startIndex = 1).episodes
    }

    internal fun parsePlaylistJsonPage(
        jsonStr: String,
        seenVideoIds: MutableSet<String> = HashSet(),
        startIndex: Int = 1
    ): ParsedPlaylistPage {
        val results = mutableListOf<FetchedPlaylistEpisode>()
        var nextToken: String? = null
        var playlistTitle: String? = null
        var unavailableMsg: String? = null

        try {
            val root = JSONObject(jsonStr)
            playlistTitle = root.optJSONObject("metadata")
                ?.optJSONObject("playlistMetadataRenderer")
                ?.optString("title")
                ?.trim()
                ?.takeIf { it.isNotEmpty() }

            unavailableMsg = extractUnavailableAlert(root)
            nextToken = collectPlaylistRenderersAndContinuation(
                node = root,
                out = results,
                seenIds = seenVideoIds,
                startIndex = startIndex
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse playlist JSON: ${e.message}")
        }

        return ParsedPlaylistPage(
            episodes = results,
            continuationToken = nextToken,
            playlistTitle = playlistTitle,
            unavailableMessage = unavailableMsg
        )
    }

    private fun extractUnavailableAlert(root: JSONObject): String? {
        val alerts = root.optJSONArray("alerts") ?: return null
        for (i in 0 until alerts.length()) {
            val alertObj = alerts.optJSONObject(i)
                ?.optJSONObject("alertWithButtonRenderer")
                ?: alerts.optJSONObject(i)?.optJSONObject("alertRenderer")
                ?: continue
            val text = extractYouTubeText(alertObj.optJSONObject("text"))
            if (text.contains("exist", ignoreCase = true) ||
                text.contains("private", ignoreCase = true) ||
                text.contains("unavailable", ignoreCase = true)
            ) {
                return text
            }
        }
        return null
    }

    private fun collectPlaylistRenderersAndContinuation(
        node: Any?,
        out: MutableList<FetchedPlaylistEpisode>,
        seenIds: MutableSet<String>,
        startIndex: Int
    ): String? {
        var foundContinuation: String? = null
        when (node) {
            is JSONObject -> {
                val renderer = node.optJSONObject("playlistVideoRenderer")
                    ?: node.optJSONObject("playlistPanelVideoRenderer")
                if (renderer != null) {
                    val videoId = renderer.optString("videoId").trim()
                    if (videoId.isNotEmpty() && seenIds.add(videoId)) {
                        val nextEpIdx = startIndex + out.size
                        val title = extractYouTubeText(renderer.optJSONObject("title"))
                            .ifBlank { "Lecture $nextEpIdx" }
                        val duration = extractYouTubeText(renderer.optJSONObject("lengthText"))
                        out.add(
                            FetchedPlaylistEpisode(
                                videoId = videoId,
                                episodeIndex = nextEpIdx,
                                title = title,
                                durationText = duration
                            )
                        )
                    }
                    return null
                }

                val contRenderer = node.optJSONObject("continuationItemRenderer")
                if (contRenderer != null) {
                    extractTokenFromContinuationRenderer(contRenderer)?.let { return it }
                }

                val nextContData = node.optJSONObject("nextContinuationData")
                if (nextContData != null) {
                    val token = nextContData.optString("continuation").trim().takeIf { it.isNotEmpty() }
                    if (token != null) {
                        return token
                    }
                }

                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val childToken = collectPlaylistRenderersAndContinuation(
                        node = node.opt(key),
                        out = out,
                        seenIds = seenIds,
                        startIndex = startIndex
                    )
                    if (foundContinuation == null && childToken != null) {
                        foundContinuation = childToken
                    }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val childToken = collectPlaylistRenderersAndContinuation(
                        node = node.opt(i),
                        out = out,
                        seenIds = seenIds,
                        startIndex = startIndex
                    )
                    if (foundContinuation == null && childToken != null) {
                        foundContinuation = childToken
                    }
                }
            }
        }
        return foundContinuation
    }

    private fun extractTokenFromContinuationRenderer(contRenderer: JSONObject): String? {
        val endpoint = contRenderer.optJSONObject("continuationEndpoint")
            ?: contRenderer.optJSONObject("button")
                ?.optJSONObject("buttonRenderer")
                ?.optJSONObject("command")
        endpoint?.optJSONObject("continuationCommand")
            ?.optString("token")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { return it }

        val execCommands = endpoint
            ?.optJSONObject("commandExecutorCommand")
            ?.optJSONArray("commands")
        if (execCommands != null) {
            for (i in 0 until execCommands.length()) {
                execCommands.optJSONObject(i)
                    ?.optJSONObject("continuationCommand")
                    ?.optString("token")
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { return it }
            }
        }
        return null
    }

    private fun extractYouTubeText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText").trim()
        if (simple.isNotEmpty()) return simple
        val content = obj.optString("content").trim()
        if (content.isNotEmpty()) return content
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
