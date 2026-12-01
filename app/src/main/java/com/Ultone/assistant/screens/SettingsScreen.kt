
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
import com.ultone.assistant.data.DeviceCompatibilityChecker
import com.ultone.assistant.data.LocalAiReadiness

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
    onPersonaChanged: (Persona) -> Unit
) {
    val context = LocalContext.current

    val deviceInfo = remember(context) {
        DeviceCompatibilityChecker.check(context)
    }

    var language by remember {
        mutableStateOf(AppPreferences.getLanguage(context))
    }

    var voiceEnabled by remember {
        mutableStateOf(AppPreferences.isVoiceEnabled(context))
    }

    var voicePersonality by remember {
        mutableStateOf(AppPreferences.getVoicePersonality(context))
    }

    var languageExpanded by remember {
        mutableStateOf(false)
    }

    val languages = listOf(
        "Auto",
        "English",
        "Hindi",
        "Urdu",
        "Arabic"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsDark)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 20.dp)
    ) {

        // HEADER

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
            description = "Choose which commander controls your assistant"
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
                    "ULTRON • Professional Mode"
                else
                    "LUNA • Friendly Mode",
                color = if (selectedPersona == Persona.ULTRON)
                    SettingsCyan else SettingsPurple,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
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

        SettingsCard(
            title = "Voice Personality",
            description = "Choose the preferred voice style"
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Automatic", "Deep", "Soft").forEach { option ->
                    FilterChip(
                        selected = voicePersonality == option,
                        onClick = {
                            voicePersonality = option
                            AppPreferences.saveVoicePersonality(
                                context,
                                option
                            )
                        },
                        label = {
                            Text(
                                text = option,
                                fontSize = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SettingsGold,
                            selectedLabelColor = SettingsDark,
                            labelColor = SettingsText
                        )
                    )
                }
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
                    Text(
                        text = "$language     ▼",
                        fontSize = 13.sp
                    )
                }

                DropdownMenu(
                    expanded = languageExpanded,
                    onDismissRequest = {
                        languageExpanded = false
                    },
                    modifier = Modifier.background(SettingsCard)
                ) {
                    languages.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option,
                                    color = SettingsText
                                )
                            },
                            onClick = {
                                language = option

                                AppPreferences.saveLanguage(
                                    context,
                                    option
                                )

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

        // LOCAL AI COMPATIBILITY

        SettingsHeading("LOCAL AI COMPATIBILITY")

        SettingsCard(
            title = "Device Analysis",
            description = "Check whether your phone can support Local AI"
        ) {
            SettingsInfoRow(
                "R",
                "Total RAM",
                "${deviceInfo.totalRamMb / 1024} GB"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingsInfoRow(
                "M",
                "Available RAM",
                "${deviceInfo.availableRamMb} MB"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingsInfoRow(
                "S",
                "Free Storage",
                "${"%.1f".format(deviceInfo.freeStorageGb)} GB"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingsInfoRow(
                "A",
                "Android Version",
                "${deviceInfo.androidVersion}"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingsInfoRow(
                "64",
                "Processor",
                if (deviceInfo.is64Bit)
                    "64-bit supported"
                else
                    "64-bit not supported"
            )

            Spacer(modifier = Modifier.height(16.dp))

            val statusColor = when (deviceInfo.readiness) {
                LocalAiReadiness.READY ->
                    Color(0xFF54D68B)

                LocalAiReadiness.LIMITED ->
                    SettingsGold

                LocalAiReadiness.NOT_RECOMMENDED ->
                    Color(0xFFFF6B6B)
            }

            Text(
                text = when (deviceInfo.readiness) {
                    LocalAiReadiness.READY ->
                        "LOCAL AI: POTENTIALLY READY"

                    LocalAiReadiness.LIMITED ->
                        "LOCAL AI: LIMITED SUPPORT"

                    LocalAiReadiness.NOT_RECOMMENDED ->
                        "CLOUD AI RECOMMENDED"
                },
                color = statusColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = deviceInfo.recommendation,
                color = SettingsMuted,
                fontSize = 11.sp
            )
        }

        // API CONFIGURATION

        SettingsHeading("API CONFIGURATION")

        AIProviderSettings()

        // ABOUT

        SettingsHeading("ABOUT")

        SettingsCard(
            title = "ULTRON x LUNA",
            description = "Your personal AI assistant"
        ) {
            SettingsInfoRow(
                "V",
                "Version",
                "1.0.0"
            )

            Spacer(modifier = Modifier.height(10.dp))

            SettingsInfoRow(
                "A",
                "Platform",
                "Android"
            )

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
        modifier = Modifier.padding(
            top = 19.dp,
            bottom = 10.dp
        )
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

        Column(
            modifier = Modifier.weight(1f)
        ) {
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
