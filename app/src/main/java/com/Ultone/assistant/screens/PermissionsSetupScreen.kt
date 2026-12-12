
package com.ultone.assistant.screens

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.text.TextUtils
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
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ultone.assistant.theme.AppColors

private fun granted(
    context: Context,
    permission: String
): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        permission
    ) == PackageManager.PERMISSION_GRANTED
}

private fun accessibilityEnabled(context: Context): Boolean {
    val expected =
        "${context.packageName}/com.ultone.assistant.permissions.UltronAccessibilityService"

    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false

    return enabled.split(":").any {
        it.equals(expected, ignoreCase = true)
    }
}

private fun notificationAccessEnabled(context: Context): Boolean {
    return NotificationManagerCompat
        .getEnabledListenerPackages(context)
        .contains(context.packageName)
}

@Composable
fun PermissionsSetupScreen(
    onContinue: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val gold = Color(0xFFD9AE50)

    var refresh by remember {
        mutableIntStateOf(0)
    }

    var gallerySelected by rememberSaveable {
        mutableStateOf(false)
    }

    var backgroundActivityConfirmed by rememberSaveable {
        mutableStateOf(false)
    }

    val runtimeLauncher =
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

    val galleryLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }
                gallerySelected = true
            }
            refresh++
        }

    // SETTINGS SE WAPAS AANE PAR STATUS CHECK

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refresh++
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun requestPermission(permission: String) {
        if (!granted(context, permission)) {
            runtimeLauncher.launch(arrayOf(permission))
        }
    }

    fun openSettings(action: String) {
        val intent = Intent(action).apply {
            if (
                action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS ||
                action == Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS ||
                action == Settings.ACTION_MANAGE_OVERLAY_PERMISSION ||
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

    // 1. MICROPHONE

    val microphoneGranted = remember(refresh) {
        granted(context, Manifest.permission.RECORD_AUDIO)
    }

    // 2. CAMERA

    val cameraGranted = remember(refresh) {
        granted(context, Manifest.permission.CAMERA)
    }

    // 3. NOTIFICATIONS

    val notificationsGranted = remember(refresh) {
        Build.VERSION.SDK_INT < 33 ||
            granted(context, Manifest.permission.POST_NOTIFICATIONS)
    }

    // 4. LOCATION

    val locationGranted = remember(refresh) {
        granted(context, Manifest.permission.ACCESS_COARSE_LOCATION) &&
            granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
    }

    // 5. CONTACTS

    val contactsGranted = remember(refresh) {
        granted(context, Manifest.permission.READ_CONTACTS)
    }

    // 6. PHONE

    val phoneGranted = remember(refresh) {
        granted(context, Manifest.permission.CALL_PHONE) &&
            (
                Build.VERSION.SDK_INT < 26 ||
                    granted(context, Manifest.permission.ANSWER_PHONE_CALLS)
            )
    }

    // 7. SMS

    val smsGranted = remember(refresh) {
        granted(context, Manifest.permission.READ_SMS) &&
            granted(context, Manifest.permission.SEND_SMS)
    }

    // 8. BLUETOOTH

    val bluetoothGranted = remember(refresh) {
        Build.VERSION.SDK_INT < 31 ||
            granted(context, Manifest.permission.BLUETOOTH_CONNECT)
    }

    // 9. CALENDAR

    val calendarGranted = remember(refresh) {
        granted(context, Manifest.permission.READ_CALENDAR) &&
            granted(context, Manifest.permission.WRITE_CALENDAR)
    }

    // 10. BACKGROUND ACTIVITY
    // Android/OEM-specific setting. Iska universal permission check nahi hai.

    // 11. EXACT ALARMS

    val exactAlarmGranted = remember(refresh) {
        if (Build.VERSION.SDK_INT >= 31) {
            val alarmManager = context.getSystemService(
                Context.ALARM_SERVICE
            ) as AlarmManager

            alarmManager.canScheduleExactAlarms()
        } else true
    }

    // 12. GALLERY & FILES
    // System picker se user ek file select karega.

    // 13. ACCESSIBILITY

    val accessibilityGranted = remember(refresh) {
        accessibilityEnabled(context)
    }

    // 14. DEFAULT ASSISTANT

    val assistantGranted = remember(refresh) {
        if (Build.VERSION.SDK_INT >= 29) {
            val roleManager = context.getSystemService(
                Context.ROLE_SERVICE
            ) as RoleManager

            roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT) &&
                roleManager.isRoleHeld(RoleManager.ROLE_ASSISTANT)
        } else false
    }

    // 15. NOTIFICATION ACCESS

    val notificationAccessGranted = remember(refresh) {
        notificationAccessEnabled(context)
    }

    // 16. BATTERY OPTIMIZATION EXEMPTION

    val batteryGranted = remember(refresh) {
        val powerManager = context.getSystemService(
            Context.POWER_SERVICE
        ) as PowerManager

        Build.VERSION.SDK_INT < 23 ||
            powerManager.isIgnoringBatteryOptimizations(
                context.packageName
            )
    }

    // 17. DISPLAY OVER OTHER APPS

    val overlayGranted = remember(refresh) {
        Build.VERSION.SDK_INT < 23 ||
            Settings.canDrawOverlays(context)
    }

    // TOTAL COMPLETION

    val completed = listOf(
        microphoneGranted,
        cameraGranted,
        notificationsGranted,
        locationGranted,
        contactsGranted,
        phoneGranted,
        smsGranted,
        bluetoothGranted,
        calendarGranted,
        backgroundActivityConfirmed,
        exactAlarmGranted,
        gallerySelected,
        accessibilityGranted,
        assistantGranted,
        notificationAccessGranted,
        batteryGranted,
        overlayGranted
    ).count { it }

    val allComplete = completed == 17

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
            .padding(top = 35.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // BRANDING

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
                "♛",
                color = gold,
                fontSize = 34.sp
            )
        }

        Spacer(Modifier.height(22.dp))

        Text(
            "LET'S GET STARTED",
            color = gold,
            fontSize = 12.sp,
            letterSpacing = 3.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "Permissions Setup",
            color = AppColors.TextPrimary,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        Text(
            "Ultron x Luna ke features activate karne ke liye neeche diye gaye access manually enable karein.",
            color = AppColors.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(20.dp))

        // PROGRESS

        Text(
            "$completed / 17 Completed",
            color = gold,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(22.dp))

        Text(
            "REQUIRED PERMISSIONS & ACCESS",
            color = gold,
            fontSize = 11.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        // 1 MICROPHONE

        PermissionCard(
            "🎙",
            "Microphone",
            "Voice commands aur live conversation ke liye.",
            microphoneGranted,
            "Allow Microphone"
        ) {
            requestPermission(Manifest.permission.RECORD_AUDIO)
        }

        // 2 CAMERA

        PermissionCard(
            "📷",
            "Camera",
            "Camera se photos aur visual input ke liye.",
            cameraGranted,
            "Allow Camera"
        ) {
            requestPermission(Manifest.permission.CAMERA)
        }

        // 3 NOTIFICATIONS

        PermissionCard(
            "🔔",
            "Notifications",
            "Assistant alerts aur reminders ke liye.",
            notificationsGranted,
            "Allow Notifications",
            Build.VERSION.SDK_INT < 33
        ) {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermission(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // 4 LOCATION

        PermissionCard(
            "📍",
            "Location",
            "Location-based tasks aur nearby information ke liye.",
            locationGranted,
            "Allow Location"
        ) {
            runtimeLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }

        // 5 CONTACTS

        PermissionCard(
            "👥",
            "Contacts",
            "Phone contacts search karne ke liye.",
            contactsGranted,
            "Allow Contacts"
        ) {
            requestPermission(Manifest.permission.READ_CONTACTS)
        }

        // 6 PHONE

        PermissionCard(
            "📞",
            "Phone Calls",
            "Supported phone call actions ke liye.",
            phoneGranted,
            "Allow Phone"
        ) {
            val permissions = mutableListOf(
                Manifest.permission.CALL_PHONE
            )

            if (Build.VERSION.SDK_INT >= 26) {
                permissions.add(Manifest.permission.ANSWER_PHONE_CALLS)
            }

            runtimeLauncher.launch(permissions.toTypedArray())
        }

        // 7 SMS

        PermissionCard(
            "💬",
            "SMS",
            "SMS read aur send karne ke liye.",
            smsGranted,
            "Allow SMS"
        ) {
            runtimeLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_SMS,
                    Manifest.permission.SEND_SMS
                )
            )
        }

        // 8 BLUETOOTH

        PermissionCard(
            "🎧",
            "Bluetooth",
            "Bluetooth accessories se connect hone ke liye.",
            bluetoothGranted,
            "Allow Bluetooth",
            Build.VERSION.SDK_INT < 31
        ) {
            if (Build.VERSION.SDK_INT >= 31) {
                requestPermission(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }

        // 9 CALENDAR

        PermissionCard(
            "📅",
            "Calendar",
            "Calendar events read aur manage karne ke liye.",
            calendarGranted,
            "Allow Calendar"
        ) {
            runtimeLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_CALENDAR,
                    Manifest.permission.WRITE_CALENDAR
                )
            )
        }

        // 10 BACKGROUND ACTIVITY

        PermissionCard(
            "⚡",
            "Background Activity",
            "Realme settings mein app ki background activity allow karein. Wapas aakar Done mark karein.",
            backgroundActivityConfirmed,
            "Open App Settings",
            false,
            "Mark Done"
        ) {
            openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        }

        Button(
            onClick = {
                backgroundActivityConfirmed = true
                refresh++
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
                .height(42.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF173B50)
            )
        ) {
            Text(
                if (backgroundActivityConfirmed) "Done ✓" else "I Enabled Background Activity",
                color = AppColors.UltronPrimary
            )
        }

        // 11 EXACT ALARMS

        PermissionCard(
            "⏰",
            "Exact Alarms",
            "Exact time par scheduled alarms aur reminders ke liye.",
            exactAlarmGranted,
            "Open Alarm Settings",
            Build.VERSION.SDK_INT < 31
        ) {
            if (Build.VERSION.SDK_INT >= 31) {
                openSettings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            }
        }

        // 12 GALLERY & FILES

        PermissionCard(
            "🖼️",
            "Gallery & Files",
            "System picker se ek file select karke access confirm karein.",
            gallerySelected,
            "Choose File",
            false,
            "Select File"
        ) {
            galleryLauncher.launch(arrayOf("*/*"))
        }

        // 13 ACCESSIBILITY

        PermissionCard(
            "♿",
            "Accessibility Service",
            "Accessibility settings mein Ultron x Luna service manually enable karein.",
            accessibilityGranted,
            "Open Accessibility Settings"
        ) {
            openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        }

        // 14 DEFAULT ASSISTANT

        PermissionCard(
            "🤖",
            "Default Assistant",
            "Ultron x Luna ko phone ka default digital assistant set karein.",
            assistantGranted,
            "Set Default Assistant",
            Build.VERSION.SDK_INT < 29
        ) {
            if (Build.VERSION.SDK_INT >= 29) {
                val roleManager = context.getSystemService(
                    Context.ROLE_SERVICE
                ) as RoleManager

                if (roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                    settingsLauncher.launch(
                        roleManager.createRequestRoleIntent(
                            RoleManager.ROLE_ASSISTANT
                        )
                    )
                }
            }
        }

        // 15 NOTIFICATION ACCESS

        PermissionCard(
            "📩",
            "Notification Access",
            "Notification listener access manually enable karein.",
            notificationAccessGranted,
            "Open Notification Settings"
        ) {
            openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }

        // 16 BATTERY OPTIMIZATION

        PermissionCard(
            "🔋",
            "Battery Optimization Exemption",
            "Battery optimization se Ultron x Luna ko exempt karein.",
            batteryGranted,
            "Request Battery Exemption"
        ) {
            if (Build.VERSION.SDK_INT >= 23) {
                openSettings(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
                )
            }
        }

        // 17 OVERLAY

        PermissionCard(
            "🪟",
            "Display Over Other Apps",
            "Floating assistant interface ke liye overlay access allow karein.",
            overlayGranted,
            "Allow Overlay"
        ) {
            if (Build.VERSION.SDK_INT >= 23) {
                openSettings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            }
        }

        Spacer(Modifier.height(18.dp))

        // PRIVACY

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF172235)
        ) {
            Text(
                "🔒  Aapki privacy aapke control mein hai. Sensitive access sirf Ultron x Luna ke requested features ke liye use hoga.",
                modifier = Modifier.padding(15.dp),
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 19.sp
            )
        }

        Spacer(Modifier.height(20.dp))

        // CONTINUE: ONLY WHEN ALL 17 COMPLETE

        if (allComplete) {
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
                    "Continue  →",
                    color = Color(0xFF10131B),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            Text(
                "Continue ke liye sabhi 17 items complete karein.",
                color = AppColors.TextMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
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

// REUSABLE PERMISSION CARD

@Composable
private fun PermissionCard(
    symbol: String,
    title: String,
    description: String,
    isGranted: Boolean,
    buttonText: String,
    notRequired: Boolean = false,
    grantedText: String = "Granted ✓",
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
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
                    Text(symbol, fontSize = 23.sp)
                }

                Spacer(Modifier.width(13.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        title,
                        color = AppColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        description,
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 17.sp
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        when {
                            isGranted -> grantedText
                            notRequired -> "Not required on this Android version"
                            else -> "Not completed"
                        },
                        color = if (isGranted || notRequired) {
                            AppColors.Success
                        } else {
                            Color(0xFFD9AE50)
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = onClick,
                enabled = !isGranted && !notRequired,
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
                    if (isGranted) grantedText else buttonText,
                    color = if (isGranted || notRequired) {
                        AppColors.Success
                    } else {
                        AppColors.UltronPrimary
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
