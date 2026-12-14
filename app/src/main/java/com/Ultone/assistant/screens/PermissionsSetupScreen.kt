package com.ultone.assistant.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.theme.AppColors

@Composable
fun PermissionsSetupScreen(
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    val gold = Color(0xFFD9AE50)

    val permissions = remember {
        buildList {
            add(Manifest.permission.RECORD_AUDIO)

            if (Build.VERSION.SDK_INT >= 33) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    var permissionStatus by remember {
        mutableStateOf("Permissions check karo")
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->

            val microphoneGranted =
                context.checkSelfPermission(
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

            permissionStatus = if (microphoneGranted) {
                "Microphone permission granted"
            } else {
                "Microphone permission nahi mili"
            }
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            "APP PERMISSIONS",
            color = gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Spacer(Modifier.height(18.dp))

        Text(
            "Allow Ultron x Luna",
            color = AppColors.TextPrimary,
            fontSize = 25.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "Voice assistant ko sahi tarah chalane ke liye kuch permissions zaroori hain.",
            color = AppColors.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 21.sp
        )

        Spacer(Modifier.height(28.dp))

        PermissionItem(
            title = "Microphone",
            description = "ULTRON aur LUNA se voice mein baat karne ke liye."
        )

        Spacer(Modifier.height(12.dp))

        if (Build.VERSION.SDK_INT >= 33) {
            PermissionItem(
                title = "Notifications",
                description = "Assistant ke notifications dikhane ke liye."
            )
        }

        Spacer(Modifier.height(24.dp))

        Text(
            permissionStatus,
            color = gold,
            fontSize = 12.sp
        )

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = {
                val missingPermissions = permissions.filter {
                    context.checkSelfPermission(it) !=
                        PackageManager.PERMISSION_GRANTED
                }

                if (missingPermissions.isNotEmpty()) {
                    permissionLauncher.launch(
                        missingPermissions.toTypedArray()
                    )
                } else {
                    permissionStatus = "All permissions granted"
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(13.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = gold
            )
        ) {
            Text(
                "GRANT PERMISSIONS",
                color = Color(0xFF10131B),
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(12.dp))

        OutlinedButton(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(13.dp)
        ) {
            Text(
                "CONTINUE",
                color = gold,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "Permissions baad mein Android Settings se bhi change kar sakte ho.",
            color = AppColors.TextSecondary,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun PermissionItem(
    title: String,
    description: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF151C29),
        shape = RoundedCornerShape(13.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                title,
                color = AppColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(5.dp))

            Text(
                description,
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}