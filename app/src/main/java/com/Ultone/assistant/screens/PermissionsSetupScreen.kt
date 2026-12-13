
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
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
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

private const val MEDIA_PREFS = "ultron_media_settings"
private const val MEDIA_MODE = "media_access_mode"

private fun hasPermission(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        permission
    ) == PackageManager.PERMISSION_GRANTED
}

private fun isAccessibilityEnabled(context: Context): Boolean {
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

private fun isNotificationAccessEnabled(context: Context): Boolean {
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

    var refresh by remember { mutableIntStateOf(0) }

    var mediaMode by rememberSaveable {
        mutableStateOf(
            context.getSharedPreferences(
                MEDIA_PREFS,
                Context.MODE_PRIVATE
            ).getString(MEDIA_MODE, "UNSET") ?: "UNSET"
        )
    }

    var showMediaOptions by rememberSaveable {
        mutableStateOf(false)
    }

    val runtimeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refresh++
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refresh++
    }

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

    fun requestPermissions(vararg permissions: String) {
        val missing = permissions.filter {
            !hasPermission(context, it)
        }

        if (missing.isNotEmpty()) {
            runtimeLauncher.launch(missing.toTypedArray())
        } else {
            refresh++
        }
    }

    fun openSettings(action: String) {
        val intent = Intent(action)

        if (
            action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS ||
            action == Settings.ACTION_MANAGE_OVERLAY_PERMISSION ||
            action == Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM ||
            action == Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
        ) {
            intent.data = Uri.parse("package:${context.packageName}")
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

    fun saveMediaMode(mode: String) {
        mediaMode = mode
        context.getSharedPreferences(
            MEDIA_PREFS,
            Context.MODE_PRIVATE
        ).edit().putString(MEDIA_MODE, mode).apply()
        refresh++
    }

    val microphone = hasPermission(
        context,
        Manifest.permission.RECORD_AUDIO
    )

    val camera = hasPermission(
        context,
        Manifest.permission.CAMERA
    )

    val notifications = Build.VERSION.SDK_INT < 33 ||
        hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)

    val location = hasPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) || hasPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION
    )

    val contacts = hasPermission(
        context,
        Manifest.permission.READ_CONTACTS
    )

    val phone = hasPermission(
        context,
        Manifest.permission.CALL_PHONE
    )

    val sms = hasPermission(
        context,
        Manifest.permission.READ_SMS
    ) && hasPermission(
        context,
        Manifest.permission.SEND_SMS
    )

    val bluetooth = Build.VERSION.SDK_INT < 31 ||
        hasPermission(context, Manifest.permission.BLUETOOTH_CONNECT)

    val calendar = hasPermission(
        context,
        Manifest.permission.READ_CALENDAR
    ) && hasPermission(
        context,
        Manifest.permission.WRITE_CALENDAR
    )

    val exactAlarm = Build.VERSION.SDK_INT < 31 ||
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .canScheduleExactAlarms()

    val accessibility = isAccessibilityEnabled(context)

    val assistant = if (Build.VERSION.SDK_INT >= 29) {
        val manager = context.getSystemService(
            Context.ROLE_SERVICE
        ) as RoleManager

        manager.isRoleAvailable(RoleManager.ROLE_ASSISTANT) &&
            manager.isRoleHeld(RoleManager.ROLE_ASSISTANT)
    } else {
        false
    }

    val notificationAccess = isNotificationAccessEnabled(context)

    val battery = Build.VERSION.SDK_INT < 23 ||
        (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(context.packageName)

    val overlay = Build.VERSION.SDK_INT < 23 ||
        Settings.canDrawOverlays(context)

    val mediaGranted = when {
        mediaMode == "DENIED" -> true
        mediaMode == "PICK" -> true
        Build.VERSION.SDK_INT >= 33 ->
            hasPermission(context, "android.permission.READ_MEDIA_IMAGES") &&
                hasPermission(context, "android.permission.READ_MEDIA_VIDEO")
        else ->
            hasPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    @Suppress("UNUSED_EXPRESSION")
    refresh

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 30.dp, bottom = 25.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .background(Color(0xFF1D2432), CircleShape)
                .border(1.dp, gold.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text("♛", color = gold, fontSize = 34.sp)
        }

        Spacer(Modifier.height(20.dp))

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
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(10.dp))

        Text(
            "Aap apni marzi se permissions allow ya deny kar sakte hain. Baad mein bhi enable kar sakte hain.",
            color = AppColors.TextSecondary,
            fontSize = 13.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(22.dp))

        Text(
            "BASIC PERMISSIONS",
            color = gold,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        PermissionCard(
            "🎙", "Microphone",
            "Voice commands aur live conversation ke liye.",
            microphone, "Allow Microphone"
        ) {
            requestPermissions(Manifest.permission.RECORD_AUDIO)
        }

        PermissionCard(
            "📷", "Camera",
            "Camera se photos aur visual input ke liye.",
            camera, "Allow Camera"
        ) {
            requestPermissions(Manifest.permission.CAMERA)
        }

        PermissionCard(
            "🔔", "Notifications",
            "Assistant alerts aur reminders ke liye.",
            notifications, "Allow Notifications",
            Build.VERSION.SDK_INT < 33
        ) {
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        Spacer(Modifier.height(18.dp))

        PermissionCard(
            "🖼", "Photos & Videos",
            "Gallery se photos aur videos share karne ka access choose karein.",
            mediaMode != "UNSET",
            "Choose / Change Access",
            alwaysClickable = true,
            statusText = when (mediaMode) {
                "ALL" -> if (mediaGranted) "Full media access selected" else "Full access permission pending"
                "PICK" -> "Selected photos/videos only"
                "DENIED" -> "Media access denied"
                else -> "Not selected"
            }
        ) {
            showMediaOptions = true
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "OPTIONAL PHONE FEATURES",
            color = gold,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        PermissionCard(
            "📍", "Location",
            "Location-based tasks ke liye.",
            location, "Allow Location"
        ) {
            requestPermissions(
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }

        PermissionCard(
            "👥", "Contacts",
            "Contacts search karne ke liye.",
            contacts, "Allow Contacts"
        ) {
            requestPermissions(Manifest.permission.READ_CONTACTS)
        }

        PermissionCard(
            "📞", "Phone Calls",
            "Supported phone call actions ke liye.",
            phone, "Allow Phone"
        ) {
            requestPermissions(Manifest.permission.CALL_PHONE)
        }

        PermissionCard(
            "💬", "SMS",
            "SMS read aur send karne ke liye.",
            sms, "Allow SMS"
        ) {
            requestPermissions(
                Manifest.permission.READ_SMS,
                Manifest.permission.SEND_SMS
            )
        }

        PermissionCard(
            "🎧", "Bluetooth",
            "Bluetooth devices se connect hone ke liye.",
            bluetooth, "Allow Bluetooth",
            Build.VERSION.SDK_INT < 31
        ) {
            if (Build.VERSION.SDK_INT >= 31) {
                requestPermissions(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }

        PermissionCard(
            "📅", "Calendar",
            "Calendar events read aur manage karne ke liye.",
            calendar, "Allow Calendar"
        ) {
            requestPermissions(
                Manifest.permission.READ_CALENDAR,
                Manifest.permission.WRITE_CALENDAR
            )
        }

        Spacer(Modifier.height(18.dp))

        Text(
            "ADVANCED ASSISTANT ACCESS",
            color = gold,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        PermissionCard(
            "🤖", "Default Assistant",
            "Ultron x Luna ko phone ka default assistant banane ke liye.",
            assistant, "Set Default Assistant",
            Build.VERSION.SDK_INT < 29,
            helperContent = {
                DefaultAssistantManualSteps()
            }
        ) {
            if (Build.VERSION.SDK_INT >= 29) {
                try {
                    val manager = context.getSystemService(
                        Context.ROLE_SERVICE
                    ) as RoleManager

                    if (manager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                        Toast.makeText(
                            context,
                            "Default assistant list mein Ultron x Luna select karein.",
                            Toast.LENGTH_LONG
                        ).show()

                        settingsLauncher.launch(
                            manager.createRequestRoleIntent(
                                RoleManager.ROLE_ASSISTANT
                            )
                        )
                    } else {
                        Toast.makeText(
                            context,
                            "Is phone mein direct assistant role available nahi hai. Default Apps settings khol rahe hain.",
                            Toast.LENGTH_LONG
                        ).show()

                        try {
                            settingsLauncher.launch(
                                Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)
                            )
                        } catch (_: Exception) {
                            settingsLauncher.launch(
                                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                            )
                        }
                    }
                } catch (_: Exception) {
                    try {
                        settingsLauncher.launch(
                            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                        )
                    } catch (_: Exception) {
                        openSettings(Settings.ACTION_SETTINGS)
                    }
                }
            }
        }

        PermissionCard(
            "♿", "Accessibility Service",
            "Phone automation aur supported accessibility actions ke liye.",
            accessibility, "Open Accessibility Settings"
        ) {
            openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        }

        PermissionCard(
            "📩", "Notification Access",
            "Notifications ko read karne ke liye.",
            notificationAccess, "Open Notification Settings"
        ) {
            openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }

        PermissionCard(
            "🪟", "Display Over Other Apps",
            "Floating assistant interface ke liye.",
            overlay, "Allow Overlay",
            Build.VERSION.SDK_INT < 23
        ) {
            if (Build.VERSION.SDK_INT >= 23) {
                openSettings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
            }
        }

        PermissionCard(
            "🔋", "Battery Optimization",
            "Background mein assistant ko reliable rakhne ke liye.",
            battery, "Battery Settings",
            Build.VERSION.SDK_INT < 23
        ) {
            if (Build.VERSION.SDK_INT >= 23) {
                openSettings(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            }
        }

        PermissionCard(
            "⏰", "Exact Alarms",
            "Exact time par reminders aur alarms ke liye.",
            exactAlarm, "Alarm Settings",
            Build.VERSION.SDK_INT < 31
        ) {
            if (Build.VERSION.SDK_INT >= 31) {
                openSettings(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            }
        }

        Spacer(Modifier.height(18.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF172235)
        ) {
            Text(
                "🔒 Aapki privacy aapke control mein hai. Optional permission deny karne par sirf usse related feature unavailable rahega.",
                modifier = Modifier.padding(15.dp),
                color = AppColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 19.sp
            )
        }

        Spacer(Modifier.height(20.dp))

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

        Spacer(Modifier.height(12.dp))

        Text(
            "Aap baad mein Settings se permissions enable kar sakte hain.",
            color = AppColors.TextMuted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(18.dp))

        Text(
            "ULTRON × LUNA",
            color = AppColors.TextMuted,
            fontSize = 10.sp,
            letterSpacing = 2.sp
        )
    }

    if (showMediaOptions) {
        AlertDialog(
            onDismissRequest = { showMediaOptions = false },
            title = {
                Text(
                    "Photo & Video Access",
                    color = AppColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        "Gallery access ka apna option select karein.",
                        color = AppColors.TextSecondary,
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(10.dp))

                    MediaOption(
                        "Allow All",
                        "Photos aur videos ki full library access.",
                        mediaMode == "ALL"
                    ) {
                        showMediaOptions = false
                        saveMediaMode("ALL")
                        if (Build.VERSION.SDK_INT >= 33) {
                            requestPermissions(
                                "android.permission.READ_MEDIA_IMAGES",
                                "android.permission.READ_MEDIA_VIDEO"
                            )
                        } else {
                            requestPermissions(
                                Manifest.permission.READ_EXTERNAL_STORAGE
                            )
                        }
                    }

                    MediaOption(
                        "Pick",
                        "Sirf wahi photos/videos select karein jo aap share karna chahte hain.",
                        mediaMode == "PICK"
                    ) {
                        saveMediaMode("PICK")
                        showMediaOptions = false
                    }

                    MediaOption(
                        "Deny",
                        "Gallery access nahi dena.",
                        mediaMode == "DENIED"
                    ) {
                        saveMediaMode("DENIED")
                        showMediaOptions = false
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMediaOptions = false }) {
                    Text("Close", color = Color(0xFFD9AE50))
                }
            },
            containerColor = Color(0xFF172235),
            titleContentColor = AppColors.TextPrimary,
            textContentColor = AppColors.TextSecondary
        )
    }
}

@Composable
private fun MediaOption(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        shape = RoundedCornerShape(13.dp),
        color = if (selected) Color(0xFF20364A) else AppColors.CardBackground,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) Color(0xFFD9AE50) else AppColors.Border
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick
            )

            Spacer(Modifier.width(8.dp))

            Column {
                Text(
                    title,
                    color = AppColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    description,
                    color = AppColors.TextSecondary,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
private fun PermissionCard(
    symbol: String,
    title: String,
    description: String,
    isGranted: Boolean,
    buttonText: String,
    notRequired: Boolean = false,
    alwaysClickable: Boolean = false,
    statusText: String? = null,
    helperContent: (@Composable () -> Unit)? = null,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        shape = RoundedCornerShape(15.dp),
        color = AppColors.CardBackground,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            AppColors.Border
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            Color(0xFF173344),
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(symbol, fontSize = 22.sp)
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        color = AppColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(Modifier.height(4.dp))

                    Text(
                        description,
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 17.sp
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(
                        statusText ?: when {
                            isGranted -> "Enabled ✓"
                            notRequired -> "Not required on this Android version"
                            else -> "Optional – not enabled"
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

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onClick,
                enabled = (!isGranted || alwaysClickable) && !notRequired,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = RoundedCornerShape(11.dp)
            ) {
                Text(
                    if (isGranted && !alwaysClickable) "Enabled ✓" else buttonText,
                    fontSize = 12.sp
                )
            }

            if (helperContent != null) {
                Spacer(Modifier.height(12.dp))
                helperContent()
            }
        }
    }
}

@Composable
private fun DefaultAssistantManualSteps() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Color(0xFF202B3D),
                RoundedCornerShape(12.dp)
            )
            .padding(12.dp)
    ) {
        Text(
            "Agar upar wala button Settings nahi kholta, to manually ye steps follow karein:",
            color = AppColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 18.sp
        )

        Spacer(Modifier.height(8.dp))

        val steps = listOf(
            "1. Phone ki Settings kholo.",
            "2. Apps par tap karo.",
            "3. Default apps kholo.",
            "4. Digital assistant app select karo.",
            "5. Default digital assistant app par tap karo.",
            "6. Ultron x Luna select karo."
        )

        steps.forEach { step ->
            Text(
                step,
                color = AppColors.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 19.sp,
                modifier = Modifier.padding(vertical = 2.dp)
            )
        }

        Spacer(Modifier.height(6.dp))

        Text(
            "Note: Realme UI version ke hisaab se menu ka naam thoda alag ho sakta hai. Aapke phone mein Ultron x Luna select dikh raha ho, to ye setup pehle se complete hai.",
            color = Color(0xFFD9AE50),
            fontSize = 10.sp,
            lineHeight = 16.sp
        )
    }
}
