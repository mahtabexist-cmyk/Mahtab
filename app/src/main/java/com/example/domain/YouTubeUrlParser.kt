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
                  background-color: #000000;
                  overflow: hidden;
                }
                #yt-player-host,
                #yt-player-host iframe {
                  position: fixed;
                  inset: 0;
                  width: 100%;
                  height: 100%;
                  border: 0;
                  margin: 0;
                  padding: 0;
                  background-color: #000000;
                  transition: transform 0.22s ease;
                }
                body.hsc-fit-cover #yt-player-host iframe {
                  transform: scale(1.26);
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
                var lastSavedSec = -1;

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

                function reportProgressSafe(forceSave) {
                  try {
                    if (!player || !player.getCurrentTime) return;
                    var sec = Math.floor(player.getCurrentTime() || 0);
                    var dur = player.getDuration ? Math.floor(player.getDuration() || 0) : 0;
                    if (sec >= 0 && currentVideoId && window.HscPlayerBridge) {
                      if (window.HscPlayerBridge.onPlaybackProgress) {
                        window.HscPlayerBridge.onPlaybackProgress(currentVideoId, sec, dur);
                      }
                      if (window.HscPlayerBridge.onPlaybackTime && (forceSave || Math.abs(sec - lastSavedSec) >= 3)) {
                        lastSavedSec = sec;
                        window.HscPlayerBridge.onPlaybackTime(currentVideoId, sec);
                      }
                    }
                  } catch (e) {}
                }

                function startTimeSyncLoop() {
                  if (timeSyncInterval) return;
                  timeSyncInterval = setInterval(function() {
                    try {
                      if (player && player.getPlayerState && player.getPlayerState() === 1) {
                        reportProgressSafe(false);
                      }
                    } catch (e) {}
                  }, 500);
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
                            reportProgressSafe(false);
                            if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerReady();
                          } catch (err) {}
                        },
                        onStateChange: function(e) {
                          try {
                            if (e.data === 1) {
                              applySpeedSafe(pendingSpeed);
                              startTimeSyncLoop();
                              reportProgressSafe(false);
                            } else if (e.data === 2) {
                              reportProgressSafe(true);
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
                  lastSavedSec = -1;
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
                  reportProgressSafe(true);
                  try { if (player && player.pauseVideo) player.pauseVideo(); } catch(e){}
                };
                window.hscSeekDelta = function(sec) {
                  try {
                    if (player && player.getCurrentTime && player.seekTo) {
                      var target = Math.max(0, player.getCurrentTime() + sec);
                      player.seekTo(target, true);
                      reportProgressSafe(true);
                    }
                  } catch(e){}
                };
                window.hscSeekTo = function(sec) {
                  try {
                    if (player && player.seekTo) {
                      var target = Math.max(0, sec);
                      player.seekTo(target, true);
                      reportProgressSafe(true);
                    }
                  } catch(e){}
                };
                window.hscSetSpeed = function(rate) {
                  pendingSpeed = rate;
                  applySpeedSafe(rate);
                };
                window.hscSetFitMode = function(mode) {
                  try {
                    if (!document.body) return;
                    if (mode === 'cover') {
                      document.body.classList.add('hsc-fit-cover');
                    } else {
                      document.body.classList.remove('hsc-fit-cover');
                    }
                  } catch(e){}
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
                window.hscGetDuration = function() {
                  try {
                    return (player && player.getDuration) ? Math.floor(player.getDuration()) : 0;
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

              function ensureViewportMeta() {
                try {
                  var vp = document.querySelector('meta[name="viewport"]');
                  var targetContent = 'width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no';
                  if (vp) {
                    if (vp.getAttribute('content') !== targetContent) {
                      vp.setAttribute('content', targetContent);
                    }
                  } else if (document.head) {
                    vp = document.createElement('meta');
                    vp.name = 'viewport';
                    vp.content = targetContent;
                    document.head.appendChild(vp);
                  }
                } catch (e) {}
              }

              function ensureTheaterCss() {
                try {
                  ensureViewportMeta();
                  if (!document.getElementById('hsc-theater-css')) {
                    var style = document.createElement('style');
                    style.id = 'hsc-theater-css';
                    style.textContent = [
                      'html, body { background: #000000 !important; overflow: hidden !important; margin: 0 !important; padding: 0 !important; width: 100% !important; height: 100% !important; }',
                      'ytm-app, ytm-watch, .watch-below-the-player { padding: 0 !important; margin: 0 !important; background: #000000 !important; }',
                      'ytm-mobile-topbar-renderer, #header-bar, .mobile-topbar-header, header, ytm-pivot-bar-renderer, ytm-watch-below-the-fold, #below, ytm-slim-video-information-renderer, ytm-watch-next-results-renderer, ytm-single-column-watch-next-results-renderer, ytm-comments-entry-point-header-renderer, ytm-companion-slot-renderer, .ytm-autonav-bar, ytm-app-banner-renderer, ytm-mealbar-promo-renderer, tp-yt-paper-dialog, ytm-consent-bump-v2-lightbox, .ytp-chrome-top, .ytp-chrome-bottom, .ytp-watermark, .ytp-paid-content-overlay, .ytp-pause-overlay, .ytm-bottom-sheet-container, ytm-engagement-panel-section-list-renderer { display: none !important; visibility: hidden !important; opacity: 0 !important; pointer-events: none !important; }',
                      '#player-container-id, #player, .player-container, #movie_player, .html5-video-player, ytm-player, .player-size { position: fixed !important; inset: 0 !important; top: 0 !important; left: 0 !important; right: 0 !important; bottom: 0 !important; width: 100% !important; height: 100% !important; max-width: 100% !important; max-height: 100% !important; margin: 0 !important; padding: 0 !important; background: #000000 !important; z-index: 2147483640 !important; overflow: hidden !important; }',
                      '.html5-video-container { position: fixed !important; inset: 0 !important; top: 0 !important; left: 0 !important; right: 0 !important; bottom: 0 !important; width: 100% !important; height: 100% !important; display: flex !important; align-items: center !important; justify-content: center !important; transform: none !important; margin: 0 !important; padding: 0 !important; }',
                      'video.html5-main-video, video { position: static !important; top: auto !important; left: auto !important; right: auto !important; bottom: auto !important; width: 100% !important; height: 100% !important; max-width: 100% !important; max-height: 100% !important; margin: auto !important; object-fit: contain !important; transform: none !important; background: #000000 !important; }',
                      'body.hsc-fit-cover video.html5-main-video, body.hsc-fit-cover video { object-fit: cover !important; }',
                      '.ytp-unmute, .ytp-unmute-inner, .ytm-mute-button { opacity: 0 !important; pointer-events: none !important; width: 1px !important; height: 1px !important; overflow: hidden !important; }'
                    ].join('\n');
                    (document.head || document.documentElement).appendChild(style);
                    setTimeout(function() {
                      try { window.dispatchEvent(new Event('resize')); } catch (e) {}
                    }, 100);
                  }
                } catch (e) {}
              }

              function getVideoEl() {
                return document.querySelector('video');
              }

              function unmuteSafely(v) {
                try {
                  var unmuteBtns = document.querySelectorAll('.ytp-unmute, button[aria-label*="Unmute" i], .ytm-mute-button');
                  for (var i = 0; i < unmuteBtns.length; i++) {
                    try { unmuteBtns[i].click(); } catch (e2) {}
                  }
                  if (v) {
                    if (v.muted) v.muted = false;
                    if (v.volume < 0.99) v.volume = 1.0;
                  }
                } catch (e) {}
              }

              function applyBrowserSpeedIfNeeded(v) {
                var targetRate = window.__hscBrowserSpeed || 1.0;
                if (v && Math.abs((v.playbackRate || 1.0) - targetRate) > 0.01) {
                  v.playbackRate = targetRate;
                }
              }

              function reportProgress(v, forceSave) {
                try {
                  if (!v) return;
                  var sec = Math.floor(v.currentTime || 0);
                  var dur = (v.duration && isFinite(v.duration)) ? Math.floor(v.duration) : 0;
                  if (window.__hscBrowserVideoId && window.HscPlayerBridge) {
                    if (window.HscPlayerBridge.onPlaybackProgress) {
                      window.HscPlayerBridge.onPlaybackProgress(window.__hscBrowserVideoId, sec, dur);
                    }
                    var prevReported = typeof window.__hscBrowserLastReportedSec === 'number' ? window.__hscBrowserLastReportedSec : -1;
                    if (forceSave || Math.abs(sec - prevReported) >= 3) {
                      window.__hscBrowserLastReportedSec = sec;
                      if (window.HscPlayerBridge.onPlaybackTime) {
                        window.HscPlayerBridge.onPlaybackTime(window.__hscBrowserVideoId, sec);
                      }
                    }
                  }
                } catch (e) {}
              }

              function clearInlineVideoBounds(v) {
                try {
                  if (!v) return;
                  if (v.style.left) v.style.left = '0px';
                  if (v.style.top) v.style.top = '0px';
                  if (v.style.width && v.style.width !== '100%') v.style.width = '100%';
                  if (v.style.height && v.style.height !== '100%') v.style.height = '100%';
                } catch (e) {}
              }

              function bindVideo(v) {
                ensureTheaterCss();
                clearInlineVideoBounds(v);
                if (!v || v.__hscBound) return;
                v.__hscBound = true;
                try {
                  v.playsInline = true;
                  unmuteSafely(v);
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
                    ensureTheaterCss();
                    clearInlineVideoBounds(v);
                    unmuteSafely(v);
                    if (!window.__hscDidInitialSeek && window.__hscBrowserStartSec > 0 && v.currentTime < window.__hscBrowserStartSec - 2) {
                      v.currentTime = window.__hscBrowserStartSec;
                      window.__hscDidInitialSeek = true;
                    }
                    applyBrowserSpeedIfNeeded(v);
                    reportProgress(v, false);
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerReady();
                  } catch (e) {}
                };

                v.addEventListener('loadedmetadata', emitReady);
                v.addEventListener('canplay', emitReady);
                v.addEventListener('playing', function() {
                  try {
                    ensureTheaterCss();
                    clearInlineVideoBounds(v);
                    unmuteSafely(v);
                    applyBrowserSpeedIfNeeded(v);
                    reportProgress(v, false);
                    if (window.HscPlayerBridge) {
                      window.HscPlayerBridge.onPlayerReady();
                      window.HscPlayerBridge.onPlayerState(1);
                    }
                  } catch (e) {}
                });
                v.addEventListener('play', function() {
                  try {
                    unmuteSafely(v);
                    applyBrowserSpeedIfNeeded(v);
                    if (window.HscPlayerBridge) window.HscPlayerBridge.onPlayerState(1);
                  } catch (e) {}
                });
                v.addEventListener('pause', function() {
                  try {
                    reportProgress(v, true);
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
                  reportProgress(v, false);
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
                  ensureTheaterCss();
                  var v = getVideoEl();
                  if (v) {
                    unmuteSafely(v);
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
                    reportProgress(v, true);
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
                    reportProgress(v, true);
                  }
                } catch (e) {}
              };
              window.hscSeekTo = function(sec) {
                try {
                  var v = getVideoEl();
                  if (v) {
                    var dur = (v.duration && isFinite(v.duration)) ? v.duration : sec;
                    var target = Math.max(0, Math.min(dur, sec));
                    v.currentTime = target;
                    reportProgress(v, true);
                  }
                } catch (e) {}
              };
              window.hscSetSpeed = function(rate) {
                window.__hscBrowserSpeed = rate;
                try {
                  applyBrowserSpeedIfNeeded(getVideoEl());
                } catch (e) {}
              };
              window.hscSetFitMode = function(mode) {
                try {
                  if (!document.body) return;
                  if (mode === 'cover') {
                    document.body.classList.add('hsc-fit-cover');
                  } else {
                    document.body.classList.remove('hsc-fit-cover');
                  }
                } catch (e) {}
              };
              window.hscEnsureMaxVolume = function() {
                try {
                  unmuteSafely(getVideoEl());
                } catch (e) {}
              };
              window.hscGetCurrentTime = function() {
                try {
                  var v = getVideoEl();
                  return v ? Math.floor(v.currentTime || 0) : 0;
                } catch (e) { return 0; }
              };
              window.hscGetDuration = function() {
                try {
                  var v = getVideoEl();
                  return (v && v.duration && isFinite(v.duration)) ? Math.floor(v.duration) : 0;
                } catch (e) { return 0; }
              };

              ensureTheaterCss();
              bindVideo(getVideoEl());
              if (!window.__hscVideoWatcher) {
                window.__hscVideoWatcher = setInterval(function() {
                  ensureTheaterCss();
                  var v = getVideoEl();
                  bindVideo(v);
                  if (v && !v.paused) {
                    if (v.muted) unmuteSafely(v);
                    reportProgress(v, false);
                  }
                }, 500);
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
