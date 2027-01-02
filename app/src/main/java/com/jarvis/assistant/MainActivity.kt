package com.jarvis.assistant

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var chatBox: LinearLayout
    private lateinit var input: EditText
    private lateinit var sendButton: Button
    private lateinit var scroll: ScrollView
    private lateinit var status: TextView
    private lateinit var prefs: SharedPreferences

    private lateinit var deviceActionExecutor: DeviceActionExecutor

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var voiceEnabled = true
    private var waiting = false
    private var pendingContactName = ""

    private val client = OkHttpClient()
    private val conversation = mutableListOf<Pair<String, String>>()
    private val memories = mutableListOf<String>()

    private val cyan = Color.rgb(0, 210, 255)
    private val dark = Color.rgb(5, 12, 25)
    private val white = Color.WHITE

    companion object {
        private const val SPEECH_REQUEST = 1001
        private const val MIC_PERMISSION_REQUEST = 1002
        private const val CAMERA_PERMISSION_REQUEST = 1003
        private const val CONTACT_PERMISSION_REQUEST = 1004

        private const val PREFS_NAME = "jarvis_memory"
        private const val CHAT_KEY = "saved_chat"
        private const val MEMORY_KEY = "saved_memories"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = dark
        window.navigationBarColor = dark

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

        deviceActionExecutor = DeviceActionExecutor(
            applicationContext
        )

        loadMemories()
        loadConversation()
        initializeTTS()
        createUI()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun makeBackground(
        color: Int,
        strokeColor: Int = color
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), strokeColor)
        }
    }

    // MEMORY STORAGE

    private fun loadMemories() {
        memories.clear()

        val saved = prefs.getString(MEMORY_KEY, null)

        if (!saved.isNullOrBlank()) {
            try {
                val array = JSONArray(saved)

                for (i in 0 until array.length()) {
                    memories.add(array.getString(i))
                }
            } catch (_: Exception) {
                memories.clear()
            }
        }
    }

    private fun saveMemories() {
        val array = JSONArray()

        memories.forEach {
            array.put(it)
        }

        prefs.edit()
            .putString(MEMORY_KEY, array.toString())
            .apply()
    }

    private fun rememberFact(fact: String) {
        val cleanFact = fact.trim()

        if (cleanFact.isEmpty()) return

        val exists = memories.any {
            it.equals(cleanFact, ignoreCase = true)
        }

        if (!exists) {
            memories.add(cleanFact)
            saveMemories()
        }
    }

    private fun showMemories() {
        val content = if (memories.isEmpty()) {
            "No saved memories yet.\n\nTell JARVIS: Remember that I like drawing."
        } else {
            memories.mapIndexed { index, fact ->
                "${index + 1}. $fact"
            }.joinToString("\n\n")
        }

        AlertDialog.Builder(this)
            .setTitle("JARVIS MEMORY")
            .setMessage(content)
            .setPositiveButton("CLOSE", null)
            .setNeutralButton("CLEAR MEMORIES") { _, _ ->

                AlertDialog.Builder(this)
                    .setTitle("Clear all memories?")
                    .setMessage("This will delete saved facts. Chat history will remain.")
                    .setNegativeButton("CANCEL", null)
                    .setPositiveButton("CLEAR") { _, _ ->

                        memories.clear()
                        saveMemories()

                        Toast.makeText(
                            this,
                            "Memories cleared",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    .show()
            }
            .show()
    }

    // CHAT HISTORY STORAGE

    private fun loadConversation() {
        conversation.clear()

        val saved = prefs.getString(CHAT_KEY, null)

        if (!saved.isNullOrBlank()) {
            try {
                val array = JSONArray(saved)

                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)

                    conversation.add(
                        Pair(
                            item.getString("role"),
                            item.getString("content")
                        )
                    )
                }
            } catch (_: Exception) {
                conversation.clear()
            }
        }
    }

    private fun saveConversation() {
        val array = JSONArray()

        conversation.takeLast(40).forEach { item ->
            array.put(
                JSONObject()
                    .put("role", item.first)
                    .put("content", item.second)
            )
        }

        prefs.edit()
            .putString(CHAT_KEY, array.toString())
            .apply()
    }

    // TEXT TO SPEECH

    private fun initializeTTS() {
        tts = TextToSpeech(this) { result ->

            ttsReady = result == TextToSpeech.SUCCESS

            if (ttsReady) {
                tts?.setSpeechRate(0.95f)
                tts?.setPitch(1.0f)
            }
        }
    }

    private fun speak(text: String) {
        if (!voiceEnabled || !ttsReady) return

        val hasHindi = text.any {
            Character.UnicodeBlock.of(it) ==
                Character.UnicodeBlock.DEVANAGARI
        }

        val language = if (hasHindi) {
            Locale("hi", "IN")
        } else {
            Locale("en", "IN")
        }

        val result = tts?.setLanguage(language)

        if (result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale.US)
        }

        tts?.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "JARVIS_REPLY"
        )
    }

    // MAIN USER INTERFACE

    private fun createUI() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(12))
            setBackgroundColor(dark)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 27f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            letterSpacing = 0.12f
        }

        val subtitle = TextView(this).apply {
            text = "PERSONAL AI ASSISTANT"
            textSize = 10f
            setTextColor(Color.LTGRAY)
        }

        heading.addView(title)
        heading.addView(subtitle)

        val memoryButton = Button(this).apply {
            text = "MEMORY"
            textSize = 9f
            setTextColor(cyan)
            setBackgroundColor(Color.rgb(15, 35, 55))
            setOnClickListener {
                showMemories()
            }
        }

        val clearButton = Button(this).apply {
            text = "CLEAR"
            textSize = 9f
            setTextColor(cyan)
            setBackgroundColor(Color.rgb(15, 35, 55))

            setOnClickListener {
                if (!waiting) {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Clear chat?")
                        .setMessage("Saved memories will not be deleted.")
                        .setNegativeButton("CANCEL", null)
                        .setPositiveButton("CLEAR") { _, _ ->
                            conversation.clear()
                            saveConversation()
                            chatBox.removeAllViews()

                            addMessage(
                                "JARVIS",
                                "Chat cleared, bhai. Your saved memories are safe."
                            )
                        }
                        .show()
                }
            }
        }

        header.addView(
            heading,
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        header.addView(memoryButton)
        header.addView(clearButton)

        root.addView(header)

        // SYSTEM CARD

        val systemCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = makeBackground(
                Color.rgb(10, 27, 45),
                Color.rgb(0, 110, 160)
            )
        }

        val systemTitle = TextView(this).apply {
            text = "◉ SYSTEM OVERVIEW"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
        }

        status = TextView(this).apply {
            text = "● ONLINE | AI CONNECTED"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(70, 240, 170))
            setPadding(0, dp(8), 0, 0)
        }

        val systemInfo = TextView(this).apply {
            text = "JARVIS 2.0 • PHONE CONTROL ENABLED"
            textSize = 10f
            setTextColor(Color.LTGRAY)
            setPadding(0, dp(5), 0, 0)
        }

        systemCard.addView(systemTitle)
        systemCard.addView(status)
        systemCard.addView(systemInfo)

        val cardParams = LinearLayout.LayoutParams(-1, -2)
        cardParams.topMargin = dp(18)
        root.addView(systemCard, cardParams)

        // VOICE CONTROLS

        val voiceControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val voiceButton = Button(this).apply {
            text = "VOICE: ON"
            textSize = 10f
            setTextColor(cyan)
            setBackgroundColor(Color.rgb(13, 35, 52))

            setOnClickListener {
                voiceEnabled = !voiceEnabled

                text = if (voiceEnabled) {
                    "VOICE: ON"
                } else {
                    "VOICE: OFF"
                }

                if (!voiceEnabled) {
                    tts?.stop()
                }
            }
        }

        val stopButton = Button(this).apply {
            text = "STOP SPEAKING"
            textSize = 10f
            setTextColor(white)
            setBackgroundColor(Color.rgb(65, 30, 40))

            setOnClickListener {
                tts?.stop()
            }
        }

        voiceControls.addView(
            voiceButton,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        voiceControls.addView(
            stopButton,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        root.addView(voiceControls)

        // CHAT AREA

        val chatTitle = TextView(this).apply {
            text = "AI CONVERSATION"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            setPadding(0, dp(16), 0, dp(10))
        }

        root.addView(chatTitle)

        scroll = ScrollView(this).apply {
            isFillViewport = true
        }

        chatBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(5), dp(2), dp(10))
        }

        scroll.addView(chatBox)

        // RESTORE OLD CHAT

        if (conversation.isEmpty()) {
            addMessage(
                "JARVIS",
                "Welcome back, bhai! Your AI memory system is ready."
            )
        } else {
            conversation.forEach { item ->
                addMessage(
                    if (item.first == "assistant") "JARVIS" else "YOU",
                    item.second
                )
            }
        }

        // QUICK PROMPTS

        val quickTitle = TextView(this).apply {
            text = "QUICK PROMPTS"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.GRAY)
            setPadding(0, dp(8), 0, dp(8))
        }

        root.addView(quickTitle)

        val quickScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }

        val quickRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        listOf(
            "Who are you?",
            "What do you remember?",
            "Tell me a fact",
            "Teach me something",
            "Battery status",
            "Open YouTube",
            "Call Rahul"
        ).forEach { prompt ->

            val chip = Button(this).apply {
                text = prompt
                textSize = 9f
                setTextColor(cyan)
                setBackgroundColor(Color.rgb(13, 35, 52))

                setOnClickListener {
                    if (!waiting) {
                        input.setText(prompt)
                        sendMessage()
                    }
                }
            }

            val params = LinearLayout.LayoutParams(-2, dp(42))
            params.rightMargin = dp(7)
            quickRow.addView(chip, params)
        }

        quickScroll.addView(quickRow)
        root.addView(quickScroll)

        // MESSAGE INPUT

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(5), dp(5), dp(5))
            background = makeBackground(
                Color.rgb(15, 30, 47),
                Color.rgb(0, 110, 150)
            )
        }

        input = EditText(this).apply {
            hint = "Ask JARVIS anything..."
            setHintTextColor(Color.GRAY)
            setTextColor(white)
            textSize = 14f
            setSingleLine(true)
            setPadding(dp(8), dp(10), dp(4), dp(10))
            background = null
        }

        val micButton = Button(this).apply {
            text = "MIC"
            textSize = 10f
            setTextColor(cyan)
            setBackgroundColor(Color.rgb(13, 45, 65))

            setOnClickListener {
                startVoiceInput()
            }
        }

        sendButton = Button(this).apply {
            text = "SEND"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.BLACK)
            setBackgroundColor(cyan)

            setOnClickListener {
                sendMessage()
            }
        }

        bottom.addView(
            input,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        bottom.addView(micButton)
        bottom.addView(sendButton)

        val bottomParams = LinearLayout.LayoutParams(-1, -2)
        bottomParams.topMargin = dp(12)
        root.addView(bottom, bottomParams)

        setContentView(root)
    }

    // VOICE INPUT

    private fun startVoiceInput() {

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                arrayOf(Manifest.permission.RECORD_AUDIO),
                MIC_PERMISSION_REQUEST
            )
            return
        }

        openSpeechRecognizer()
    }

    private fun openSpeechRecognizer() {

        try {
            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )

                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    "hi-IN"
                )

                putExtra(
                    RecognizerIntent.EXTRA_PROMPT,
                    "Speak to JARVIS"
                )

                putExtra(
                    RecognizerIntent.EXTRA_MAX_RESULTS,
                    1
                )
            }

            startActivityForResult(intent, SPEECH_REQUEST)

        } catch (_: Exception) {
            addMessage(
                "JARVIS",
                "Speech recognition is not available on this phone."
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == MIC_PERMISSION_REQUEST) {

            if (grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {

                openSpeechRecognizer()

            } else {
                addMessage(
                    "JARVIS",
                    "Microphone permission is required."
                )
            }
        }

        if (requestCode == CONTACT_PERMISSION_REQUEST) {

            if (grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {

                val result = deviceActionExecutor.callContact(
                    pendingContactName
                )

                addMessage("JARVIS", result)
                conversation.add("assistant" to result)
                saveConversation()
                speak(result)

            } else {
                addMessage(
                    "JARVIS",
                    "Bhai, contacts permission nahi mili."
                )
            }

            pendingContactName = ""
        }
    }

    @Deprecated("Using compatible activity result callback")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == SPEECH_REQUEST &&
            resultCode == RESULT_OK) {

            val results = data?.getStringArrayListExtra(
                RecognizerIntent.EXTRA_RESULTS
            )

            val spokenText = results?.firstOrNull()

            if (!spokenText.isNullOrBlank()) {
                input.setText(spokenText)
                sendMessage()
            }
        }
    }

    // CHAT MESSAGE

    private fun addMessage(
        sender: String,
        message: String
    ): TextView {

        val isJarvis = sender == "JARVIS"

        val bubble = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), dp(12), dp(13), dp(12))

            background = makeBackground(
                if (isJarvis)
                    Color.rgb(10, 31, 49)
                else
                    Color.rgb(22, 47, 70),
                if (isJarvis)
                    Color.rgb(0, 130, 175)
                else
                    Color.rgb(50, 110, 150)
            )
        }

        val name = TextView(this).apply {
            text = if (isJarvis) "◉ J.A.R.V.I.S" else "YOU"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
        }

        val content = TextView(this).apply {
            text = message
            textSize = 15f
            setTextColor(white)
            setPadding(0, dp(7), 0, 0)
            setLineSpacing(dp(3).toFloat(), 1f)
            setTextIsSelectable(true)
        }

        bubble.addView(name)
        bubble.addView(content)

        val params = LinearLayout.LayoutParams(-1, -2)
        params.bottomMargin = dp(10)

        chatBox.addView(bubble, params)

        scroll.post {
            scroll.fullScroll(View.FOCUS_DOWN)
        }

        return content
    }

    // MEMORY COMMANDS

    private fun handleMemoryCommand(question: String): Boolean {

        val lower = question.lowercase(Locale.getDefault())

        val prefixes = listOf(
            "remember that ",
            "remember: ",
            "yaad rakhna ",
            "yaad rakh ",
            "jarvis remember that "
        )

        for (prefix in prefixes) {

            if (lower.startsWith(prefix)) {

                val fact = question.substring(prefix.length).trim()

                if (fact.isNotEmpty()) {

                    rememberFact(fact)

                    val reply = "Sure bhai! I will remember: $fact"

                    addMessage("JARVIS", reply)
                    conversation.add("assistant" to reply)

                } else {
                    addMessage(
                        "JARVIS",
                        "Bhai, mujhe batao kya yaad rakhna hai."
                    )
                }

                saveConversation()
                speak("Sure bhai, I will remember this.")
                return true
            }
        }

        if (
            lower.contains("what do you remember") ||
            lower.contains("what you remember") ||
            lower.contains("tumhe kya yaad") ||
            lower.contains("meri memory") ||
            lower.contains("show my memories")
        ) {

            val reply = if (memories.isEmpty()) {
                "Bhai, abhi meri memory empty hai."
            } else {
                "Bhai, mujhe ye baatein yaad hain:\n" +
                    memories.joinToString("\n") { "• $it" }
            }

            addMessage("JARVIS", reply)
            conversation.add("assistant" to reply)

            saveConversation()
            speak(reply)

            return true
        }

        return false
    }

    // PHONE CONTROL + CONTACT CALLING

    private fun handleDeviceCommand(question: String): Boolean {

        val lower = question.lowercase(Locale.getDefault())

        // CONTACT CALLING

        if (deviceActionExecutor.isContactCommand(question)) {

            val contactName =
                deviceActionExecutor.getContactName(question)

            if (contactName.isBlank()) {
                addMessage(
                    "JARVIS",
                    "Bhai, contact ka naam batao."
                )
                return true
            }

            if (!deviceActionExecutor.hasContactsPermission()) {

                pendingContactName = contactName

                requestPermissions(
                    arrayOf(Manifest.permission.READ_CONTACTS),
                    CONTACT_PERMISSION_REQUEST
                )

                return true
            }

            val result = deviceActionExecutor.callContact(contactName)

            addMessage("JARVIS", result)
            conversation.add("assistant" to result)
            saveConversation()
            speak(result)

            return true
        }

        // EXISTING PHONE COMMANDS

        val deviceKeywords = listOf(
            "battery",
            "flashlight",
            "torch",
            "volume up",
            "volume down",
            "open youtube",
            "open whatsapp",
            "open chrome",
            "open instagram",
            "टॉर्च",
            "बैटरी"
        )

        if (deviceKeywords.none { lower.contains(it) }) {
            return false
        }

        try {

            val result = deviceActionExecutor.execute(question)

            addMessage("JARVIS", result)

            conversation.add("assistant" to result)
            saveConversation()
            speak(result)

        } catch (e: Exception) {

            addMessage(
                "JARVIS",
                "Phone command failed: ${e.message}"
            )
        }

        return true
    }

    // SEND MESSAGE TO AI

    private fun sendMessage() {

        if (waiting) return

        val question = input.text.toString().trim()

        if (question.isEmpty()) return

        input.setText("")

        addMessage("YOU", question)

        conversation.add("user" to question)
        saveConversation()

        // FIRST CHECK MEMORY COMMAND

        if (handleMemoryCommand(question)) return

        // THEN CHECK PHONE AND CONTACT COMMAND

        if (handleDeviceCommand(question)) return

        val apiKey = BuildConfig.OPENROUTER_API_KEY

        if (apiKey.isBlank()) {

            addMessage(
                "JARVIS",
                "Bhai, OpenRouter API key connected nahi hai. GitHub Secrets check karo."
            )

            return
        }

        waiting = true
        sendButton.isEnabled = false
        status.text = "PROCESSING..."

        addMessage("JARVIS", "Thinking...")

        val memoryContext = if (memories.isEmpty()) {
            "No saved memories yet."
        } else {
            memories.joinToString("\n") { "- $it" }
        }

        val messages = JSONArray()

        messages.put(
            JSONObject().apply {
                put("role", "system")
                put(
                    "content",
                    """
                    You are JARVIS, the user's personal AI assistant.

                    Call the user bhai.
                    Reply in Hindi, Hinglish or English according to the user's language.
                    Keep answers simple, friendly and helpful.
                    Use saved memories when relevant.
                    Never invent personal information.
                    Never claim that you performed phone actions unless they actually happened.

                    SAVED USER MEMORIES:
                    $memoryContext
                    """.trimIndent()
                )
            }
        )

        conversation.takeLast(30).forEach { item ->
            messages.put(
                JSONObject().apply {
                    put("role", item.first)
                    put("content", item.second)
                }
            )
        }

        val requestBody = JSONObject().apply {
            put("model", "openrouter/free")
            put("messages", messages)
            put("temperature", 0.7)
        }

        val body = requestBody.toString().toRequestBody(
            "application/json; charset=utf-8".toMediaType()
        )

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {

            override fun onFailure(
                call: Call,
                e: IOException
            ) {
                runOnUiThread {

                    addMessage(
                        "JARVIS",
                        "Bhai, internet connection check karo. Error: ${e.message}"
                    )

                    finishLoading()
                }
            }

            override fun onResponse(
                call: Call,
                response: Response
            ) {
                response.use {

                    val responseText = it.body?.string().orEmpty()

                    runOnUiThread {

                        try {

                            if (!it.isSuccessful) {

                                addMessage(
                                    "JARVIS",
                                    "API error: ${it.code}\n$responseText"
                                )

                            } else {

                                val json = JSONObject(responseText)

                                val reply = json
                                    .getJSONArray("choices")
                                    .getJSONObject(0)
                                    .getJSONObject("message")
                                    .getString("content")
                                    .trim()

                                addMessage("JARVIS", reply)

                                conversation.add("assistant" to reply)
                                saveConversation()

                                speak(reply)
                            }

                        } catch (e: Exception) {

                            addMessage(
                                "JARVIS",
                                "Bhai, response samajhne mein problem hui: ${e.message}"
                            )
                        }

                        finishLoading()
                    }
                }
            }
        })
    }

    // FINISH LOADING

    private fun finishLoading() {

        waiting = false

        sendButton.isEnabled = true

        status.text = "ONLINE - READY"

        scroll.post {
            scroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    // CLOSE ACTIVITY

    override fun onDestroy() {

        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }

        tts = null

        super.onDestroy()
    }
}
