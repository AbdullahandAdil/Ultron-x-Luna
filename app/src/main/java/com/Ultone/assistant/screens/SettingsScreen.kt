
package com.ultone.assistant.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.data.AppPreferences
import com.ultone.assistant.data.Persona
import com.ultone.assistant.voice.WhisperNative

private val SettingsGold = Color(0xFFD9AE50)
private val SettingsDark = Color(0xFF080B14)
private val SettingsCard = Color(0xFF111C2D)
private val SettingsBorder = Color(0xFF293B53)
private val SettingsText = Color(0xFFE8EDF5)
private val SettingsMuted = Color(0xFF9BA9BC)
private val SettingsCyan = Color(0xFF24DFFF)
private val SettingsPurple = Color(0xFFBD65FF)

@Composable
fun SettingsScreen(
    selectedPersona: Persona,
    onPersonaChanged: (Persona) -> Unit,
    onOfflineModelsClick: () -> Unit
) {
    val context = LocalContext.current

    var language by remember {
        mutableStateOf(AppPreferences.getLanguage(context))
    }

    var voiceEnabled by remember {
        mutableStateOf(AppPreferences.isVoiceEnabled(context))
    }

    var languageExpanded by remember { mutableStateOf(false) }
    var modeExpanded by remember { mutableStateOf(false) }
    var nicknameExpanded by remember { mutableStateOf(false) }

    var personalityMode by remember(selectedPersona) {
        mutableStateOf(
            AppPreferences.getPersonalityMode(context, selectedPersona)
        )
    }

    var romanticNickname by remember(selectedPersona) {
        mutableStateOf(
            AppPreferences.getRomanticNickname(context, selectedPersona)
        )
    }

    var whisperResult by remember {
        mutableStateOf("Native engine abhi test nahi hua.")
    }

    var whisperTesting by remember {
        mutableStateOf(false)
    }

    val languages = listOf("Auto", "English", "Hindi", "Urdu", "Arabic")

    val personalityModes = if (selectedPersona == Persona.ULTRON) {
        listOf("Best Friend", "Assistant", "Boyfriend")
    } else {
        listOf("Best Friend", "Assistant", "Girlfriend")
    }

    val nicknames = listOf(
        "Jaan",
        "Baby",
        "Babu",
        "Sweetheart",
        "Kuchu-Puchu"
    )

    val romanticMode = if (selectedPersona == Persona.ULTRON) {
        "Boyfriend"
    } else {
        "Girlfriend"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsDark)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp)
    ) {

        Text(
            text = "SETTINGS",
            color = SettingsGold,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = "Customize your AI assistant experience",
            color = SettingsMuted,
            fontSize = 12.sp
        )

        Spacer(modifier = Modifier.height(25.dp))

        // PERSONALITY

        SettingsHeading("PERSONALITY")

        SettingsCard(
            title = "Active Assistant",
            description = "Choose which assistant you want to use"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PersonaButton(
                    name = "ULTRON",
                    selected = selectedPersona == Persona.ULTRON,
                    color = SettingsCyan,
                    modifier = Modifier.weight(1f)
                ) {
                    onPersonaChanged(Persona.ULTRON)
                }

                PersonaButton(
                    name = "LUNA",
                    selected = selectedPersona == Persona.LUNA,
                    color = SettingsPurple,
                    modifier = Modifier.weight(1f)
                ) {
                    onPersonaChanged(Persona.LUNA)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (selectedPersona == Persona.ULTRON)
                    "ULTRON • Male Assistant"
                else
                    "LUNA • Female Assistant",
                color = if (selectedPersona == Persona.ULTRON)
                    SettingsCyan
                else
                    SettingsPurple,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // PERSONALITY MODE

        SettingsCard(
            title = "${selectedPersona.name} Personality Mode",
            description = "Choose how your assistant should behave"
        ) {
            Box {
                OutlinedButton(
                    onClick = { modeExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = SettingsGold
                    )
                ) {
                    Text("$personalityMode     ▼", fontSize = 13.sp)
                }

                DropdownMenu(
                    expanded = modeExpanded,
                    onDismissRequest = { modeExpanded = false },
                    modifier = Modifier.background(SettingsCard)
                ) {
                    personalityModes.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(option, color = SettingsText)
                            },
                            onClick = {
                                personalityMode = option
                                AppPreferences.savePersonalityMode(
                                    context,
                                    selectedPersona,
                                    option
                                )
                                modeExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val modeDescription = when (personalityMode) {
                "Best Friend" ->
                    "Friendly, natural and casual. Uses your Customize Screen name."
                "Assistant" ->
                    "Professional, disciplined and respectful. Always calls you Boss."
                else ->
                    if (selectedPersona == Persona.ULTRON)
                        "Affectionate boyfriend personality. Uses your chosen nickname."
                    else
                        "Affectionate girlfriend personality. Uses your chosen nickname."
            }

            Text(
                text = modeDescription,
                color = SettingsMuted,
                fontSize = 11.sp
            )

            if (personalityMode == romanticMode) {
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Romantic Nickname",
                    color = SettingsText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(7.dp))

                Box {
                    OutlinedButton(
                        onClick = { nicknameExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = SettingsGold
                        )
                    ) {
                        Text("$romanticNickname     ▼", fontSize = 13.sp)
                    }

                    DropdownMenu(
                        expanded = nicknameExpanded,
                        onDismissRequest = { nicknameExpanded = false },
                        modifier = Modifier.background(SettingsCard)
                    ) {
                        nicknames.forEach { nickname ->
                            DropdownMenuItem(
                                text = {
                                    Text(nickname, color = SettingsText)
                                },
                                onClick = {
                                    romanticNickname = nickname
                                    AppPreferences.saveRomanticNickname(
                                        context,
                                        selectedPersona,
                                        nickname
                                    )
                                    nicknameExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = romanticNickname,
                    onValueChange = {
                        romanticNickname = it
                        AppPreferences.saveRomanticNickname(
                            context,
                            selectedPersona,
                            it
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Or type your own nickname") },
                    placeholder = { Text("Enter nickname") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = SettingsText,
                        unfocusedTextColor = SettingsText,
                        focusedBorderColor = SettingsGold,
                        unfocusedBorderColor = SettingsBorder,
                        focusedLabelColor = SettingsGold,
                        unfocusedLabelColor = SettingsMuted,
                        cursorColor = SettingsGold
                    )
                )
            }
        }

        // VOICE

        SettingsHeading("VOICE")

        SettingsCard(
            title = "Voice Assistant",
            description = "Enable or disable voice interaction"
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (voiceEnabled)
                        "Voice Enabled"
                    else
                        "Voice Disabled",
                    color = SettingsText,
                    fontSize = 13.sp
                )

                Switch(
                    checked = voiceEnabled,
                    onCheckedChange = {
                        voiceEnabled = it
                        AppPreferences.saveVoiceEnabled(context, it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SettingsDark,
                        checkedTrackColor = SettingsGold
                    )
                )
            }
        }

        // LANGUAGE

        SettingsHeading("LANGUAGE")

        SettingsCard(
            title = "App Language",
            description = "Select your preferred language"
        ) {
            Box {
                OutlinedButton(
                    onClick = { languageExpanded = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = SettingsGold
                    )
                ) {
                    Text("$language     ▼", fontSize = 13.sp)
                }

                DropdownMenu(
                    expanded = languageExpanded,
                    onDismissRequest = { languageExpanded = false },
                    modifier = Modifier.background(SettingsCard)
                ) {
                    languages.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(option, color = SettingsText)
                            },
                            onClick = {
                                language = option
                                AppPreferences.saveLanguage(context, option)
                                languageExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Multi-language support",
                color = SettingsMuted,
                fontSize = 11.sp
            )
        }

        // APPEARANCE

        SettingsHeading("APPEARANCE")

        SettingsCard(
            title = "Dark Theme",
            description = "Futuristic dark interface with gold accents"
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Currently Active",
                    color = SettingsGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    text = "● ON",
                    color = Color(0xFF54D68B),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // PRIVACY

        SettingsHeading("PRIVACY & PERMISSIONS")

        SettingsCard(
            title = "Your Privacy",
            description = "You stay in control of your assistant"
        ) {
            SettingsInfoRow(
                "●",
                "Permission Control",
                "Phone permissions will require your approval"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingsInfoRow(
                "●",
                "Personal Data",
                "Your personal information should remain protected"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingsInfoRow(
                "●",
                "Sensitive Actions",
                "Important actions will require your confirmation"
            )
        }

        // WHISPER ENGINE TEST

        SettingsHeading("SPEECH RECOGNITION")

        SettingsCard(
            title = "Whisper Native Engine",
            description = "Stage 1: Check whether the Whisper native library works on this phone."
        ) {
            Text(
                text = whisperResult,
                color = when {
                    whisperResult.startsWith("PASS") ->
                        Color(0xFF54D68B)
                    whisperResult.startsWith("FAIL") ->
                        Color(0xFFFF7070)
                    else -> SettingsMuted
                },
                fontSize = 12.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = {
                    whisperTesting = true
                    whisperResult = WhisperNative.testEngine()
                    whisperTesting = false
                },
                enabled = !whisperTesting,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SettingsGold,
                    contentColor = SettingsDark
                )
            ) {
                Text(
                    text = if (whisperTesting)
                        "TESTING..."
                    else
                        "TEST NATIVE ENGINE",
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // OFFLINE AI MODELS

        SettingsHeading("OFFLINE AI MODELS")

        SettingsCard(
            title = "Offline Model Manager",
            description = "Download and manage Whisper, Gemma and Kokoro models on your phone."
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Whisper • Gemma • Kokoro",
                        color = SettingsGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    Text(
                        text = "Manage offline AI model downloads",
                        color = SettingsMuted,
                        fontSize = 11.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = onOfflineModelsClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SettingsGold,
                        contentColor = SettingsDark
                    )
                ) {
                    Text("OPEN")
                }
            }
        }

        // ABOUT

        SettingsHeading("ABOUT")

        SettingsCard(
            title = "ULTRON x LUNA",
            description = "Your personal AI assistant"
        ) {
            SettingsInfoRow("V", "Version", "1.0.0")

            Spacer(modifier = Modifier.height(10.dp))

            SettingsInfoRow("A", "Platform", "Android")

            Spacer(modifier = Modifier.height(10.dp))

            SettingsInfoRow(
                "©",
                "Developed for",
                "ULTRON x LUNA Project"
            )
        }

        Spacer(modifier = Modifier.height(25.dp))

        Text(
            text = "TOGETHER, ALWAYS...",
            color = SettingsGold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        Spacer(modifier = Modifier.height(15.dp))
    }
}

// SECTION HEADING

@Composable
private fun SettingsHeading(title: String) {
    Text(
        text = title,
        color = SettingsGold,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.8.sp,
        modifier = Modifier.padding(top = 19.dp, bottom = 10.dp)
    )
}

// SETTINGS CARD

@Composable
private fun SettingsCard(
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 11.dp)
            .border(
                width = 1.dp,
                color = SettingsBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .background(
                color = SettingsCard,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(15.dp)
    ) {
        Text(
            text = title,
            color = SettingsText,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = description,
            color = SettingsMuted,
            fontSize = 11.sp
        )

        Spacer(modifier = Modifier.height(13.dp))

        content()
    }
}

// PERSONA BUTTON

@Composable
private fun PersonaButton(
    name: String,
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected)
                color.copy(alpha = 0.15f)
            else
                Color.Transparent,
            contentColor = color
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) color else SettingsBorder
        )
    ) {
        Text(
            text = if (selected) "✓ $name" else name,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

// INFORMATION ROW

@Composable
private fun SettingsInfoRow(
    symbol: String,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .background(
                    SettingsGold.copy(alpha = 0.12f),
                    RoundedCornerShape(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                color = SettingsGold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = SettingsText,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = description,
                color = SettingsMuted,
                fontSize = 10.sp
            )
        }
    }
}
