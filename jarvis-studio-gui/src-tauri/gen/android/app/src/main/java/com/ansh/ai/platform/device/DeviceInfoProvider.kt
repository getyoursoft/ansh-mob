package com.ansh.ai.platform.device

import android.Manifest
import android.app.ActivityManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.ansh.ai.BuildConfig
import com.ansh.ai.data.models.DeviceInfoItem
import com.ansh.ai.data.models.DeviceInfoSection
import com.ansh.ai.integration.RustBridge
import com.ansh.ai.platform.security.BiometricHelper
import java.util.Locale

/**
 * Reads supported public Android hardware, sensor, battery, network, audio, display,
 * camera, thermal, and app diagnostic information. Uses documented APIs only — zero
 * hidden APIs, zero sensitive identifiers (no IMEI, MAC, or serial numbers).
 */
object DeviceInfoProvider {

    fun collectAll(context: Context): List<DeviceInfoSection> {
        val appCtx = context.applicationContext
        return listOf(
            systemSection(),
            memoryAndStorageSection(appCtx),
            batterySection(appCtx),
            displaySection(appCtx),
            mediaAndCameraSection(appCtx),
            connectivitySection(appCtx),
            sensorsAndThermalSection(appCtx),
            appAndCoreSection(appCtx),
        )
    }

    private fun systemSection(): DeviceInfoSection = DeviceInfoSection(
        title = "System & CPU",
        items = listOf(
            DeviceInfoItem("Manufacturer", Build.MANUFACTURER),
            DeviceInfoItem("Model", Build.MODEL),
            DeviceInfoItem("Android version", "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"),
            DeviceInfoItem("CPU ABIs", Build.SUPPORTED_ABIS.joinToString(", ")),
            DeviceInfoItem("Hardware", Build.HARDWARE),
            DeviceInfoItem("Cores", Runtime.getRuntime().availableProcessors().toString()),
        ),
    )

    private fun memoryAndStorageSection(ctx: Context): DeviceInfoSection {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val availRamMb = mi.availMem / (1024 * 1024)
        val totalRamMb = mi.totalMem / (1024 * 1024)

        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val availStorageGb = if (stat != null) stat.availableBytes / (1024.0 * 1024.0 * 1024.0) else -1.0
        val totalStorageGb = if (stat != null) stat.totalBytes / (1024.0 * 1024.0 * 1024.0) else -1.0

        return DeviceInfoSection(
            title = "Memory & Storage",
            items = listOf(
                DeviceInfoItem("RAM available", "$availRamMb MB / $totalRamMb MB"),
                DeviceInfoItem("Low memory", if (mi.lowMemory) "Yes" else "No"),
                DeviceInfoItem(
                    "Internal storage",
                    if (totalStorageGb > 0) String.format(Locale.US, "%.1f GB free / %.1f GB", availStorageGb, totalStorageGb) else "Unavailable",
                ),
            ),
        )
    }

    private fun batterySection(ctx: Context): DeviceInfoSection {
        val intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val pct = if (level >= 0) (level * 100) / scale else -1
        val status = when (intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }
        val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val tempStr = if (tempTenths > 0) String.format(Locale.US, "%.1f °C", tempTenths / 10.0) else "Unavailable"

        return DeviceInfoSection(
            title = "Battery",
            items = listOf(
                DeviceInfoItem("Charge", if (pct >= 0) "$pct% ($status)" else status),
                DeviceInfoItem("Health", health),
                DeviceInfoItem("Temperature", tempStr),
            ),
        )
    }

    @Suppress("DEPRECATION")
    private fun displaySection(ctx: Context): DeviceInfoSection {
        val dm = ctx.resources.displayMetrics
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val refreshRate = runCatching { wm.defaultDisplay?.refreshRate ?: 0f }.getOrDefault(0f)
        return DeviceInfoSection(
            title = "Display",
            items = listOf(
                DeviceInfoItem("Resolution", "${dm.widthPixels} x ${dm.heightPixels} px"),
                DeviceInfoItem("Density", "${dm.densityDpi} dpi"),
                DeviceInfoItem("Refresh rate", if (refreshRate > 0f) String.format(Locale.US, "%.0f Hz", refreshRate) else "Unknown"),
            ),
        )
    }

