package com.jarvis.assistant

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.provider.Settings
import android.net.Uri

class DeviceActionExecutor(
    private val context: Context
) {

    private var torchOn = false

    fun execute(command: String): String {

        val text = command.lowercase().trim()

        return when {

            text.contains("battery") ->
                batteryStatus()

            text.contains("flashlight") ||
            text.contains("torch") ||
            text.contains("टॉर्च") ->
                toggleFlashlight()

            text.contains("volume up") ->
                changeVolume(true)

            text.contains("volume down") ->
                changeVolume(false)

            text.contains("open youtube") ->
                openApp("com.google.android.youtube")

            text.contains("open whatsapp") ->
                openApp("com.whatsapp")

            text.contains("open chrome") ->
                openApp("com.android.chrome")

            text.contains("open instagram") ->
                openApp("com.instagram.android")

            else -> "Command not supported yet."
        }
    }

    private fun batteryStatus(): String {
        val batteryManager =
            context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

        val level = batteryManager.getIntProperty(
            BatteryManager.BATTERY_PROPERTY_CAPACITY
        )

        return "Your phone battery is $level percent."
    }

    private fun toggleFlashlight(): String {
        return try {
            val cameraManager =
                context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "Flashlight is not available."

            torchOn = !torchOn
            cameraManager.setTorchMode(cameraId, torchOn)

            if (torchOn) "Flashlight turned ON."
            else "Flashlight turned OFF."

        } catch (e: Exception) {
            "Unable to control flashlight. Please check camera permission."
        }
    }

    private fun changeVolume(up: Boolean): String {
        val audioManager =
            context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (up) AudioManager.ADJUST_RAISE
            else AudioManager.ADJUST_LOWER,
            AudioManager.FLAG_SHOW_UI
        )

        return if (up) "Volume increased."
        else "Volume decreased."
    }

    private fun openApp(packageName: String): String {
        return try {
            val intent = context.packageManager
                .getLaunchIntentForPackage(packageName)

            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                "Opening application."
            } else {
                "This application is not installed."
            }
        } catch (e: Exception) {
            "Unable to open application."
        }
    }
}
