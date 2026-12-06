package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import com.example.core.Mp4ExportCodec
import com.example.core.Mp4ResolutionTarget
import com.example.core.SourceVideoInfo
import com.example.core.defaultMp4ExportFileName
import com.example.core.formatFileSizeMb
import com.example.core.inspectDeviceCodecs
import com.example.core.inspectSourceVideo
import com.example.core.openVideoInPlayer
import com.example.core.shareVideoToPlatform
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralAmber
import com.example.ui.theme.ViralEmerald
import com.example.ui.viewmodel.Mp4ExportUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Mp4ExportCard(
    selectedUri: Uri?,
    exportState: Mp4ExportUiState,
    onExportMp4: (
        sourceUri: Uri,
        destinationSafUri: Uri?,
        fileName: String,
        codec: Mp4ExportCodec,
        resolution: Mp4ResolutionTarget
    ) -> Unit,
    onCancelExport: () -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val deviceCodecs = remember { inspectDeviceCodecs() }
    var sourceInfo by remember(selectedUri) { mutableStateOf<SourceVideoInfo?>(null) }

    var selectedCodec by rememberSaveable { mutableStateOf(Mp4ExportCodec.H264_UNIVERSAL) }
    var selectedResolution by rememberSaveable { mutableStateOf(Mp4ResolutionTarget.ORIGINAL) }
    var fileNameInput by rememberSaveable { mutableStateOf(defaultMp4ExportFileName()) }

    LaunchedEffect(selectedUri) {
        sourceInfo = if (selectedUri != null) {
            inspectSourceVideo(context, selectedUri)
        } else {
            null
        }
        if (selectedUri != null) {
            fileNameInput = defaultMp4ExportFileName()
        }
    }

    // SAF zero-permission "Save As" picker for custom folders / SD card
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { destUri ->
        val src = selectedUri
        if (destUri != null && src != null) {
            onExportMp4(
                src,
                destUri,
                fileNameInput,
                selectedCodec,
                selectedResolution
            )
        }
    }

    val isRunning = exportState is Mp4ExportUiState.Running

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, ViralEmerald.copy(alpha = 0.45f))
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
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = ViralEmerald
                    )
                    Text(
                        text = "Exporter en MP4",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                StudioBadge(text = "H.264 / HEVC", accent = ViralEmerald)
            }

            Text(
                text = "Enregistre ton projet vidéo sur le stockage de l'appareil au format MP4 optimisé et lisible sur tout téléphone Android.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Hardware / Android codec support summary
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CodecCapabilityPill(
                    label = "H.264 / AVC",
                    supported = deviceCodecs.supportsH264Encoder
                )
                CodecCapabilityPill(
                    label = "H.265 / HEVC",
                    supported = deviceCodecs.supportsHevcEncoder
                )
                CodecCapabilityPill(
                    label = "Audio AAC",
                    supported = deviceCodecs.supportsAacEncoder
                )
            }

            // Source inspection card
            if (selectedUri == null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioSurfaceElevated,
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Sélectionne ci-dessous une prise prompteur, un assemblage timeline ou une vidéo de la galerie pour débloquer l'export MP4.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                sourceInfo?.let { info ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioSurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (info.isAndroidMp4Compatible) ViralEmerald.copy(alpha = 0.5f)
                            else ViralAmber.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Source : ${info.displayName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                StudioBadge(
                                    text = if (info.isAndroidMp4Compatible) "MP4 Natif" else "Conversion requise",
                                    accent = if (info.isAndroidMp4Compatible) ViralEmerald else ViralAmber
                                )
                            }
                            Text(
                                text = info.codecSummary(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // File name input
                OutlinedTextField(
                    value = fileNameInput,
                    onValueChange = { if (!isRunning) fileNameInput = it },
                    label = { Text("Nom du fichier (.mp4)") },
                    singleLine = true,
                    enabled = !isRunning,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ViralEmerald,
                        unfocusedBorderColor = StudioOutline,
                        focusedContainerColor = StudioSurfaceElevated,
                        unfocusedContainerColor = StudioSurfaceElevated
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mp4_export_filename_input")
                )

                // Codec selector
                Text(
                    text = "Profil codec Android",
                    style = MaterialTheme.typography.labelLarge,
                    color = BlowViolet
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mp4ExportCodec.entries.forEach { codec ->
                        val hevcUnavailable = codec == Mp4ExportCodec.HEVC_HIGH_EFFICIENCY && !deviceCodecs.supportsHevcEncoder
                        val remuxDisabled = codec == Mp4ExportCodec.FAST_REMUX_ORIGINAL &&
                            sourceInfo?.isAndroidMp4Compatible == false
                        val enabled = !isRunning && !hevcUnavailable && !remuxDisabled
                        val selected = selectedCodec == codec

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = when {
                                selected -> BlowPink.copy(alpha = 0.14f)
                                else -> StudioSurfaceElevated
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) BlowPink else StudioOutline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = enabled) {
                                    selectedCodec = codec
                                    if (codec == Mp4ExportCodec.FAST_REMUX_ORIGINAL) {
                                        selectedResolution = Mp4ResolutionTarget.ORIGINAL
                                    }
                                }
                                .testTag("mp4_codec_${codec.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HighQuality,
                                    contentDescription = null,
                                    tint = when {
                                        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        selected -> BlowPink
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = codec.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (enabled) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                    )
                                    Text(
                                        text = when {
                                            hevcUnavailable -> "Encodeur H.265 non disponible sur cet appareil"
                                            remuxDisabled -> "Nécessite une source déjà en H.264/HEVC + AAC"
                                            else -> codec.subtitle
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Resolution target selector
                if (selectedCodec != Mp4ExportCodec.FAST_REMUX_ORIGINAL) {
                    Text(
                        text = "Résolution de sortie",
                        style = MaterialTheme.typography.labelLarge,
                        color = BlowViolet
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Mp4ResolutionTarget.entries.forEach { res ->
                            val isSelected = selectedResolution == res
                            FilterChip(
                                selected = isSelected,
                                enabled = !isRunning,
                                onClick = { selectedResolution = res },
                                label = { Text(res.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ViralEmerald.copy(alpha = 0.2f),
                                    selectedLabelColor = ViralEmerald
                                )
                            )
                        }
                    }
                }

                // Action buttons
                if (isRunning) {
                    val running = exportState as Mp4ExportUiState.Running
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(
                            progress = { running.progress.coerceIn(0f, 1f) },
                            color = ViralEmerald,
                            trackColor = StudioOutline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = running.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = ViralEmerald,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onCancelExport,
                                modifier = Modifier.testTag("cancel_mp4_export_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Annuler l'export MP4",
                                    tint = ViralAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Annuler", color = ViralAmber)
                            }
                        }
                    }
                } else {
                    GradientActionButton(
                        text = "Exporter en MP4 (Galerie)",
                        icon = Icons.Rounded.Download,
                        onClick = {
                            onExportMp4(
                                selectedUri,
                                null,
                                fileNameInput,
                                selectedCodec,
                                selectedResolution
                            )
                        },
                        modifier = Modifier.testTag("export_mp4_gallery_button")
                    )

                    OutlinedButton(
                        onClick = {
                            val cleanName = fileNameInput
                                .trim()
                                .ifBlank { defaultMp4ExportFileName() }
                                .let { if (it.endsWith(".mp4", ignoreCase = true)) it else "$it.mp4" }
                            createDocumentLauncher.launch(cleanName)
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_mp4_save_as_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = BlowViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Enregistrer dans un dossier...",
                            color = BlowViolet,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Result or error feedback
                when (exportState) {
                    is Mp4ExportUiState.Success -> {
                        val res = exportState.result
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ViralEmerald.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, ViralEmerald.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mp4_export_success_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = ViralEmerald
                                    )
                                    Text(
                                        text = "Export MP4 réussi !",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ViralEmerald
                                    )
                                }
                                Text(
                                    text = "${res.fileName} • ${formatFileSizeMb(res.fileSizeBytes)} • ${res.width}×${res.height}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Codecs : ${res.videoCodecUsed} + ${res.audioCodecUsed} • ${res.savedLocationLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { openVideoInPlayer(context, res.outputUri) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Lire")
                                    }
                                    Button(
                                        onClick = {
                                            shareVideoToPlatform(context, res.outputUri, "", null)
                                            onNotify("Partage du MP4 prêt !")
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ViralEmerald,
                                            contentColor = Color(0xFF042619)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Partager", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    is Mp4ExportUiState.Error -> {
                        ErrorBanner(message = exportState.message)
                    }

                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun CodecCapabilityPill(
    label: String,
    supported: Boolean
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (supported) ViralEmerald.copy(alpha = 0.14f) else StudioSurfaceElevated,
        border = BorderStroke(
            1.dp,
            if (supported) ViralEmerald.copy(alpha = 0.45f) else StudioOutline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = if (supported) ViralEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (supported) "$label OK" else "$label Indispo",
                style = MaterialTheme.typography.labelSmall,
                color = if (supported) ViralEmerald else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
