package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.LocalAuthManager
import com.example.auth.SessionState
import com.example.core.configureAppCheck
import com.example.seo.DeepLinkTarget
import com.example.seo.SeoSerpEngine
import com.example.ui.navigation.StudioApp
import com.example.ui.navigation.StudioTab
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.OnboardingCarouselScreen
import com.example.ui.theme.BlowPink
import com.example.ui.theme.BlowUpStudioTheme
import com.example.ui.theme.StudioObsidian
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val deepLinkTargetFlow = MutableStateFlow<DeepLinkTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // STEP 1: Configure App Check with launch intent before any UI or Firebase AI operations
        configureAppCheck(this, intent)
        deepLinkTargetFlow.value = SeoSerpEngine.parseDeepLinkTarget(intent?.dataString)

        // STEP 2: Render Compose UI gated behind onboarding + simple local email/username sign-in
        setContent {
            BlowUpStudioTheme {
                val pendingDeepLink by deepLinkTargetFlow.collectAsStateWithLifecycle()
                AppNavigation(
                    pendingDeepLink = pendingDeepLink,
                    onConsumeDeepLink = { deepLinkTargetFlow.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        SeoSerpEngine.parseDeepLinkTarget(intent.dataString)?.let { target ->
            deepLinkTargetFlow.value = target
        }
    }
}

@Composable
fun AppNavigation(
    pendingDeepLink: DeepLinkTarget? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authManager = remember(context) { LocalAuthManager(context.applicationContext) }
    val sessionState by authManager.sessionStateFlow.collectAsStateWithLifecycle(
        initialValue = SessionState.Loading
    )
    val hasSeenOnboarding by authManager.hasSeenOnboardingFlow.collectAsStateWithLifecycle(
        initialValue = null
    )
    var requestedTab by rememberSaveable { mutableStateOf<StudioTab?>(null) }
    var openSeoHubRequested by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(pendingDeepLink) {
        if (pendingDeepLink != null) {
            when (pendingDeepLink) {
                DeepLinkTarget.SCRIPTS -> requestedTab = StudioTab.SCRIPTS
                DeepLinkTarget.GROWTH -> requestedTab = StudioTab.GROWTH
                DeepLinkTarget.COACH -> requestedTab = StudioTab.COACH
                DeepLinkTarget.PROMPTER -> requestedTab = StudioTab.PROMPTER
                DeepLinkTarget.PUBLISH -> requestedTab = StudioTab.PUBLISH
                DeepLinkTarget.SEO_HUB -> {
                    requestedTab = StudioTab.PUBLISH
                    openSeoHubRequested = true
                }
            }
            onConsumeDeepLink()
        }
    }

    when {
        hasSeenOnboarding == null || sessionState is SessionState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StudioObsidian),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = BlowPink)
            }
        }

        hasSeenOnboarding == false -> {
            OnboardingCarouselScreen(
                onFinish = { targetTab ->
                    requestedTab = targetTab
                    scope.launch { authManager.setOnboardingCompleted(true) }
                },
                onSkip = {
                    scope.launch { authManager.setOnboardingCompleted(true) }
                }
            )
        }

        sessionState is SessionState.SignedOut -> {
            AuthScreen(authManager = authManager)
        }

        sessionState is SessionState.SignedIn -> {
            val user = (sessionState as SessionState.SignedIn).user
            key(user.uid) {
                StudioApp(
                    currentUserId = user.uid,
                    userDisplayName = user.displayName,
                    userIdentifier = user.emailOrUsername,
                    authManager = authManager,
                    requestedTab = requestedTab,
                    onConsumeRequestedTab = { requestedTab = null },
                    openSeoHubRequested = openSeoHubRequested,
                    onConsumeOpenSeoHub = { openSeoHubRequested = false }
                )
            }
        }
    }
}
