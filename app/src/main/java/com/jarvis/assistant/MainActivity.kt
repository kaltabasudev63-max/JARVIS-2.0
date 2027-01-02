
package com.jarvis.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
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
    private lateinit var micButton: Button
    private lateinit var voiceButton: Button
    private lateinit var scroll: ScrollView
    private lateinit var status: TextView

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var voiceEnabled = true
    private var waiting = false

    private val client = OkHttpClient()
    private val conversation = mutableListOf<Pair<String, String>>()

    private val cyan = Color.rgb(0, 210, 255)
    private val dark = Color.rgb(5, 12, 25)
    private val white = Color.WHITE

    companion object {
        private const val SPEECH_REQUEST = 1001
        private const val MIC_PERMISSION_REQUEST = 1002
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = dark
        window.navigationBarColor = dark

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

    private fun stopSpeaking() {
        tts?.stop()
    }

    private fun createUI() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(18), dp(16), dp(12))
            setBackgroundColor(dark)
        }

        // HEADER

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
            letterSpacing = 0.15f
        }

        heading.addView(title)
        heading.addView(subtitle)

        val clearButton = Button(this).apply {
            text = "CLEAR"
            textSize = 10f
            setTextColor(cyan)
            setBackgroundColor(Color.rgb(15, 35, 55))

            setOnClickListener {
                if (!waiting) {
                    stopSpeaking()
                    conversation.clear()
                    chatBox.removeAllViews()
                    addMessage(
                        "JARVIS",
                        "Chat cleared, bhai. Ready for your next command."
                    )
                }
            }
        }

        header.addView(
            heading,
            LinearLayout.LayoutParams(0, -2, 1f)
        )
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
            text = "◉  SYSTEM OVERVIEW"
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
            text = "JARVIS 2.0  •  VOICE ASSISTANT"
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

        voiceButton = Button(this).apply {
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
                    stopSpeaking()
                }
            }
        }

        val stopButton = Button(this).apply {
            text = "STOP SPEAKING"
            textSize = 10f
            setTextColor(white)
            setBackgroundColor(Color.rgb(65, 30, 40))

            setOnClickListener {
                stopSpeaking()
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

        val voiceParams = LinearLayout.LayoutParams(-1, -2)
        voiceParams.topMargin = dp(8)
        root.addView(voiceControls, voiceParams)

        // CHAT TITLE

        val chatTitle = TextView(this).apply {
            text = "AI CONVERSATION"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            setPadding(0, dp(16), 0, dp(10))
        }

        root.addView(chatTitle)

        // CHAT AREA

        scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        chatBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(5), dp(2), dp(10))
        }

        scroll.addView(chatBox)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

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

        val prompts = listOf(
            "Who are you?",
            "Tell me a fact",
            "Teach me something",
            "Motivate me"
        )

        prompts.forEach { prompt ->
            val chip = Button(this).apply {
                text = prompt
                textSize = 10f
                setTextColor(cyan)
                setPadding(dp(8), 0, dp(8), 0)
                setBackgroundColor(Color.rgb(13, 35, 52))

                setOnClickListener {
                    if (!waiting) {
                        input.setText(prompt)
                        sendMessage()
                    }
                }
            }

            val chipParams = LinearLayout.LayoutParams(-2, dp(42))
            chipParams.rightMargin = dp(7)
            quickRow.addView(chip, chipParams)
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

        micButton = Button(this).apply {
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

        addMessage(
            "JARVIS",
            "Welcome back, bhai! Voice assistant is ready. How can I assist you?"
        )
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

        } catch (e: Exception) {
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
                    "Microphone permission is required for voice input."
                )
            }
        }
    }

    @Deprecated("Using the compatible activity result callback")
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

    // OPENROUTER AI

    private fun sendMessage() {

        if (waiting) return

        val question = input.text.toString().trim()
        if (question.isEmpty()) return

        val apiKey = BuildConfig.OPENROUTER_API_KEY

        if (apiKey.isBlank()) {
            addMessage(
                "JARVIS",
                "API key missing. Check GitHub Actions Secret."
            )
            return
        }

        input.text.clear()

        addMessage("YOU", question)
        conversation.add(Pair("user", question))

        waiting = true
        sendButton.isEnabled = false

        status.text = "● PROCESSING REQUEST..."
        status.setTextColor(Color.YELLOW)

        val thinking = addMessage(
            "JARVIS",
            "Analyzing your request..."
        )

        val messages = JSONArray()

        messages.put(
            JSONObject()
                .put("role", "system")
                .put(
                    "content",
                    """
                    You are JARVIS 2.0, a personal AI assistant.
                    Address the user as bhai naturally.
                    Reply in Hindi, Hinglish or English
                    according to the user's language.
                    Be intelligent, friendly and helpful.
                    Give accurate and practical answers.
                    Never pretend to control the phone
                    unless that action is actually available.
                    """.trimIndent()
                )
        )

        conversation.takeLast(20).forEach { item ->
            messages.put(
                JSONObject()
                    .put("role", item.first)
                    .put("content", item.second)
            )
        }

        val json = JSONObject()
            .put("model", "openrouter/free")
            .put("messages", messages)
            .put("temperature", 0.7)
            .toString()

        val body = json.toRequestBody(
            "application/json; charset=utf-8".toMediaType()
        )

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
            .addHeader("X-Title", "JARVIS 2.0")
            .post(body)
            .build()

        client.newCall(request).enqueue(object : Callback {

            override fun onFailure(
                call: Call,
                e: IOException
            ) {
                runOnUiThread {
                    thinking.text =
                        "Connection failed. Check your internet and try again."
                    finishLoading()
                }
            }

            override fun onResponse(
                call: Call,
                response: Response
            ) {

                val code = response.code
                val responseText = response.body?.string()

                runOnUiThread {

                    if (code !in 200..299) {

                        thinking.text =
                            "AI server error ($code). Please try again."

                    } else {

                        try {
                            val result = JSONObject(responseText ?: "")

                            val answer = result
                                .getJSONArray("choices")
                                .getJSONObject(0)
                                .getJSONObject("message")
                                .getString("content")
                                .trim()

                            thinking.text = answer

                            conversation.add(
                                Pair("assistant", answer)
                            )

                            speak(answer)

                        } catch (e: Exception) {

                            thinking.text =
                                "Could not read AI response. Please try again."
                        }
                    }

                    finishLoading()
                }
            }
        })
    }

    private fun finishLoading() {

        waiting = false
        sendButton.isEnabled = true

        status.text = "● ONLINE | AI CONNECTED"
        status.setTextColor(Color.rgb(70, 240, 170))

        scroll.post {
          
scroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}
