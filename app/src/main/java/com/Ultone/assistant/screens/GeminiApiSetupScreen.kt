
package com.ultone.assistant.screens

import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.data.AppPreferences
import com.ultone.assistant.data.Persona
import com.ultone.assistant.theme.AppColors
import com.ultone.assistant.voice.StreamingSpeech

private data class VoiceOption(
    val name: String,
    val style: String
)

@Composable
fun GeminiApiSetupScreen(
    onContinue: (String) -> Unit
) {
    val context = LocalContext.current
    val gold = Color(0xFFD9AE50)
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var apiKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val ultronVoices = remember {
        listOf(
            VoiceOption("Achird", "Friendly"),
            VoiceOption("Algenib", "Gravelly"),
            VoiceOption("Algieba", "Smooth"),
            VoiceOption("Alnilam", "Firm"),
            VoiceOption("Charon", "Informative")
        )
    }

    val lunaVoices = remember {
        listOf(
            VoiceOption("Achernar", "Soft"),
            VoiceOption("Aoede", "Breezy"),
            VoiceOption("Autonoe", "Bright"),
            VoiceOption("Callirrhoe", "Easy-going"),
            VoiceOption("Despina", "Smooth")
        )
    }

    var selectedUltronVoice by remember {
        mutableStateOf(AppPreferences.getUltronVoice(context))
    }

    var selectedLunaVoice by remember {
        mutableStateOf(AppPreferences.getLunaVoice(context))
    }

    var ultronSelected by remember {
        mutableStateOf(AppPreferences.isUltronVoiceSelected(context))
    }

    var lunaSelected by remember {
        mutableStateOf(AppPreferences.isLunaVoiceSelected(context))
    }

    var guidePersona by remember {
        mutableStateOf(AppPreferences.getSetupGuidePersona(context))
    }

    var playingVoice by remember { mutableStateOf("") }
    var previewError by remember { mutableStateOf("") }

    val speech = remember(context) {
        StreamingSpeech(context, Persona.ULTRON)
    }

    DisposableEffect(speech) {
        onDispose {
            speech.release()
        }
    }

    fun playSample(voice: VoiceOption, persona: Persona) {
        if (apiKey.isBlank()) {
            errorMessage = "Pehle Gemini API key enter karo."
            return
        }

        errorMessage = ""
        previewError = ""
        playingVoice = voice.name

        val sample = if (persona == Persona.ULTRON) {
            "Hello. I am Ultron, your personal AI assistant. I am ready to help you."
        } else {
            "Hello. I am Luna, your personal AI assistant. It is wonderful to meet you."
        }

        speech.previewVoice(
            apiKey = apiKey.trim(),
            voiceName = voice.name,
            sampleText = sample,
            samplePersona = persona
        ) { success, message ->
            mainHandler.post {
                if (playingVoice == voice.name) {
                    playingVoice = ""
                    if (!success) {
                        previewError = message ?: "Voice preview failed."
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 35.dp, bottom = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // LOGO

        Box(
            modifier = Modifier
                .size(68.dp)
                .background(
                    Color(0xFF1D2432),
                    RoundedCornerShape(20.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text("♛", color = gold, fontSize = 38.sp)
        }

        Spacer(Modifier.height(22.dp))

        Text(
            "AI CONNECTION SETUP",
            color = gold,
            fontSize = 11.sp,
            letterSpacing = 3.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "Connect Your Gemini AI",
            color = AppColors.TextPrimary,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "Gemini API connect karo aur ULTRON aur LUNA ki apni pasand ki voice select karo.",
            color = AppColors.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 21.sp
        )

        Spacer(Modifier.height(28.dp))

        // API KEY SECTION

        SectionHeading("1. GEMINI API KEY", gold)

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = apiKey,
            onValueChange = {
                apiKey = it
                errorMessage = ""
                previewError = ""
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("Enter your Gemini API key")
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            visualTransformation = if (showKey) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                TextButton(onClick = {
                    showKey = !showKey
                }) {
                    Text(
                        if (showKey) "Hide" else "Show",
                        color = gold
                    )
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = gold,
                unfocusedBorderColor = AppColors.Border,
                focusedTextColor = AppColors.TextPrimary,
                unfocusedTextColor = AppColors.TextPrimary,
                cursorColor = gold
            )
        )

        Spacer(Modifier.height(12.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF172235),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(Modifier.padding(15.dp)) {
                Text(
                    "API KEY KAISE MILEGI?",
                    color = gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    "1. Google AI Studio open karo.\n" +
                    "2. Apne Google account se sign in karo.\n" +
                    "3. Get API key par tap karo.\n" +
                    "4. Create API key select karo.\n" +
                    "5. Key copy karke yahan paste karo.",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 21.sp
                )

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = {
                        try {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(
                                    "https://aistudio.google.com/app/apikey"
                                )
                            )
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            errorMessage = "Link open nahi ho saka."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = gold
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        "OPEN GOOGLE AI STUDIO ↗",
                        color = Color(0xFF10131B),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            "🔒 API key encrypted Android storage mein save hogi.",
            color = AppColors.TextSecondary,
            fontSize = 11.sp
        )

        Spacer(Modifier.height(30.dp))

        // ULTRON VOICES

        SectionHeading("2. ULTRON — MALE VOICES", gold)

        Spacer(Modifier.height(6.dp))

        Text(
            "Apni pasand ki ULTRON voice select karo aur sample suno.",
            color = AppColors.TextSecondary,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(12.dp))

        ultronVoices.forEach { voice ->
            VoiceOptionCard(
                voice = voice,
                selected = selectedUltronVoice == voice.name,
                playing = playingVoice == voice.name,
                gold = gold,
                onSelect = {
                    selectedUltronVoice = voice.name
                    ultronSelected = true
                    AppPreferences.saveUltronVoice(
                        context,
                        voice.name
                    )
                },
                onPlay = {
                    if (playingVoice == voice.name) {
                        speech.stop()
                        playingVoice = ""
                    } else {
                        playSample(voice, Persona.ULTRON)
                    }
                }
            )
        }

        Spacer(Modifier.height(24.dp))

        // LUNA VOICES

        SectionHeading("3. LUNA — FEMALE VOICES", gold)

        Spacer(Modifier.height(6.dp))

        Text(
            "LUNA ke liye apni pasand ki natural voice select karo.",
            color = AppColors.TextSecondary,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(12.dp))

        lunaVoices.forEach { voice ->
            VoiceOptionCard(
                voice = voice,
                selected = selectedLunaVoice == voice.name,
                playing = playingVoice == voice.name,
                gold = gold,
                onSelect = {
                    selectedLunaVoice = voice.name
                    lunaSelected = true
                    AppPreferences.saveLunaVoice(
                        context,
                        voice.name
                    )
                },
                onPlay = {
                    if (playingVoice == voice.name) {
                        speech.stop()
                        playingVoice = ""
                    } else {
                        playSample(voice, Persona.LUNA)
                    }
                }
            )
        }

        if (previewError.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                previewError,
                color = Color(0xFFFF7777),
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(28.dp))

        // SETUP GUIDE VOICE

        SectionHeading("4. SETUP GUIDE VOICE", gold)

        Spacer(Modifier.height(8.dp))

        Text(
            "Permissions aur Customize screen par kaun instructions bolega?",
            color = AppColors.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 19.sp
        )

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GuideChoice(
                title = "ULTRON",
                subtitle = "Male voice",
                selected = guidePersona == Persona.ULTRON,
                gold = gold,
                modifier = Modifier.weight(1f),
                onClick = {
                    guidePersona = Persona.ULTRON
                    AppPreferences.saveSetupGuidePersona(
                        context,
                        Persona.ULTRON
                    )
                }
            )

            GuideChoice(
                title = "LUNA",
                subtitle = "Female voice",
                selected = guidePersona == Persona.LUNA,
                gold = gold,
                modifier = Modifier.weight(1f),
                onClick = {
                    guidePersona = Persona.LUNA
                    AppPreferences.saveSetupGuidePersona(
                        context,
                        Persona.LUNA
                    )
                }
            )
        }

        Spacer(Modifier.height(24.dp))

        // ERROR

        if (errorMessage.isNotBlank()) {
            Text(
                errorMessage,
                color = Color(0xFFFF7777),
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
        }

        // CONTINUE

        val canContinue =
            apiKey.trim().isNotEmpty() &&
            ultronSelected &&
            lunaSelected

        Button(
            onClick = {
                val key = apiKey.trim()

                if (key.isEmpty()) {
                    errorMessage = "Gemini API key enter karo."
                } else if (!ultronSelected || !lunaSelected) {
                    errorMessage = "Dono assistants ki voice select karo."
                } else {
                    AppPreferences.saveUltronVoice(
                        context,
                        selectedUltronVoice
                    )
                    AppPreferences.saveLunaVoice(
                        context,
                        selectedLunaVoice
                    )
                    AppPreferences.saveSetupGuidePersona(
                        context,
                        guidePersona
                    )
                    onContinue(key)
                }
            },
            enabled = canContinue && playingVoice.isEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(55.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = gold,
                disabledContainerColor = Color(0xFF454545)
            )
        ) {
            Text(
                "CONTINUE  →",
                color = Color(0xFF10131B),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "ULTRON × LUNA",
            color = AppColors.TextMuted,
            fontSize = 10.sp,
            letterSpacing = 2.sp
        )
    }
}

@Composable
private fun SectionHeading(
    title: String,
    gold: Color
) {
    Text(
        title,
        color = gold,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun VoiceOptionCard(
    voice: VoiceOption,
    selected: Boolean,
    playing: Boolean,
    gold: Color,
    onSelect: () -> Unit,
    onPlay: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable { onSelect() },
        color = if (selected) {
            Color(0xFF292719)
        } else {
            Color(0xFF172235)
        },
        shape = RoundedCornerShape(13.dp),
        border = androidx.compose.foundation.BorderStroke(
            width = if (selected) 1.5.dp else 0.7.dp,
            color = if (selected) gold else AppColors.Border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 13.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onSelect,
                colors = RadioButtonDefaults.colors(
                    selectedColor = gold,
                    unselectedColor = AppColors.TextSecondary
                )
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 5.dp)
            ) {
                Text(
                    voice.name,
                    color = AppColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    voice.style,
                    color = AppColors.TextSecondary,
                    fontSize = 11.sp
                )
            }

            TextButton(onClick = onPlay) {
                Text(
                    if (playing) "STOP" else "▶ SAMPLE",
                    color = gold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun GuideChoice(
    title: String,
    subtitle: String,
    selected: Boolean,
    gold: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        color = if (selected) {
            Color(0xFF292719)
        } else {
            Color(0xFF172235)
        },
        shape = RoundedCornerShape(13.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) gold else AppColors.Border
        )
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                title,
                color = if (selected) gold else AppColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )

            Spacer(Modifier.height(4.dp))

            Text(
                subtitle,
                color = AppColors.TextSecondary,
                fontSize = 11.sp
            )

            if (selected) {
                Text(
                    "SELECTED ✓",
                    color = gold,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
