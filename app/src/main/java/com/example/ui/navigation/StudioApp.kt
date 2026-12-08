package com.example.ui.navigation

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.LocalAuthManager
import com.example.data.ai.BlowUpAiService
import com.example.data.local.BlowUpDatabase
import com.example.data.repository.CreatorRepository
import com.example.ui.components.AiConnectionDiagnosticDialog
import com.example.ui.components.AppSeoSerpHubDialog
import com.example.ui.components.BlowUpLogoMark
import com.example.ui.components.StudioBadge
import com.example.ui.viewmodel.AiActionState
import com.example.ui.screens.CoachScreen
import com.example.ui.screens.GrowthAuditScreen
import com.example.ui.screens.PublishScreen
import com.example.ui.screens.ScriptsScreen
import com.example.ui.screens.TeleprompterScreen
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowViolet
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.ViralCoral
import com.example.ui.theme.ViralEmerald
import com.example.ui.viewmodel.StudioViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.launch

enum class StudioTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    SCRIPTS("scripts", "Scripts", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    GROWTH("growth", "Croissance", Icons.Rounded.TrendingUp, Icons.Outlined.TrendingUp),
    COACH("coach", "Coach IA", Icons.Rounded.Psychology, Icons.Outlined.Psychology),
    PROMPTER("prompter", "Prompteur", Icons.Rounded.Videocam, Icons.Outlined.Videocam),
    PUBLISH("publish", "Publier", Icons.Rounded.Share, Icons.Outlined.Share)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioApp(
    currentUserId: String,
    userDisplayName: String?,
    userIdentifier: String?,
    authManager: LocalAuthManager,
    requestedTab: StudioTab? = null,
    onConsumeRequestedTab: () -> Unit = {},
    openSeoHubRequested: Boolean = false,
    onConsumeOpenSeoHub: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val viewModel: StudioViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = BlowUpDatabase.getInstance(app)
                StudioViewModel(
                    repository = CreatorRepository(db),
                    aiService = BlowUpAiService(app.applicationContext),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val scriptsState by viewModel.scriptsState.collectAsStateWithLifecycle()
    val analysesState by viewModel.analysesState.collectAsStateWithLifecycle()
    val accountAuditsState by viewModel.accountAuditsState.collectAsStateWithLifecycle()
    val scriptGenState by viewModel.scriptGenState.collectAsStateWithLifecycle()
    val scriptGenProgress by viewModel.scriptGenProgress.collectAsStateWithLifecycle()
    val busySequenceKey by viewModel.busySequenceKey.collectAsStateWithLifecycle()
    val coachState by viewModel.coachState.collectAsStateWithLifecycle()
    val accountAuditActionState by viewModel.accountAuditActionState.collectAsStateWithLifecycle()
    val captionsState by viewModel.captionsState.collectAsStateWithLifecycle()
    val videoSeoState by viewModel.videoSeoState.collectAsStateWithLifecycle()
    val aiDiagnosticState by viewModel.aiDiagnosticState.collectAsStateWithLifecycle()
    val assemblyState by viewModel.assemblyState.collectAsStateWithLifecycle()
    val mp4ExportState by viewModel.mp4ExportState.collectAsStateWithLifecycle()
    val activePrompterTitle by viewModel.activePrompterTitle.collectAsStateWithLifecycle()
    val activePrompterText by viewModel.activePrompterText.collectAsStateWithLifecycle()
    val recordedVideos by viewModel.recordedVideos.collectAsStateWithLifecycle()
    val selectedPublishUri by viewModel.selectedPublishVideoUri.collectAsStateWithLifecycle()
    val selectedPublishCaption by viewModel.selectedPublishCaption.collectAsStateWithLifecycle()
    val pendingScriptDraft by viewModel.pendingScriptDraft.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(StudioTab.SCRIPTS) }
    var showAccountDialog by remember { mutableStateOf(false) }
    var showSeoHubDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            currentTab = requestedTab
            onConsumeRequestedTab()
        }
    }

    LaunchedEffect(openSeoHubRequested) {
        if (openSeoHubRequested) {
            showSeoHubDialog = true
            onConsumeOpenSeoHub()
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    if (currentTab != StudioTab.SCRIPTS) {
        BackHandler {
            currentTab = StudioTab.SCRIPTS
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = StudioObsidian,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = StudioObsidian,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    windowInsets = WindowInsets.statusBars,
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BlowUpLogoMark(size = 30.dp)
                            Column {
                                Text(
                                    text = "BlowUp Studio",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }
                            StudioBadge(text = "GRATUIT", accent = ViralEmerald)
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showSeoHubDialog = true },
                            modifier = Modifier.testTag("seo_hub_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = "SEO & Google SERP",
                                tint = ViralEmerald
                            )
                        }
                        IconButton(
                            onClick = { showAccountDialog = true },
                            modifier = Modifier.testTag("account_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = "Compte créateur",
                                tint = BlowPink
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = StudioSurface,
                        tonalElevation = 0.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BlowPink,
                                    selectedTextColor = BlowPink,
                                    indicatorColor = BlowPink.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = StudioSurface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        StudioTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = BlowPink,
                                    selectedTextColor = BlowPink,
                                    indicatorColor = BlowPink.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        StudioTab.SCRIPTS -> ScriptsScreen(
                            profileState = profileState,
                            scriptsState = scriptsState,
                            scriptGenState = scriptGenState,
                            generationProgress = scriptGenProgress,
                            busySequenceKey = busySequenceKey,
                            onSaveProfile = { niche, platform, audience, tone, goal ->
                                viewModel.saveCreatorProfile(niche, platform, audience, tone, goal)
                            },
                            onGenerateScript = { niche, topic, platform, format, dur, tone, audience ->
                                viewModel.generateScript(niche, topic, platform, format, dur, tone, audience)
                            },
                            onExtendTimeline = { script ->
                                viewModel.extendScriptTimeline(script)
                            },
                            onRegenerateSequence = { script, idx ->
                                viewModel.regenerateScriptSequence(script, idx)
                            },
                            onFilmSequenceInPrompter = { script, seq ->
                                viewModel.loadSequenceInPrompter(script, seq)
                                currentTab = StudioTab.PROMPTER
                            },
                            onFilmInPrompter = { script ->
                                viewModel.loadScriptInPrompter(script)
                                currentTab = StudioTab.PROMPTER
                            },
                            onToggleFilmed = { viewModel.toggleScriptFilmed(it) },
                            onDeleteScript = { viewModel.deleteScript(it) },
                            onNotify = { viewModel.showMessage(it) },
                            prefilledDraft = pendingScriptDraft,
                            onConsumePrefilledDraft = { viewModel.consumePendingScriptDraft() }
                        )

                        StudioTab.GROWTH -> GrowthAuditScreen(
                            auditsState = accountAuditsState,
                            auditActionState = accountAuditActionState,
                            onAnalyzeAccount = { input ->
                                viewModel.analyzeSocialAccount(input)
                            },
                            onUpdateAuditMetrics = { audit, f, v, c, e ->
                                viewModel.updateAccountAuditMetrics(audit, f, v, c, e)
                            },
                            onDeleteAudit = { id -> viewModel.deleteAccountAudit(id) },
                            onLaunchScriptFromAngle = { angle, platform ->
                                viewModel.setPendingScriptDraft(angle, platform)
                                currentTab = StudioTab.SCRIPTS
                            },
                            onTestAiConnection = { viewModel.runAiConnectionDiagnostic() },
                            isTestingAi = aiDiagnosticState is AiActionState.Loading
                        )

                        StudioTab.COACH -> CoachScreen(
                            analysesState = analysesState,
                            coachState = coachState,
                            onAnalyzeVideo = { uri, notes, platform ->
                                viewModel.analyzeVideo(context, uri, notes, platform)
                            },
                            onAnalyzeScript = { title, text, platform ->
                                viewModel.analyzeScriptIdea(title, text, platform)
                            },
                            onUseRewrittenHookInPrompter = { title, text ->
                                viewModel.loadCustomPrompterText(title, text)
                                currentTab = StudioTab.PROMPTER
                            },
                            onDeleteAnalysis = { viewModel.deleteAnalysis(it) },
                            onNotify = { viewModel.showMessage(it) },
                            onTestAiConnection = { viewModel.runAiConnectionDiagnostic() },
                            isTestingAi = aiDiagnosticState is AiActionState.Loading
                        )

                        StudioTab.PROMPTER -> TeleprompterScreen(
                            prompterTitle = activePrompterTitle,
                            prompterText = activePrompterText,
                            scriptsState = scriptsState,
                            onUpdateCustomText = { t, body -> viewModel.loadCustomPrompterText(t, body) },
                            onSelectScript = { viewModel.loadScriptInPrompter(it) },
                            onVideoSaved = { uri, durationMs -> viewModel.onVideoRecorded(uri, durationMs) },
                            onGoToPublish = { currentTab = StudioTab.PUBLISH },
                            onNotify = { viewModel.showMessage(it) }
                        )

                        StudioTab.PUBLISH -> PublishScreen(
                            profileState = profileState,
                            recordedVideos = recordedVideos,
                            selectedVideoUriString = selectedPublishUri,
                            publishCaption = selectedPublishCaption,
                            captionsState = captionsState,
                            videoSeoState = videoSeoState,
                            assemblyState = assemblyState,
                            mp4ExportState = mp4ExportState,
                            onSelectVideoUri = { viewModel.selectVideoForPublish(it) },
                            onUpdateCaption = { viewModel.updatePublishCaption(it) },
                            onGenerateAllCaptions = { topic, niche ->
                                viewModel.generateAllPlatformCaptions(topic, niche)
                            },
                            onGenerateVideoSeo = { topic, niche ->
                                viewModel.generateVideoSeoPack(topic, niche)
                            },
                            onOpenAppSeoHub = { showSeoHubDialog = true },
                            onAssembleTimeline = { uris ->
                                viewModel.assembleTimelineClips(context, uris)
                            },
                            onExportMp4 = { srcUri, destSafUri, fileName, codec, res ->
                                viewModel.exportSelectedVideoToMp4(
                                    context = context,
                                    sourceUri = srcUri,
                                    destinationSafUri = destSafUri,
                                    outputFileName = fileName,
                                    codecChoice = codec,
                                    resolutionTarget = res
                                )
                            },
                            onCancelMp4Export = { viewModel.cancelMp4Export() },
                            onNotify = { viewModel.showMessage(it) }
                        )
                    }
                }
            }
        }
    }

    if (showAccountDialog) {
        val scriptCount = (scriptsState as? UiState.Success)?.data?.size ?: 0
        val analysisCount = (analysesState as? UiState.Success)?.data?.size ?: 0
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            containerColor = StudioSurface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BlowUpLogoMark(size = 28.dp)
                    Text("Mon Studio Créateur", style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioSurfaceElevated,
                        border = BorderStroke(1.dp, StudioOutline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        ) {
                            Text(
                                text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Créateur Pro",
                                style = MaterialTheme.typography.titleMedium
                            )
                            if (!userIdentifier.isNullOrBlank()) {
                                Text(
                                    text = userIdentifier,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Accès : Studio Créateur Public — 100 % Gratuit",
                                style = MaterialTheme.typography.labelMedium,
                                color = ViralEmerald
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMiniCard("Scripts", "$scriptCount", Modifier.weight(1f))
                        StatMiniCard("Audits IA", "$analysisCount", Modifier.weight(1f))
                        StatMiniCard("Prises", "${recordedVideos.size}", Modifier.weight(1f))
                    }

                    OutlinedButton(
                        onClick = {
                            showAccountDialog = false
                            scope.launch {
                                authManager.setOnboardingCompleted(false)
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BlowViolet),
                        border = BorderStroke(1.dp, BlowViolet.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("replay_onboarding_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Revoir le guide interactif", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://blowup-studio.onrender.com/confidentialite")
                                )
                                context.startActivity(intent)
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ViralEmerald),
                        border = BorderStroke(1.dp, ViralEmerald.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_policy_button")
                    ) {
                        Icon(Icons.Rounded.Policy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Confidentialité & Conditions", fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            showAccountDialog = false
                            scope.launch {
                                authManager.signOut()
                            }
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ViralCoral),
                        border = BorderStroke(1.dp, ViralCoral.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Changer de compte / Déconnexion", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text("Fermer", color = BlowPink)
                }
            }
        )
    }

    if (showSeoHubDialog) {
        AppSeoSerpHubDialog(
            onDismiss = { showSeoHubDialog = false },
            onNotify = { viewModel.showMessage(it) }
        )
    }

    if (aiDiagnosticState !is AiActionState.Idle) {
        AiConnectionDiagnosticDialog(
            state = aiDiagnosticState,
            onRetest = { viewModel.runAiConnectionDiagnostic() },
            onDismiss = { viewModel.resetAiDiagnostic() },
            onNotify = { viewModel.showMessage(it) }
        )
    }
}

@Composable
private fun StatMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = StudioSurfaceElevated,
        border = BorderStroke(1.dp, StudioOutline)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = value, style = MaterialTheme.typography.titleLarge, color = BlowViolet)
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
