
package com.ultone.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ultone.assistant.components.AppHeader
import com.ultone.assistant.components.BottomNavigationBar
import com.ultone.assistant.data.AIProvider
import com.ultone.assistant.data.AIProviderPreferences
import com.ultone.assistant.data.AppPreferences
import com.ultone.assistant.data.Persona
import com.ultone.assistant.data.SecureApiKeyStorage
import com.ultone.assistant.screens.*
import com.ultone.assistant.theme.UltronLunaTheme
import com.ultone.assistant.voice.VoiceAssistantController
import com.ultone.assistant.voice.VoiceCommandHandler
import com.ultone.assistant.voice.WhisperModelManager
import com.ultone.assistant.voice.WhisperNative
import kotlinx.coroutines.delay

enum class AppPage {
    SPLASH,
    GEMINI_API_SETUP,
    PERMISSIONS,
    CUSTOMIZE,
    HOME,
    CHAT,
    AGENTS,
    HISTORY,
    ABOUT,
    SETTINGS,
    OFFLINE_MODELS
}

class MainActivity : ComponentActivity() {

    private val assistantLaunch = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        assistantLaunch.value =
            intent?.action == Intent.ACTION_ASSIST

        setContent {
            UltronLunaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF080B14)
                ) {
                    UltronLunaApp(
                        startOnAssistant = assistantLaunch.value
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        assistantLaunch.value =
            intent.action == Intent.ACTION_ASSIST
    }
}

