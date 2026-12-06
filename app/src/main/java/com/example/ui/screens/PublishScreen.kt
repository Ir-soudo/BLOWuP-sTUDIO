package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Mp4ExportCodec
import com.example.core.Mp4ResolutionTarget
import com.example.core.copyTextToClipboard
import com.example.core.openVideoInPlayer
import com.example.core.queryVideoDurationMs
import com.example.core.resolveDisplayName
import com.example.core.shareVideoToPlatform
import com.example.data.model.CreatorProfile
import com.example.data.model.LocalRecordedVideo
import com.example.data.model.MultiPlatformCaptions
import com.example.data.model.SocialPlatform
import com.example.seo.VideoSeoPack
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GradientActionButton
import com.example.ui.components.Mp4ExportCard
import com.example.ui.components.StudioBadge
import com.example.ui.components.VideoSeoSerpCard
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralEmerald
import com.example.ui.viewmodel.AiActionState
import com.example.ui.viewmodel.AssemblyUiState
import com.example.ui.viewmodel.Mp4ExportUiState
import com.example.ui.viewmodel.UiState

@Composable
fun PublishScreen(
    profileState: UiState<CreatorProfile?>,
    recordedVideos: List<LocalRecordedVideo>,
    selectedVideoUriString: String?,
    publishCaption: String,
    captionsState: AiActionState<MultiPlatformCaptions>,
    videoSeoState: AiActionState<VideoSeoPack>,
    assemblyState: AssemblyUiState,
    mp4ExportState: Mp4ExportUiState,
    onSelectVideoUri: (String) -> Unit,
    onUpdateCaption: (String) -> Unit,
    onGenerateAllCaptions: (String, String) -> Unit,
    onGenerateVideoSeo: (String, String) -> Unit,
    onOpenAppSeoHub: () -> Unit,
    onAssembleTimeline: (List<Uri>) -> Unit,
    onExportMp4: (
        sourceUri: Uri,
        destinationSafUri: Uri?,
        fileName: String,
        codec: Mp4ExportCodec,
        resolution: Mp4ResolutionTarget
    ) -> Unit,
    onCancelMp4Export: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val activeNiche = (profileState as? UiState.Success)?.data?.niche ?: "Créateur"
    val selectedUri = selectedVideoUriString?.let { Uri.parse(it) }
    val selectedName = remember(selectedVideoUriString) {
        selectedUri?.let { resolveDisplayName(context, it) }
    }

    val timelineQueue = remember { mutableStateListOf<String>() }
    var totalTimelineMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(timelineQueue.toList()) {
        var total = 0L
        timelineQueue.forEach { uriStr ->
            total += queryVideoDurationMs(context, Uri.parse(uriStr))
        }
        totalTimelineMs = total
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSelectVideoUri(uri.toString())
            onNotify("Vidéo sélectionnée pour publication !")
        }
    }

    val timelineClipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 15)
    ) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                val raw = uri.toString()
                if (raw !in timelineQueue) {
                    timelineQueue.add(raw)
                }
            }
            onNotify("${uris.size} clip(s) ajouté(s) à la timeline.")
        }
    }

    val checklistItems = remember {
        mutableStateListOf(
            "Hook visuel & texte choc dans les 3 premières secondes" to false,
            "Format vertical 9:16 + aucune pause longue (> 0.5s)" to false,
            "Sous-titres dynamiques ajoutés pour le visionnage sans son" to false,
            "Publier entre 18h et 21h et répondre aux 10 premiers commentaires" to false
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Timeline multi-clips assembler up to 10 minutes (600s)
            item {
                Surface(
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
                                Icon(Icons.Rounded.MovieFilter, contentDescription = null, tint = BlowViolet)
                                Text(
                                    text = "Assemblage Timeline",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            StudioBadge(
                                text = "${formatMs(totalTimelineMs)} / 10:00",
                                accent = if (totalTimelineMs <= 600_000L) ViralEmerald else BlowPink
                            )
                        }

                        Text(
                            text = "Enchaîne plusieurs séquences filmées (même caméra et résolution) pour exporter une vidéo continue jusqu'à 10 minutes.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    timelineClipPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ajouter clips")
                            }
                            if (recordedVideos.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        var added = 0
                                        recordedVideos.reversed().forEach { rec ->
                                            if (rec.uriString !in timelineQueue) {
                                                timelineQueue.add(rec.uriString)
                                                added++
                                            }
                                        }
                                        if (added > 0) onNotify("$added prise(s) prompteur ajoutée(s) !")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("+ Prises (${recordedVideos.size})")
                                }
                            }
                        }

                        if (timelineQueue.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                timelineQueue.forEachIndexed { idx, uriStr ->
                                    val label = resolveDisplayName(context, Uri.parse(uriStr)) ?: "Clip #${idx + 1}"
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = StudioSurfaceElevated,
                                        border = BorderStroke(1.dp, StudioOutline)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${idx + 1}. $label",
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { timelineQueue.removeAt(idx) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Retirer le clip",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            GradientActionButton(
                                text = "Assembler ${timelineQueue.size} clips en 1 MP4",
                                icon = Icons.Rounded.MovieFilter,
                                loading = assemblyState is AssemblyUiState.Running,
                                onClick = {
                                    onAssembleTimeline(timelineQueue.map { Uri.parse(it) })
                                },
                                modifier = Modifier.testTag("assemble_timeline_button")
                            )
                        }

                        if (assemblyState is AssemblyUiState.Running) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LinearProgressIndicator(
                                    progress = { assemblyState.progress.coerceIn(0f, 1f) },
                                    color = BlowViolet,
                                    trackColor = StudioOutline,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Text(
                                    text = assemblyState.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BlowViolet
                                )
                            }
                        } else if (assemblyState is AssemblyUiState.Error) {
                            ErrorBanner(message = assemblyState.message)
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = StudioSurface,
                    border = BorderStroke(1.dp, StudioOutline)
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
                            Text(
                                text = "Poste partout en 1 clic",
                                style = MaterialTheme.typography.titleLarge
                            )
                            StudioBadge(text = "4 Réseaux", accent = ViralEmerald)
                        }

                        Text(
                            text = "Sélectionne ta vidéo, optimise tes légendes avec l'IA puis publie directement sur chaque plateforme.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = StudioSurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (selectedUri != null) ViralEmerald else StudioOutline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                                .testTag("publish_pick_video")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VideoLibrary,
                                    contentDescription = "Choisir une vidéo",
                                    tint = if (selectedUri != null) ViralEmerald else BlowPink,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedName ?: "Choisir une vidéo à publier",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = if (selectedUri != null) "Prête pour TikTok, Reels & Shorts" else "Galerie ou prise prompteur récente",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selectedUri != null) {
                                    IconButton(onClick = { openVideoInPlayer(context, selectedUri) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Lire la vidéo",
                                            tint = ViralEmerald
                                        )
                                    }
                                }
                            }
                        }

                        if (recordedVideos.isNotEmpty()) {
                            Text(
                                text = "Prises & assemblages récents :",
                                style = MaterialTheme.typography.labelLarge,
                                color = BlowViolet
                            )
                            recordedVideos.take(4).forEach { rec ->
                                val isChosen = rec.uriString == selectedVideoUriString
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isChosen) BlowPink.copy(alpha = 0.14f) else StudioSurfaceElevated,
                                    border = BorderStroke(1.dp, if (isChosen) BlowPink else StudioOutline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectVideoUri(rec.uriString) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = rec.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = formatMs(rec.durationMs),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BlowPink
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = publishCaption,
                            onValueChange = onUpdateCaption,
                            label = { Text("Légende & hashtags (ou sujet pour l'IA)") },
                            placeholder = { Text("Ex: Les 3 secrets pour exploser sur TikTok en 2026...") },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BlowPink,
                                unfocusedBorderColor = StudioOutline,
                                focusedContainerColor = StudioSurfaceElevated,
                                unfocusedContainerColor = StudioSurfaceElevated
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("publish_caption_input")
                        )

                        GradientActionButton(
                            text = "Adapter légendes aux 4 réseaux (IA)",
                            icon = Icons.Rounded.AutoAwesome,
                            loading = captionsState is AiActionState.Loading,
                            onClick = { onGenerateAllCaptions(publishCaption, activeNiche) },
                            modifier = Modifier.testTag("generate_multi_captions_button")
                        )

                        if (captionsState is AiActionState.Error) {
                            ErrorBanner(message = captionsState.message)
                        }
                    }
                }
            }

            if (captionsState is AiActionState.Success) {
                val c = captionsState.data
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = StudioSurface,
                        border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Légendes optimisées par réseau",
                                style = MaterialTheme.typography.titleMedium,
                                color = BlowViolet
                            )
                            PlatformCaptionBox("TikTok", c.tiktok, onCopy = {
                                copyTextToClipboard(context, "TikTok", c.tiktok)
                                onUpdateCaption(c.tiktok)
                                onNotify("Légende TikTok copiée !")
                            })
                            PlatformCaptionBox("Instagram Reels", c.instagram, onCopy = {
                                copyTextToClipboard(context, "Instagram", c.instagram)
                                onUpdateCaption(c.instagram)
                                onNotify("Légende Instagram copiée !")
                            })
                            PlatformCaptionBox(
                                "YouTube Shorts",
                                "${c.youtubeTitle}\n\n${c.youtubeDesc}",
                                onCopy = {
                                    val full = "${c.youtubeTitle}\n\n${c.youtubeDesc}"
                                    copyTextToClipboard(context, "YouTube", full)
                                    onUpdateCaption(full)
                                    onNotify("Titre & description YouTube copiés !")
                                }
                            )
                            PlatformCaptionBox("Facebook Reels", c.facebook, onCopy = {
                                copyTextToClipboard(context, "Facebook", c.facebook)
                                onUpdateCaption(c.facebook)
                                onNotify("Légende Facebook copiée !")
                            })
                        }
                    }
                }
            }

            item {
                Mp4ExportCard(
                    selectedUri = selectedUri,
                    exportState = mp4ExportState,
                    onExportMp4 = onExportMp4,
                    onCancelExport = onCancelMp4Export,
                    onNotify = onNotify
                )
            }

            item {
                VideoSeoSerpCard(
                    topicOrCaption = publishCaption.ifBlank { selectedName.orEmpty() },
                    niche = activeNiche,
                    videoSeoState = videoSeoState,
                    onGenerateVideoSeo = onGenerateVideoSeo,
                    onOpenAppSeoHub = onOpenAppSeoHub,
                    onNotify = onNotify
                )
            }

            item {
                Text(
                    text = "Lancer la publication",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            item {
                val captions = (captionsState as? AiActionState.Success)?.data
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlatformShareButton(
                            platform = SocialPlatform.TIKTOK,
                            accent = BlowPink,
                            onClick = {
                                val text = captions?.tiktok?.ifBlank { publishCaption } ?: publishCaption
                                val direct = shareVideoToPlatform(context, selectedUri, text, SocialPlatform.TIKTOK)
                                onNotify(
                                    if (direct) "Légende copiée ! Colle-la dans TikTok."
                                    else "Légende copiée ! Choisis TikTok dans le menu de partage."
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        PlatformShareButton(
                            platform = SocialPlatform.INSTAGRAM,
                            accent = BlowViolet,
                            onClick = {
                                val text = captions?.instagram?.ifBlank { publishCaption } ?: publishCaption
                                val direct = shareVideoToPlatform(context, selectedUri, text, SocialPlatform.INSTAGRAM)
                                onNotify(
                                    if (direct) "Légende copiée ! Colle-la dans Instagram."
                                    else "Légende copiée ! Choisis Instagram dans le partage."
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PlatformShareButton(
                            platform = SocialPlatform.YOUTUBE,
                            accent = Color(0xFFFF6B6B),
                            onClick = {
                                val ytText = if (captions != null && captions.youtubeTitle.isNotBlank()) {
                                    "${captions.youtubeTitle}\n\n${captions.youtubeDesc}"
                                } else publishCaption
                                val direct = shareVideoToPlatform(context, selectedUri, ytText, SocialPlatform.YOUTUBE)
                                onNotify(
                                    if (direct) "Titre & description copiés ! Colle-les dans YouTube."
                                    else "Titre copié ! Choisis YouTube dans le partage."
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        PlatformShareButton(
                            platform = SocialPlatform.FACEBOOK,
                            accent = Color(0xFF60A5FA),
                            onClick = {
                                val text = captions?.facebook?.ifBlank { publishCaption } ?: publishCaption
                                val direct = shareVideoToPlatform(context, selectedUri, text, SocialPlatform.FACEBOOK)
                                onNotify(
                                    if (direct) "Légende copiée ! Colle-la dans Facebook."
                                    else "Légende copiée ! Choisis Facebook dans le partage."
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            shareVideoToPlatform(context, selectedUri, publishCaption, null)
                            onNotify("Légende copiée ! Menu de partage ouvert.")
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, StudioOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("universal_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Partager via le menu Android")
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = StudioSurface,
                    border = BorderStroke(1.dp, StudioOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.RocketLaunch, contentDescription = null, tint = ViralEmerald)
                            Text(
                                text = "Checklist Avant Publication",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        checklistItems.forEachIndexed { idx, (label, checked) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        checklistItems[idx] = label to !checked
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = if (checked) ViralEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (checked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun PlatformCaptionBox(
    label: String,
    text: String,
    onCopy: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, StudioOutline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = BlowPink
                )
                IconButton(onClick = onCopy, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copier légende $label",
                        tint = BlowViolet,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(text = text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PlatformShareButton(
    platform: SocialPlatform,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = accent.copy(alpha = 0.16f),
            contentColor = accent
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier.height(54.dp)
    ) {
        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = platform.shortLabel,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
    }
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format("%02d:%02d", min, sec)
}
