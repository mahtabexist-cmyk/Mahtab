package com.example.watch

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri

object CustomTabsPlaybackHelper {

    private val COMMON_BROWSER_PACKAGES = listOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.sec.android.app.sbrowser",
        "com.brave.browser",
        "com.microsoft.emmx",
        "com.opera.browser",
        "com.opera.mini.native",
        "org.mozilla.firefox"
    )

    fun launchInCustomTab(
        context: Context,
        url: String,
        toolbarColorArgb: Int,
        preferAnchoredSheet: Boolean = true
    ): Result<Unit> {
        val uri = try {
            val parsed = url.toUri()
            if (parsed.scheme.isNullOrBlank() || parsed.host.isNullOrBlank()) {
                return Result.failure(IllegalArgumentException("Invalid lecture URL."))
            }
            parsed
        } catch (_: Exception) {
            return Result.failure(IllegalArgumentException("Invalid lecture URL."))
        }

        val needsNewTaskFlag = context !is Activity

        try {
            val darkParams = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(toolbarColorArgb)
                .setSecondaryToolbarColor(toolbarColorArgb)
                .setNavigationBarColor(toolbarColorArgb)
                .build()

            val builder = CustomTabsIntent.Builder()
                .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
                .setDefaultColorSchemeParams(darkParams)
                .setColorSchemeParams(CustomTabsIntent.COLOR_SCHEME_DARK, darkParams)
                .setUrlBarHidingEnabled(true)
                .setShowTitle(true)
                .setCloseButtonPosition(CustomTabsIntent.CLOSE_BUTTON_POSITION_END)
                .setShareState(CustomTabsIntent.SHARE_STATE_OFF)

            if (preferAnchoredSheet) {
                val displayMetrics = context.resources.displayMetrics
                val heightPx = (displayMetrics.heightPixels * 0.88f).toInt().coerceAtLeast(600)
                runCatching {
                    builder.setInitialActivityHeightPx(
                        heightPx,
                        CustomTabsIntent.ACTIVITY_HEIGHT_ADJUSTABLE
                    )
                }
            }

            val customTabsIntent = builder.build()

            if (needsNewTaskFlag) {
                customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            val customTabsPkg = runCatching {
                CustomTabsClient.getPackageName(context, null)
                    ?: CustomTabsClient.getPackageName(context, COMMON_BROWSER_PACKAGES, true)
            }.getOrNull()

            if (!customTabsPkg.isNullOrBlank()) {
                customTabsIntent.intent.`package` = customTabsPkg
            }
            customTabsIntent.launchUrl(context, uri)
            return Result.success(Unit)
        } catch (_: Exception) {
            // Fall through to standard browser VIEW intent if Custom Tabs fails
        }

        return try {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                if (needsNewTaskFlag) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(fallbackIntent)
            Result.success(Unit)
        } catch (_: Exception) {
            Result.failure(
                IllegalStateException("কোনো ব্রাউজার পাওয়া যায়নি। App Theater Player ব্যবহার করো।")
            )
        }
    }
}