@Composable
fun UltronLunaApp(
    startOnAssistant: Boolean = false
) {
    val context = LocalContext.current

    var currentPage by remember {
        mutableStateOf(
            if (
                startOnAssistant &&
                AppPreferences.isSetupComplete(context)
            ) {
                AppPage.HOME
            } else {
                AppPage.SPLASH
            }
        )
    }

    var previousPage by remember {
        mutableStateOf(AppPage.HOME)
    }

    var selectedPersona by remember {
        mutableStateOf(
            AppPreferences.getPersona(context)
        )
    }

    var userName by remember {
        mutableStateOf(
            AppPreferences.getUserName(context)
        )
    }

    var voiceStatus by remember {
        mutableStateOf("Standby")
    }

    // AUTOMATIC WHISPER MODEL LOADING

    LaunchedEffect(Unit) {
        if (
            AppPreferences.isSetupComplete(context) &&
            WhisperModelManager.isModelDownloaded(context) &&
            !WhisperNative.isModelLoaded()
        ) {
            try {
                WhisperModelManager.loadModel(context)
            } catch (_: Exception) {
                // App ko normal chalne do.
            }
        }
    }

    // ASSISTANT GESTURE

    LaunchedEffect(startOnAssistant) {
        if (
            startOnAssistant &&
            AppPreferences.isSetupComplete(context)
        ) {
            currentPage = AppPage.HOME
        }
    }

    // NAVIGATION

    fun navigate(page: AppPage) {
        if (
            page == AppPage.SETTINGS ||
            page == AppPage.OFFLINE_MODELS
        ) {
            previousPage = currentPage
        }

        currentPage = page
    }

    // SETTINGS

    fun openSettings() {
        previousPage = currentPage
        currentPage = AppPage.SETTINGS
    }

    // PERSONA

    fun updatePersona(persona: Persona) {
        selectedPersona = persona
        AppPreferences.savePersona(context, persona)
    }

    // VOICE COMMAND HANDLER

    val voiceCommandHandler = remember {
        VoiceCommandHandler(
            onNavigate = { page ->
                navigate(page)
            },
            onResponse = { response ->
                voiceStatus = response
            }
        )
    }

    // VOICE CONTROLLER

    val voiceController = remember(selectedPersona) {
        VoiceAssistantController(
            context = context,
            persona = selectedPersona,

            onCommand = { command ->
                voiceCommandHandler.handleCommand(command)
            },

            onStatus = { status ->
                voiceStatus = status
            },

            onWakeWord = { name ->
                voiceStatus = "$name activated"
            }
        )
    }

    DisposableEffect(voiceController) {
        onDispose {
            voiceController.destroy()
        }
    }

    // MICROPHONE PERMISSION

    val microphonePermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                voiceController.start()
            } else {
                voiceStatus = "Microphone permission denied"
            }
        }

    // VOICE CONTROL

    fun toggleVoice() {
        if (voiceController.isRunning()) {
            voiceController.stop()
            voiceStatus = "Standby"
        } else {
            val permissionGranted =
                context.checkSelfPermission(
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

            if (permissionGranted) {
                voiceController.start()
            } else {
                microphonePermissionLauncher.launch(
                    Manifest.permission.RECORD_AUDIO
                )
            }
        }
    }

    // SPLASH NAVIGATION

    LaunchedEffect(currentPage) {
        if (currentPage == AppPage.SPLASH) {
            delay(2500)

            currentPage = when {
                AppPreferences.isSetupComplete(context) -> {
                    AppPage.HOME
                }

                !AppPreferences.isGeminiApiComplete(context) ||
                    !AIProviderPreferences.hasApiKey(
                        context,
                        AIProvider.GEMINI
                    ) -> {
                    AppPage.GEMINI_API_SETUP
                }

                !AppPreferences.isPermissionsComplete(context) -> {
                    AppPage.PERMISSIONS
                }

                else -> {
                    AppPage.CUSTOMIZE
                }
            }
        }
    }

    // BACK HANDLING

    BackHandler(
        enabled = currentPage == AppPage.SETTINGS ||
            currentPage == AppPage.OFFLINE_MODELS
    ) {
        currentPage = if (currentPage == AppPage.OFFLINE_MODELS) {
            AppPage.SETTINGS
        } else {
            previousPage
        }
    }

    // SCREEN TRANSITIONS

    Crossfade(
        targetState = currentPage,
        animationSpec = tween(
            durationMillis = 400,
            easing = FastOutSlowInEasing
        ),
        label = "AppScreenTransition"
    ) { page ->

        when (page) {

            AppPage.SPLASH -> {
                SplashScreen()
            }

            AppPage.GEMINI_API_SETUP -> {
                GeminiApiSetupScreen(
                    onContinue = { apiKey ->
                        val cleanApiKey = apiKey.trim()

                        if (cleanApiKey.isNotEmpty()) {
                            SecureApiKeyStorage.saveGeminiApiKey(
                                context,
                                cleanApiKey
                            )

                            AIProviderPreferences.saveProvider(
                                context,
                                AIProvider.GEMINI
                            )

                            AppPreferences.setGeminiApiComplete(
                                context,
                                true
                            )

                            currentPage = AppPage.PERMISSIONS
                        }
                    }
                )
            }

            AppPage.PERMISSIONS -> {
                PermissionsSetupScreen(
                    onContinue = {
                        AppPreferences.setPermissionsComplete(
                            context,
                            true
                        )

                        currentPage = AppPage.CUSTOMIZE
                    }
                )
            }

            AppPage.CUSTOMIZE -> {
                CustomizeScreen(
                    selectedPersona = selectedPersona,
                    userName = userName,

                    onPersonaSelected = {
                        updatePersona(it)
                    },

                    onNameChanged = {
                        userName = it
                    },

                    onSave = {
                        AppPreferences.saveUserName(
                            context,
                            userName
                        )

                        AppPreferences.savePersona(
                            context,
                            selectedPersona
                        )

                        AppPreferences.setCustomizeComplete(
                            context,
                            true
                        )

                        AppPreferences.setSetupComplete(
                            context,
                            true
                        )

                        currentPage = AppPage.HOME
                    },

                    onSettingsClick = {
                        openSettings()
                    }
                )
            }

            AppPage.HOME -> {
                HomeScreen(
                    selectedPersona = selectedPersona,
                    userName = userName,

                    onNavigate = {
                        navigate(it)
                    },

                    onSettingsClick = {
                        openSettings()
                    },

                    onVoiceClick = {
                        toggleVoice()
                    },

                    isVoiceRunning = voiceController.isRunning(),
                    voiceStatus = voiceStatus
                )
            }

            AppPage.CHAT -> {
                PageWithNavigation(
                    selectedPage = AppPage.CHAT,
                    onNavigate = { navigate(it) },
                    onSettingsClick = { openSettings() },
                    onVoiceClick = { toggleVoice() }
                ) {
                    ChatScreen(
                        selectedPersona = selectedPersona,
                        userName = userName
                    )
                }
            }

            AppPage.AGENTS -> {
                PageWithNavigation(
                    selectedPage = AppPage.AGENTS,
                    onNavigate = { navigate(it) },
                    onSettingsClick = { openSettings() },
                    onVoiceClick = { toggleVoice() }
                ) {
                    AgentsScreen()
                }
            }

            AppPage.HISTORY -> {
                PageWithNavigation(
                    selectedPage = AppPage.HISTORY,
                    onNavigate = { navigate(it) },
                    onSettingsClick = { openSettings() },
                    onVoiceClick = { toggleVoice() }
                ) {
                    HistoryScreen()
                }
            }

            AppPage.ABOUT -> {
                PageWithNavigation(
                    selectedPage = AppPage.ABOUT,
                    onNavigate = { navigate(it) },
                    onSettingsClick = { openSettings() },
                    onVoiceClick = { toggleVoice() }
                ) {
                    AboutScreen()
                }
            }

            AppPage.SETTINGS -> {
                PageWithNavigation(
                    selectedPage = AppPage.SETTINGS,
                    onNavigate = { navigate(it) },
                    onSettingsClick = { openSettings() },
                    onVoiceClick = { toggleVoice() }
                ) {
                    SettingsScreen(
                        selectedPersona = selectedPersona,
                        onPersonaChanged = {
                            updatePersona(it)
                        },
                        onOfflineModelsClick = {
                            navigate(AppPage.OFFLINE_MODELS)
                        }
                    )
                }
            }

            AppPage.OFFLINE_MODELS -> {
                PageWithNavigation(
                    selectedPage = AppPage.SETTINGS,
                    onNavigate = { navigate(it) },
                    onSettingsClick = { openSettings() },
                    onVoiceClick = { toggleVoice() }
                ) {
                    OfflineModelsScreen(
                        onBack = {
                            currentPage = AppPage.SETTINGS
                        }
                    )
                }
            }
        }
    }
}

// COMMON PAGE LAYOUT WITH FIXED HEADER

@Composable
fun PageWithNavigation(
    selectedPage: AppPage,
    onNavigate: (AppPage) -> Unit,
    onSettingsClick: () -> Unit = {},
    onVoiceClick: () -> Unit = {},
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080B14))
    ) {

        // FIXED SHARED HEADER

        AppHeader(
            onNavigate = onNavigate,
            onSettingsClick = onSettingsClick
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(1.dp)
                .background(Color(0xFF263448))
        )

        // ONLY THIS AREA SCROLLS

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            content()
        }

        BottomNavigationBar(
            selectedPage = selectedPage,
            onPageSelected = onNavigate,
            onVoiceClick = onVoiceClick
        )
    }
}
