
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
private val ProviderCard = Color(0xFF111C2D)
private val ProviderText = Color(0xFFE8EDF5)
private val ProviderMuted = Color(0xFF9BA9BC)

@Composable
fun AIProviderSettings() {

    val context = LocalContext.current

    var selectedProvider by remember {
        mutableStateOf(
            AIProviderPreferences.getProvider(context)
        )
    }

    var geminiKey by remember {
        mutableStateOf("")
    }

    var openAIKey by remember {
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

    var openAISaved by remember {
        mutableStateOf(
            AIProviderPreferences.hasApiKey(
                context,
                AIProvider.OPENAI
            )
        )
    }

    var statusMessage by remember {
        mutableStateOf("")
    }

    var statusIsError by remember {
        mutableStateOf(false)
    }

    fun showStatus(message: String, isError: Boolean = false) {
        statusMessage = message
        statusIsError = isError
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                ProviderDark,
                RoundedCornerShape(16.dp)
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Text(
            text = "ACTIVE AI PROVIDER",
            color = ProviderGold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Choose which AI model will answer your messages.",
            color = ProviderMuted,
            fontSize = 11.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            FilterChip(
                selected = selectedProvider == AIProvider.GEMINI,
                onClick = {
                    selectedProvider = AIProvider.GEMINI
                    AIProviderPreferences.saveProvider(
                        context,
                        AIProvider.GEMINI
                    )
                    showStatus("Gemini selected")
                },
                label = {
                    Text("Google Gemini")
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ProviderGold,
                    selectedLabelColor = ProviderDark,
                    labelColor = ProviderText
                )
            )

            FilterChip(
                selected = selectedProvider == AIProvider.OPENAI,
                onClick = {
                    selectedProvider = AIProvider.OPENAI
                    AIProviderPreferences.saveProvider(
                        context,
                        AIProvider.OPENAI
                    )
                    showStatus("OpenAI selected")
                },
                label = {
                    Text("OpenAI")
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = ProviderGold,
                    selectedLabelColor = ProviderDark,
                    labelColor = ProviderText
                )
            )
        }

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

                        showStatus("Gemini API Key saved securely")
                    } catch (error: Exception) {
                        showStatus(
                            error.message ?: "Could not save Gemini key",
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
                    SecureApiKeyStorage.deleteGeminiApiKey(context)
                    geminiSaved = false
                    geminiKey = ""

                    showStatus("Gemini API Key deleted")
                },
                enabled = geminiSaved
            ) {
                Text("Delete")
            }
        }

        HorizontalDivider(
            color = Color(0xFF293B53)
        )

        // OPENAI API KEY

        Text(
            text = "OPENAI API KEY",
            color = ProviderText,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = openAIKey,
            onValueChange = {
                openAIKey = it
            },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("Enter OpenAI API Key")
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
            text = if (openAISaved)
                "● OpenAI key saved"
            else
                "○ OpenAI key not saved",
            color = if (openAISaved)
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
                        SecureApiKeyStorage.saveOpenAIApiKey(
                            context,
                            openAIKey
                        )

                        openAISaved = true
                        openAIKey = ""

                        showStatus("OpenAI API Key saved securely")
                    } catch (error: Exception) {
                        showStatus(
                            error.message ?: "Could not save OpenAI key",
                            true
                        )
                    }
                },
                enabled = openAIKey.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ProviderGold,
                    contentColor = ProviderDark
                )
            ) {
                Text("Save Key")
            }

            OutlinedButton(
                onClick = {
                    SecureApiKeyStorage.deleteOpenAIApiKey(context)
                    openAISaved = false
                    openAIKey = ""

                    showStatus("OpenAI API Key deleted")
                },
                enabled = openAISaved
            ) {
                Text("Delete")
            }
        }

        HorizontalDivider(
            color = Color(0xFF293B53)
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
            text = "API usage may incur charges depending on your provider and account. Never share your API keys.",
            color = ProviderMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
    }
}