    private fun mediaAndCameraSection(ctx: Context): DeviceInfoSection {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val ids = runCatching { cm.cameraIdList }.getOrDefault(emptyArray())
        val hasFlash = runCatching {
            ids.any { id -> cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrDefault(false)
        val hasMic = ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_MICROPHONE)

        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .map { audioTypeName(it.type) }
            .distinct()
            .take(5)
            .joinToString(", ")
            .ifEmpty { "Default speaker" }

        return DeviceInfoSection(
            title = "Camera & Audio",
            items = listOf(
                DeviceInfoItem("Cameras", "${ids.size} detected (Flash: ${if (hasFlash) "Yes" else "No"})"),
                DeviceInfoItem("Microphone hardware", if (hasMic) "Available" else "Not reported"),
                DeviceInfoItem("Audio outputs", outputs),
            ),
        )
    }

    private fun connectivitySection(ctx: Context): DeviceInfoSection {
        val connMgr = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = connMgr.activeNetwork
        val caps = active?.let { connMgr.getNetworkCapabilities(it) }
        val networkLabel = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi connected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular connected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet connected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN connected"
            else -> "Connected"
        }

        val btMgr = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val btAdapter = btMgr?.adapter
        val btPermissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        val btLabel = when {
            btAdapter == null -> "Not supported"
            !btPermissionOk -> "Permission needed for details"
            runCatching { btAdapter.isEnabled }.getOrDefault(false) -> {
                val count = runCatching { btAdapter.bondedDevices?.size ?: 0 }.getOrDefault(0)
                "Enabled ($count paired)"
            }
            else -> "Off"
        }

        return DeviceInfoSection(
            title = "Connectivity",
            items = listOf(
                DeviceInfoItem("Network", networkLabel),
                DeviceInfoItem("Bluetooth", btLabel),
            ),
        )
    }

    private fun sensorsAndThermalSection(ctx: Context): DeviceInfoSection {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensors = sm.getSensorList(Sensor.TYPE_ALL)
        val hasGyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
        val hasAccel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
        val hasProx = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null

        val thermal = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
            when (pm.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "Nominal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Light"
                PowerManager.THERMAL_STATUS_MODERATE -> "Moderate"
                PowerManager.THERMAL_STATUS_SEVERE -> "Severe"
                PowerManager.THERMAL_STATUS_CRITICAL -> "Critical"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "Shutdown"
                else -> "Unknown"
            }
        } else {
            "API 29+ required"
        }

        return DeviceInfoSection(
            title = "Sensors & Thermal",
            items = listOf(
                DeviceInfoItem("Sensors", "${sensors.size} total (Accel: $hasAccel, Gyro: $hasGyro, Prox: $hasProx)"),
                DeviceInfoItem("Thermal status", thermal),
            ),
        )
    }

    private fun appAndCoreSection(ctx: Context): DeviceInfoSection {
        val bio = BiometricHelper.availability(ctx)
        return DeviceInfoSection(
            title = "ANSH Diagnostics",
            items = listOf(
                DeviceInfoItem("App version", "${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"),
                DeviceInfoItem("Rust core JNI", if (RustBridge.isAvailable()) "Active (${RustBridge.lastCallMicros()} µs)" else "Unavailable"),
                DeviceInfoItem("Biometric auth", bio.second),
                DeviceInfoItem("Wake model note", "Bundled ONNX targets 'Hey Jarvis' phonemes"),
            ),
        )
    }

    private fun audioTypeName(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired headset"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB audio"
        AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "BLE audio"
        else -> "Audio ($type)"
    }
}
