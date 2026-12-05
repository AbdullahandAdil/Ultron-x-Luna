
package com.ultone.assistant.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.data.AIProvider
import com.ultone.assistant.data.AIProviderPreferences
import com.ultone.assistant.data.SecureApiKeyStorage

private val ProviderGold = Color(0xFFD9AE50)
private val ProviderDark = Color(0xFF080B14)
private val ProviderText = Color(0xFFE8EDF5)
private val ProviderMuted = Color(0xFF9BA9BC)

@Composable
fun AIProviderSettings() {

    val context = LocalContext.current

    var geminiKey by remember {
        mutableStateOf("")
    }

    var geminiSaved by remember {
        mutableStateOf(
            AIProviderPreferences.hasApiKey(
                context,
                AIProvider.GEMINI
            )
        )
    }

    var statusMessage by remember {
        mutableStateOf("")
    }

    var statusIsError by remember {
        mutableStateOf(false)
    }

    // KEEP GEMINI AS THE ONLY CLOUD PROVIDER

    LaunchedEffect(Unit) {
        AIProviderPreferences.saveProvider(
            context,
            AIProvider.GEMINI
        )
    }

    fun showStatus(
        message: String,
        isError: Boolean = false
    ) {
        statusMessage = message
        statusIsError = isError
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                ProviderDark,
                RoundedCornerShape(16.dp)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Text(
            text = "AI PROVIDER",
            color = ProviderGold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Ultron x Luna uses Google Gemini for cloud AI and Gemma for offline AI.",
            color = ProviderMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )

        HorizontalDivider(
            color = Color(0xFF293B53)
        )

        // GEMINI API KEY

        Text(
            text = "GOOGLE GEMINI API KEY",
            color = ProviderText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = geminiKey,
            onValueChange = {
                geminiKey = it
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("Enter Gemini API Key")
            },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ProviderGold,
                unfocusedBorderColor = Color(0xFF293B53),
                focusedTextColor = ProviderText,
                unfocusedTextColor = ProviderText,
                cursorColor = ProviderGold
            )
        )

        Text(
            text = if (geminiSaved)
                "● Gemini key saved"
            else
                "○ Gemini key not saved",
            color = if (geminiSaved)
                Color(0xFF54D68B)
            else
                ProviderMuted,
            fontSize = 11.sp
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Button(
                onClick = {
                    try {
                        SecureApiKeyStorage.saveGeminiApiKey(
                            context,
                            geminiKey
                        )

                        geminiSaved = true
                        geminiKey = ""

                        showStatus(
                            "Gemini API Key saved securely"
                        )

                    } catch (error: Exception) {

                        showStatus(
                            error.message
                                ?: "Could not save Gemini key",
                            true
                        )
                    }
                },
                enabled = geminiKey.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ProviderGold,
                    contentColor = ProviderDark
                )
            ) {
                Text("Save Key")
            }

            OutlinedButton(
                onClick = {
                    SecureApiKeyStorage.deleteGeminiApiKey(
                        context
                    )

                    geminiSaved = false
                    geminiKey = ""

                    showStatus(
                        "Gemini API Key deleted"
                    )
                },
                enabled = geminiSaved
            ) {
                Text("Delete")
            }
        }

        HorizontalDivider(
            color = Color(0xFF293B53)
        )

        // LOCAL GEMMA

        Text(
            text = "LOCAL GEMMA AI",
            color = ProviderGold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Gemma runs directly on your phone. No API key or internet connection is required for local text conversations.",
            color = ProviderMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )

        // STATUS

        if (statusMessage.isNotBlank()) {
            Text(
                text = statusMessage,
                color = if (statusIsError)
                    Color(0xFFFF7070)
                else
                    Color(0xFF54D68B),
                fontSize = 12.sp
            )
        }

        Text(
            text = "Gemini free-tier usage has limits. Never share your API key.",
            color = ProviderMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
    }
}
