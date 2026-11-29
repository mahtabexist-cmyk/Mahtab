package com.example.domain

import java.net.URI
import java.net.URLDecoder

data class ParsedYouTubeLink(
    val normalizedUrl: String,
    val videoId: String?,
    val playlistId: String?,
    val isPlaylist: Boolean
) {
    fun buildEmbedUrl(autoplay: Boolean = true, episodeVideoId: String? = null): String {
        val auto = if (autoplay) "1" else "0"
        val targetVideo = episodeVideoId?.takeIf { it.isNotBlank() } ?: videoId
        return when {
            targetVideo != null ->
                "https://www.youtube-nocookie.com/embed/$targetVideo?rel=0&modestbranding=1&playsinline=1&autoplay=$auto&enablejsapi=1"
            isPlaylist && playlistId != null ->
                "https://www.youtube.com/embed/videoseries?list=$playlistId&rel=0&modestbranding=1&playsinline=1&autoplay=$auto&enablejsapi=1"
            else -> normalizedUrl
        }
    }

    fun buildInAppBrowserUrl(episodeVideoId: String? = null): String {
        val targetVideo = episodeVideoId?.takeIf { it.isNotBlank() } ?: videoId
        return when {
            targetVideo != null -> "https://m.youtube.com/watch?v=$targetVideo"
            isPlaylist && playlistId != null -> "https://m.youtube.com/playlist?list=$playlistId"
            else -> normalizedUrl
        }
    }

    /**
     * Unified in-app IFrame API theater HTML that supports seamless episode switching via
     * `window.hscLoadVideo(videoId, speed, startSeconds)` and playback position reporting.
     */
    fun buildTheaterPlayerHtml(
        episodeVideoId: String? = null,
        initialSpeed: Float = 1.0f,
        startSeconds: Int = 0
    ): String {
        val targetVideo = episodeVideoId?.takeIf { it.isNotBlank() } ?: videoId
        val safePlaylist = playlistId.orEmpty()
        val speedStr = initialSpeed.toString()
        val safeStart = startSeconds.coerceAtLeast(0)
        val playerVarsJson = buildString {
            append("{")
            append("autoplay: 1,")
            append("playsinline: 1,")
            append("rel: 0,")
            append("modestbranding: 1,")
            append("iv_load_policy: 3,")
            append("fs: 1,")
            append("controls: 1,")
            append("enablejsapi: 1")
            if (safeStart > 0) {
                append(", start: $safeStart")
            }
            if (targetVideo.isNullOrBlank() && safePlaylist.isNotBlank()) {
                append(", listType: 'playlist', list: '$safePlaylist'")
            }
            append("}")
        }
        val videoIdJs = if (targetVideo != null) "'$targetVideo'" else "undefined"

        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
              <meta name="referrer" content="strict-origin-when-cross-origin" />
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
                var pendingVideoId = null;
                var pendingStartSeconds = $safeStart;
                var currentVideoId = ${if (targetVideo != null) "'$targetVideo'" else "''"};
                window.__hscPlayerReady = false;
                var timeSyncInterval = null;

                var tag = document.createElement('script');
                tag.src = 'https://www.youtube.com/iframe_api';
                tag.onerror = function() {
                  try {
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerError(2);
                  } catch (err) {}
                };
                var firstScriptTag = document.getElementsByTagName('script')[0];
                firstScriptTag.parentNode.insertBefore(tag, firstScriptTag);

                function applySpeedSafe(rate) {
                  try {
                    if (player && player.setPlaybackRate) {
                      var cur = player.getPlaybackRate ? player.getPlaybackRate() : null;
                      if (cur === null || Math.abs(cur - rate) > 0.01) {
                        player.setPlaybackRate(rate);
                      }
                    }
                  } catch (e) {}
                }

                function reportCurrentTimeSafe() {
                  try {
                    if (!player || !player.getCurrentTime) return;
                    var sec = Math.floor(player.getCurrentTime() || 0);
                    if (sec >= 0 && currentVideoId && window.HscPlayerBridge && window.HscPlayerBridge.onPlaybackTime) {
                      window.HscPlayerBridge.onPlaybackTime(currentVideoId, sec);
                    }
                  } catch (e) {}
                }

                function startTimeSyncLoop() {
                  if (timeSyncInterval) return;
                  timeSyncInterval = setInterval(function() {
                    try {
                      if (player && player.getPlayerState && player.getPlayerState() === 1) {
                        reportCurrentTimeSafe();
                      }
                    } catch (e) {}
                  }, 3000);
                }

                function onYouTubeIframeAPIReady() {
                  try {
                    player = new YT.Player('yt-player-host', {
                      width: '100%',
                      height: '100%',
                      videoId: $videoIdJs,
                      playerVars: $playerVarsJson,
                      events: {
                        onReady: function(e) {
                          window.__hscPlayerReady = true;
                          try {
                            applySpeedSafe(pendingSpeed);
                            if (pendingVideoId && e.target.loadVideoById) {
                              var nextId = pendingVideoId;
                              var nextStart = pendingStartSeconds || 0;
                              pendingVideoId = null;
                              currentVideoId = nextId;
                              e.target.loadVideoById({ videoId: nextId, startSeconds: nextStart });
                              applySpeedSafe(pendingSpeed);
                            } else if (pendingStartSeconds > 0 && e.target.seekTo) {
                              var cur = e.target.getCurrentTime ? e.target.getCurrentTime() : 0;
                              if (cur < pendingStartSeconds - 2) {
                                e.target.seekTo(pendingStartSeconds, true);
                              }
                            }
                            startTimeSyncLoop();
                            if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerReady();
                          } catch (err) {}
                        },
                        onStateChange: function(e) {
                          try {
                            if (e.data === 1) {
                              applySpeedSafe(pendingSpeed);
                              startTimeSyncLoop();
                            } else if (e.data === 2) {
                              reportCurrentTimeSafe();
                            } else if (e.data === 0) {
                              if (currentVideoId && window.HscPlayerBridge && window.HscPlayerBridge.onPlaybackTime) {
                                window.HscPlayerBridge.onPlaybackTime(currentVideoId, 0);
                              }
                            }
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

                window.hscLoadVideo = function(videoId, rate, startSec) {
                  if (typeof rate === 'number' && isFinite(rate)) {
                    pendingSpeed = rate;
                  }
                  var targetStart = (typeof startSec === 'number' && isFinite(startSec) && startSec > 0) ? Math.floor(startSec) : 0;
                  pendingStartSeconds = targetStart;
                  if (!videoId) return;
                  currentVideoId = videoId;
                  if (window.__hscPlayerReady && player && player.loadVideoById) {
                    try {
                      player.loadVideoById({ videoId: videoId, startSeconds: targetStart });
                      applySpeedSafe(pendingSpeed);
                      if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerReady();
                    } catch (e) {
                      pendingVideoId = videoId;
                    }
                  } else {
                    pendingVideoId = videoId;
                  }
                };
                window.hscPlay = function() { try { if (player && player.playVideo) player.playVideo(); } catch(e){} };
                window.hscPause = function() {
                  reportCurrentTimeSafe();
                  try { if (player && player.pauseVideo) player.pauseVideo(); } catch(e){}
                };
                window.hscSeekDelta = function(sec) {
                  try {
                    if (player && player.getCurrentTime && player.seekTo) {
                      var target = Math.max(0, player.getCurrentTime() + sec);
                      player.seekTo(target, true);
                      if (currentVideoId && window.HscPlayerBridge && window.HscPlayerBridge.onPlaybackTime) {
                        window.HscPlayerBridge.onPlaybackTime(currentVideoId, Math.floor(target));
                      }
                    }
                  } catch(e){}
                };
                window.hscSetSpeed = function(rate) {
                  pendingSpeed = rate;
                  applySpeedSafe(rate);
                };
                window.hscEnsureMaxVolume = function() {
                  try {
                    if (player) {
                      if (player.isMuted && player.isMuted() && player.unMute) player.unMute();
                      if (player.setVolume) player.setVolume(100);
                    }
                  } catch(e){}
                };
                window.hscGetCurrentTime = function() {
                  try {
                    return (player && player.getCurrentTime) ? Math.floor(player.getCurrentTime()) : 0;
                  } catch(e) { return 0; }
                };
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    fun buildInAppBrowserShimJs(
        episodeVideoId: String? = null,
        initialSpeed: Float = 1.0f,
        startSeconds: Int = 0
    ): String {
        val targetVideo = (episodeVideoId?.takeIf { it.isNotBlank() } ?: videoId).orEmpty().replace("'", "")
        val safeStart = startSeconds.coerceAtLeast(0)
        return """
            (function() {
              window.__hscBrowserSpeed = $initialSpeed;
              window.__hscBrowserVideoId = '$targetVideo';
              window.__hscBrowserStartSec = $safeStart;
              if (window.__hscShimInitVideoId !== '$targetVideo') {
                window.__hscShimInitVideoId = '$targetVideo';
                window.__hscDidInitialSeek = false;
                window.__hscBrowserLastReportedSec = -1;
              }

              function getVideoEl() {
                return document.querySelector('video');
              }

              function applyBrowserSpeedIfNeeded(v) {
                var targetRate = window.__hscBrowserSpeed || 1.0;
                if (v && Math.abs((v.playbackRate || 1.0) - targetRate) > 0.01) {
                  v.playbackRate = targetRate;
                }
              }

              function bindVideo(v) {
                if (!v || v.__hscBound) return;
                v.__hscBound = true;
                try {
                  v.playsInline = true;
                  applyBrowserSpeedIfNeeded(v);
                  if (!window.__hscDidInitialSeek && window.__hscBrowserStartSec > 0 && v.readyState >= 1) {
                    if (v.currentTime < window.__hscBrowserStartSec - 2) {
                      v.currentTime = window.__hscBrowserStartSec;
                    }
                    window.__hscDidInitialSeek = true;
                  }
                } catch (e) {}

                var emitReady = function() {
                  try {
                    if (!window.__hscDidInitialSeek && window.__hscBrowserStartSec > 0 && v.currentTime < window.__hscBrowserStartSec - 2) {
                      v.currentTime = window.__hscBrowserStartSec;
                      window.__hscDidInitialSeek = true;
                    }
                    applyBrowserSpeedIfNeeded(v);
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerReady();
                  } catch (e) {}
                };

                v.addEventListener('loadedmetadata', emitReady);
                v.addEventListener('canplay', emitReady);
                v.addEventListener('playing', function() {
                  try {
                    applyBrowserSpeedIfNeeded(v);
                    if (window.HscPlayerBridge) {
                      window.HscPlayerBridge.onPlayerReady();
                      window.HscPlayerBridge.onPlayerState(1);
                    }
                  } catch (e) {}
                });
                v.addEventListener('play', function() {
                  try {
                    applyBrowserSpeedIfNeeded(v);
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerState(1);
                  } catch (e) {}
                });
                v.addEventListener('pause', function() {
                  try {
                    var sec = Math.floor(v.currentTime || 0);
                    if (window.__hscBrowserVideoId && window.HscPlayerBridge && window.HscPlayerBridge.onPlaybackTime) {
                      window.HscPlayerBridge.onPlaybackTime(window.__hscBrowserVideoId, sec);
                    }
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerState(2);
                  } catch (e) {}
                });
                v.addEventListener('waiting', function() {
                  try {
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerState(3);
                  } catch (e) {}
                });
                v.addEventListener('ended', function() {
                  try {
                    if (window.__hscBrowserVideoId && window.HscPlayerBridge && window.HscPlayerBridge.onPlaybackTime) {
                      window.HscPlayerBridge.onPlaybackTime(window.__hscBrowserVideoId, 0);
                    }
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerState(0);
                  } catch (e) {}
                });
                v.addEventListener('timeupdate', function() {
                  try {
                    var sec = Math.floor(v.currentTime || 0);
                    var prevReported = typeof window.__hscBrowserLastReportedSec === 'number' ? window.__hscBrowserLastReportedSec : -1;
                    if (Math.abs(sec - prevReported) >= 3) {
                      window.__hscBrowserLastReportedSec = sec;
                      if (window.__hscBrowserVideoId && window.HscPlayerBridge && window.HscPlayerBridge.onPlaybackTime) {
                        window.HscPlayerBridge.onPlaybackTime(window.__hscBrowserVideoId, sec);
                      }
                    }
                  } catch (e) {}
                });

                if (v.readyState >= 1) {
                  emitReady();
                  if (!v.paused && window.HscPlayerBridge) {
                    window.HscPlayerBridge.onPlayerState(1);
                  }
                }
              }

              window.hscPlay = function() {
                try {
                  var v = getVideoEl();
                  if (v) {
                    v.muted = false;
                    v.play();
                  } else {
                    var btn = document.querySelector('.ytp-large-play-button, button[aria-label*="Play"]');
                    if (btn) btn.click();
                  }
                } catch (e) {}
              };
              window.hscPause = function() {
                try {
                  var v = getVideoEl();
                  if (v) {
                    if (window.__hscBrowserVideoId && window.HscPlayerBridge && window.HscPlayerBridge.onPlaybackTime) {
                      window.HscPlayerBridge.onPlaybackTime(window.__hscBrowserVideoId, Math.floor(v.currentTime || 0));
                    }
                    v.pause();
                  }
                } catch (e) {}
              };
              window.hscSeekDelta = function(sec) {
                try {
                  var v = getVideoEl();
                  if (v) {
                    var target = Math.max(0, (v.currentTime || 0) + sec);
                    v.currentTime = target;
                    if (window.__hscBrowserVideoId && window.HscPlayerBridge && window.HscPlayerBridge.onPlaybackTime) {
                      window.HscPlayerBridge.onPlaybackTime(window.__hscBrowserVideoId, Math.floor(target));
                    }
                  }
                } catch (e) {}
              };
              window.hscSetSpeed = function(rate) {
                window.__hscBrowserSpeed = rate;
                try {
                  applyBrowserSpeedIfNeeded(getVideoEl());
                } catch (e) {}
              };
              window.hscEnsureMaxVolume = function() {
                try {
                  var v = getVideoEl();
                  if (v) {
                    v.muted = false;
                    v.volume = 1.0;
                  }
                } catch (e) {}
              };
              window.hscGetCurrentTime = function() {
                try {
                  var v = getVideoEl();
                  return v ? Math.floor(v.currentTime || 0) : 0;
                } catch (e) { return 0; }
              };

              bindVideo(getVideoEl());
              if (!window.__hscVideoWatcher) {
                window.__hscVideoWatcher = setInterval(function() {
                  bindVideo(getVideoEl());
                }, 800);
              }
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
