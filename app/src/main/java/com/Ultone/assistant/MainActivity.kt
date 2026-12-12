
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    SETTINGS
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

    val context = androidx.compose.ui.platform.LocalContext.current

    var currentPage by remember {
        mutableStateOf(
            if (
                startOnAssistant &&
                AppPreferences.isSetupComplete(context)
            ) {
                AppPage.CHAT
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

    // Handle Assistant launch while app is already open.
    LaunchedEffect(startOnAssistant) {
        if (
            startOnAssistant &&
            AppPreferences.isSetupComplete(context)
        ) {
            currentPage = AppPage.CHAT
        }
    }

    // NAVIGATION

    fun navigate(page: AppPage) {
        currentPage = page
    }

    // SETTINGS

    fun openSettings() {
        previousPage = currentPage
        currentPage = AppPage.SETTINGS
    }

    // PERSONA UPDATE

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

    // VOICE ASSISTANT CONTROLLER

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

    // DESTROY OLD CONTROLLER WHEN REPLACED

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

    // START / STOP VOICE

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

    // SPLASH -> NEXT SCREEN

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

    // SETTINGS BACK

    BackHandler(
        enabled = currentPage == AppPage.SETTINGS
    ) {
        currentPage = previousPage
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

            // SPLASH

            AppPage.SPLASH -> {
                SplashScreen()
            }

            // GEMINI API SETUP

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

            // PERMISSIONS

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

            // CUSTOMIZE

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

            // HOME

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

            // CHAT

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

            // AGENTS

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

            // HISTORY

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

            // ABOUT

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

            // SETTINGS

            AppPage.SETTINGS -> {

                SettingsScreen(
                    selectedPersona = selectedPersona,
                    onPersonaChanged = {
                        updatePersona(it)
                    }
                )
            }
        }
    }
}

// COMMON APP HEADER

@Composable
fun AppHeader(
    onSettingsClick: () -> Unit
) {

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .background(Color(0xFF080B14))
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {

        Text(
            text = "☰",
            color = Color.White,
            fontSize = 29.sp,
            modifier = Modifier.align(Alignment.CenterStart)
        )

        Image(
            painter = painterResource(
                id = R.drawable.app_logo
            ),
            contentDescription = "Ultron x Luna Logo",
            modifier = Modifier
                .align(Alignment.Center)
                .size(45.dp),
            contentScale = ContentScale.Fit
        )

        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {

            Text(
                text = "⚙",
                color = Color.White,
                fontSize = 27.sp
            )
        }
    }
}

// COMMON PAGE LAYOUT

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

        AppHeader(
            onSettingsClick = onSettingsClick
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(1.dp)
                .background(Color(0xFF263448))
        )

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
