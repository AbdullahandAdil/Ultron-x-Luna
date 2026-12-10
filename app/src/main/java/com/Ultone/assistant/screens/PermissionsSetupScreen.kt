
package com.ultone.assistant.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import com.ultone.assistant.theme.AppColors

@Composable
fun PermissionsSetupScreen(
    onContinue: () -> Unit
) {
    val context = LocalContext.current

    var microphoneGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val microphoneLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            microphoneGranted = granted
        }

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
                .padding(top = 35.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            // Top branding
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .background(
                        Color(0xFF1D2432),
                        CircleShape
                    )
                    .border(
                        1.dp,
                        gold.copy(alpha = 0.55f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "♛",
                    color = gold,
                    fontSize = 34.sp
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "LET'S GET STARTED",
                color = gold,
                fontSize = 12.sp,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Permissions Setup",
                color = AppColors.TextPrimary,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Ultron x Luna ko properly kaam karne ke liye kuch permissions ki zaroorat hogi.",
                color = AppColors.TextSecondary,
                fontSize = 14.sp,
                lineHeight = 22.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(30.dp))

            // Microphone permission
            PermissionCard(
                symbol = "🎙",
                title = "Microphone",
                description = "Voice commands, live conversation aur voice interaction ke liye.",
                status = if (microphoneGranted) {
                    "Permission granted"
                } else {
                    "Permission required for voice"
                },
                statusColor = if (microphoneGranted) {
                    AppColors.Success
                } else {
                    gold
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            if (!microphoneGranted) {
                Button(
                    onClick = {
                        microphoneLauncher.launch(
                            Manifest.permission.RECORD_AUDIO
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF173B50)
                    )
                ) {
                    Text(
                        text = "Allow Microphone",
                        color = AppColors.UltronPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Other permissions information
            Text(
                text = "OTHER PERMISSIONS",
                color = gold,
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            )

            PermissionInfoCard(
                symbol = "📷",
                title = "Camera & Photos",
                description = "Images capture aur upload karne ke liye. Zaroorat padne par permission/picker khulega."
            )

            Spacer(modifier = Modifier.height(10.dp))

            PermissionInfoCard(
                symbol = "🔔",
                title = "Notifications",
                description = "Reminders aur important assistant notifications ke liye. Feature use karte waqt maangi jayegi."
            )

            Spacer(modifier = Modifier.height(10.dp))

            PermissionInfoCard(
                symbol = "📍",
                title = "Location",
                description = "Weather aur location-based tasks ke liye. Sirf zaroorat padne par maangi jayegi."
            )

            Spacer(modifier = Modifier.height(10.dp))

            PermissionInfoCard(
                symbol = "⚡",
                title = "Background Activity",
                description = "Optional wake-word feature ke liye future mein alag setup aur approval hoga."
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Privacy note
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF172235)
            ) {
                Row(
                    modifier = Modifier.padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🔒",
                        fontSize = 22.sp
                    )

                    Spacer(modifier = Modifier.size(12.dp))

                    Text(
                        text = "Aapki privacy important hai. Permissions aapke control mein rahengi. Aap baad mein Android Settings se bhi inhe change kar sakte hain.",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 19.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Continue
            Button(
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = gold
                )
            ) {
                Text(
                    text = "Continue",
                    color = Color(0xFF10131B),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.size(8.dp))

                Text(
                    text = "→",
                    color = Color(0xFF10131B),
                    fontSize = 20.sp
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            TextButton(
                onClick = onContinue
            ) {
                Text(
                    text = "I'll allow permissions later",
                    color = AppColors.TextMuted,
                    fontSize = 12.sp
                )
            }

            Text(
                text = "ULTRON × LUNA",
                color = AppColors.TextMuted,
                fontSize = 10.sp,
                letterSpacing = 2.sp
            )
        }
    }
}

@Composable
private fun PermissionCard(
    symbol: String,
    title: String,
    description: String,
    status: String,
    statusColor: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        color = AppColors.CardBackground,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            AppColors.Border
        )
    ) {
        Row(
            modifier = Modifier.padding(17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(
                        Color(0xFF173344),
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = symbol,
                    fontSize = 25.sp
                )
            }

            Spacer(modifier = Modifier.size(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    color = AppColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = description,
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = status,
                    color = statusColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PermissionInfoCard(
    symbol: String,
    title: String,
    description: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = AppColors.Surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            AppColors.Border
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = symbol,
                fontSize = 23.sp
            )

            Spacer(modifier = Modifier.size(13.dp))

            Column {
                Text(
                    text = title,
                    color = AppColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = description,
                    color = AppColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}
