package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.SocialPlatform
import com.example.ui.components.BlowUpLogoMark
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioBadge
import com.example.ui.navigation.StudioTab
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralAmber
import com.example.ui.theme.ViralEmerald
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class OnboardingPageData(
    val badge: String,
    val title: String,
    val subtitle: String,
    val drawableRes: Int,
    val accent: Color,
    val targetTab: StudioTab
)

@Composable
fun OnboardingCarouselScreen(
    onFinish: (StudioTab?) -> Unit,
    onSkip: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val pages = remember {
        listOf(
            OnboardingPageData(
                badge = "1 • CRÉATION VIDÉO IA",
                title = "Scripts viraux & timelines jusqu'à 10 min",
                subtitle = "Génère des accroches anti-scroll, des plans détaillés et des légendes adaptées à chaque plateforme.",
                drawableRes = R.drawable.img_onboarding_creation_1796553397703,
                accent = BlowPink,
                targetTab = StudioTab.SCRIPTS
            ),
            OnboardingPageData(
                badge = "2 • ANALYTICS & CROISSANCE",
                title = "Audite tes comptes & projette ta vitesse",
                subtitle = "Analyse TikTok, YouTube, Instagram et Facebook, compare Avant / Après et simule ta croissance à 7, 30 et 90 jours.",
                drawableRes = R.drawable.img_onboarding_analytics_1796553397418,
                accent = ViralEmerald,
                targetTab = StudioTab.GROWTH
            ),
            OnboardingPageData(
                badge = "3 • PROMPTEUR CAMÉRA PRO",
                title = "Filme en 1 prise jusqu'en 4K / 8K",
                subtitle = "Lis ton texte fluide devant l'objectif, ajuste vitesse et miroir, et assemble tes séquences jusqu'à 10 minutes.",
                drawableRes = R.drawable.img_onboarding_teleprompter_1796553398976,
                accent = BlowViolet,
                targetTab = StudioTab.PROMPTER
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val activePage = pages[pagerState.currentPage]
    val animatedGlowColor by animateColorAsState(
        targetValue = activePage.accent,
        label = "onboardingGlow"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Halo atmosphérique dynamique selon la diapositive active
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedGlowColor.copy(alpha = 0.22f),
                        BlowViolet.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.22f),
                    radius = size.width * 0.9f
                ),
                radius = size.width * 0.9f,
                center = Offset(size.width * 0.5f, size.height * 0.22f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Barre supérieure : Logo + Passer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BlowUpLogoMark(size = 30.dp)
                    Text(
                        text = "BlowUp Studio",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    StudioBadge(text = "Démarrage", accent = animatedGlowColor)
                }

                TextButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("onboarding_skip_button")
                ) {
                    Text(
                        text = "Passer",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Carrousel interactif
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("onboarding_pager"),
                pageSpacing = 14.dp
            ) { pageIndex ->
                val page = pages[pageIndex]
                val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction)
                    .absoluteValue.coerceIn(0f, 1f)
                val scale = 1f - (pageOffset * 0.05f)
                val alpha = 1f - (pageOffset * 0.28f)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                        }
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Illustration générée
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = StudioSurface,
                        border = BorderStroke(1.2.dp, page.accent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                painter = painterResource(id = page.drawableRes),
                                contentDescription = page.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color.Transparent,
                                                StudioObsidian.copy(alpha = 0.72f)
                                            )
                                        )
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(12.dp)
                            ) {
                                StudioBadge(text = page.badge, accent = page.accent)
                            }
                        }
                    }

                    Text(
                        text = page.title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = page.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    // Mini-démonstrateur interactif propre à chaque pilier
                    when (pageIndex) {
                        0 -> InteractiveVideoCreationPreview()
                        1 -> InteractiveAnalyticsPreview()
                        else -> InteractiveTeleprompterPreview()
                    }
                }
            }

            // Indicateurs de page + Boutons de navigation
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pages.forEachIndexed { idx, page ->
                        val isCurrent = idx == pagerState.currentPage
                        val pillWidth by animateDpAsState(
                            targetValue = if (isCurrent) 28.dp else 10.dp,
                            animationSpec = spring(),
                            label = "indicatorWidth"
                        )
                        Box(
                            modifier = Modifier
                                .height(10.dp)
                                .width(pillWidth)
                                .clip(CircleShape)
                                .background(
                                    if (isCurrent) page.accent else StudioOutline
                                )
                                .clickable {
                                    scope.launch { pagerState.animateScrollToPage(idx) }
                                }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pagerState.currentPage > 0) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                }
                            },
                            border = BorderStroke(1.dp, StudioOutline),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("onboarding_prev_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Précédent",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    val isLastPage = pagerState.currentPage == pages.lastIndex
                    GradientActionButton(
                        text = if (isLastPage) "C'est parti !" else "Suivant",
                        icon = if (isLastPage) Icons.Rounded.RocketLaunch else Icons.AutoMirrored.Rounded.ArrowForward,
                        onClick = {
                            if (isLastPage) {
                                onFinish(null)
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("onboarding_next_button")
                    )
                }

                TextButton(
                    onClick = { onFinish(activePage.targetTab) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = when (activePage.targetTab) {
                            StudioTab.SCRIPTS -> "Tester directement Scripts IA →"
                            StudioTab.GROWTH -> "Ouvrir directement Analytics & Croissance →"
                            else -> "Lancer directement le Prompteur →"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = activePage.accent
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveVideoCreationPreview() {
    val presets = remember {
        listOf(
            Triple(
                "Hook 30s",
                "« Arrête de perdre 2h par jour sur tes montages : voici la méthode en 3 clics. »",
                "1 plan rapide • Score viral est. 89/100"
            ),
            Triple(
                "Tuto 3 min",
                "« 3 erreurs caméra qui ruinent ta portée (et comment les corriger dès aujourd'hui). »",
                "5 séquences rythmées • Relance toutes les 35s"
            ),
            Triple(
                "Timeline 10 min",
                "« Le guide complet étape par étape pour passer de 0 à 10 000 abonnés en 90 jours. »",
                "12 séquences chapitrées • Assemblage MP4 multi-clips"
            )
        )
    }
    var selectedIdx by remember { mutableIntStateOf(0) }
    val active = presets[selectedIdx]

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = BlowPink, modifier = Modifier.size(16.dp))
                Text(
                    text = "Essaie un format de script",
                    style = MaterialTheme.typography.labelLarge,
                    color = BlowPink
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEachIndexed { idx, item ->
                    val chosen = idx == selectedIdx
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedIdx = idx },
                        shape = RoundedCornerShape(12.dp),
                        color = if (chosen) BlowPink.copy(alpha = 0.2f) else StudioSurfaceElevated,
                        border = BorderStroke(1.dp, if (chosen) BlowPink else StudioOutline)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = item.first,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (chosen) BlowPink else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(text = active.second, style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = active.third,
                        style = MaterialTheme.typography.labelSmall,
                        color = ViralEmerald
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveAnalyticsPreview() {
    var platform by remember { mutableStateOf(SocialPlatform.TIKTOK) }
    val stats = when (platform) {
        SocialPlatform.TIKTOK -> Triple("87/100", "+520 ab./sem", "Levier n°1 : Rétention 3s & boucle de fin")
        SocialPlatform.YOUTUBE -> Triple("89/100", "+640 ab./sem", "Levier n°1 : Shorts d'entrée + Vidéo 8-10 min")
        SocialPlatform.INSTAGRAM -> Triple("88/100", "+480 ab./sem", "Levier n°1 : Partages en DM & Carrousels")
        SocialPlatform.FACEBOOK -> Triple("86/100", "+410 ab./sem", "Levier n°1 : Vidéos natives 2-4 min & débats")
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = ViralEmerald, modifier = Modifier.size(16.dp))
                Text(
                    text = "Simule un réseau social",
                    style = MaterialTheme.typography.labelLarge,
                    color = ViralEmerald
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SocialPlatform.entries.forEach { p ->
                    val chosen = p == platform
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { platform = p },
                        shape = RoundedCornerShape(12.dp),
                        color = if (chosen) ViralEmerald.copy(alpha = 0.2f) else StudioSurfaceElevated,
                        border = BorderStroke(1.dp, if (chosen) ViralEmerald else StudioOutline)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = p.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (chosen) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (chosen) ViralEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, StudioOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StudioBadge(text = "Score cible ${stats.first}", accent = ViralEmerald)
                        StudioBadge(text = stats.second, accent = BlowPink)
                    }
                    Text(
                        text = stats.third,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveTeleprompterPreview() {
    var playing by remember { mutableStateOf(true) }
    var speedFactor by remember { mutableFloatStateOf(1.4f) }
    val scrollState = rememberScrollState()

    LaunchedEffect(playing, speedFactor) {
        while (playing) {
            if (scrollState.value >= scrollState.maxValue && scrollState.maxValue > 0) {
                scrollState.scrollTo(0)
            } else {
                scrollState.scrollBy(speedFactor)
            }
            delay(28L)
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = BlowViolet, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Aperçu Prompteur en direct",
                        style = MaterialTheme.typography.labelLarge,
                        color = BlowViolet
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("1x" to 1.0f, "2x" to 2.2f).forEach { (label, spd) ->
                        val active = speedFactor == spd
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) BlowViolet.copy(alpha = 0.22f) else StudioSurfaceElevated,
                            border = BorderStroke(1.dp, if (active) BlowViolet else StudioOutline),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { speedFactor = spd }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) BlowViolet else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BlowPink.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, BlowPink),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { playing = !playing }
                    ) {
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "Pause" else "Lire",
                            tint = BlowPink,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(16.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StudioObsidian,
                border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Arrête de scroller si tu veux enfin faire décoller tes vues.\n\n" +
                            "Regarde droit vers ta caméra : BlowUp fait défiler ton script au rythme exact de ta voix.\n\n" +
                            "Enregistre en HD/4K jusqu'à 10 minutes en une seule prise !",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = ViralAmber
                    )
                }
            }
        }
    }
}
