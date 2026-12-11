
package com.ultone.assistant.screens

import android.content.Intent
import android.net.Uri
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

private const val ULTRON_VOICE = "Algenib"
private const val LUNA_VOICE = "Achernar"

@Composable
fun GeminiApiSetupScreen(
    onContinue: (String) -> Unit
) {
    val context = LocalContext.current
    val gold = Color(0xFFD9AE50)

    var apiKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    var guidePersona by remember {
        mutableStateOf(
            AppPreferences.getSetupGuidePersona(context)
        )
    }

    // Dono fixed voices automatically save hongi.
    LaunchedEffect(Unit) {
        AppPreferences.saveUltronVoice(
            context,
            ULTRON_VOICE
        )

        AppPreferences.saveLunaVoice(
            context,
            LUNA_VOICE
        )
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
            Text(
                "♛",
                color = gold,
                fontSize = 38.sp
            )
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
            "Gemini API connect karo. ULTRON aur LUNA ki fixed voices automatically configure hongi.",
            color = AppColors.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 21.sp
        )

        Spacer(Modifier.height(28.dp))

        // API KEY

        SectionHeading(
            title = "1. GEMINI API KEY",
            gold = gold
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = apiKey,
            onValueChange = {
                apiKey = it
                errorMessage = ""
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
                TextButton(
                    onClick = {
                        showKey = !showKey
                    }
                ) {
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
            Column(
                Modifier.padding(15.dp)
            ) {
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
                            errorMessage =
                                "Link open nahi ho saka."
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

        // FIXED VOICES

        SectionHeading(
            title = "2. ASSISTANT VOICES",
            gold = gold
        )

        Spacer(Modifier.height(8.dp))

        Text(
            "Dono assistants ki voices fixed hain. Inhein manually select karne ki zaroorat nahi.",
            color = AppColors.TextSecondary,
            fontSize = 12.sp,
            lineHeight = 19.sp
        )

        Spacer(Modifier.height(16.dp))

        FixedVoiceCard(
            title = "ULTRON",
            voiceName = ULTRON_VOICE,
            description = "Gravelly Male · Deep & Professional",
            symbol = "♂",
            gold = gold
        )

        Spacer(Modifier.height(12.dp))

        FixedVoiceCard(
            title = "LUNA",
            voiceName = LUNA_VOICE,
            description = "Soft Female · Gentle & Natural",
            symbol = "♀",
            gold = gold
        )

        Spacer(Modifier.height(30.dp))

        // SETUP GUIDE

        SectionHeading(
            title = "3. SETUP GUIDE VOICE",
            gold = gold
        )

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

        Button(
            onClick = {
                val key = apiKey.trim()

                if (key.isEmpty()) {
                    errorMessage =
                        "Gemini API key enter karo."
                } else {
                    AppPreferences.saveUltronVoice(
                        context,
                        ULTRON_VOICE
                    )

                    AppPreferences.saveLunaVoice(
                        context,
                        LUNA_VOICE
                    )

                    AppPreferences.saveSetupGuidePersona(
                        context,
                        guidePersona
                    )

                    onContinue(key)
                }
            },
            enabled = apiKey.trim().isNotEmpty(),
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
private fun FixedVoiceCard(
    title: String,
    voiceName: String,
    description: String,
    symbol: String,
    gold: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF292719),
        shape = RoundedCornerShape(15.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.2.dp,
            gold
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(45.dp)
                    .background(
                        Color(0xFF172235),
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    symbol,
                    color = gold,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 13.dp)
            ) {
                Text(
                    title,
                    color = gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    voiceName,
                    color = AppColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    description,
                    color = AppColors.TextSecondary,
                    fontSize = 11.sp
                )
            }

            Text(
                "FIXED ✓",
                color = gold,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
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
        modifier = modifier.clickable {
            onClick()
        },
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
                color = if (selected) {
                    gold
                } else {
                    AppColors.TextPrimary
                },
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
