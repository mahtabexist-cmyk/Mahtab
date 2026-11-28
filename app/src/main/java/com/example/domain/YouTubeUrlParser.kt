package com.example.domain

import java.net.URI
import java.net.URLDecoder

data class ParsedYouTubeLink(
    val normalizedUrl: String,
    val videoId: String?,
    val playlistId: String?,
    val isPlaylist: Boolean
) {
    /**
     * Clean mobile YouTube watch/playlist URL that plays ALL videos and full playlists
     * reliably without hitting Error 150/152/153 (third-party embed disabled).
     */
    fun buildCleanWatchUrl(episodeVideoId: String? = null): String {
        val targetVideo = episodeVideoId?.takeIf { it.isNotBlank() } ?: videoId
        return when {
            isPlaylist && playlistId != null && targetVideo != null ->
                "https://m.youtube.com/watch?v=$targetVideo&list=$playlistId"
            isPlaylist && playlistId != null ->
                "https://m.youtube.com/playlist?list=$playlistId"
            targetVideo != null ->
                "https://m.youtube.com/watch?v=$targetVideo"
            else -> normalizedUrl
        }
    }

    fun buildEmbedUrl(autoplay: Boolean = true, episodeVideoId: String? = null): String {
        val auto = if (autoplay) "1" else "0"
        val targetVideo = episodeVideoId?.takeIf { it.isNotBlank() } ?: videoId
        return when {
            isPlaylist && playlistId != null && targetVideo != null ->
                "https://www.youtube-nocookie.com/embed/$targetVideo?list=$playlistId&rel=0&modestbranding=1&playsinline=1&autoplay=$auto&enablejsapi=1"
            isPlaylist && playlistId != null ->
                "https://www.youtube.com/embed/videoseries?list=$playlistId&rel=0&modestbranding=1&playsinline=1&autoplay=$auto&enablejsapi=1"
            targetVideo != null ->
                "https://www.youtube-nocookie.com/embed/$targetVideo?rel=0&modestbranding=1&playsinline=1&autoplay=$auto&enablejsapi=1"
            else -> normalizedUrl
        }
    }

    fun buildCustomTabsUrl(episodeVideoId: String? = null): String = buildCleanWatchUrl(episodeVideoId)

    fun buildEmbedHtml(episodeVideoId: String? = null): String {
        val src = buildEmbedUrl(autoplay = true, episodeVideoId = episodeVideoId)
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              <style>
                html, body {
                  margin: 0;
                  padding: 0;
                  width: 100%;
                  height: 100%;
                  background-color: #0B0E14;
                  overflow: hidden;
                }
                iframe {
                  position: absolute;
                  top: 0;
                  left: 0;
                  width: 100%;
                  height: 100%;
                  border: 0;
                }
              </style>
            </head>
            <body>
              <iframe
                src="$src"
                referrerpolicy="strict-origin-when-cross-origin"
                allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen"
                allowfullscreen>
              </iframe>
            </body>
            </html>
        """.trimIndent()
    }

    fun buildTheaterPlayerHtml(
        episodeVideoId: String? = null,
        initialSpeed: Float = 1.0f
    ): String {
        val targetVideo = episodeVideoId?.takeIf { it.isNotBlank() } ?: videoId
        val safePlaylist = playlistId.orEmpty()
        val speedStr = initialSpeed.toString()
        val playerVarsJson = buildString {
            append("{")
            append("autoplay: 1,")
            append("playsinline: 1,")
            append("rel: 0,")
            append("modestbranding: 1,")
            append("iv_load_policy: 3,")
            append("fs: 1,")
            append("controls: 1,")
            append("origin: 'https://hscmission.app'")
            if (targetVideo.isNullOrBlank() && safePlaylist.isNotBlank()) {
                append(", listType: 'playlist', list: '$safePlaylist'")
            } else if (safePlaylist.isNotBlank()) {
                append(", list: '$safePlaylist'")
            }
            append("}")
        }
        val videoIdJs = if (targetVideo != null) "'$targetVideo'" else "undefined"

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              <style>
                html, body {
                  margin: 0;
                  padding: 0;
                  width: 100%;
                  height: 100%;
                  background-color: #0B0E14;
                  overflow: hidden;
                }
                #yt-player-host {
                  position: fixed;
                  inset: 0;
                  width: 100%;
                  height: 100%;
                }
              </style>
            </head>
            <body>
              <div id="yt-player-host"></div>
              <script>
                var player = null;
                var pendingSpeed = $speedStr;
                var tag = document.createElement('script');
                tag.src = 'https://www.youtube.com/iframe_api';
                var firstScriptTag = document.getElementsByTagName('script')[0];
                firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

                function onYouTubeIframeAPIReady() {
                  try {
                    player = new YT.Player('yt-player-host', {
                      width: '100%',
                      height: '100%',
                      videoId: $videoIdJs,
                      playerVars: $playerVarsJson,
                      events: {
                        onReady: function(e) {
                          try {
                            e.target.setPlaybackRate(pendingSpeed);
                            if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerReady();
                          } catch (err) {}
                        },
                        onStateChange: function(e) {
                          try {
                            if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerState(e.data);
                          } catch (err) {}
                        },
                        onError: function(e) {
                          try {
                            if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerError(e.data);
                          } catch (err) {}
                        }
                      }
                    });
                  } catch (err) {
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerError(150);
                  }
                }

                window.hscPlay = function() { try { if (player && player.playVideo) player.playVideo(); } catch(e){} };
                window.hscPause = function() { try { if (player && player.pauseVideo) player.pauseVideo(); } catch(e){} };
                window.hscSeekDelta = function(sec) {
                  try {
                    if (player && player.getCurrentTime && player.seekTo) {
                      player.seekTo(Math.max(0, player.getCurrentTime() + sec), true);
                    }
                  } catch(e){}
                };
                window.hscSetSpeed = function(rate) {
                  pendingSpeed = rate;
                  try { if (player && player.setPlaybackRate) player.setPlaybackRate(rate); } catch(e){}
                };
                window.hscEnsureMaxVolume = function() {
                  try {
                    if (player) {
                      if (player.isMuted && player.isMuted() && player.unMute) player.unMute();
                      if (player.setVolume) player.setVolume(100);
                    }
                  } catch(e){}
                };
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    /**
     * Injected into mobile YouTube watch pages (m.youtube.com/watch?v=...) when third-party
     * embedding is restricted by the channel (Error 101/150/152/153). Isolates the HTML5 player
     * cleanly inside the in-app theater viewport without hiding ancestor elements.
     */
    fun buildDirectWatchFocusScript(initialSpeed: Float = 1.0f): String {
        val speedStr = initialSpeed.toString()
        return """
            (function() {
              try {
                window.__hscPendingSpeed = $speedStr;

                if (!document.getElementById('hsc-focus-watch-style')) {
                  var style = document.createElement('style');
                  style.id = 'hsc-focus-watch-style';
                  style.textContent = [
                    'html, body { margin: 0 !important; padding: 0 !important; background: #0B0E14 !important; overflow: hidden !important; height: 100% !important; width: 100% !important; }',
                    'ytm-mobile-topbar-renderer, header.mobile-topbar-header, .mobile-topbar-header, ytm-single-column-watch-next-results-renderer, ytm-watch-next-secondary-results-renderer, ytm-item-section-renderer, ytm-comments-entry-point-header-renderer, ytm-mealbar-promo-renderer, ytm-bottom-ui-container, ytm-pivot-bar-renderer, .watch-below-the-player, #below, .related-chips-slot-wrapper, .ytm-autonav-bar, ytm-engagement-panel-section-list-renderer, .ytp-pause-overlay-container, .ytp-endscreen-content, ytm-companion-ad-renderer, ytm-promoted-sparkles-web-renderer, .open-app-button, .header-bar { display: none !important; }',
                    '#player-container-id, .player-container, #player, #movie_player { position: fixed !important; top: 0 !important; left: 0 !important; right: 0 !important; bottom: 0 !important; width: 100vw !important; height: 100vh !important; max-width: 100vw !important; max-height: 100vh !important; margin: 0 !important; padding: 0 !important; z-index: 2147483000 !important; background: #0B0E14 !important; }',
                    '#player-container-id video, #player video, video.html5-main-video { width: 100% !important; height: 100% !important; max-height: 100vh !important; object-fit: contain !important; background: #0B0E14 !important; }'
                  ].join('\n');
                  (document.head || document.documentElement).appendChild(style);
                }

                function dismissPrompts() {
                  try {
                    var btns = document.querySelectorAll('ytm-mealbar-promo-renderer button, .ytp-unmute-shrink, [aria-label*="Accept"], [aria-label*="Reject all"], [aria-label*="Got it"]');
                    for (var i = 0; i < btns.length; i++) {
                      var label = (btns[i].getAttribute('aria-label') || btns[i].innerText || '').toLowerCase();
                      if (label.indexOf('accept') !== -1 || label.indexOf('dismiss') !== -1 || label.indexOf('no thanks') !== -1) {
                        btns[i].click();
                      }
                    }
                  } catch(e){}
                }

                function getVideo() {
                  return document.querySelector('#player video, video.html5-main-video, video');
                }

                window.hscPlay = function() {
                  try {
                    var v = getVideo();
                    if (v) {
                      if (v.muted) v.muted = false;
                      var p = v.play();
                      if (p && p.catch) p.catch(function(){});
                    }
                  } catch(e){}
                };
                window.hscPause = function() {
                  try { var v = getVideo(); if (v) v.pause(); } catch(e){}
                };
                window.hscSeekDelta = function(sec) {
                  try {
                    var v = getVideo();
                    if (v && isFinite(v.currentTime)) {
                      v.currentTime = Math.max(0, v.currentTime + sec);
                    }
                  } catch(e){}
                };
                window.hscSetSpeed = function(rate) {
                  window.__hscPendingSpeed = rate;
                  try { var v = getVideo(); if (v) v.playbackRate = rate; } catch(e){}
                };
                window.hscEnsureMaxVolume = function() {
                  try {
                    var v = getVideo();
                    if (v) {
                      if (v.muted) v.muted = false;
                      v.volume = 1.0;
                    }
                  } catch(e){}
                };

                function bindVideo() {
                  dismissPrompts();
                  var v = getVideo();
                  if (!v) return false;
                  if (v.dataset.hscBound !== '1') {
                    v.dataset.hscBound = '1';
                    try { v.playbackRate = window.__hscPendingSpeed || 1.0; } catch(e){}
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerReady();

                    v.addEventListener('loadeddata', function() {
                      try { v.playbackRate = window.__hscPendingSpeed || 1.0; } catch(e){}
                      if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerReady();
                    });
                    v.addEventListener('playing', function() {
                      if (window.HscPlayerBridge) {
                        window.HscPlayerBridge.onPlayerReady();
                        window.HscPlayerBridge.onPlayerState(1);
                      }
                    });
                    v.addEventListener('play', function() {
                      if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerState(1);
                    });
                    v.addEventListener('pause', function() {
                      if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerState(2);
                    });
                    v.addEventListener('ended', function() {
                      if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerState(0);
                    });
                    if (!v.paused) {
                      if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerState(1);
                    } else {
                      var p = v.play();
                      if (p && p.catch) p.catch(function(){});
                    }
                  }
                  return true;
                }

                if (!window.__hscBindInterval) {
                  var tries = 0;
                  window.__hscBindInterval = setInterval(function() {
                    tries++;
                    bindVideo();
                    if (tries > 40) {
                      clearInterval(window.__hscBindInterval);
                      window.__hscBindInterval = null;
                    }
                  }, 350);
                }
                bindVideo();
              } catch(e){}
            })();
        """.trimIndent()
    }
}

object YouTubeUrlParser {
    private val ALLOWED_HOSTS = setOf(
        "youtube.com",
        "www.youtube.com",
        "m.youtube.com",
        "music.youtube.com",
        "youtu.be",
        "www.youtu.be",
        "youtube-nocookie.com",
        "www.youtube-nocookie.com"
    )

    private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{6,20}$")
    private val PLAYLIST_ID_REGEX = Regex("^[A-Za-z0-9_-]{8,80}$")
    private val URL_IN_SHARE_TEXT_REGEX = Regex("(https?://[^\\s]+|(?:www\\.|m\\.|music\\.)?(?:youtube\\.com|youtu\\.be|youtube-nocookie\\.com)/[^\\s]+)", RegexOption.IGNORE_CASE)

    fun parse(rawInput: String): ParsedYouTubeLink? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val lowerWhole = trimmed.lowercase()
        if (lowerWhole.startsWith("javascript:") ||
            lowerWhole.startsWith("file:") ||
            lowerWhole.startsWith("data:") ||
            lowerWhole.startsWith("intent:")
        ) {
            return null
        }

        val candidate = if (trimmed.contains(' ') || trimmed.contains('\n')) {
            URL_IN_SHARE_TEXT_REGEX.find(trimmed)?.value?.trimEnd('.', ',', ';', ')', ']') ?: return null
        } else {
            trimmed
        }

        val lower = candidate.lowercase()
        val withScheme = if (lower.startsWith("http://") || lower.startsWith("https://")) {
            candidate
        } else {
            "https://$candidate"
        }

        val uri = try {
            URI(withScheme)
        } catch (_: Exception) {
            return null
        }

        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null

        val host = uri.host?.lowercase() ?: return null
        if (host !in ALLOWED_HOSTS) return null

        val queryParams = parseQueryParams(uri.rawQuery)
        val pathSegments = uri.path
            .orEmpty()
            .split('/')
            .filter { it.isNotBlank() }

        var videoId: String? = null
        val playlistId: String? = queryParams["list"]?.takeIf { PLAYLIST_ID_REGEX.matches(it) }

        if (host == "youtu.be" || host == "www.youtu.be") {
            videoId = pathSegments.firstOrNull()?.takeIf { VIDEO_ID_REGEX.matches(it) }
        } else {
            val first = pathSegments.firstOrNull()?.lowercase()
            when (first) {
                "watch" -> {
                    videoId = queryParams["v"]?.takeIf { VIDEO_ID_REGEX.matches(it) }
                }
                "embed", "live", "shorts", "v" -> {
                    val second = pathSegments.getOrNull(1)
                    if (!second.equals("videoseries", ignoreCase = true)) {
                        videoId = second?.takeIf { VIDEO_ID_REGEX.matches(it) }
                    }
                }
                "playlist" -> {
                    // playlistId already captured from query
                }
            }
        }

        if (videoId == null && playlistId == null) {
            return null
        }

        val isPlaylist = playlistId != null && (videoId == null || pathSegments.firstOrNull()?.equals("playlist", ignoreCase = true) == true || queryParams.containsKey("list"))
        val normalizedUrl = when {
            isPlaylist && videoId != null ->
                "https://www.youtube.com/watch?v=$videoId&list=$playlistId"
            isPlaylist ->
                "https://www.youtube.com/playlist?list=$playlistId"
            videoId != null ->
                "https://www.youtube.com/watch?v=$videoId"
            else -> return null
        }

        return ParsedYouTubeLink(
            normalizedUrl = normalizedUrl,
            videoId = videoId,
            playlistId = playlistId,
            isPlaylist = isPlaylist
        )
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, String>()
        rawQuery.split('&').forEach { pair ->
            if (pair.isBlank()) return@forEach
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) pair.substring(0, idx) else pair
            val value = if (idx >= 0) pair.substring(idx + 1) else ""
            val decodedKey = urlDecode(key)
            val decodedVal = urlDecode(value)
            if (decodedKey.isNotEmpty()) {
                result[decodedKey] = decodedVal
            }
        }
        return result
    }

    private fun urlDecode(value: String): String {
        return try {
            URLDecoder.decode(value, "UTF-8")
        } catch (_: Exception) {
            value
        }
    }
}
