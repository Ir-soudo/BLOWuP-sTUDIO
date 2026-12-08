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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.copyTextToClipboard
import com.example.data.ai.AiConnectionDiagnosticReport
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralCoral
import com.example.ui.theme.ViralEmerald
import com.example.ui.viewmodel.AiActionState

@Composable
fun TestAiConnectionButton(
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = !loading,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = BlowViolet),
        border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("test_ai_connection_button")
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = BlowViolet,
                strokeWidth = 2.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Test de la connexion IA en cours...", fontWeight = FontWeight.SemiBold)
        } else {
            Icon(
                imageVector = Icons.Rounded.NetworkCheck,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Tester la connexion IA", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun AiConnectionDiagnosticDialog(
    state: AiActionState<AiConnectionDiagnosticReport>,
    onRetest: () -> Unit,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    if (state is AiActionState.Idle) return
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NetworkCheck,
                    contentDescription = null,
                    tint = BlowViolet
                )
                Text("Diagnostic Connexion IA", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (state) {
                    is AiActionState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = BlowPink,
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp
                            )
                            Text(
                                text = "Vérification d'App Check et test des modèles Gemini...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    is AiActionState.Error -> {
                        ErrorBanner(message = state.message)
                    }

                    is AiActionState.Success -> {
                        val report = state.data
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = StudioSurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (report.appCheckOk) ViralEmerald.copy(alpha = 0.6f) else ViralCoral.copy(alpha = 0.6f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (report.appCheckOk) "App Check : OK" else "App Check : ÉCHEC",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (report.appCheckOk) ViralEmerald else ViralCoral
                                )
                                Text(
                                    text = report.appCheckDetail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        report.modelResults.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = StudioSurfaceElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (item.success) ViralEmerald.copy(alpha = 0.5f) else StudioOutline
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = if (item.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                                contentDescription = null,
                                                tint = if (item.success) ViralEmerald else ViralCoral,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = item.modelName,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                        StudioBadge(
                                            text = if (item.success) "SUCCÈS • ${item.latencyMs}ms" else "ÉCHEC • ${item.latencyMs}ms",
                                            accent = if (item.success) ViralEmerald else ViralCoral
                                        )
                                    }

                                    Text(
                                        text = "Rôle : ${item.roleLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    if (item.success) {
                                        item.responsePreview?.let { preview ->
                                            Text(
                                                text = "Réponse : $preview",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ViralEmerald
                                            )
                                        }
                                    } else {
                                        val errTypeLabel = item.errorType?.name ?: "UNKNOWN"
                                        val httpLabel = item.httpStatus?.toString() ?: "N/A"
                                        Text(
                                            text = "Erreur : $errTypeLabel / HTTP $httpLabel",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ViralCoral
                                        )
                                        Text(
                                            text = item.technicalMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val summary = buildString {
                                    appendLine("App Check: ${if (report.appCheckOk) "OK" else "FAIL"} - ${report.appCheckDetail}")
                                    report.modelResults.forEach { r ->
                                        appendLine("${r.modelName} (${r.roleLabel}): ${if (r.success) "OK" else "FAIL [${r.errorType}/${r.httpStatus}]"} (${r.latencyMs}ms) - ${r.technicalMessage}")
                                    }
                                }
                                copyTextToClipboard(context, "Diagnostic IA", summary)
                                onNotify("Rapport de diagnostic copié !")
                            },
                            border = BorderStroke(1.dp, StudioOutline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copier le rapport")
                        }
                    }

                    AiActionState.Idle -> Unit
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer", color = BlowPink)
            }
        },
        dismissButton = {
            if (state !is AiActionState.Loading) {
                TextButton(onClick = onRetest) {
                    Text("Relancer", color = BlowViolet)
                }
            }
        }
    )
}
