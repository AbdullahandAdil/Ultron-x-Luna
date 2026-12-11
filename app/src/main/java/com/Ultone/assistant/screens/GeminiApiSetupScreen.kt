
package com.ultone.assistant.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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

    // Fixed voices automatically save hongi.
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
            "Apni Gemini API key connect karo aur ULTRON x LUNA ka setup complete karo.",
            color = AppColors.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 21.sp
        )

        Spacer(Modifier.height(28.dp))

        // API KEY SECTION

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

        // API KEY GUIDE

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

        Spacer(Modifier.height(28.dp))

        // FIXED VOICE INFORMATION

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF172235),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    "ASSISTANT VOICES",
                    color = gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    "ULTRON  •  Algenib",
                    color = AppColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    "Deep & Professional Male Voice",
                    color = AppColors.TextSecondary,
                    fontSize = 11.sp
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    "LUNA  •  Achernar",
                    color = AppColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    "Soft & Natural Female Voice",
                    color = AppColors.TextSecondary,
                    fontSize = 11.sp
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    "Dono assistants apni fixed voice automatically use karenge.",
                    color = gold,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        // ERROR MESSAGE

        if (errorMessage.isNotBlank()) {
            Text(
                errorMessage,
                color = Color(0xFFFF7777),
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))
        }

        // CONTINUE BUTTON

        Button(
            onClick = {
                val key = apiKey.trim()

                if (key.isEmpty()) {
                    errorMessage = "Gemini API key enter karo."
                } else {
                    AppPreferences.saveUltronVoice(
                        context,
                        ULTRON_VOICE
                    )

                    AppPreferences.saveLunaVoice(
                        context,
                        LUNA_VOICE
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
