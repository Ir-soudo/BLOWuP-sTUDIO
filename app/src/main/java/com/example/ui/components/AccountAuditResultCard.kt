package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.growth.GrowthProjectionEngine
import com.example.data.model.AccountAuditResult
import com.example.data.model.MetricSource
import com.example.data.model.SocialPlatform
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralAmber
import com.example.ui.theme.ViralCoral
import com.example.ui.theme.ViralEmerald

private fun sourceAccent(source: MetricSource): Color = when (source) {
    MetricSource.USER_MEASURED -> ViralEmerald
    MetricSource.URL_PARSED -> BlowViolet
    MetricSource.AI_ESTIMATED -> ViralAmber
    MetricSource.DEMO_SIMULATED -> BlowPink
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountAuditResultCard(
    audit: AccountAuditResult,
    onUpdateMetrics: (followers: Long, avgViews: Long, postsPerWeek: Int, engagement: Double) -> Unit,
    onOpenBeforeAfter: () -> Unit,
    onOpenProjections: () -> Unit,
    onLaunchScriptFromAngle: (String, SocialPlatform) -> Unit,
    modifier: Modifier = Modifier
) {
    val platform = SocialPlatform.fromRaw(audit.platform)
    var showEditMetricsDialog by remember(audit.id) { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = StudioSurface,
        border = BorderStroke(1.5.dp, BlowViolet.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // En-tête compte & source
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StudioBadge(text = platform.shortLabel, accent = BlowPink)
                        val handleSrc = MetricSource.fromRaw(audit.handleSource)
                        StudioBadge(text = handleSrc.badgeLabel, accent = sourceAccent(handleSrc))
                    }
                    Text(
                        text = audit.displayHandle,
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (audit.nicheOrTheme.isNotBlank()) {
                        Text(
                            text = audit.nicheOrTheme,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!audit.accountUrl.isNullOrBlank()) {
                        Text(
                            text = audit.accountUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = BlowViolet
                        )
                    }
                }

                if (!audit.isDemoExample) {
                    OutlinedButton(
                        onClick = { showEditMetricsDialog = true },
                        border = BorderStroke(1.dp, StudioOutline),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("edit_audit_metrics_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Corriger", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Grille KPI avec provenance explicite (Saisie réelle vs Estimation IA)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricProvenanceTile(
                        label = "Abonnés",
                        value = GrowthProjectionEngine.formatCompactNumber(audit.followers),
                        source = MetricSource.fromRaw(audit.followersSource),
                        modifier = Modifier.weight(1f)
                    )
                    MetricProvenanceTile(
                        label = "Vues moy. / post",
                        value = GrowthProjectionEngine.formatCompactNumber(audit.avgViewsPerPost),
                        source = MetricSource.fromRaw(audit.viewsSource),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricProvenanceTile(
                        label = "Fréquence",
                        value = "${audit.postsPerWeek} / sem",
                        source = MetricSource.fromRaw(audit.frequencySource),
                        modifier = Modifier.weight(1f)
                    )
                    MetricProvenanceTile(
                        label = "Engagement",
                        value = String.format(java.util.Locale.FRANCE, "%.1f %%", audit.engagementRatePercent),
                        source = MetricSource.fromRaw(audit.engagementSource),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Jauges & scores détaillés
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ViralScoreGauge(
                    score = audit.overallScore,
                    label = "Score Audit",
                    size = 94.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    AuditAxisBar("Accroche & Rétention", audit.hookRetentionScore)
                    AuditAxisBar("Format ${platform.shortLabel}", audit.formatFitScore)
                    AuditAxisBar("Régularité", audit.consistencyScore)
                    AuditAxisBar("Conversion abonnés", audit.conversionScore)
                }
            }

            if (audit.dominantFormats.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    audit.dominantFormats.forEach { format ->
                        StudioBadge(text = "Format : $format", accent = BlowViolet)
                    }
                }
            }

            HorizontalDivider(color = StudioOutline)

            // Points forts
            if (audit.strengths.isNotEmpty()) {
                AuditBulletBlock(
                    title = "Points forts détectés",
                    items = audit.strengths,
                    icon = Icons.Rounded.CheckCircle,
                    accent = ViralEmerald
                )
            }

            // Blocages de croissance
            if (audit.growthBlockers.isNotEmpty()) {
                AuditBulletBlock(
                    title = "Blocages qui freinent ta croissance",
                    items = audit.growthBlockers,
                    icon = Icons.Rounded.WarningAmber,
                    accent = ViralCoral
                )
            }

            // Opportunités spécifiques à la plateforme
            if (audit.platformOpportunities.isNotEmpty()) {
                AuditBulletBlock(
                    title = "Opportunités ${platform.shortLabel}",
                    items = audit.platformOpportunities,
                    icon = Icons.Rounded.Lightbulb,
                    accent = ViralAmber
                )
            }

            // Plan d'action priorisé
            if (audit.priorityActionPlan.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = BlowViolet.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.4f))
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
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = BlowPink,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Plan d'action priorisé (${audit.recommendedCadencePerWeek}/sem recommandé)",
                                style = MaterialTheme.typography.labelLarge,
                                color = BlowPink
                            )
                        }
                        audit.priorityActionPlan.forEachIndexed { idx, step ->
                            Text(
                                text = "${idx + 1}. $step",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            // Raccourcis vers Avant/Après, Projections & Scripts IA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenBeforeAfter,
                    border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BlowViolet),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Avant / Après", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onOpenProjections,
                    border = BorderStroke(1.dp, ViralEmerald.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ViralEmerald),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.TrendingUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Projections", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (audit.editorialAngles.isNotEmpty()) {
                OutlinedButton(
                    onClick = { onLaunchScriptFromAngle(audit.editorialAngles.first(), platform) },
                    border = BorderStroke(1.dp, BlowPink.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BlowPink),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Créer le script #1 recommandé dans Scripts IA")
                }
            }
        }
    }

    if (showEditMetricsDialog) {
        EditAccountMetricsDialog(
            initialFollowers = audit.followers,
            initialViews = audit.avgViewsPerPost,
            initialPostsPerWeek = audit.postsPerWeek,
            initialEngagement = audit.engagementRatePercent,
            onDismiss = { showEditMetricsDialog = false },
            onSave = { f, v, p, e ->
                showEditMetricsDialog = false
                onUpdateMetrics(f, v, p, e)
            }
        )
    }
}

@Composable
private fun MetricProvenanceTile(
    label: String,
    value: String,
    source: MetricSource,
    modifier: Modifier = Modifier
) {
    val accent = sourceAccent(source)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, StudioOutline)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            StudioBadge(text = source.badgeLabel, accent = accent)
        }
    }
}

