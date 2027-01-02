package com.jarvis.assistant

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.provider.ContactsContract
import android.net.Uri
import androidx.core.content.ContextCompat

class DeviceActionExecutor(
    private val context: Context
) {

    private var torchOn = false

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isContactCommand(command: String): Boolean {
        val text = command.lowercase().trim()

        return text.startsWith("call ") ||
                text.startsWith("phone ") ||
                text.startsWith("dial ")
    }

    fun getContactName(command: String): String {
        val text = command.trim()

        return when {
            text.startsWith("call ", true) ->
                text.substring(5).trim()

            text.startsWith("phone ", true) ->
                text.substring(6).trim()

            text.startsWith("dial ", true) ->
                text.substring(5).trim()

            else -> ""
        }
    }

    fun callContact(contactName: String): String {

        if (!hasContactsPermission()) {
            return "Contacts permission is required."
        }

        if (contactName.isBlank()) {
            return "Bhai, contact ka naam batao."
        }

        return try {

            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )

            val cursor = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null
            )

            var foundName: String? = null
            var foundNumber: String? = null

            cursor?.use {
                while (it.moveToNext()) {

                    val name = it.getString(0) ?: ""
                    val number = it.getString(1) ?: ""

                    if (name.equals(contactName, ignoreCase = true)) {
                        foundName = name
                        foundNumber = number
                        break
                    }
                }
            }

            if (foundNumber.isNullOrBlank()) {
                return "Bhai, contact $contactName nahi mila."
            }

            val dialIntent = Intent(
                Intent.ACTION_DIAL,
                Uri.parse("tel:${Uri.encode(foundNumber)}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(dialIntent)

            "Opening dialer for $foundName. Please confirm the call."

        } catch (e: Exception) {
            "Unable to open contact dialer."
        }
    }

    fun execute(command: String): String {

        val text = command.lowercase().trim()

        return when {

            text.contains("battery") ||
            text.contains("बैटरी") ->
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
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

            } ?: return "Flashlight is not available."

            torchOn = !torchOn

            cameraManager.setTorchMode(cameraId, torchOn)

            if (torchOn) {
                "Flashlight turned ON."
            } else {
                "Flashlight turned OFF."
            }

        } catch (e: Exception) {
            "Unable to control flashlight."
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

        return if (up) {
            "Volume increased."
        } else {
            "Volume decreased."
        }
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
