
package com.ultone.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            UltronLunaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF080B14)
                ) {
                    UltronLunaApp()
                }
            }
        }
    }
}

@Composable
fun UltronLunaApp() {

    val context = androidx.compose.ui.platform.LocalContext.current

    var currentPage by remember {
        mutableStateOf(AppPage.SPLASH)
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

    // SPLASH -> NEXT SCREEN
    // Total splash duration = 2.5 seconds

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

    // SAVE PERSONA

    fun updatePersona(persona: Persona) {
        selectedPersona = persona
        AppPreferences.savePersona(context, persona)
    }

    // NAVIGATION

    fun navigate(page: AppPage) {
        currentPage = page
    }

    // OPEN SETTINGS

    fun openSettings() {
        previousPage = currentPage
        currentPage = AppPage.SETTINGS
    }

    // SETTINGS BACK

    BackHandler(
        enabled = currentPage == AppPage.SETTINGS
    ) {
        currentPage = previousPage
    }

    // SMOOTH SCREEN TRANSITIONS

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
                    }
                )
            }

            // CHAT

            AppPage.CHAT -> {

                PageWithNavigation(
                    selectedPage = AppPage.CHAT,
                    onNavigate = { navigate(it) },
                    onSettingsClick = { openSettings() }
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
                    onSettingsClick = { openSettings() }
                ) {

                    AgentsScreen()
                }
            }

            // HISTORY

            AppPage.HISTORY -> {

                PageWithNavigation(
                    selectedPage = AppPage.HISTORY,
                    onNavigate = { navigate(it) },
                    onSettingsClick = { openSettings() }
                ) {

                    HistoryScreen()
                }
            }

            // ABOUT

            AppPage.ABOUT -> {

                PageWithNavigation(
                    selectedPage = AppPage.ABOUT,
                    onNavigate = { navigate(it) },
                    onSettingsClick = { openSettings() }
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

        // HAMBURGER

        Text(
            text = "☰",
            color = Color.White,
            fontSize = 29.sp,
            modifier = Modifier.align(Alignment.CenterStart)
        )

        // CROWN LOGO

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

        // SETTINGS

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
    content: @Composable () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080B14))
    ) {

        // FIXED HEADER

        AppHeader(
            onSettingsClick = onSettingsClick
        )

        // HEADER DIVIDER

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(1.dp)
                .background(Color(0xFF263448))
        )

        // SCREEN CONTENT

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            content()
        }

        // FIXED BOTTOM NAVIGATION

        BottomNavigationBar(
            selectedPage = selectedPage,
            onPageSelected = onNavigate
        )
    }
}
