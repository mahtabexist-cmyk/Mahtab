package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.AcademyColors
import com.example.ui.theme.displayOutfit
import kotlinx.coroutines.delay

@Composable
fun LaunchSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.86f) }
    val contentAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
    }
    LaunchedEffect(visible) {
        if (visible) {
            contentAlpha.animateTo(1f, animationSpec = tween(durationMillis = 320))
            delay(650L)
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(260))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF103F23),
                            Color(0xFF071B10),
                            Color(0xFF050A07)
                        )
                    )
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onFinished
                )
                .testTag("launch_splash_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .padding(32.dp)
                    .alpha(contentAlpha.value)
            ) {
                Box(
                    modifier = Modifier
                        .size(132.dp)
                        .scale(logoScale.value)
                        .clip(RoundedCornerShape(32.dp))
                        .border(
                            width = 1.5.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    AcademyColors.electricLime.copy(alpha = 0.75f),
                                    Color(0xFF9333EA).copy(alpha = 0.65f)
                                )
                            ),
                            shape = RoundedCornerShape(32.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_hsc_logo_art),
                        contentDescription = "HSC Mission Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "HSC MISSION",
                        style = MaterialTheme.typography.headlineMedium.displayOutfit(),
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Dream Big · Study Hard",
                        style = MaterialTheme.typography.labelLarge,
                        color = AcademyColors.electricLime
                    )
                }

                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(logoScale.value)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(AcademyColors.electricLime)
                    )
                }
            }
        }
    }
}

private data class IntroTourSlide(
    val badge: String,
    val title: String,
    val subtitle: String,
    @DrawableRes val artRes: Int
)

private val TOUR_SLIDES = listOf(
    IntroTourSlide(
        badge = "01 · ADAPTIVE PLAN",
        title = "১৫৪ দিনের স্মার্ট HSC রুটিন",
        subtitle = "Physics, Chemistry, Math ও Biology প্রতিটি অধ্যায়ের ৫-স্টেপ চেকলিস্ট, মিস-ডে অটো শিফট এবং প্রগ্রেস বিশ্লেষণ এক স্ক্রিনে।",
        artRes = R.drawable.img_academy_hero_banner
    ),
    IntroTourSlide(
        badge = "02 · ANIME MENTOR",
        title = "WAIFU AI স্টাডি মেন্টর",
        subtitle = "তোমার লাইভ সিলেবাস প্রোগ্রেস দেখে রোজ বাস্তবমুখী রুটিন প্ল্যান, ছবির প্রশ্ন সলভ এবং স্মার্ট রিয়ালিটি চেক।",
        artRes = R.drawable.img_waifu_avatar
    ),
    IntroTourSlide(
        badge = "03 · DISTRACTION-FREE",
        title = "Focus Watch + Real Sound DSP",
        subtitle = "YouTube প্লেলিস্ট সিরিয়াল ক্লাস, ফুল-স্ক্রিন থিয়েটার ভিউ এবং মাল্টি-ব্যান্ড ভয়েস ক্ল্যারিটি সাউন্ড বুস্ট।",
        artRes = R.drawable.img_focus_watch_banner
    )
)

@Composable
fun AppIntroTourDialog(
    onDismiss: () -> Unit
) {
    var page by remember { mutableIntStateOf(0) }
    val slide = TOUR_SLIDES[page]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 420.dp)
                .testTag("app_intro_tour_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF0E1812),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = slide.artRes),
                        contentDescription = slide.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x26050A07),
                                        Color(0xCC060D09)
                                    )
                                )
                            )
                    )
                    Surface(
                        color = Color(0x99050A07),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close intro",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        color = Color(0xCC101B14),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = slide.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = AcademyColors.electricLime,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = slide.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    text = slide.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFC3D4C8),
                    textAlign = TextAlign.Start
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TOUR_SLIDES.indices.forEach { idx ->
                            val active = idx == page
                            Box(
                                modifier = Modifier
                                    .width(if (active) 22.dp else 8.dp)
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) AcademyColors.electricLime
                                        else Color.White.copy(alpha = 0.22f)
                                    )
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (page < TOUR_SLIDES.lastIndex) {
                            TextButton(onClick = onDismiss) {
                                Text("Skip", color = Color(0xFF9CB0A3))
                            }
                        }
                        Button(
                            onClick = {
                                if (page < TOUR_SLIDES.lastIndex) {
                                    page += 1
                                } else {
                                    onDismiss()
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AcademyColors.electricLime,
                                contentColor = AcademyColors.limeInk
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("intro_tour_next_button")
                        ) {
                            Text(
                                text = if (page < TOUR_SLIDES.lastIndex) "Next" else "Let's Study",
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.size(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
