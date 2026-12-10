package com.ultone.assistant.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.ultone.assistant.theme.AppColors

private fun hasPermission(
    context: android.content.Context,
    permission: String
): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        permission
    ) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun PermissionsSetupScreen(
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    val gold = Color(0xFFD9AE50)

    var refresh by remember { mutableIntStateOf(0) }

    fun granted(permissions: List<String>): Boolean {
        return permissions.all { hasPermission(context, it) }
    }

    fun requestSettings(intent: Intent) {
        try {
            settingsLauncherPlaceholder()
        } catch (_: Exception) {
            // Settings launch is handled by the activity launcher below.
        }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {
            refresh++
        }

    val settingsLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) {
            refresh++
        }

    val filesLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) {
            refresh++
        }

    fun request(permissions: List<String>) {
        val missing = permissions.filter {
            !hasPermission(context, it)
        }

        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        } else {
            refresh++
        }
    }

    fun openSettings(action: String) {
        val intent = Intent(action).apply {
            if (
                action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS ||
                action == Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
            ) {
                data = Uri.parse("package:${context.packageName}")
            }
        }

        try {
            settingsLauncher.launch(intent)
        } catch (_: Exception) {
            settingsLauncher.launch(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }

    val microphone = listOf(
        Manifest.permission.RECORD_AUDIO
    )

    val camera = listOf(
        Manifest.permission.CAMERA
    )

    val notifications = if (Build.VERSION.SDK_INT >= 33) {
        listOf(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        emptyList()
    }

    val location = listOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION
    )

    val contacts = listOf(
        Manifest.permission.READ_CONTACTS
    )

    val phone = buildList {
        add(Manifest.permission.CALL_PHONE)
        if (Build.VERSION.SDK_INT >= 26) {
            add(Manifest.permission.ANSWER_PHONE_CALLS)
        }
    }

    val sms = listOf(
        Manifest.permission.READ_SMS,
        Manifest.permission.SEND_SMS
    )

    val bluetooth = if (Build.VERSION.SDK_INT >= 31) {
        listOf(Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        emptyList()
    }

    val calendar = listOf(
        Manifest.permission.READ_CALENDAR,
        Manifest.permission.WRITE_CALENDAR
    )

    val microphoneGranted = remember(refresh) {
        granted(microphone)
    }

    val allRuntimePermissions = buildList {
        addAll(microphone)
        addAll(camera)
        addAll(notifications)
        addAll(location)
        addAll(contacts)
        addAll(phone)
        addAll(sms)
        addAll(bluetooth)
        addAll(calendar)
    }.distinct()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
            .padding(top = 35.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // Branding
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
            text = "Ultron x Luna ko apne phone ke features use karne den. Sirf zaroori permissions allow karein.",
            color = AppColors.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(25.dp))

        // Microphone
        PermissionCard(
            symbol = "🎙",
            title = "Microphone",
            description = "Voice commands aur live conversation ke liye.",
            status = if (microphoneGranted) {
                "Permission granted"
            } else {
                "Compulsory for voice interaction"
            },
            statusColor = if (microphoneGranted) {
                AppColors.Success
            } else {
                gold
            },
            buttonText = if (microphoneGranted) "Granted ✓" else "Allow Microphone",
            enabled = !microphoneGranted,
            onClick = { request(microphone) }
        )

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "OTHER PERMISSIONS",
            color = gold,
            fontSize = 11.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Camera
        PermissionCard(
            symbol = "📷",
            title = "Camera",
            description = "Photos lene aur camera se information capture karne ke liye.",
            status = if (granted(camera)) "Permission granted" else "Optional",
            statusColor = if (granted(camera)) AppColors.Success else gold,
            buttonText = if (granted(camera)) "Granted ✓" else "Allow Camera",
            enabled = !granted(camera),
            onClick = { request(camera) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Gallery and Files
        PermissionCard(
            symbol = "🖼️",
            title = "Gallery & Files",
            description = "Photo, PDF aur doosri files select karke assistant ko bhejne ke liye.",
            status = "File picker: selected files only",
            statusColor = AppColors.TextSecondary,
            buttonText = "Choose Files",
            enabled = true,
            onClick = {
                filesLauncher.launch(arrayOf("*/*"))
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Notifications
        PermissionCard(
            symbol = "🔔",
            title = "Notifications",
            description = "Reminders aur assistant ke important alerts ke liye.",
            status = when {
                Build.VERSION.SDK_INT < 33 -> "Runtime permission not needed"
                granted(notifications) -> "Permission granted"
                else -> "Optional"
            },
            statusColor = if (
                Build.VERSION.SDK_INT < 33 || granted(notifications)
            ) AppColors.Success else gold,
            buttonText = when {
                Build.VERSION.SDK_INT < 33 -> "Not required"
                granted(notifications) -> "Granted ✓"
                else -> "Allow Notifications"
            },
            enabled = Build.VERSION.SDK_INT >= 33 &&
                !granted(notifications),
            onClick = { request(notifications) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Location
        PermissionCard(
            symbol = "📍",
            title = "Location",
            description = "Weather, nearby places aur location-based tasks ke liye.",
            status = if (granted(location)) "Permission granted" else "Optional",
            statusColor = if (granted(location)) AppColors.Success else gold,
            buttonText = if (granted(location)) "Granted ✓" else "Allow Location",
            enabled = !granted(location),
            onClick = { request(location) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Contacts
        PermissionCard(
            symbol = "👥",
            title = "Contacts",
            description = "Contact names aur numbers dhoondhne ke liye.",
            status = if (granted(contacts)) "Permission granted" else "Optional",
            statusColor = if (granted(contacts)) AppColors.Success else gold,
            buttonText = if (granted(contacts)) "Granted ✓" else "Allow Contacts",
            enabled = !granted(contacts),
            onClick = { request(contacts) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Phone calls
        PermissionCard(
            symbol = "📞",
            title = "Phone Calls",
            description = "Phone calls initiate karne aur supported call features ke liye.",
            status = if (granted(phone)) "Permission granted" else "Optional",
            statusColor = if (granted(phone)) AppColors.Success else gold,
            buttonText = if (granted(phone)) "Granted ✓" else "Allow Phone",
            enabled = !granted(phone),
            onClick = { request(phone) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // SMS
        PermissionCard(
            symbol = "💬",
            title = "SMS",
            description = "SMS read aur send karne ke liye. Sensitive permission hai.",
            status = if (granted(sms)) "Permission granted" else "Optional",
            statusColor = if (granted(sms)) AppColors.Success else gold,
            buttonText = if (granted(sms)) "Granted ✓" else "Allow SMS",
            enabled = !granted(sms),
            onClick = { request(sms) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Bluetooth
        PermissionCard(
            symbol = "🎧",
            title = "Bluetooth",
            description = "Supported Bluetooth devices aur accessories se connect hone ke liye.",
            status = when {
                Build.VERSION.SDK_INT < 31 -> "Runtime permission not needed"
                granted(bluetooth) -> "Permission granted"
                else -> "Optional"
            },
            statusColor = if (
                Build.VERSION.SDK_INT < 31 || granted(bluetooth)
            ) AppColors.Success else gold,
            buttonText = when {
                Build.VERSION.SDK_INT < 31 -> "Not required"
                granted(bluetooth) -> "Granted ✓"
                else -> "Allow Bluetooth"
            },
            enabled = Build.VERSION.SDK_INT >= 31 &&
                !granted(bluetooth),
            onClick = { request(bluetooth) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Calendar
        PermissionCard(
            symbol = "📅",
            title = "Calendar",
            description = "Calendar events aur appointments read aur manage karne ke liye.",
            status = if (granted(calendar)) "Permission granted" else "Optional",
            statusColor = if (granted(calendar)) AppColors.Success else gold,
            buttonText = if (granted(calendar)) "Granted ✓" else "Allow Calendar",
            enabled = !granted(calendar),
            onClick = { request(calendar) }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Background activity
        PermissionCard(
            symbol = "⚡",
            title = "Background Activity",
            description = "Background battery settings. Wake-word feature ke liye future setup bhi zaroori hoga.",
            status = "Android Settings se manage karein",
            statusColor = gold,
            buttonText = "Open Settings",
            enabled = true,
            onClick = {
                openSettings(
                    Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
                )
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Alarms and reminders
        PermissionCard(
            symbol = "⏰",
            title = "Alarms & Reminders",
            description = "Exact time par alarms aur scheduled reminders ke liye.",
            status = if (Build.VERSION.SDK_INT >= 31) {
                "Special access, if needed"
            } else {
                "Optional"
            },
            statusColor = gold,
            buttonText = "Open Settings",
            enabled = Build.VERSION.SDK_INT >= 31,
            onClick = {
                if (Build.VERSION.SDK_INT >= 31) {
                    openSettings(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
                    )
                }
            }
        )

        Spacer(modifier = Modifier.height(22.dp))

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
                Text("🔒", fontSize = 22.sp)

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = "Aapki privacy aapke control mein hai. Optional permissions baad mein Android Settings se bhi change kar sakte hain.",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 19.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Allow all
        Button(
            onClick = {
                if (allRuntimePermissions.isNotEmpty()) {
                    request(allRuntimePermissions)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF173B50)
            )
        ) {
            Text(
                text = "✓  Allow All Runtime Permissions",
                color = AppColors.UltronPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Continue: microphone compulsory
        Button(
            onClick = onContinue,
            enabled = microphoneGranted,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = gold,
                disabledContainerColor = Color(0xFF343B4C)
            )
        ) {
            Text(
                text = if (microphoneGranted) {
                    "Continue  →"
                } else {
                    "Allow Microphone to Continue"
                },
                color = if (microphoneGranted) {
                    Color(0xFF10131B)
                } else {
                    Color.LightGray
                },
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Microphone compulsory hai. Baaki permissions baad mein bhi allow kar sakte hain.",
            color = AppColors.TextMuted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "ULTRON × LUNA",
            color = AppColors.TextMuted,
            fontSize = 10.sp,
            letterSpacing = 2.sp
        )
    }
}

@Composable
private fun PermissionCard(
    symbol: String,
    title: String,
    description: String,
    status: String,
    statusColor: Color,
    buttonText: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = AppColors.CardBackground,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            AppColors.Border
        )
    ) {
        Column(
            modifier = Modifier.padding(15.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(
                            Color(0xFF173344),
                            RoundedCornerShape(13.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = symbol,
                        fontSize = 23.sp
                    )
                }

                Spacer(modifier = Modifier.width(13.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = title,
                        color = AppColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = description,
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 17.sp
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = status,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(43.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF173B50),
                    disabledContainerColor = Color(0xFF263246)
                )
            ) {
                Text(
                    text = buttonText,
                    color = if (enabled) {
                        AppColors.UltronPrimary
                    } else {
                        AppColors.Success
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}