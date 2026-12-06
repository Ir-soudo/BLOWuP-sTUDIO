package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.copyTextToClipboard
import com.example.data.model.CreatorProfile
import com.example.data.model.GenerationProgress
import com.example.data.model.ScriptSequence
import com.example.data.model.SocialPlatform
import com.example.data.model.ViralScript
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GradientActionButton
import com.example.ui.components.PlatformChipRow
import com.example.ui.components.StudioBadge
import com.example.ui.components.ViralScoreGauge
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralEmerald
import com.example.ui.viewmodel.AiActionState
import com.example.ui.viewmodel.UiState

private val VIRAL_FORMATS = listOf(
    "Storytelling",
    "Top 3 / Liste",
    "Mythe vs Réalité",
    "Tuto Express",
    "Opinion Tranchée",
    "POV / Sketch"
)

private val DURATIONS_SEC = listOf(30, 60, 180, 300, 600) // Jusqu'à 10 minutes (600s)

private val QUICK_NICHES = listOf(
    "Business & Finance",
    "Tech & IA",
    "Lifestyle & Productivité",
    "Fitness & Nutrition",
    "Humour & Divertissement",
    "Cuisine & Recettes"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScriptsScreen(
    profileState: UiState<CreatorProfile?>,
    scriptsState: UiState<List<ViralScript>>,
    scriptGenState: AiActionState<ViralScript>,
    generationProgress: GenerationProgress?,
    busySequenceKey: String?,
    onSaveProfile: (String, SocialPlatform, String?, String?, Long?) -> Unit,
    onGenerateScript: (String, String, SocialPlatform, String, Int, String?, String?) -> Unit,
    onExtendTimeline: (ViralScript) -> Unit,
    onRegenerateSequence: (ViralScript, Int) -> Unit,
    onFilmSequenceInPrompter: (ViralScript, ScriptSequence) -> Unit,
    onFilmInPrompter: (ViralScript) -> Unit,
    onToggleFilmed: (ViralScript) -> Unit,
    onDeleteScript: (String) -> Unit,
    onNotify: (String) -> Unit,
    prefilledDraft: Pair<String, SocialPlatform>? = null,
    onConsumePrefilledDraft: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentProfile = (profileState as? UiState.Success)?.data
    val activeNiche = currentProfile?.niche ?: "Créateur Lifestyle & Astuces"

    var selectedPlatform by rememberSaveable {
        mutableStateOf(SocialPlatform.fromRaw(currentProfile?.primaryPlatform))
    }
    var selectedFormat by rememberSaveable { mutableStateOf(VIRAL_FORMATS.first()) }
    var selectedDuration by rememberSaveable { mutableIntStateOf(60) }
    var topicInput by rememberSaveable { mutableStateOf("") }
    var showNicheDialog by remember { mutableStateOf(false) }

    LaunchedEffect(prefilledDraft) {
        if (prefilledDraft != null) {
            topicInput = prefilledDraft.first
            selectedPlatform = prefilledDraft.second
            onConsumePrefilledDraft()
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
                NicheBannerCard(
                    niche = activeNiche,
                    tone = currentProfile?.creatorTone,
                    onEditClick = { showNicheDialog = true }
                )
            }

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
                            Text(
                                text = "Générateur de Script & Timeline",
                                style = MaterialTheme.typography.titleLarge
                            )
                            StudioBadge(text = "Jusqu'à 10m", accent = BlowPink)
                        }

                        PlatformChipRow(
                            selected = selectedPlatform,
                            onSelect = { selectedPlatform = it }
                        )

                        OutlinedTextField(
                            value = topicInput,
                            onValueChange = { topicInput = it },
                            label = { Text("De quoi parle ta vidéo ?") },
                            placeholder = { Text("Ex: Guide complet pour percer sur YouTube et TikTok en 2026") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BlowPink,
                                unfocusedBorderColor = StudioOutline,
                                focusedContainerColor = StudioSurfaceElevated,
                                unfocusedContainerColor = StudioSurfaceElevated
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("script_topic_input")
                        )

                        Text(
                            text = "Format viral",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VIRAL_FORMATS.forEach { format ->
                                val selected = format == selectedFormat
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedFormat = format },
                                    label = { Text(format) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BlowViolet.copy(alpha = 0.22f),
                                        selectedLabelColor = BlowViolet
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Durée cible (max 10 min)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StudioBadge(
                                text = formatScriptDuration(selectedDuration),
                                accent = ViralEmerald
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DURATIONS_SEC.forEach { sec ->
                                val selected = sec == selectedDuration
                                val label = if (sec >= 60) "${sec / 60} min" else "${sec}s"
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedDuration = sec },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BlowPink.copy(alpha = 0.2f),
                                        selectedLabelColor = BlowPink
                                    )
                                )
                            }
                        }

                        Slider(
                            value = selectedDuration.toFloat(),
                            onValueChange = { selectedDuration = (it.toInt() / 15) * 15 },
                            valueRange = 15f..600f,
                            colors = SliderDefaults.colors(thumbColor = BlowPink, activeTrackColor = BlowPink)
                        )

                        if (selectedDuration > 60) {
                            val planCount = when {
                                selectedDuration <= 120 -> 4
                                selectedDuration <= 180 -> 5
                                selectedDuration <= 300 -> 8
                                else -> 12
                            }
                            Text(
                                text = "Mode Timeline IA : découpage automatique en $planCount séquences prêtes à filmer ou assembler (~${(planCount / 3 + 1) * 5}s de génération).",
                                style = MaterialTheme.typography.labelMedium,
                                color = BlowViolet
                            )
                        }

                        GradientActionButton(
                            text = if (selectedDuration > 60) {
                                "Générer ma timeline (${formatScriptDuration(selectedDuration)})"
                            } else {
                                "Générer mon script viral"
                            },
                            icon = Icons.Rounded.AutoAwesome,
                            loading = scriptGenState is AiActionState.Loading,
                            onClick = {
                                onGenerateScript(
                                    activeNiche,
                                    topicInput,
                                    selectedPlatform,
                                    selectedFormat,
                                    selectedDuration,
                                    currentProfile?.creatorTone,
                                    currentProfile?.targetAudience
                                )
                            },
                            modifier = Modifier.testTag("generate_script_button")
                        )

                        if (scriptGenState is AiActionState.Loading && generationProgress != null) {
                            val fraction = if (generationProgress.totalSteps > 0) {
                                (generationProgress.completedSteps.toFloat() / generationProgress.totalSteps.toFloat())
                                    .coerceIn(0.08f, 0.96f)
                            } else 0.5f
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    color = BlowPink,
                                    trackColor = StudioOutline,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = generationProgress.stepLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "~${generationProgress.estimatedRemainingSec}s",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = BlowPink
                                    )
                                }
                            }
                        }

                        if (scriptGenState is AiActionState.Error) {
                            ErrorBanner(message = scriptGenState.message)
                        }
                    }
                }
            }

            if (scriptGenState is AiActionState.Success) {
                item {
                    GeneratedScriptHighlightCard(
                        script = scriptGenState.data,
                        busySequenceKey = busySequenceKey,
                        onExtendTimeline = { onExtendTimeline(scriptGenState.data) },
                        onRegenerateSequence = { seqIdx ->
                            onRegenerateSequence(scriptGenState.data, seqIdx)
                        },
                        onFilmSequence = { seq ->
                            onFilmSequenceInPrompter(scriptGenState.data, seq)
                        },
                        onFilmInPrompter = { chosen -> onFilmInPrompter(chosen) },
                        onCopyCaption = {
                            copyTextToClipboard(
                                context,
                                "Légende",
                                scriptGenState.data.fullCaptionWithHashtags()
                            )
                            onNotify("Légende et hashtags copiés !")
                        }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mes projets & scripts",
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (scriptsState is UiState.Success) {
                        Text(
                            text = "${scriptsState.data.size} projet(s)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            when (scriptsState) {
                is UiState.Loading -> {
                    item {
                        Text(
                            text = "Chargement de ta bibliothèque...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is UiState.Error -> {
                    item {
                        ErrorBanner(message = scriptsState.message)
                    }
                }
                is UiState.Success -> {
                    if (scriptsState.data.isEmpty()) {
                        item {
                            EmptyScriptsCard()
                        }
                    } else {
                        items(
                            items = scriptsState.data,
                            key = { it.id.ifBlank { it.title + it.createdAtMs } }
                        ) { script ->
                            SavedScriptCard(
                                script = script,
                                busySequenceKey = busySequenceKey,
                                onExtendTimeline = { onExtendTimeline(script) },
                                onFilmSequence = { seq -> onFilmSequenceInPrompter(script, seq) },
                                onFilmInPrompter = { onFilmInPrompter(script) },
                                onToggleFilmed = { onToggleFilmed(script) },
                                onCopyCaption = {
                                    copyTextToClipboard(
                                        context,
                                        "Légende",
                                        script.fullCaptionWithHashtags()
                                    )
                                    onNotify("Légende et hashtags copiés !")
                                },
                                onDelete = { onDeleteScript(script.id) }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showNicheDialog) {
        NicheEditorDialog(
            initialNiche = activeNiche,
            initialPlatform = SocialPlatform.fromRaw(currentProfile?.primaryPlatform),
            initialTone = currentProfile?.creatorTone.orEmpty(),
            initialAudience = currentProfile?.targetAudience.orEmpty(),
            onDismiss = { showNicheDialog = false },
            onSave = { niche, platform, audience, tone ->
                onSaveProfile(niche, platform, audience, tone, 5L)
                selectedPlatform = platform
                showNicheDialog = false
            }
        )
    }
}

@Composable
private fun NicheBannerCard(
    niche: String,
    tone: String?,
    onEditClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditClick() }
            .testTag("niche_banner_card")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TA NICHE ACTUELLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = BlowViolet
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = niche,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!tone.isNullOrBlank()) {
                    Text(
                        text = "Ton : $tone",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onEditClick) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Modifier ma niche",
                    tint = BlowPink
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneratedScriptHighlightCard(
    script: ViralScript,
    busySequenceKey: String?,
    onExtendTimeline: () -> Unit,
    onRegenerateSequence: (Int) -> Unit,
    onFilmSequence: (ScriptSequence) -> Unit,
    onFilmInPrompter: (ViralScript) -> Unit,
    onCopyCaption: () -> Unit
) {
    var selectedHookIndex by remember(script.title) { mutableIntStateOf(0) }
    val activeHook = script.hooks.getOrElse(selectedHookIndex) { script.hooks.firstOrNull().orEmpty() }
    val totalDurationSec = script.totalTimelineDurationSec()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = StudioSurface,
        border = BorderStroke(1.5.dp, BlowPink.copy(alpha = 0.65f))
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
                Column(modifier = Modifier.weight(1f)) {
                    StudioBadge(
                        text = "PRÊT • ${formatScriptDuration(totalDurationSec)}",
                        accent = ViralEmerald
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = script.title,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                ViralScoreGauge(
                    score = script.viralScore.toInt(),
                    label = "Potentiel",
                    size = 76.dp
                )
            }

            Text(
                text = "Choisis ton accroche (0-3s) :",
                style = MaterialTheme.typography.labelLarge,
                color = BlowPink
            )

            script.hooks.forEachIndexed { idx, hook ->
                val isSelected = idx == selectedHookIndex
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) BlowPink.copy(alpha = 0.14f) else StudioSurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) BlowPink else StudioOutline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedHookIndex = idx }
                ) {
                    Text(
                        text = "Hook ${idx + 1} : \"$hook\"",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (script.sequences.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Timeline des séquences (${script.sequences.size} plans)",
                        style = MaterialTheme.typography.labelLarge,
                        color = BlowViolet
                    )
                    if (totalDurationSec < 600) {
                        val isExtending = busySequenceKey == "${script.id}:extend"
                        TextButton(
                            onClick = onExtendTimeline,
                            enabled = busySequenceKey == null
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(if (isExtending) "Ajout..." else "+30s (max 10m)")
                        }
                    }
                }

                script.sequences.forEach { seq ->
                    val isBusy = busySequenceKey == "${script.id}:${seq.index}"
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
                                    text = "#${seq.index} • ${seq.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BlowPink,
                                    modifier = Modifier.weight(1f)
                                )
                                StudioBadge(text = "${seq.durationSec}s", accent = BlowViolet)
                            }
                            if (seq.visualDirection.isNotBlank()) {
                                Text(
                                    text = "Plan : ${seq.visualDirection}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ViralEmerald
                                )
                            }
                            Text(
                                text = seq.spokenText,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onRegenerateSequence(seq.index) },
                                    enabled = busySequenceKey == null,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text(if (isBusy) "..." else "Régénérer")
                                }
                                OutlinedButton(
                                    onClick = { onFilmSequence(seq) },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ViralEmerald),
                                    border = BorderStroke(1.dp, ViralEmerald.copy(alpha = 0.6f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Filmer")
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Corps du script (Prompteur)",
                    style = MaterialTheme.typography.labelLarge,
                    color = BlowViolet
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioSurfaceElevated
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = activeHook,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                            color = BlowPink
                        )
                        Text(
                            text = script.body,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = "CTA : ${script.cta}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ViralEmerald
                        )
                    }
                }
            }

            Text(
                text = "Conseils tournage & montage : ${script.filmingTips}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (script.hashtags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    script.hashtags.forEach { tag ->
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
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Légende")
                }

                GradientActionButton(
                    text = "Tout filmer au prompteur",
                    icon = Icons.Rounded.Videocam,
                    onClick = {
                        val patched = script.copy(
                            hooks = listOf(activeHook) + script.hooks.filterIndexed { i, _ -> i != selectedHookIndex }
                        )
                        onFilmInPrompter(patched)
                    },
                    modifier = Modifier.weight(1.4f)
                )
            }
        }
    }
}

@Composable
private fun SavedScriptCard(
    script: ViralScript,
    busySequenceKey: String?,
    onExtendTimeline: () -> Unit,
    onFilmSequence: (ScriptSequence) -> Unit,
    onFilmInPrompter: () -> Unit,
    onToggleFilmed: () -> Unit,
    onCopyCaption: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val totalDurationSec = script.totalTimelineDurationSec()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioOutline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .testTag("saved_script_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(onClick = onToggleFilmed) {
                    Icon(
                        imageVector = if (script.filmed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (script.filmed) "Marqué comme filmé" else "Marquer comme filmé",
                        tint = if (script.filmed) ViralEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = script.title,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioBadge(
                            text = SocialPlatform.fromRaw(script.platform).shortLabel,
                            accent = BlowPink
                        )
                        StudioBadge(
                            text = "${formatScriptDuration(totalDurationSec)} • ${script.viralScore}/100",
                            accent = BlowViolet
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Supprimer le script",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (script.sequences.size > 1) {
                        Text(
                            text = "${script.sequences.size} séquences dans la timeline :",
                            style = MaterialTheme.typography.labelLarge,
                            color = BlowViolet
                        )
                        script.sequences.forEach { seq ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "#${seq.index} ${seq.title} (${seq.durationSec}s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onFilmSequence(seq) }) {
                                    Text("Filmer", color = ViralEmerald)
                                }
                            }
                        }
                    } else {
                        Text(
                            text = script.teleprompterText(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Légende : ${script.fullCaptionWithHashtags()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = BlowViolet
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCopyCaption,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BlowPink),
                            border = BorderStroke(1.dp, BlowPink.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Copier")
                        }
                        if (totalDurationSec < 600) {
                            OutlinedButton(
                                onClick = onExtendTimeline,
                                enabled = busySequenceKey == null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("+30s")
                            }
                        }
                        OutlinedButton(
                            onClick = onFilmInPrompter,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ViralEmerald),
                            border = BorderStroke(1.dp, ViralEmerald.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Prompteur")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyScriptsCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, StudioOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.MovieCreation,
                contentDescription = null,
                tint = BlowPink,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = "Aucun script pour l'instant",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Entre un sujet ci-dessus pour générer un script court ou une timeline complète jusqu'à 10 minutes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NicheEditorDialog(
    initialNiche: String,
    initialPlatform: SocialPlatform,
    initialTone: String,
    initialAudience: String,
    onDismiss: () -> Unit,
    onSave: (String, SocialPlatform, String?, String?) -> Unit
) {
    var niche by remember { mutableStateOf(initialNiche) }
    var platform by remember { mutableStateOf(initialPlatform) }
    var tone by remember { mutableStateOf(initialTone) }
    var audience by remember { mutableStateOf(initialAudience) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("Configurer ma niche", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = niche,
                    onValueChange = { niche = it },
                    label = { Text("Ta niche principale") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QUICK_NICHES.forEach { preset ->
                        AssistChip(
                            onClick = { niche = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = StudioSurfaceElevated
                            )
                        )
                    }
                }
                PlatformChipRow(selected = platform, onSelect = { platform = it })
                OutlinedTextField(
                    value = tone,
                    onValueChange = { tone = it },
                    label = { Text("Ton (ex: énergique, cash, drôle)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = audience,
                    onValueChange = { audience = it },
                    label = { Text("Audience cible (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(niche, platform, audience, tone) }) {
                Text("Enregistrer", color = BlowPink, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

private fun formatScriptDuration(sec: Int): String {
    val bounded = sec.coerceAtLeast(0)
    val min = bounded / 60
    val rem = bounded % 60
    return if (min > 0) String.format("%d:%02d", min, rem) else "${rem}s"
}