@Composable
private fun AuditAxisBar(label: String, score: Int) {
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
            Text(text = label, style = MaterialTheme.typography.labelSmall)
            Text(
                text = "$score%",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
        LinearProgressIndicator(
            progress = { score.coerceIn(0, 100) / 100f },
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
private fun AuditBulletBlock(
    title: String,
    items: List<String>,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
        items.forEach { text ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp)
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun EditAccountMetricsDialog(
    initialFollowers: Long,
    initialViews: Long,
    initialPostsPerWeek: Int,
    initialEngagement: Double,
    onDismiss: () -> Unit,
    onSave: (Long, Long, Int, Double) -> Unit
) {
    var followersText by remember { mutableStateOf(initialFollowers.toString()) }
    var viewsText by remember { mutableStateOf(initialViews.toString()) }
    var cadenceText by remember { mutableStateOf(initialPostsPerWeek.toString()) }
    var engagementText by remember { mutableStateOf(initialEngagement.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = {
            Text("Corriger mes métriques réelles", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ces valeurs seront marquées comme « Saisie réelle » et mettront à jour tes projections.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = followersText,
                    onValueChange = { followersText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Abonnés actuels") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = viewsText,
                    onValueChange = { viewsText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Vues moyennes par contenu") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cadenceText,
                    onValueChange = { cadenceText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Publications par semaine (1 à 14)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = engagementText,
                    onValueChange = { engagementText = it },
                    label = { Text("Taux d'engagement (%)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val f = followersText.toLongOrNull() ?: initialFollowers
                    val v = viewsText.toLongOrNull() ?: initialViews
                    val c = (cadenceText.toIntOrNull() ?: initialPostsPerWeek).coerceIn(1, 14)
                    val e = (engagementText.replace(',', '.').toDoubleOrNull() ?: initialEngagement)
                        .coerceIn(0.2, 30.0)
                    onSave(f, v, c, e)
                }
            ) {
                Text("Enregistrer", color = ViralEmerald, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}
