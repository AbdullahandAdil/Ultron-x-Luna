
package com.ultone.assistant.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs

enum class DeviceRamTier {
    LOW_2GB,
    LOW_3GB,
    STANDARD_4GB,
    HIGH_6GB,
    HIGH_8GB_PLUS
}

enum class LocalAiReadiness {
    ANDROID_NOT_SUPPORTED,
    CLOUD_RECOMMENDED,
    LOCAL_TEST_POSSIBLE
}

data class DeviceCompatibilityReport(
    val androidVersion: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val freeStorageMb: Long,
    val isLowMemoryDevice: Boolean,
    val supports64Bit: Boolean,
    val ramTier: DeviceRamTier,
    val readiness: LocalAiReadiness
)

object DeviceCompatibility {

    fun check(context: Context): DeviceCompatibilityReport {

        val activityManager =
            context.getSystemService(Context.ACTIVITY_SERVICE)
                    as ActivityManager

        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        val totalRamMb = memoryInfo.totalMem / (1024 * 1024)
        val availableRamMb = memoryInfo.availMem / (1024 * 1024)

        val stat = StatFs(context.filesDir.absolutePath)
        val freeStorageMb =
            stat.availableBytes / (1024 * 1024)

        val androidVersion = Build.VERSION.SDK_INT

        val supports64Bit =
            Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()

        val isLowMemoryDevice = memoryInfo.lowMemory

        val ramTier = when {
            totalRamMb < 3072 -> DeviceRamTier.LOW_2GB
            totalRamMb < 4096 -> DeviceRamTier.LOW_3GB
            totalRamMb < 6144 -> DeviceRamTier.STANDARD_4GB
            totalRamMb < 8192 -> DeviceRamTier.HIGH_6GB
            else -> DeviceRamTier.HIGH_8GB_PLUS
        }

        val readiness = when {
            androidVersion < 24 ->
                LocalAiReadiness.ANDROID_NOT_SUPPORTED

            !supports64Bit ->
                LocalAiReadiness.CLOUD_RECOMMENDED

            availableRamMb < 900 ->
                LocalAiReadiness.CLOUD_RECOMMENDED

            freeStorageMb < 1200 ->
                LocalAiReadiness.CLOUD_RECOMMENDED

            isLowMemoryDevice ->
                LocalAiReadiness.CLOUD_RECOMMENDED

            else ->
                LocalAiReadiness.LOCAL_TEST_POSSIBLE
        }

        return DeviceCompatibilityReport(
            androidVersion = androidVersion,
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            freeStorageMb = freeStorageMb,
            isLowMemoryDevice = isLowMemoryDevice,
            supports64Bit = supports64Bit,
            ramTier = ramTier,
            readiness = readiness
        )
    }
}
