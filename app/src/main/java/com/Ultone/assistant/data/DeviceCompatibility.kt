
package com.ultone.assistant.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs

enum class LocalAiReadiness {
    READY,
    LIMITED,
    NOT_RECOMMENDED
}

data class DeviceCompatibility(
    val androidVersion: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val freeStorageGb: Double,
    val isLowRamDevice: Boolean,
    val is64Bit: Boolean,
    val readiness: LocalAiReadiness,
    val recommendation: String
)

object DeviceCompatibilityChecker {

    fun check(context: Context): DeviceCompatibility {

        val activityManager =
            context.getSystemService(Context.ACTIVITY_SERVICE)
                    as ActivityManager

        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        val totalRamMb =
            memoryInfo.totalMem / (1024L * 1024L)

        val availableRamMb =
            memoryInfo.availMem / (1024L * 1024L)

        val storage = StatFs(
            Environment.getDataDirectory().path
        )

        val freeStorageBytes =
            storage.availableBlocksLong *
                    storage.blockSizeLong

        val freeStorageGb =
            freeStorageBytes.toDouble() /
                    (1024.0 * 1024.0 * 1024.0)

        val isLowRamDevice =
            activityManager.isLowRamDevice

        val is64Bit =
            Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()

        val readiness = when {
            totalRamMb >= 6000 &&
                    freeStorageGb >= 5.0 &&
                    is64Bit ->
                LocalAiReadiness.READY

            totalRamMb >= 3000 &&
                    freeStorageGb >= 3.0 ->
                LocalAiReadiness.LIMITED

            else ->
                LocalAiReadiness.NOT_RECOMMENDED
        }

        val recommendation = when (readiness) {
            LocalAiReadiness.READY ->
                "Your device may support lightweight Local AI models."

            LocalAiReadiness.LIMITED ->
                "Use a very lightweight Local AI model or Cloud AI fallback."

            LocalAiReadiness.NOT_RECOMMENDED ->
                "Cloud AI is recommended for this device."
        }

        return DeviceCompatibility(
            androidVersion = Build.VERSION.SDK_INT,
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            freeStorageGb = freeStorageGb,
            isLowRamDevice = isLowRamDevice,
            is64Bit = is64Bit,
            readiness = readiness,
            recommendation = recommendation
        )
    }
}
