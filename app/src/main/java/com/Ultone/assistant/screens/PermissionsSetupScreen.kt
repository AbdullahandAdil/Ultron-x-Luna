
package com.ultone.assistant.screens

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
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
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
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

@Composable
fun PermissionsSetupScreen(
    onContinue: () -> Unit
) {

    val context = LocalContext.current
    val gold = Color(0xFFD9AE50)

    var refresh by remember {
        mutableIntStateOf(0)
    }

    var microphoneRequestAttempted by rememberSaveable {
        mutableStateOf(false)
    }

    // GENERAL MULTIPLE PERMISSION LAUNCHER

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {
            refresh++
        }

    // DEDICATED MICROPHONE PERMISSION LAUNCHER

    val microphoneLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            refresh++
        }

    // SETTINGS RETURN CHECK

    val settingsLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) {
            refresh++
        }

    // FILE PICKER

    val filesLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) {
            refresh++
        }

    fun isGranted(
        permissions: List<String>
    ): Boolean {
        return permissions.all {
            hasPermission(context, it)
        }
    }

    // REQUEST MULTIPLE PERMISSIONS

    fun request(
        permissions: List<String>
    ) {

        val missing = permissions.filter {
            !hasPermission(context, it)
        }

        if (missing.isNotEmpty()) {
            permissionLauncher.launch(
                missing.toTypedArray()
            )
        } else {
            refresh++
        }
    }

    // OPEN ANDROID SETTINGS

    fun openSettings(action: String) {

        val intent = Intent(action).apply {

            if (
                action ==
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
            ) {
                data = Uri.parse(
                    "package:${context.packageName}"
                )
            }

            if (
                action ==
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            ) {
                data = Uri.parse(
                    "package:${context.packageName}"
                )
            }
        }

        try {
            settingsLauncher.launch(intent)
        } catch (_: Exception) {

            settingsLauncher.launch(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse(
                        "package:${context.packageName}"
                    )
                )
            )
        }
    }

    // MICROPHONE PERMISSION REQUEST

    fun requestMicrophone() {

        // Already granted
        if (
            hasPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            )
        ) {
            refresh++
            return
        }

        val activity = context as? Activity

        val permanentlyDenied =
            microphoneRequestAttempted &&
            activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.RECORD_AUDIO
            )

        if (permanentlyDenied) {

            // User must enable permission manually.
            openSettings(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            )

        } else {

            microphoneRequestAttempted = true

            microphoneLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        }
    }

    // PERMISSION GROUPS

    val microphone = listOf(
        Manifest.permission.RECORD_AUDIO
    )

    val camera = listOf(
        Manifest.permission.CAMERA
    )

    val notifications =
        if (Build.VERSION.SDK_INT >= 33) {
            listOf(
                Manifest.permission.POST_NOTIFICATIONS
            )
        } else emptyList()

    val location = listOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION
    )

    val contacts = listOf(
        Manifest.permission.READ_CONTACTS
    )

    val phone = buildList {

        add(
            Manifest.permission.CALL_PHONE
        )

        if (Build.VERSION.SDK_INT >= 26) {
            add(
                Manifest.permission.ANSWER_PHONE_CALLS
            )
        }
    }

    val sms = listOf(
        Manifest.permission.READ_SMS,
        Manifest.permission.SEND_SMS
    )

    val bluetooth =
        if (Build.VERSION.SDK_INT >= 31) {
            listOf(
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else emptyList()

    val calendar = listOf(
        Manifest.permission.READ_CALENDAR,
        Manifest.permission.WRITE_CALENDAR
    )

    // PERMISSION STATUS

    val microphoneGranted = remember(refresh) {
        isGranted(microphone)
    }

    val cameraGranted = remember(refresh) {
        isGranted(camera)
    }

    val notificationGranted = remember(refresh) {
        Build.VERSION.SDK_INT < 33 ||
            isGranted(notifications)
    }

    val locationGranted = remember(refresh) {
        isGranted(location)
    }

    val contactsGranted = remember(refresh) {
        isGranted(contacts)
    }

    val phoneGranted = remember(refresh) {
        isGranted(phone)
    }

    val smsGranted = remember(refresh) {
        isGranted(sms)
    }

    val bluetoothGranted = remember(refresh) {
        Build.VERSION.SDK_INT < 31 ||
            isGranted(bluetooth)
    }

    val calendarGranted = remember(refresh) {
        isGranted(calendar)
    }

    // BATTERY OPTIMIZATION STATUS

    val batteryOptimizationDisabled = remember(refresh) {

        val powerManager = context.getSystemService(
            Context.POWER_SERVICE
        ) as PowerManager

        Build.VERSION.SDK_INT < 23 ||
            powerManager.isIgnoringBatteryOptimizations(
                context.packageName
            )
    }

    // EXACT ALARM STATUS

    val exactAlarmGranted = remember(refresh) {

        if (Build.VERSION.SDK_INT >= 31) {

            val alarmManager = context.getSystemService(
                Context.ALARM_SERVICE
            ) as AlarmManager

            alarmManager.canScheduleExactAlarms()

        } else true
    }

    // ALL RUNTIME PERMISSIONS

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

    // MAIN SCREEN

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .verticalScroll(
                rememberScrollState()
            )
            .padding(horizontal = 22.dp)
            .padding(
                top = 35.dp,
                bottom = 28.dp
            ),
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

        Spacer(
            modifier = Modifier.height(22.dp)
        )

        Text(
            "LET'S GET STARTED",
            color = gold,
            fontSize = 12.sp,
            letterSpacing = 3.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        Text(
            "Permissions Setup",
            color = AppColors.TextPrimary,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        Text(
            "Ultron x Luna ko apne phone ke features use karne den. Sirf zaroori permissions allow karein.",
            color = AppColors.TextSecondary,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center
        )

        Spacer(
            modifier = Modifier.height(25.dp)
        )

        // REQUIRED PERMISSION

        Text(
            "REQUIRED PERMISSION",
            color = gold,
            fontSize = 11.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        // MICROPHONE

        PermissionCard(
            symbol = "🎙",
            title = "Microphone",
            description = "Voice commands aur live conversation ke liye.",
            status = if (microphoneGranted)
                "Permission granted"
            else
                "Compulsory for voice interaction",
            statusColor = if (microphoneGranted)
                AppColors.Success
            else
                gold,
            buttonText = if (microphoneGranted)
                "Granted ✓"
            else
                "Allow Microphone",
            enabled = !microphoneGranted,
            onClick = {
                requestMicrophone()
            }
        )

        Spacer(
            modifier = Modifier.height(22.dp)
        )

        // OTHER PERMISSIONS

        Text(
            "OTHER PERMISSIONS",
            color = gold,
            fontSize = 11.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        // CAMERA

        PermissionCard(
            "📷",
            "Camera",
            "Photos lene aur camera se information capture karne ke liye.",
            if (cameraGranted) "Permission granted" else "Optional",
            if (cameraGranted) AppColors.Success else gold,
            if (cameraGranted) "Granted ✓" else "Allow Camera",
            !cameraGranted
        ) {
            request(camera)
        }

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        // GALLERY

        PermissionCard(
            "🖼️",
            "Gallery & Files",
            "Photo, PDF aur doosri files select karke assistant ko bhejne ke liye.",
            "File picker: selected files only",
            AppColors.TextSecondary,
            "Choose Files",
            true
        ) {
            filesLauncher.launch(
                arrayOf("*/*")
            )
        }

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        // NOTIFICATIONS

        PermissionCard(
            "🔔",
            "Notifications",
            "Reminders aur assistant ke important alerts ke liye.",
            if (notificationGranted) "Permission granted" else "Optional",
            if (notificationGranted) AppColors.Success else gold,
            if (Build.VERSION.SDK_INT < 33)
                "Not required"
            else if (notificationGranted)
                "Granted ✓"
            else
                "Allow Notifications",
            Build.VERSION.SDK_INT >= 33 &&
                !notificationGranted
        ) {
            request(notifications)
        }

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        // LOCATION

        PermissionCard(
            "📍",
            "Location",
            "Weather, nearby places aur location-based tasks ke liye.",
            if (locationGranted) "Permission granted" else "Optional",
            if (locationGranted) AppColors.Success else gold,
            if (locationGranted) "Granted ✓" else "Allow Location",
            !locationGranted
        ) {
            request(location)
        }

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        // CONTACTS

        PermissionCard(
            "👥",
            "Contacts",
            "Contact names aur numbers dhoondhne ke liye.",
            if (contactsGranted) "Permission granted" else "Optional",
            if (contactsGranted) AppColors.Success else gold,
            if (contactsGranted) "Granted ✓" else "Allow Contacts",
            !contactsGranted
        ) {
            request(contacts)
        }

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        // PHONE

        PermissionCard(
            "📞",
            "Phone Calls",
            "Phone calls initiate karne aur supported call features ke liye.",
            if (phoneGranted) "Permission granted" else "Optional",
            if (phoneGranted) AppColors.Success else gold,
            if (phoneGranted) "Granted ✓" else "Allow Phone",
            !phoneGranted
        ) {
            request(phone)
        }

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        // SMS

        PermissionCard(
            "💬",
            "SMS",
            "SMS read aur send karne ke liye. Sensitive permission hai.",
            if (smsGranted) "Permission granted" else "Optional",
            if (smsGranted) AppColors.Success else gold,
            if (smsGranted) "Granted ✓" else "Allow SMS",
            !smsGranted
        ) {
            request(sms)
        }

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        // BLUETOOTH

        PermissionCard(
            "🎧",
            "Bluetooth",
            "Supported Bluetooth devices aur accessories se connect hone ke liye.",
            if (bluetoothGranted) "Permission granted" else "Optional",
            if (bluetoothGranted) AppColors.Success else gold,
            if (Build.VERSION.SDK_INT < 31)
                "Not required"
            else if (bluetoothGranted)
                "Granted ✓"
            else
                "Allow Bluetooth",
            Build.VERSION.SDK_INT >= 31 &&
                !bluetoothGranted
        ) {
            request(bluetooth)
        }

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        // CALENDAR

        PermissionCard(
            "📅",
            "Calendar",
            "Calendar events aur appointments read aur manage karne ke liye.",
            if (calendarGranted) "Permission granted" else "Optional",
            if (calendarGranted) AppColors.Success else gold,
            if (calendarGranted) "Granted ✓" else "Allow Calendar",
            !calendarGranted
        ) {
            request(calendar)
        }

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        // BACKGROUND ACTIVITY

        PermissionCard(
            "⚡",
            "Background Activity",
            "Battery optimization settings. Wake-word feature ke liye future setup bhi zaroori hoga.",
            if (batteryOptimizationDisabled)
                "Battery optimization disabled"
            else
                "Optional: Android Settings",
            if (batteryOptimizationDisabled)
                AppColors.Success
            else
                gold,
            if (batteryOptimizationDisabled)
                "Enabled ✓"
            else
                "Open Settings",
            !batteryOptimizationDisabled
        ) {
            openSettings(
                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
            )
        }

        Spacer(
            modifier = Modifier.height(10.dp)
        )

        // EXACT ALARMS

        PermissionCard(
            "⏰",
            "Alarms & Reminders",
            "Exact time par alarms aur scheduled reminders ke liye.",
            if (exactAlarmGranted)
                "Access available"
            else
                "Optional: Special access",
            if (exactAlarmGranted)
                AppColors.Success
            else
                gold,
            if (exactAlarmGranted)
                "Available ✓"
            else
                "Open Settings",
            Build.VERSION.SDK_INT >= 31 &&
                !exactAlarmGranted
        ) {
            if (Build.VERSION.SDK_INT >= 31) {
                openSettings(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
                )
            }
        }

        Spacer(
            modifier = Modifier.height(22.dp)
        )

        // PRIVACY MESSAGE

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
                    "🔒",
                    fontSize = 22.sp
                )

                Spacer(
                    modifier = Modifier.width(12.dp)
                )

                Text(
                    "Aapki privacy aapke control mein hai. Optional permissions baad mein Android Settings se bhi change kar sakte hain.",
                    color = AppColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 19.sp
                )
            }
        }

        Spacer(
            modifier = Modifier.height(20.dp)
        )

        // ALLOW ALL BUTTON

        Button(
            onClick = {

                if (!microphoneGranted) {
                    requestMicrophone()
                } else {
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
                "✓  Allow All Runtime Permissions",
                color = AppColors.UltronPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        // CONTINUE BUTTON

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
                if (microphoneGranted)
                    "Continue  →"
                else
                    "Allow Microphone to Continue",
                color = if (microphoneGranted)
                    Color(0xFF10131B)
                else
                    Color.LightGray,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(
            modifier = Modifier.height(12.dp)
        )

        Text(
            "Microphone compulsory hai. Baaki permissions baad mein bhi allow kar sakte hain.",
            color = AppColors.TextMuted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp
        )

        Spacer(
            modifier = Modifier.height(18.dp)
        )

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
                        symbol,
                        fontSize = 23.sp
                    )
                }

                Spacer(
                    modifier = Modifier.width(13.dp)
                )

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        title,
                        color = AppColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(
                        modifier = Modifier.height(4.dp)
                    )

                    Text(
                        description,
                        color = AppColors.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 17.sp
                    )

                    Spacer(
                        modifier = Modifier.height(6.dp)
                    )

                    Text(
                        status,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(
                modifier = Modifier.height(12.dp)
            )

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
                    buttonText,
                    color = if (enabled)
                        AppColors.UltronPrimary
                    else
                        AppColors.Success,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
