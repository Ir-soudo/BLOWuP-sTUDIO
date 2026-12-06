package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.growth.GrowthProjectionEngine
import com.example.data.model.AccountAuditResult
import com.example.data.model.GrowthScenario
import com.example.data.model.MetricSource
import com.example.data.model.ScenarioProjection
import com.example.data.model.SocialPlatform
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralAmber
import com.example.ui.theme.ViralCoral
import com.example.ui.theme.ViralEmerald

@Composable
fun BeforeAfterComparisonCard(
    audit: AccountAuditResult,
    realisticProjection: ScenarioProjection?,
    isDemoMode: Boolean,
    hasUserAudit: Boolean,
    onToggleDemoMode: (Boolean) -> Unit,
    onLaunchRecommendedScript: (String, SocialPlatform) -> Unit,
    onGoToProjections: () -> Unit,
    modifier: Modifier = Modifier
) {
    val platform = SocialPlatform.fromRaw(audit.platform)
    val deltaScore = (audit.projectedPostAuditScore - audit.overallScore).coerceAtLeast(0)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Switch Exemple Démo vs Compte Analysé
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = StudioSurface,
            border = BorderStroke(1.dp, StudioOutline)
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Comparatif Avant / Après analyse",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${platform.displayName} • ${audit.displayHandle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StudioBadge(
                        text = if (isDemoMode) MetricSource.DEMO_SIMULATED.badgeLabel else "Ton compte",
                        accent = if (isDemoMode) ViralAmber else ViralEmerald
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToggleSegmentButton(
                        label = if (hasUserAudit) "Mon compte analysé" else "Mon compte (aucun)",
                        selected = !isDemoMode,
                        enabled = hasUserAudit,
                        onClick = { onToggleDemoMode(false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("before_after_user_toggle")
                    )
                    ToggleSegmentButton(
                        label = "Exemple démo réaliste",
                        selected = isDemoMode,
                        enabled = true,
                        onClick = { onToggleDemoMode(true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("before_after_demo_toggle")
                    )
                }

                if (!hasUserAudit && isDemoMode) {
                    Text(
                        text = "Lance un audit dans l'onglet « Audit Compte » pour remplacer l'exemple démo par ton propre compte.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Carte AVANT BlowUp Studio
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ViralCoral.copy(alpha = 0.08f),
            border = BorderStroke(1.2.dp, ViralCoral.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = ViralCoral,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "AVANT BlowUp Studio",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ViralCoral
                        )
                    }
                    StudioBadge(text = "Score actuel ${audit.overallScore}/100", accent = ViralCoral)
                }

                Text(
                    text = audit.beforeSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val beforePoints = listOf(
                    "Diagnostic flou : aucun score précis des 3 premières secondes (${audit.hookRetentionScore}/100).",
                    "Publication irrégulière : ${audit.postsPerWeek} contenu(s)/semaine sans calendrier dédié.",
                    "Accroches peu optimisées et formats mal calibrés pour ${platform.shortLabel} (${audit.formatFitScore}/100).",
                    "Métriques actuelles : ${GrowthProjectionEngine.formatCompactNumber(audit.avgViewsPerPost)} vues/post • ${GrowthProjectionEngine.formatCompactNumber(audit.followers)} abonnés."
                ) + audit.growthBlockers.take(2)

                beforePoints.forEach { point ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = ViralCoral,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = point,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Flèche de transformation
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = BlowViolet.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = BlowPink,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "+$deltaScore pts potentiels avec le plan BlowUp",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = BlowPink
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = BlowPink,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Carte APRÈS analyse & plan BlowUp Studio
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = ViralEmerald.copy(alpha = 0.08f),
            border = BorderStroke(1.5.dp, ViralEmerald.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            imageVector = Icons.Rounded.RocketLaunch,
                            contentDescription = null,
                            tint = ViralEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "APRÈS analyse & plan BlowUp",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ViralEmerald
                        )
                    }
                    StudioBadge(text = "Cible ${audit.projectedPostAuditScore}/100", accent = ViralEmerald)
                }

                Text(
                    text = audit.afterSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                val projectionGainText = if (realisticProjection != null) {
                    "Projection réaliste (90j) : ~${GrowthProjectionEngine.formatCompactNumber(realisticProjection.followersAt90d)} abonnés " +
                        "(+${GrowthProjectionEngine.formatCompactNumber(realisticProjection.weeklyFollowerGain)}/sem) et " +
                        "~${GrowthProjectionEngine.formatCompactNumber(realisticProjection.avgViewsPerPostAt90d)} vues/post."
                } else {
                    "Projection chiffrée sur 7j / 30j / 90j prête dans l'onglet Projections."
                }

                val afterItems = listOf(
                    "Audit détaillé sur 4 axes : Accroche, Format, Régularité & Conversion.",
                    "Cadence cible recommandée : ${audit.recommendedCadencePerWeek} publications/semaine.",
                    "Formats prioritaires : ${audit.recommendedFormats.joinToString(" • ").ifBlank { "Shorts / Reels rythmés" }}.",
                    projectionGainText
                )

                afterItems.forEach { item ->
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
                                .size(16.dp)
                        )
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (audit.editorialAngles.isNotEmpty()) {
                    HorizontalDivider(color = StudioOutline)
                    Text(
                        text = "Angles de scripts prioritaires prêts à tourner",
                        style = MaterialTheme.typography.labelLarge,
                        color = BlowPink
                    )
                    audit.editorialAngles.take(3).forEachIndexed { idx, angle ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StudioSurfaceElevated,
                            border = BorderStroke(1.dp, StudioOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. $angle",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onLaunchRecommendedScript(angle, platform) },
                                    border = BorderStroke(1.dp, BlowPink.copy(alpha = 0.55f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BlowPink),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Text("Scripter", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onGoToProjections,
                    border = BorderStroke(1.dp, ViralEmerald.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ViralEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "Simuler la vitesse de croissance (${GrowthScenario.REALISTIC.label})",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ToggleSegmentButton(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(12.dp),
        color = when {
            selected -> BlowViolet.copy(alpha = 0.22f)
            else -> StudioSurfaceElevated
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) BlowViolet else StudioOutline
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    selected -> BlowViolet
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1
            )
        }
    }
}
