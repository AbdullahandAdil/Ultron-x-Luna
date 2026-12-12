
package com.ultone.assistant.screens

import android.Manifest
import android.app.AlarmManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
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
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ultone.assistant.theme.AppColors

private fun hasPermission(
    context: Context,
    permission: String
): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        permission
    ) == PackageManager.PERMISSION_GRANTED
}

private fun isAccessibilityEnabled(
    context: Context
): Boolean {
    val expected =
        "${context.packageName}/com.ultone.assistant.permissions.UltronAccessibilityService"

    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false

    return enabledServices.split(":").any {
        it.equals(expected, ignoreCase = true)
    }
}

private fun isNotificationAccessEnabled(
    context: Context
): Boolean {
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

    // RUNTIME PERMISSION LAUNCHER

    val runtimeLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {
            refresh++
        }

    // SETTINGS LAUNCHER

    val settingsLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) {
            refresh++
        }

    // GALLERY FILE PICKER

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
                    gallerySelected = true
                } catch (_: SecurityException) {
                    gallerySelected = false
                } catch (_: Exception) {
                    gallerySelected = false
                }
            }

            refresh++
        }

    // REFRESH WHEN APP RETURNS FROM SETTINGS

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

    // REQUEST HELPER

    fun requestPermissions(vararg permissions: String) {
        val missing = permissions.filter {
            !hasPermission(context, it)
        }

        if (missing.isNotEmpty()) {
            runtimeLauncher.launch(missing.toTypedArray())
        }
    }

    // SETTINGS HELPER

    fun openSettings(action: String) {
        val intent = Intent(action)

        if (
            action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS ||
            action == Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS ||
            action == Settings.ACTION_MANAGE_OVERLAY_PERMISSION ||
            action == Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
        ) {
            intent.data = Uri.parse(
                "package:${context.packageName}"
            )
        }

        try {
            settingsLauncher.launch(intent)
        } catch (_: Exception) {
            try {
                settingsLauncher.launch(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            } catch (_: Exception) {
                // Settings screen unavailable.
            }
        }
    }

    // 1. MICROPHONE

    val microphoneGranted = hasPermission(
        context,
        Manifest.permission.RECORD_AUDIO
    )

    // 2. CAMERA

    val cameraGranted = hasPermission(
        context,
        Manifest.permission.CAMERA
    )

    // 3. NOTIFICATIONS

    val notificationsGranted =
        Build.VERSION.SDK_INT < 33 ||
            hasPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            )

    // 4. LOCATION

    val locationGranted =
        hasPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) &&
        hasPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        )

    // 5. CONTACTS

    val contactsGranted = hasPermission(
        context,
        Manifest.permission.READ_CONTACTS
    )

    // 6. PHONE CALLS

    val phoneGranted =
        hasPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) &&
        (
            Build.VERSION.SDK_INT < 26 ||
                hasPermission(
                    context,
                    Manifest.permission.ANSWER_PHONE_CALLS
                )
        )

    // 7. SMS

    val smsGranted =
        hasPermission(
            context,
            Manifest.permission.READ_SMS
        ) &&
        hasPermission(
            context,
            Manifest.permission.SEND_SMS
        )

    // 8. BLUETOOTH

    val bluetoothGranted =
        Build.VERSION.SDK_INT < 31 ||
            hasPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            )

    // 9. CALENDAR

    val calendarGranted =
        hasPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) &&
        hasPermission(
            context,
            Manifest.permission.WRITE_CALENDAR
        )

    // 10. BACKGROUND ACTIVITY
    // Android has no universal permission for this.
    // User confirmation is manual, not system verified.

    // 11. EXACT ALARMS

    val exactAlarmGranted =
        if (Build.VERSION.SDK_INT >= 31) {
            val alarmManager =
                context.getSystemService(
                    Context.ALARM_SERVICE
                ) as AlarmManager

            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

    // 12. GALLERY & FILES
    // System picker grants access to the selected file only.

    // 13. ACCESSIBILITY

    val accessibilityGranted =
        isAccessibilityEnabled(context)

    // 14. DEFAULT ASSISTANT

    val assistantGranted =
        if (Build.VERSION.SDK_INT >= 29) {
            val roleManager =
                context.getSystemService(
                    Context.ROLE_SERVICE
                ) as RoleManager

            roleManager.isRoleAvailable(
                RoleManager.ROLE_ASSISTANT
            ) &&
            roleManager.isRoleHeld(
                RoleManager.ROLE_ASSISTANT
            )
        } else {
            false
        }

    val assistantComplete =
        Build.VERSION.SDK_INT < 29 || assistantGranted

    // 15. NOTIFICATION ACCESS

    val notificationAccessGranted =
        isNotificationAccessEnabled(context)

    // 16. BATTERY OPTIMIZATION

    val batteryGranted =
        if (Build.VERSION.SDK_INT >= 23) {
            val powerManager =
                context.getSystemService(
                    Context.POWER_SERVICE
                ) as PowerManager

            powerManager.isIgnoringBatteryOptimizations(
                context.packageName
            )
        } else {
            true
        }

    // 17. DISPLAY OVER OTHER APPS

    val overlayGranted =
        Build.VERSION.SDK_INT < 23 ||
            Settings.canDrawOverlays(context)

    // COMPLETION LIST

    val completionList = listOf(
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
        assistantComplete,
        notificationAccessGranted,
        batteryGranted,
        overlayGranted
    )

    val completed = completionList.count { it }
    val allComplete = completed == 17

    // MAIN UI

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp)
            .padding(
                top = 35.dp,
                bottom = 28.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // BRAND LOGO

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
            "Ultron x Luna ke features activate karne ke liye neeche diye gaye access enable karein.",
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

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .background(
                    Color(0xFF263246),
                    RoundedCornerShape(10.dp)
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(
                        completed / 17f
                    )
                    .fillMaxHeight()
                    .background(
                        gold,
                        RoundedCornerShape(10.dp)
                    )
            )
        }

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
            requestPermissions(
                Manifest.permission.RECORD_AUDIO
            )
        }

        // 2 CAMERA

        PermissionCard(
            "📷",
            "Camera",
            "Camera se photos aur visual input ke liye.",
            cameraGranted,
            "Allow Camera"
        ) {
            requestPermissions(
                Manifest.permission.CAMERA
            )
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
                requestPermissions(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }
        }

        // 4 LOCATION

        PermissionCard(
            "📍",
            "Location",
            "Location-based tasks ke liye precise location allow karein.",
            locationGranted,
            "Allow Location"
        ) {
            requestPermissions(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION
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
            requestPermissions(
                Manifest.permission.READ_CONTACTS
            )
        }

        // 6 PHONE

        PermissionCard(
            "📞",
            "Phone Calls",
            "Supported phone call actions ke liye.",
            phoneGranted,
            "Allow Phone"
        ) {
            if (Build.VERSION.SDK_INT >= 26) {
                requestPermissions(
                    Manifest.permission.CALL_PHONE,
                    Manifest.permission.ANSWER_PHONE_CALLS
                )
            } else {
                requestPermissions(
                    Manifest.permission.CALL_PHONE
                )
            }
        }

        // 7 SMS

        PermissionCard(
            "💬",
            "SMS",
            "SMS read aur send karne ke liye.",
            smsGranted,
            "Allow SMS"
        ) {
            requestPermissions(
                Manifest.permission.READ_SMS,
                Manifest.permission.SEND_SMS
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
                requestPermissions(
                    Manifest.permission.BLUETOOTH_CONNECT
                )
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
            requestPermissions(
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR
            )
        }

        // 10 BACKGROUND ACTIVITY

        PermissionCard(
            "⚡",
            "Background Activity",
            "Realme settings mein background activity allow karein. Iska status manually confirm hoga.",
            backgroundActivityConfirmed,
            "Open App Settings",
            false,
            "Confirmed ✓"
        ) {
            openSettings(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            )
        }

        Button(
            onClick = {
                backgroundActivityConfirmed = true
                refresh++
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
                .height(43.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF173B50)
            )
        ) {
            Text(
                if (backgroundActivityConfirmed) {
                    "Background Activity Confirmed ✓"
                } else {
                    "I Enabled Background Activity"
                },
                color = AppColors.UltronPrimary,
                fontSize = 12.sp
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
                openSettings(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
                )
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
            "File Selected ✓"
        ) {
            galleryLauncher.launch(
                arrayOf("*/*")
            )
        }

        // 13 ACCESSIBILITY

        PermissionCard(
            "♿",
            "Accessibility Service",
            "Accessibility settings mein Ultron x Luna service manually enable karein.",
            accessibilityGranted,
            "Open Accessibility Settings"
        ) {
            openSettings(
                Settings.ACTION_ACCESSIBILITY_SETTINGS
            )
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
                val roleManager =
                    context.getSystemService(
                        Context.ROLE_SERVICE
                    ) as RoleManager

                if (
                    roleManager.isRoleAvailable(
                        RoleManager.ROLE_ASSISTANT
                    )
                ) {
                    try {
                        settingsLauncher.launch(
                            roleManager.createRequestRoleIntent(
                                RoleManager.ROLE_ASSISTANT
                            )
                        )
                    } catch (_: Exception) {
                        refresh++
                    }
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
            openSettings(
                Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            )
        }

        // 16 BATTERY OPTIMIZATION

        PermissionCard(
            "🔋",
            "Battery Optimization Exemption",
            "Battery optimization se Ultron x Luna ko exempt karein.",
            batteryGranted,
            "Request Battery Exemption",
            Build.VERSION.SDK_INT < 23
        ) {
            if (Build.VERSION.SDK_INT >= 23) {
                openSettings(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
                )
            }
        }

        // 17 DISPLAY OVER OTHER APPS

        PermissionCard(
            "🪟",
            "Display Over Other Apps",
            "Floating assistant interface ke liye overlay access allow karein.",
            overlayGranted,
            "Allow Overlay",
            Build.VERSION.SDK_INT < 23
        ) {
            if (Build.VERSION.SDK_INT >= 23) {
                openSettings(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // PRIVACY NOTE

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF172235)
        ) {
            Text(
                "🔒  Aapki privacy aapke control mein hai. Sensitive access sirf requested features ke liye use hoga.",
                modifier = Modifier.padding(15.dp),
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 19.sp
            )
        }

        Spacer(Modifier.height(20.dp))

        // CONTINUE ONLY WHEN ALL 17 COMPLETE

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
                    Text(
                        symbol,
                        fontSize = 23.sp
                    )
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
