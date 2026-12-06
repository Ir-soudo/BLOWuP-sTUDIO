package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.growth.GrowthProjectionEngine
import com.example.data.model.GrowthProjectionSummary
import com.example.data.model.GrowthScenario
import com.example.data.model.ScenarioProjection
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralAmber
import com.example.ui.theme.ViralEmerald

private enum class ChartMetricMode(val label: String) {
    FOLLOWERS("Abonnés"),
    CUMULATIVE_VIEWS("Vues cumulées")
}

private fun scenarioColor(scenario: GrowthScenario): Color = when (scenario) {
    GrowthScenario.CONSERVATIVE -> ViralAmber
    GrowthScenario.REALISTIC -> BlowViolet
    GrowthScenario.DYNAMIC -> ViralEmerald
}

@Composable
fun GrowthProjectionPanel(
    summary: GrowthProjectionSummary,
    selectedScenario: GrowthScenario,
    onSelectScenario: (GrowthScenario) -> Unit,
    modifier: Modifier = Modifier
) {
    var chartMetric by remember { mutableStateOf(ChartMetricMode.FOLLOWERS) }
    val activeScenarioProj = summary.scenarios.firstOrNull { it.scenario == selectedScenario }
        ?: summary.scenarios.first()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Sélecteur de scénario + cartes de vitesse estimée
        Surface(
            shape = RoundedCornerShape(20.dp),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = BlowPink,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Vitesse estimée (${activeScenarioProj.scenario.label})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    StudioBadge(
                        text = "${summary.postsPerWeek} posts/sem",
                        accent = scenarioColor(selectedScenario)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    summary.scenarios.forEach { proj ->
                        val selected = proj.scenario == selectedScenario
                        val color = scenarioColor(proj.scenario)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectScenario(proj.scenario) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) color.copy(alpha = 0.2f) else StudioSurfaceElevated,
                            border = BorderStroke(1.dp, if (selected) color else StudioOutline)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = proj.scenario.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Text(
                    text = activeScenarioProj.scenario.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // KPI de vélocité
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VelocityStatBox(
                        title = "Abonnés / semaine",
                        value = "+${GrowthProjectionEngine.formatCompactNumber(activeScenarioProj.weeklyFollowerGain)}",
                        subtitle = "+${GrowthProjectionEngine.formatCompactNumber(activeScenarioProj.monthlyFollowerGain)} / mois",
                        accent = scenarioColor(selectedScenario),
                        modifier = Modifier.weight(1f)
                    )
                    VelocityStatBox(
                        title = "Vues / semaine",
                        value = "+${GrowthProjectionEngine.formatCompactNumber(activeScenarioProj.weeklyViewsGain)}",
                        subtitle = "+${GrowthProjectionEngine.formatCompactNumber(activeScenarioProj.viewsGainPerPost)} vues/post (J90)",
                        accent = BlowPink,
                        modifier = Modifier.weight(1f)
                    )
                }

                val milestoneText = activeScenarioProj.estimatedDaysToMilestone?.let { days ->
                    val weeks = (days / 7.0).let { kotlin.math.ceil(it).toInt() }
                    "Prochain palier ${GrowthProjectionEngine.formatCompactNumber(activeScenarioProj.nextMilestoneFollowers)} abonnés estimé en ~$days jours (~$weeks sem.)"
                } ?: "Palier ${GrowthProjectionEngine.formatCompactNumber(activeScenarioProj.nextMilestoneFollowers)} abonnés en cours d'évaluation"

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StudioSurfaceElevated,
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = milestoneText,
                        style = MaterialTheme.typography.labelMedium,
                        color = ViralEmerald,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Graphique multi-scénarios (J0 -> J7 -> J30 -> J90)
        Surface(
            shape = RoundedCornerShape(20.dp),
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
                    Text(
                        text = "Trajectoire sur 90 jours",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChartMetricMode.entries.forEach { mode ->
                            val active = mode == chartMetric
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) BlowPink.copy(alpha = 0.2f) else StudioSurfaceElevated,
                                border = BorderStroke(1.dp, if (active) BlowPink else StudioOutline),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { chartMetric = mode }
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) BlowPink else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                MultiScenarioCurveChart(
                    scenarios = summary.scenarios,
                    metricMode = chartMetric,
                    highlightedScenario = selectedScenario
                )

                // Légende
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    summary.scenarios.forEach { proj ->
                        val color = scenarioColor(proj.scenario)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                modifier = Modifier.size(10.dp),
                                shape = CircleShape,
                                color = color
                            ) {}
                            Text(
                                text = proj.scenario.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = color
                            )
                        }
                    }
                }
            }
        }

        // Tableau comparatif 7j / 30j / 90j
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
                    text = "Tableau comparatif par horizon",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Scénario",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1.2f)
                    )
                    Text(
                        text = "7 jours",
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.End,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "30 jours",
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.End,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "90 jours",
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.End,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = StudioOutline)

                summary.scenarios.forEach { proj ->
                    val color = scenarioColor(proj.scenario)
                    val isViews = chartMetric == ChartMetricMode.CUMULATIVE_VIEWS
                    val d7 = if (isViews) proj.cumulativeViewsAt7d else proj.followersAt7d
                    val d30 = if (isViews) proj.cumulativeViewsAt30d else proj.followersAt30d
                    val d90 = if (isViews) proj.cumulativeViewsAt90d else proj.followersAt90d

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = proj.scenario.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = color,
                            modifier = Modifier.weight(1.2f)
                        )
                        Text(
                            text = GrowthProjectionEngine.formatCompactNumber(d7),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = GrowthProjectionEngine.formatCompactNumber(d30),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = GrowthProjectionEngine.formatCompactNumber(d90),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = color,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Leviers d'accélération
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = StudioSurface,
            border = BorderStroke(1.dp, StudioOutline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = ViralAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Leviers qui accélèrent le plus ta vitesse",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                summary.topLevers.forEach { lever ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioSurfaceElevated,
                        border = BorderStroke(1.dp, StudioOutline),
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
                                    text = lever.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                StudioBadge(text = lever.speedMultiplierLabel, accent = ViralEmerald)
                            }
                            Text(
                                text = lever.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Mention d'estimation algorithmique
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioSurfaceElevated,
            border = BorderStroke(1.dp, StudioOutline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = summary.disclaimer,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun VelocityStatBox(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MultiScenarioCurveChart(
    scenarios: List<ScenarioProjection>,
    metricMode: ChartMetricMode,
    highlightedScenario: GrowthScenario
) {
    val valueOf: (ScenarioProjection, Int) -> Double = { proj, idx ->
        val pt = proj.points.getOrNull(idx)
        if (metricMode == ChartMetricMode.CUMULATIVE_VIEWS) {
            (pt?.projectedCumulativeViews ?: 0L).toDouble()
        } else {
            (pt?.projectedFollowers ?: 0L).toDouble()
        }
    }

    val allValues = scenarios.flatMap { proj -> (0..3).map { valueOf(proj, it) } }
    val minVal = (allValues.minOrNull() ?: 0.0)
    val maxVal = (allValues.maxOrNull() ?: 100.0).coerceAtLeast(minVal + 10.0)
    val range = (maxVal - minVal).coerceAtLeast(1.0)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Max : ${GrowthProjectionEngine.formatCompactNumber(maxVal.toLong())}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Départ : ${GrowthProjectionEngine.formatCompactNumber(minVal.toLong())}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
        ) {
            val padX = 16.dp.toPx()
            val padY = 14.dp.toPx()
            val plotW = (size.width - padX * 2f).coerceAtLeast(10f)
            val plotH = (size.height - padY * 2f).coerceAtLeast(10f)

            // Grille horizontale
            val gridDash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            for (step in 0..3) {
                val y = padY + (plotH * step / 3f)
                drawLine(
                    color = StudioOutline,
                    start = Offset(padX, y),
                    end = Offset(padX + plotW, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (step in 1..2) gridDash else null
                )
            }

            // Positions X correspondant à J0, J7, J30, J90
            val xRatios = listOf(0.0f, 0.18f, 0.52f, 1.0f)

            scenarios.forEach { proj ->
                val color = scenarioColor(proj.scenario)
                val isHighlighted = proj.scenario == highlightedScenario
                val strokeW = if (isHighlighted) 3.5.dp.toPx() else 2.dp.toPx()
                val alpha = if (isHighlighted) 1f else 0.55f

                val path = Path()
                val offsets = (0..3).map { idx ->
                    val x = padX + plotW * xRatios[idx]
                    val normalizedY = ((valueOf(proj, idx) - minVal) / range).toFloat().coerceIn(0f, 1f)
                    val y = padY + plotH * (1f - normalizedY)
                    Offset(x, y)
                }

                offsets.forEachIndexed { idx, pt ->
                    if (idx == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
                }

                drawPath(
                    path = path,
                    color = color.copy(alpha = alpha),
                    style = Stroke(
                        width = strokeW,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                offsets.forEach { pt ->
                    drawCircle(
                        color = color.copy(alpha = alpha),
                        radius = if (isHighlighted) 5.dp.toPx() else 3.5.dp.toPx(),
                        center = pt
                    )
                }
            }
        }

        // Étiquettes temporelles alignées approximativement aux ratios X
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("J0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("J7", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("J30", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("J90", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
