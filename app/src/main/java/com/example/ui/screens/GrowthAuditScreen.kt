package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.growth.GrowthProjectionEngine
import com.example.data.model.AccountAuditResult
import com.example.data.model.AccountMetricsInput
import com.example.data.model.GrowthScenario
import com.example.data.model.SocialPlatform
import com.example.ui.components.AccountAuditResultCard
import com.example.ui.components.BeforeAfterComparisonCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.GradientActionButton
import com.example.ui.components.GrowthProjectionPanel
import com.example.ui.components.PlatformChipRow
import com.example.ui.components.StudioBadge
import com.example.ui.components.TestAiConnectionButton
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralAmber
import com.example.ui.theme.ViralEmerald
import com.example.ui.viewmodel.AiActionState
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToInt

private enum class GrowthScreenTab(val label: String) {
    AUDIT("Audit Compte"),
    BEFORE_AFTER("Avant / Après"),
    PROJECTIONS("Projections")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrowthAuditScreen(
    auditsState: UiState<List<AccountAuditResult>>,
    auditActionState: AiActionState<AccountAuditResult>,
    onAnalyzeAccount: (AccountMetricsInput) -> Unit,
    onUpdateAuditMetrics: (AccountAuditResult, Long, Long, Int, Double) -> Unit,
    onDeleteAudit: (String) -> Unit,
    onLaunchScriptFromAngle: (String, SocialPlatform) -> Unit,
    onTestAiConnection: () -> Unit = {},
    isTestingAi: Boolean = false
) {
    var activeSubTab by rememberSaveable { mutableStateOf(GrowthScreenTab.AUDIT) }

    // Formulaire d'audit multi-plateforme
    var selectedPlatform by rememberSaveable { mutableStateOf(SocialPlatform.TIKTOK) }
    var accountInput by rememberSaveable { mutableStateOf("") }
    var nicheInput by rememberSaveable { mutableStateOf("") }
    var followersInput by rememberSaveable { mutableStateOf("") }
    var avgViewsInput by rememberSaveable { mutableStateOf("") }
    var postsPerWeekInput by rememberSaveable { mutableStateOf("") }
    var engagementInput by rememberSaveable { mutableStateOf("") }
    var selectedFormats by remember { mutableStateOf<List<String>>(emptyList()) }
    var showMetricsEditor by rememberSaveable { mutableStateOf(true) }

    // Détection automatique de plateforme quand l'utilisateur colle une URL
    val parsedPreview = remember(accountInput, selectedPlatform) {
        GrowthProjectionEngine.parseSocialAccountInput(accountInput, selectedPlatform)
    }

    val savedAudits = (auditsState as? UiState.Success)?.data.orEmpty()
    var selectedAuditId by rememberSaveable { mutableStateOf<String?>(null) }

    val activeUserAudit: AccountAuditResult? = when {
        selectedAuditId != null -> savedAudits.firstOrNull { it.id == selectedAuditId }
        auditActionState is AiActionState.Success -> auditActionState.data
        else -> savedAudits.firstOrNull()
    }

    var useDemoMode by rememberSaveable { mutableStateOf(activeUserAudit == null) }
    LaunchedEffect(activeUserAudit?.id) {
        if (activeUserAudit != null && auditActionState is AiActionState.Success) {
            selectedAuditId = activeUserAudit.id
            useDemoMode = false
        }
    }

    val demoAudit = remember(selectedPlatform) {
        GrowthProjectionEngine.buildDemoAccountAudit(selectedPlatform)
    }
    val displayedComparisonAudit = if (useDemoMode || activeUserAudit == null) demoAudit else activeUserAudit

    // Paramètres ajustables de projection (Vitesse d'augmentation)
    var projPlatform by rememberSaveable { mutableStateOf(SocialPlatform.TIKTOK) }
    var projFollowersText by rememberSaveable { mutableStateOf(displayedComparisonAudit.followers.toString()) }
    var projViewsText by rememberSaveable { mutableStateOf(displayedComparisonAudit.avgViewsPerPost.toString()) }
    var projCadence by rememberSaveable { mutableIntStateOf(5) }
    var projExecutionQuality by rememberSaveable { mutableFloatStateOf(80f) }
    var selectedScenario by rememberSaveable { mutableStateOf(GrowthScenario.REALISTIC) }

    // Synchronise les valeurs de départ quand l'utilisateur change de compte actif ou passe en mode démo
    LaunchedEffect(displayedComparisonAudit.id, displayedComparisonAudit.followers, displayedComparisonAudit.avgViewsPerPost) {
        projPlatform = SocialPlatform.fromRaw(displayedComparisonAudit.platform)
        projFollowersText = displayedComparisonAudit.followers.toString()
        projViewsText = displayedComparisonAudit.avgViewsPerPost.toString()
        projCadence = displayedComparisonAudit.recommendedCadencePerWeek.coerceIn(1, 14)
    }

    val startingFollowers = projFollowersText.toLongOrNull()?.coerceAtLeast(0L) ?: displayedComparisonAudit.followers
    val startingViews = projViewsText.toLongOrNull()?.coerceAtLeast(100L) ?: displayedComparisonAudit.avgViewsPerPost
    val projectionSummary = remember(
        projPlatform,
        startingFollowers,
        startingViews,
        projCadence,
        projExecutionQuality,
        displayedComparisonAudit.engagementRatePercent
    ) {
        GrowthProjectionEngine.calculateProjection(
            platform = projPlatform,
            startingFollowers = startingFollowers,
            startingAvgViews = startingViews,
            postsPerWeek = projCadence,
            executionQualityPercent = projExecutionQuality.roundToInt(),
            engagementRatePercent = displayedComparisonAudit.engagementRatePercent
        )
    }

    val realisticProjection = projectionSummary.scenarios.firstOrNull { it.scenario == GrowthScenario.REALISTIC }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Barre de sous-onglets : Audit Compte | Avant / Après | Projections
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GrowthScreenTab.entries.forEach { tab ->
                        val selected = tab == activeSubTab
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { activeSubTab = tab }
                                .testTag("growth_tab_${tab.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) BlowPink.copy(alpha = 0.2f) else StudioSurface,
                            border = BorderStroke(1.dp, if (selected) BlowPink else StudioOutline)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) BlowPink else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            when (activeSubTab) {
                GrowthScreenTab.AUDIT -> {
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
                                            text = "Audit Multi-Plateforme",
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        Text(
                                            text = "TikTok, YouTube, Instagram & Facebook",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StudioBadge(text = "4 Réseaux", accent = BlowViolet)
                                }

                                PlatformChipRow(
                                    selected = selectedPlatform,
                                    onSelect = {
                                        selectedPlatform = it
                                        selectedFormats = emptyList()
                                    }
                                )

                                OutlinedTextField(
                                    value = accountInput,
                                    onValueChange = { newVal ->
                                        accountInput = newVal
                                        val parsed = GrowthProjectionEngine.parseSocialAccountInput(newVal, selectedPlatform)
                                        if (parsed.platformAutoDetected && parsed.platform != selectedPlatform) {
                                            selectedPlatform = parsed.platform
                                        }
                                    },
                                    label = { Text("Identifiant (@pseudo) ou URL du compte") },
                                    placeholder = { Text("Ex: @toncompte ou https://www.tiktok.com/@toncompte") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BlowPink,
                                        unfocusedBorderColor = StudioOutline,
                                        focusedContainerColor = StudioSurfaceElevated,
                                        unfocusedContainerColor = StudioSurfaceElevated
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("audit_account_input")
                                )

                                if (parsedPreview.platformAutoDetected && accountInput.isNotBlank()) {
                                    Text(
                                        text = "Détecté automatiquement : ${parsedPreview.platform.displayName} • ${parsedPreview.handle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ViralEmerald
                                    )
                                }

                                OutlinedTextField(
                                    value = nicheInput,
                                    onValueChange = { nicheInput = it },
                                    label = { Text("Niche / thématique du compte") },
                                    placeholder = { Text("Ex: Finance perso, Beauté, Tech, Cuisine...") },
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

                                // Section métriques manuelles / correction
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = StudioSurfaceElevated,
                                    border = BorderStroke(1.dp, StudioOutline)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { showMetricsEditor = !showMetricsEditor },
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Tune,
                                                    contentDescription = null,
                                                    tint = BlowPink,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Métriques réelles (saisie ou correction)",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                            Icon(
                                                imageVector = if (showMetricsEditor) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                                contentDescription = null
                                            )
                                        }

                                        AnimatedVisibility(visible = showMetricsEditor) {
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.Top
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Info,
                                                        contentDescription = null,
                                                        tint = ViralAmber,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Sans API OAuth connectée, les champs laissés vides seront estimés par l'IA et clairement étiquetés « Estimation IA ».",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedTextField(
                                                        value = followersInput,
                                                        onValueChange = { followersInput = it.filter { ch -> ch.isDigit() } },
                                                        label = { Text("Abonnés") },
                                                        placeholder = { Text("Ex: 3500") },
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    OutlinedTextField(
                                                        value = avgViewsInput,
                                                        onValueChange = { avgViewsInput = it.filter { ch -> ch.isDigit() } },
                                                        label = { Text("Vues moy.") },
                                                        placeholder = { Text("Ex: 1200") },
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    OutlinedTextField(
                                                        value = postsPerWeekInput,
                                                        onValueChange = { postsPerWeekInput = it.filter { ch -> ch.isDigit() } },
                                                        label = { Text("Posts / sem") },
                                                        placeholder = { Text("Ex: 3") },
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    OutlinedTextField(
                                                        value = engagementInput,
                                                        onValueChange = { engagementInput = it },
                                                        label = { Text("Engag. %") },
                                                        placeholder = { Text("Ex: 3.5") },
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }

                                                Text(
                                                    text = "Formats dominants sur ${selectedPlatform.shortLabel}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    GrowthProjectionEngine.availableFormatsFor(selectedPlatform).forEach { fmt ->
                                                        val picked = fmt in selectedFormats
                                                        FilterChip(
                                                            selected = picked,
                                                            onClick = {
                                                                selectedFormats = if (picked) {
                                                                    selectedFormats - fmt
                                                                } else {
                                                                    selectedFormats + fmt
                                                                }
                                                            },
                                                            label = { Text(fmt, style = MaterialTheme.typography.labelSmall) },
                                                            colors = FilterChipDefaults.filterChipColors(
                                                                selectedContainerColor = BlowViolet.copy(alpha = 0.22f),
                                                                selectedLabelColor = BlowViolet
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                GradientActionButton(
                                    text = "Analyser ce compte",
                                    icon = Icons.Rounded.QueryStats,
                                    loading = auditActionState is AiActionState.Loading,
                                    onClick = {
                                        onAnalyzeAccount(
                                            AccountMetricsInput(
                                                platform = selectedPlatform,
                                                accountInput = accountInput,
                                                nicheOrTheme = nicheInput,
                                                followers = followersInput.toLongOrNull(),
                                                avgViewsPerPost = avgViewsInput.toLongOrNull(),
                                                postsPerWeek = postsPerWeekInput.toIntOrNull(),
                                                engagementRatePercent = engagementInput.replace(',', '.').toDoubleOrNull(),
                                                dominantFormats = selectedFormats
                                            )
                                        )
                                    },
                                    modifier = Modifier.testTag("run_account_audit_button")
                                )

                                if (auditActionState is AiActionState.Error) {
                                    ErrorBanner(message = auditActionState.message)
                                }

                                TestAiConnectionButton(
                                    loading = isTestingAi,
                                    onClick = onTestAiConnection
                                )
                            }
                        }
                    }

                    if (activeUserAudit != null) {
                        item {
                            AccountAuditResultCard(
                                audit = activeUserAudit,
                                onUpdateMetrics = { f, v, c, e ->
                                    onUpdateAuditMetrics(activeUserAudit, f, v, c, e)
                                },
                                onOpenBeforeAfter = {
                                    useDemoMode = false
                                    activeSubTab = GrowthScreenTab.BEFORE_AFTER
                                },
                                onOpenProjections = {
                                    useDemoMode = false
                                    activeSubTab = GrowthScreenTab.PROJECTIONS
                                },
                                onLaunchScriptFromAngle = onLaunchScriptFromAngle
                            )
                        }
                    }

                    item {
                        Text(
                            text = "Comptes analysés enregistrés",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    if (savedAudits.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = StudioSurfaceElevated,
                                border = BorderStroke(1.dp, StudioOutline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Analytics,
                                        contentDescription = null,
                                        tint = BlowViolet,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = "Entre un compte TikTok, YouTube, Instagram ou Facebook ci-dessus pour sauvegarder ton premier audit complet.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = savedAudits,
                            key = { it.id.ifBlank { it.displayHandle + it.createdAtMs } }
                        ) { itemAudit ->
                            SavedAccountAuditRow(
                                audit = itemAudit,
                                selected = itemAudit.id == activeUserAudit?.id,
                                onSelect = {
                                    selectedAuditId = itemAudit.id
                                    useDemoMode = false
                                },
                                onDelete = { onDeleteAudit(itemAudit.id) }
                            )
                        }
                    }
                }

                GrowthScreenTab.BEFORE_AFTER -> {
                    if (useDemoMode) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = StudioSurface,
                                border = BorderStroke(1.dp, StudioOutline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Choisir la plateforme de l'exemple démo",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    PlatformChipRow(
                                        selected = selectedPlatform,
                                        onSelect = { selectedPlatform = it }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        BeforeAfterComparisonCard(
                            audit = displayedComparisonAudit,
                            realisticProjection = realisticProjection,
                            isDemoMode = useDemoMode || activeUserAudit == null,
                            hasUserAudit = activeUserAudit != null,
                            onToggleDemoMode = { wantDemo ->
                                useDemoMode = wantDemo
                            },
                            onLaunchRecommendedScript = onLaunchScriptFromAngle,
                            onGoToProjections = { activeSubTab = GrowthScreenTab.PROJECTIONS }
                        )
                    }
                }

                GrowthScreenTab.PROJECTIONS -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = StudioSurface,
                            border = BorderStroke(1.dp, StudioOutline)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Simulateur de vitesse & horizons",
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        Text(
                                            text = "Base : ${displayedComparisonAudit.displayHandle}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StudioBadge(
                                        text = if (useDemoMode || activeUserAudit == null) "Mode démo" else "Ton compte",
                                        accent = if (useDemoMode || activeUserAudit == null) ViralAmber else ViralEmerald
                                    )
                                }

                                PlatformChipRow(
                                    selected = projPlatform,
                                    onSelect = { projPlatform = it }
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = projFollowersText,
                                        onValueChange = { projFollowersText = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Abonnés départ") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = projViewsText,
                                        onValueChange = { projViewsText = it.filter { ch -> ch.isDigit() } },
                                        label = { Text("Vues moy. départ") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                // Fréquence ajustable (3 / 5 / 7 ou slider 1..14)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Fréquence de publication",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = "$projCadence contenus / semaine",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = BlowPink
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(3, 5, 7, 10).forEach { freq ->
                                            val chosen = projCadence == freq
                                            FilterChip(
                                                selected = chosen,
                                                onClick = { projCadence = freq },
                                                label = { Text("$freq/sem") },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BlowPink.copy(alpha = 0.2f),
                                                    selectedLabelColor = BlowPink
                                                )
                                            )
                                        }
                                    }
                                    Slider(
                                        value = projCadence.toFloat(),
                                        onValueChange = { projCadence = it.roundToInt().coerceIn(1, 14) },
                                        valueRange = 1f..14f,
                                        steps = 12,
                                        colors = SliderDefaults.colors(
                                            thumbColor = BlowPink,
                                            activeTrackColor = BlowPink
                                        )
                                    )
                                }

                                // Qualité d'exécution / régularité d'application BlowUp
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Qualité d'exécution des recommandations",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Text(
                                            text = "${projExecutionQuality.roundToInt()} %",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ViralEmerald
                                        )
                                    }
                                    Slider(
                                        value = projExecutionQuality,
                                        onValueChange = { projExecutionQuality = it.coerceIn(40f, 100f) },
                                        valueRange = 40f..100f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = ViralEmerald,
                                            activeTrackColor = ViralEmerald
                                        )
                                    )
                                }
                            }
                        }
                    }

                    item {
                        GrowthProjectionPanel(
                            summary = projectionSummary,
                            selectedScenario = selectedScenario,
                            onSelectScenario = { selectedScenario = it }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SavedAccountAuditRow(
    audit: AccountAuditResult,
    selected: Boolean,
    onSelect: () -> Unit,
    onDelete: () -> Unit
) {
    val platform = SocialPlatform.fromRaw(audit.platform)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) BlowViolet.copy(alpha = 0.14f) else StudioSurface,
        border = BorderStroke(1.dp, if (selected) BlowViolet else StudioOutline),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onSelect() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioBadge(text = platform.shortLabel, accent = BlowPink)
                    StudioBadge(
                        text = "${audit.overallScore}/100",
                        accent = if (audit.overallScore >= 75) ViralEmerald else ViralAmber
                    )
                }
                Text(text = audit.displayHandle, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${GrowthProjectionEngine.formatCompactNumber(audit.followers)} abonnés • " +
                        "${GrowthProjectionEngine.formatCompactNumber(audit.avgViewsPerPost)} vues/post • ${audit.postsPerWeek}/sem",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Supprimer cet audit de compte",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
