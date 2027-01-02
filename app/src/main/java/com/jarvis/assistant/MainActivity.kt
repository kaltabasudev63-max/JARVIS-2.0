
package com.jarvis.assistant

import android.app.Activity
import android.os.Bundle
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

class MainActivity : Activity() {

    private lateinit var chatBox: LinearLayout
    private lateinit var input: EditText
    private lateinit var sendButton: TextView
    private lateinit var scroll: ScrollView
    private lateinit var status: TextView

    private val client = OkHttpClient()

    private val conversation =
        mutableListOf<Pair<String, String>>()

    private var waiting = false

    private val cyan = Color.rgb(0, 210, 255)
    private val white = Color.WHITE
    private val background = Color.rgb(5, 12, 25)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = background
        window.navigationBarColor = background

        createDashboard()
    }

    private fun createDashboard() {

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(12))
            setBackgroundColor(background)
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
            text = "PERSONAL AI SYSTEM"
            textSize = 10f
            letterSpacing = 0.18f
            setTextColor(Color.LTGRAY)
        }

        heading.addView(title)
        heading.addView(subtitle)

        val clearButton = TextView(this).apply {
            text = "CLEAR"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = rounded(
                Color.rgb(15, 34, 53),
                cyan,
                1,
                12
            )
            setOnClickListener {
                conversation.clear()
                chatBox.removeAllViews()
                addMessage(
                    "JARVIS",
                    "Chat cleared, bhai. I am ready for your next command."
                )
            }
        }

        header.addView(
            heading,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        header.addView(clearButton)

        root.addView(header)

        // SYSTEM STATUS CARD

        val systemCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(13))
            background = rounded(
                Color.rgb(10, 27, 45),
                Color.rgb(0, 105, 150),
                1,
                16
            )
        }

        val systemTitle = TextView(this).apply {
            text = "◉  SYSTEM OVERVIEW"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            letterSpacing = 0.1f
        }

        status = TextView(this).apply {
            text = "● ONLINE  |  AI CONNECTED"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(70, 240, 170))
            setPadding(0, dp(8), 0, 0)
        }

        val systemInfo = TextView(this).apply {
            text = "JARVIS 2.0  •  PERSONAL ASSISTANT"
            textSize = 10f
            setTextColor(Color.LTGRAY)
            setPadding(0, dp(5), 0, 0)
        }

        systemCard.addView(systemTitle)
        systemCard.addView(status)
        systemCard.addView(systemInfo)

        val cardParams = LinearLayout.LayoutParams(
            -1, -2
        ).apply {
            topMargin = dp(18)
        }

        root.addView(systemCard, cardParams)

        // CHAT HEADING

        val chatHeading = TextView(this).apply {
            text = "AI CONVERSATION"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.12f
            setTextColor(cyan)
            setPadding(2, dp(20), 0, dp(10))
        }

        root.addView(chatHeading)

        // CHAT AREA

        scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        chatBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(3), dp(5), dp(3), dp(10))
        }

        scroll.addView(chatBox)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                -1, 0, 1f
            )
        )

        // QUICK COMMANDS

        val quickTitle = TextView(this).apply {
            text = "QUICK PROMPTS"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.GRAY)
            setPadding(0, dp(7), 0, dp(8))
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

            val chip = TextView(this).apply {
                text = prompt
                textSize = 11f
                setTextColor(cyan)
                gravity = Gravity.CENTER
                setPadding(
                    dp(13), dp(10),
                    dp(13), dp(10)
                )
                background = rounded(
                    Color.rgb(13, 29, 46),
                    Color.rgb(0, 105, 145),
                    1,
                    20
                )

                setOnClickListener {
                    input.setText(prompt)
                    sendMessage()
                }
            }

            val params = LinearLayout.LayoutParams(
                -2, -2
            ).apply {
                rightMargin = dp(8)
            }

            quickRow.addView(chip, params)
        }

        quickScroll.addView(quickRow)
        root.addView(quickScroll)

        // MESSAGE INPUT PANEL

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(5), dp(5), dp(5))
            background = rounded(
                Color.rgb(15, 30, 47),
                Color.rgb(0, 105, 145),
                1,
                16
            )
        }

        input = EditText(this).apply {
            hint = "Ask JARVIS anything..."
            setHintTextColor(Color.GRAY)
            setTextColor(white)
            textSize = 14f
            setSingleLine(true)
            setPadding(dp(10), dp(10), dp(5), dp(10))
            background = null
        }

        sendButton = TextView(this).apply {
            text = "SEND  ➤"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.BLACK)
            gravity = Gravity.CENTER
            setPadding(
                dp(15), dp(13),
                dp(15), dp(13)
            )
            background = rounded(
                cyan,
                cyan,
                1,
                12
            )

            setOnClickListener {
                sendMessage()
            }
        }

        bottom.addView(
            input,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        bottom.addView(sendButton)

        val bottomParams = LinearLayout.LayoutParams(
            -1, -2
        ).apply {
            topMargin = dp(13)
        }

        root.addView(bottom, bottomParams)

        setContentView(root)

        addMessage(
            "JARVIS",
            "Welcome back, bhai! Systems are online. How can I assist you today?"
        )
    }

    // MESSAGE BUBBLES

    private fun addMessage(
        sender: String,
        message: String
    ): TextView {

        val isJarvis = sender == "JARVIS"

        val bubble = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(14), dp(12),
                dp(14), dp(12)
            )
            background = rounded(
                if (isJarvis)
                    Color.rgb(10, 31, 49)
                else
                    Color.rgb(22, 47, 70),
                if (isJarvis) cyan
                else Color.rgb(50, 110, 150),
                1,
                15
            )
        }

        val name = TextView(this).apply {
            text = if (isJarvis)
                "◉  J.A.R.V.I.S"
            else
                "YOU"

            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.1f

            setTextColor(
                if (isJarvis) cyan
                else Color.rgb(100, 205, 255)
            )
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

        val params = LinearLayout.LayoutParams(
            if (isJarvis) dp(290) else dp(280),
            -2
        ).apply {
            bottomMargin = dp(12)
            gravity = if (isJarvis)
                Gravity.START
            else
                Gravity.END
        }

        chatBox.addView(bubble, params)

        scroll.post {
            scroll.fullScroll(View.FOCUS_DOWN)
        }

        return content
    }

    // AI CONNECTION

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
        sendButton.alpha = 0.5f
        status.text = "● PROCESSING YOUR REQUEST..."
        status.setTextColor(Color.YELLOW)

        val thinkingView = addMessage(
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
                    Call the user bhai naturally.
                    Respond in Hindi, Hinglish or English
                    according to the user's language.
                    Be intelligent, friendly and helpful.
                    Give accurate and practical answers.
                    Never pretend to control the phone
                    unless the action is actually available.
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
            .url(
                "https://openrouter.ai/api/v1/chat/completions"
            )
            .addHeader(
                "Authorization",
                "Bearer $apiKey"
            )
            .addHeader(
                "Content-Type",
                "application/json"
            )
            .addHeader(
                "X-Title",
                "JARVIS 2.0"
            )
            .post(body)
            .build()

        client.newCall(request).enqueue(
            object : Callback {

                override fun onFailure(
                    call: Call,
                    e: IOException
                ) {
                    runOnUiThread {

                        thinkingView.text =
                            "Connection failed. Check your internet and try again."

                        finishLoading()
                    }
                }

                override fun onResponse(
                    call: Call,
                    response: Response
                ) {

                    val code = response.code
                    val responseText =
                        response.body?.string()

                    runOnUiThread {

                        if (code !in 200..299) {

                            thinkingView.text =
                                "AI server error ($code). Please try again."

                        } else {

                            try {

                                val result =
                                    JSONObject(responseText ?: "")

                                val answer = result
                                    .getJSONArray("choices")
                                    .getJSONObject(0)
                                    .getJSONObject("message")
                                    .getString("content")
                                    .trim()

                                thinkingView.text = answer

                                conversation.add(
                                    Pair("assistant", answer)
                                )

                            } catch (e: Exception) {

                                thinkingView.text =
                                    "I couldn't read the AI response. Please try again."
                            }
                        }

                        finishLoading()
                    }
                }
            }
        )
    }

    private fun finishLoading() {

        waiting = false

        sendButton.isEnabled = true
        sendButton.alpha = 1f

        status.text = "● ONLINE  |  AI CONNECTED"
        status.setTextColor(
            Color.rgb(70, 240, 170)
        )

        scroll.post {
            scroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    // UI HELPERS

    private fun rounded(
        color: Int,
        strokeColor: Int,
        strokeWidth: Int,
        radius: Int
    ): GradientDrawable {

        return GradientDrawable().apply {
            setColor(color)
            setCornerRadius(dp(radius).toFloat())
            setStroke(dp(strokeWidth), strokeColor)
        }
    }

    private fun dp(value: Int): Int {
        return (
            value * resources.displayMetrics.density
        ).toInt()
    }
}
