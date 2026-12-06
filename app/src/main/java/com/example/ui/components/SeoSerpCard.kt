package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.copyTextToClipboard
import com.example.seo.SeoSerpEngine
import com.example.seo.VideoSeoPack
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralAmber
import com.example.ui.theme.ViralEmerald
import com.example.ui.viewmodel.AiActionState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppSeoSerpHubDialog(
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var domainInput by rememberSaveable { mutableStateOf(SeoSerpEngine.DEFAULT_DOMAIN) }
    var metaTitleInput by rememberSaveable { mutableStateOf(SeoSerpEngine.DEFAULT_META_TITLE) }
    var metaDescInput by rememberSaveable { mutableStateOf(SeoSerpEngine.DEFAULT_META_DESCRIPTION) }
    var sha256Input by rememberSaveable { mutableStateOf("") }

    val asoPack = remember { SeoSerpEngine.buildPlayStoreAsoPack() }
    val serpPreview = remember(domainInput, metaTitleInput, metaDescInput) {
        SeoSerpEngine.buildSerpPreview(domainInput, metaTitleInput, metaDescInput)
    }
    val (seoScore, checks) = remember(domainInput, metaTitleInput, metaDescInput, sha256Input) {
        SeoSerpEngine.evaluateAppSeoReadiness(
            domain = domainInput,
            hasAppLinksManifest = true,
            hasJsonLdSchema = true,
            hasSitemapAndRobots = true,
            sha256Fingerprint = sha256Input,
            playTitle = asoPack.appTitle,
            metaTitle = metaTitleInput,
            metaDesc = metaDescInput
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 20.dp),
            shape = RoundedCornerShape(26.dp),
            color = StudioObsidian,
            border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.55f))
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = ViralEmerald
                        )
                        Column {
                            Text(
                                text = "SEO & Google SERP",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Visibilité moteur de recherche & App Links",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_seo_hub_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Fermer le hub SEO"
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Readiness Score + Truth Note
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = StudioSurface,
                        border = BorderStroke(1.dp, ViralEmerald.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            ViralScoreGauge(
                                score = seoScore,
                                label = "Score SEO",
                                size = 84.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Prêt pour l'indexation SERP",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "App Links intégrés dans AndroidManifest.xml + pack HTML Schema.org / sitemap.xml prêt à publier sur ton domaine et Google Play.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Live Google SERP Snippet Preview
                    Text(
                        text = "Aperçu en haut de la SERP Google",
                        style = MaterialTheme.typography.titleMedium,
                        color = BlowViolet
                    )
                    GoogleSerpSnippetCard(
                        title = serpPreview.title,
                        breadcrumbUrl = serpPreview.breadcrumbUrl,
                        metaDescription = serpPreview.metaDescription,
                        sitelinks = serpPreview.richSitelines,
                        faqHighlight = serpPreview.faqHighlight
                    )

                    // Editable SEO fields
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = StudioSurface,
                        border = BorderStroke(1.dp, StudioOutline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Paramètres de ton site & App Links",
                                style = MaterialTheme.typography.titleMedium
                            )
                            OutlinedTextField(
                                value = domainInput,
                                onValueChange = { domainInput = it },
                                label = { Text("Nom de domaine cible") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ViralEmerald,
                                    unfocusedBorderColor = StudioOutline,
                                    focusedContainerColor = StudioSurfaceElevated,
                                    unfocusedContainerColor = StudioSurfaceElevated
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("seo_domain_input")
                            )
                            OutlinedTextField(
                                value = metaTitleInput,
                                onValueChange = { metaTitleInput = it.take(70) },
                                label = { Text("Balise <title> SERP (${metaTitleInput.length}/60 car.)") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BlowPink,
                                    unfocusedBorderColor = StudioOutline,
                                    focusedContainerColor = StudioSurfaceElevated,
                                    unfocusedContainerColor = StudioSurfaceElevated
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = metaDescInput,
                                onValueChange = { metaDescInput = it.take(170) },
                                label = { Text("Meta-description (${metaDescInput.length}/160 car.)") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BlowViolet,
                                    unfocusedBorderColor = StudioOutline,
                                    focusedContainerColor = StudioSurfaceElevated,
                                    unfocusedContainerColor = StudioSurfaceElevated
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = sha256Input,
                                onValueChange = { sha256Input = it },
                                label = { Text("Empreinte SHA-256 Play (assetlinks.json)") },
                                placeholder = { Text("Ex: 14:6D:E9:83:C5:73:06:50:D8:EE...") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ViralAmber,
                                    unfocusedBorderColor = StudioOutline,
                                    focusedContainerColor = StudioSurfaceElevated,
                                    unfocusedContainerColor = StudioSurfaceElevated
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Checklist
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = StudioSurface,
                        border = BorderStroke(1.dp, StudioOutline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Contrôles techniques SERP & ASO",
                                style = MaterialTheme.typography.titleMedium
                            )
                            checks.forEach { check ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (check.passed) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (check.passed) ViralEmerald else ViralAmber,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = check.title,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = check.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Copyable Web & ASO assets
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = StudioSurface,
                        border = BorderStroke(1.dp, BlowPink.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Code, contentDescription = null, tint = BlowPink)
                                Text(
                                    text = "Pack Web & Play Store prêt à déployer",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = "Pour qu'un moteur de recherche (Google, Bing) affiche BlowUp Studio en haut de la SERP, héberge ces fichiers sur ton domaine et soumets le sitemap dans Google Search Console :",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val html = SeoSerpEngine.buildLandingHtml(
                                            domainInput,
                                            metaTitleInput,
                                            metaDescInput
                                        )
                                        copyTextToClipboard(context, "index.html", html)
                                        onNotify("Page index.html + Schema.org JSON-LD copiée !")
                                    },
                                    modifier = Modifier.testTag("copy_seo_html_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copier index.html")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val sitemap = SeoSerpEngine.buildSitemapXml(domainInput)
                                        copyTextToClipboard(context, "sitemap.xml", sitemap)
                                        onNotify("sitemap.xml copié !")
                                    }
                                ) {
                                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copier sitemap.xml")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val robots = SeoSerpEngine.buildRobotsTxt(domainInput)
                                        copyTextToClipboard(context, "robots.txt", robots)
                                        onNotify("robots.txt copié !")
                                    }
                                ) {
                                    Text("Copier robots.txt")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val assetLinks = SeoSerpEngine.buildAssetLinksJson(
                                            sha256Fingerprint = sha256Input
                                        )
                                        copyTextToClipboard(context, "assetlinks.json", assetLinks)
                                        onNotify(".well-known/assetlinks.json copié !")
                                    }
                                ) {
                                    Text("Copier assetlinks.json")
                                }
                            }

                            Button(
                                onClick = {
                                    val asoText = buildString {
                                        append("Titre Play Store (${asoPack.appTitle.length}/30) : ${asoPack.appTitle}\n\n")
                                        append("Description courte : ${asoPack.shortDescription}\n\n")
                                        append("Description complète :\n${asoPack.fullDescription}\n\n")
                                        append("Mots-clés : ${asoPack.tags.joinToString(", ")}")
                                    }
                                    copyTextToClipboard(context, "Fiche ASO Play Store", asoText)
                                    onNotify("Fiche Play Store ASO optimisée copiée !")
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BlowViolet.copy(alpha = 0.2f),
                                    contentColor = BlowViolet
                                ),
                                border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Copier la fiche Play Store ASO", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoSeoSerpCard(
    topicOrCaption: String,
    niche: String,
    videoSeoState: AiActionState<VideoSeoPack>,
    onGenerateVideoSeo: (String, String) -> Unit,
    onOpenAppSeoHub: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = BlowViolet)
                    Text(
                        text = "SEO & Google SERP",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                StudioBadge(text = "Rich Snippets", accent = BlowViolet)
            }

            Text(
                text = "Génère un titre, une meta-description et des mots-clés longue traîne pour classer ta vidéo sur Google, YouTube et TikTok Search.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            GradientActionButton(
                text = "Optimiser pour Google SERP (IA)",
                icon = Icons.Rounded.Search,
                loading = videoSeoState is AiActionState.Loading,
                onClick = { onGenerateVideoSeo(topicOrCaption, niche) },
                modifier = Modifier.testTag("generate_video_seo_button")
            )

            OutlinedButton(
                onClick = onOpenAppSeoHub,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, ViralEmerald.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_app_seo_hub_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = ViralEmerald,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Configurer SEO & SERP de BlowUp Studio",
                    color = ViralEmerald,
                    fontWeight = FontWeight.SemiBold
                )
            }

            when (videoSeoState) {
                is AiActionState.Error -> {
                    ErrorBanner(message = videoSeoState.message)
                }

                is AiActionState.Success -> {
                    val pack = videoSeoState.data
                    GoogleSerpSnippetCard(
                        title = pack.seoTitle,
                        breadcrumbUrl = "https://${SeoSerpEngine.DEFAULT_DOMAIN} › ${pack.slug}",
                        metaDescription = pack.metaDescription,
                        sitelinks = listOf(pack.primaryKeyword) + pack.longTailKeywords.take(3),
                        faqHighlight = null
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pack.longTailKeywords.forEach { kw ->
                            StudioBadge(text = kw, accent = BlowPink)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val text = "${pack.seoTitle}\n\n${pack.metaDescription}\n\nMots-clés : ${pack.primaryKeyword}, ${pack.longTailKeywords.joinToString(", ")}"
                                copyTextToClipboard(context, "SEO Vidéo", text)
                                onNotify("Titre & meta SEO copiés !")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copier Meta")
                        }
                        OutlinedButton(
                            onClick = {
                                copyTextToClipboard(context, "JSON-LD VideoObject", pack.jsonLdVideoObject)
                                onNotify("Schema VideoObject JSON-LD copié !")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copier JSON-LD")
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoogleSerpSnippetCard(
    title: String,
    breadcrumbUrl: String,
    metaDescription: String,
    sitelinks: List<String>,
    faqHighlight: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("google_serp_preview_card"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1A1C24),
        border = BorderStroke(1.dp, Color(0xFF33394D))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(BlowPink.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "B",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = BlowPink
                    )
                }
                Column {
                    Text(
                        text = "BlowUp Studio",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE8EAED)
                    )
                    Text(
                        text = breadcrumbUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9AA0A6),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color(0xFF8AB4F8),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = metaDescription,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFFBDC1C6),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (sitelinks.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sitelinks.take(4).forEach { link ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF262A36)
                        ) {
                            Text(
                                text = link,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF8AB4F8),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (!faqHighlight.isNullOrBlank()) {
                Text(
                    text = faqHighlight,
                    style = MaterialTheme.typography.labelSmall,
                    color = ViralEmerald
                )
            }
        }
    }
}
