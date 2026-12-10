
package com.ultone.assistant.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.theme.AppColors

@Composable
fun GeminiApiSetupScreen(
    onContinue: (String) -> Unit
) {
    var apiKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val gold = Color(0xFFD9AE50)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = 45.dp, bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Logo
            Box(
                modifier = Modifier
                    .size(70.dp)
                    .background(
                        Color(0xFF1D2432),
                        RoundedCornerShape(22.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "♛",
                    color = gold,
                    fontSize = 38.sp
                )
            }

            Spacer(Modifier.height(28.dp))

            Text(
                text = "AI CONNECTION SETUP",
                color = gold,
                fontSize = 11.sp,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Connect Your Gemini AI",
                color = AppColors.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Enter your Gemini API key to activate the intelligence behind ULTRON and LUNA.",
                color = AppColors.TextSecondary,
                fontSize = 14.sp,
                lineHeight = 22.sp
            )

            Spacer(Modifier.height(35.dp))

            // API key heading
            Text(
                text = "GEMINI API KEY",
                color = gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                modifier = Modifier.fillMaxWidth()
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
                shape = RoundedCornerShape(15.dp),
                visualTransformation = if (showKey) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    TextButton(
                        onClick = { showKey = !showKey }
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

            if (errorMessage.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))

                Text(
                    text = errorMessage,
                    color = Color(0xFFFF6B6B),
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(16.dp))

            // Security information
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(15.dp),
                color = Color(0xFF172235)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "🔒  Your key, your control",
                        color = gold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "Your API key will be stored using encrypted Android storage. It will not be displayed in normal Settings.",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 19.sp
                    )
                }
            }

            Spacer(Modifier.height(25.dp))

            // Get API key information
            Text(
                text = "Don't have an API key?",
                color = AppColors.TextSecondary,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(5.dp))

            Text(
                text = "Create one through Google AI Studio.",
                color = gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(Modifier.height(30.dp))

            // Continue button
            Button(
                onClick = {
                    val key = apiKey.trim()

                    if (key.isEmpty()) {
                        errorMessage = "Please enter your Gemini API key."
                    } else {
                        onContinue(key)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(55.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = gold
                )
            ) {
                Text(
                    text = "CONTINUE  →",
                    color = Color(0xFF10131B),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = "ULTRON × LUNA",
                color = AppColors.TextMuted,
                fontSize = 10.sp,
                letterSpacing = 2.sp
            )
        }
    }
}
