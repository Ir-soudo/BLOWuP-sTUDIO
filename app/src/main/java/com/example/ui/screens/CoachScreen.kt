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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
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
import com.example.core.copyTextToClipboard
import com.example.core.resolveDisplayName
import com.example.data.model.AnalysisMode
import com.example.data.model.SocialPlatform
import com.example.data.model.VideoAnalysis
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GradientActionButton
import com.example.ui.components.PlatformChipRow
import com.example.ui.components.StudioBadge
import com.example.ui.components.TestAiConnectionButton
import com.example.ui.components.ViralScoreGauge
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralAmber
import com.example.ui.theme.ViralCoral
import com.example.ui.theme.ViralEmerald
import com.example.ui.viewmodel.AiActionState
import com.example.ui.viewmodel.UiState

@Composable
fun CoachScreen(
    analysesState: UiState<List<VideoAnalysis>>,
    coachState: AiActionState<VideoAnalysis>,
    onAnalyzeVideo: (Uri, String, SocialPlatform) -> Unit,
    onAnalyzeScript: (String, String, SocialPlatform) -> Unit,
    onUseRewrittenHookInPrompter: (String, String) -> Unit,
    onDeleteAnalysis: (String) -> Unit,
    onNotify: (String) -> Unit,
    onTestAiConnection: () -> Unit = {},
    isTestingAi: Boolean = false
) {
    val context = LocalContext.current
    var mode by rememberSaveable { mutableStateOf(AnalysisMode.VIDEO) }
    var platform by rememberSaveable { mutableStateOf(SocialPlatform.TIKTOK) }
    var selectedVideoUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedVideoLabel by rememberSaveable { mutableStateOf<String?>(null) }
    var notesOrScript by rememberSaveable { mutableStateOf("") }
    var scriptTitle by rememberSaveable { mutableStateOf("") }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedVideoUriString = uri.toString()
            selectedVideoLabel = resolveDisplayName(context, uri) ?: "Vidéo prête à analyser"
        }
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
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = StudioSurface,
                    border = BorderStroke(1.dp, StudioOutline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Coach Viral IA",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "L'IA analyse ta vidéo et te dit quoi améliorer",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StudioBadge(text = "Audit Pro", accent = BlowViolet)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModeTogglePill(
                                label = "Analyser une vidéo",
                                selected = mode == AnalysisMode.VIDEO,
                                onClick = { mode = AnalysisMode.VIDEO },
                                modifier = Modifier.weight(1f)
                            )
                            ModeTogglePill(
                                label = "Analyser un script",
                                selected = mode == AnalysisMode.SCRIPT,
                                onClick = { mode = AnalysisMode.SCRIPT },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        PlatformChipRow(
                            selected = platform,
                            onSelect = { platform = it }
                        )

                        if (mode == AnalysisMode.VIDEO) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = StudioSurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (selectedVideoUriString != null) ViralEmerald else StudioOutline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        videoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    }
                                    .testTag("pick_video_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VideoLibrary,
                                        contentDescription = "Choisir une vidéo",
                                        tint = if (selectedVideoUriString != null) ViralEmerald else BlowPink,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selectedVideoLabel ?: "Sélectionner une vidéo dans ta galerie",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = if (selectedVideoUriString != null) {
                                                "Appuie pour changer de vidéo"
                                            } else {
                                                "L'IA inspecte l'accroche visuelle, le cadrage et le rythme"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = notesOrScript,
                                onValueChange = { notesOrScript = it },
                                label = { Text("Ce que tu dis / contexte (optionnel)") },
                                placeholder = { Text("Ex: Je parle de productivité, j'ai peur que mon début soit trop lent") },
                                minLines = 2,
                                maxLines = 4,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BlowPink,
                                    unfocusedBorderColor = StudioOutline,
                                    focusedContainerColor = StudioSurfaceElevated,
                                    unfocusedContainerColor = StudioSurfaceElevated
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            OutlinedTextField(
                                value = scriptTitle,
                                onValueChange = { scriptTitle = it },
                                label = { Text("Titre ou idée courte") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BlowPink,
                                    unfocusedBorderColor = StudioOutline,
                                    focusedContainerColor = StudioSurfaceElevated,
                                    unfocusedContainerColor = StudioSurfaceElevated
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = notesOrScript,
                                onValueChange = { notesOrScript = it },
                                label = { Text("Colle ton hook, script ou concept") },
                                placeholder = { Text("Ex: Salut les amis, aujourd'hui je vais vous montrer...") },
                                minLines = 4,
                                maxLines = 8,
                                shape = RoundedCornerShape(16.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = BlowPink,
                                    unfocusedBorderColor = StudioOutline,
                                    focusedContainerColor = StudioSurfaceElevated,
                                    unfocusedContainerColor = StudioSurfaceElevated
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("coach_script_input")
                            )
                        }

                        GradientActionButton(
                            text = if (mode == AnalysisMode.VIDEO) "Analyser ma vidéo" else "Auditer mon script",
                            icon = Icons.Rounded.Psychology,
                            loading = coachState is AiActionState.Loading,
                            onClick = {
                                if (mode == AnalysisMode.VIDEO) {
                                    val uri = selectedVideoUriString?.let { Uri.parse(it) }
                                    if (uri == null) {
                                        onNotify("Choisis d'abord une vidéo dans ta galerie.")
                                    } else {
                                        onAnalyzeVideo(uri, notesOrScript, platform)
                                    }
                                } else {
                                    onAnalyzeScript(scriptTitle, notesOrScript, platform)
                                }
                            },
                            modifier = Modifier.testTag("run_coach_button")
                        )

                        if (coachState is AiActionState.Error) {
                            ErrorBanner(message = coachState.message)
                        }

                        TestAiConnectionButton(
                            loading = isTestingAi,
                            onClick = onTestAiConnection
                        )
                    }
                }
            }

            if (coachState is AiActionState.Success) {
                item {
                    AnalysisResultCard(
                        analysis = coachState.data,
                        onCopyCaption = {
                            copyTextToClipboard(
                                context,
                                "Légende optimisée",
                                coachState.data.fullCaptionWithHashtags()
                            )
                            onNotify("Légende optimisée copiée !")
                        },
                        onSendHookToPrompter = {
                            onUseRewrittenHookInPrompter(
                                coachState.data.sourceTitle,
                                "${coachState.data.rewrittenHook}\n\n${notesOrScript.ifBlank { coachState.data.optimizedCaption }}"
                            )
                        }
                    )
                }
            }

            item {
                Text(
                    text = "Historique de tes audits",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            when (analysesState) {
                is UiState.Loading -> {
                    item {
                        Text(
                            text = "Chargement de tes audits...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is UiState.Error -> {
                    item { ErrorBanner(message = analysesState.message) }
                }
                is UiState.Success -> {
                    if (analysesState.data.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = StudioSurfaceElevated,
                                border = BorderStroke(1.dp, StudioOutline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayCircle,
                                        contentDescription = null,
                                        tint = BlowViolet,
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Text(
                                        text = "Sélectionne une vidéo ou colle un brouillon de script pour obtenir ton premier score viral.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = analysesState.data,
                            key = { it.id.ifBlank { it.sourceTitle + it.createdAtMs } }
                        ) { itemAnalysis ->
                            PastAnalysisCard(
                                analysis = itemAnalysis,
                                onDelete = { onDeleteAnalysis(itemAnalysis.id) },
                                onCopyCaption = {
                                    copyTextToClipboard(
                                        context,
                                        "Légende",
                                        itemAnalysis.fullCaptionWithHashtags()
                                    )
                                    onNotify("Légende copiée !")
                                }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ModeTogglePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = if (selected) BlowViolet.copy(alpha = 0.22f) else StudioSurfaceElevated,
        border = BorderStroke(1.dp, if (selected) BlowViolet else StudioOutline)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) BlowViolet else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalysisResultCard(
    analysis: VideoAnalysis,
    onCopyCaption: () -> Unit,
    onSendHookToPrompter: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StudioSurface,
        border = BorderStroke(1.5.dp, BlowViolet.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ViralScoreGauge(
                    score = analysis.overallScore.toInt(),
                    label = "Score Global",
                    size = 94.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScoreMetricBar("Accroche 3s", analysis.hookScore.toInt())
                    ScoreMetricBar("Rétention", analysis.retentionScore.toInt())
                    ScoreMetricBar("Partage", analysis.shareScore.toInt())
                }
            }

            if (analysis.strengths.isNotEmpty()) {
                Text(
                    text = "Ce qui fonctionne déjà",
                    style = MaterialTheme.typography.titleMedium,
                    color = ViralEmerald
                )
                analysis.strengths.forEach { s ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ViralEmerald,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp)
                        )
                        Text(text = s, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (analysis.improvements.isNotEmpty()) {
                Text(
                    text = "Quoi améliorer maintenant",
                    style = MaterialTheme.typography.titleMedium,
                    color = BlowPink
                )
                analysis.improvements.forEach { imp ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = ViralAmber,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp)
                        )
                        Text(text = imp, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BlowPink.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, BlowPink.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = BlowPink,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Accroche réécrite par l'IA",
                            style = MaterialTheme.typography.labelLarge,
                            color = BlowPink
                        )
                    }
                    Text(
                        text = "\"${analysis.rewrittenHook}\"",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }

            if (analysis.hashtags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    analysis.hashtags.forEach { tag ->
                        StudioBadge(
                            text = if (tag.startsWith("#")) tag else "#$tag",
                            accent = BlowViolet
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCopyCaption,
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Copier légende")
                }
                OutlinedButton(
                    onClick = onSendHookToPrompter,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ViralEmerald),
                    border = BorderStroke(1.dp, ViralEmerald.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Refilmer")
                }
            }
        }
    }
}

@Composable
private fun ScoreMetricBar(label: String, score: Int) {
    val color = when {
        score >= 80 -> ViralEmerald
        score >= 55 -> ViralAmber
        else -> ViralCoral
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Text(
                text = "$score%",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { (score.coerceIn(0, 100)) / 100f },
            color = color,
            trackColor = StudioOutline,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun PastAnalysisCard(
    analysis: VideoAnalysis,
    onDelete: () -> Unit,
    onCopyCaption: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = analysis.sourceTitle, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StudioBadge(
                            text = SocialPlatform.fromRaw(analysis.platform).shortLabel,
                            accent = BlowPink
                        )
                        StudioBadge(
                            text = "${analysis.overallScore}/100",
                            accent = if (analysis.overallScore >= 75) ViralEmerald else ViralAmber
                        )
                    }
                }
                IconButton(onClick = onCopyCaption) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copier légende",
                        tint = BlowViolet
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Supprimer l'audit",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "Hook conseillé : \"${analysis.rewrittenHook}\"",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
