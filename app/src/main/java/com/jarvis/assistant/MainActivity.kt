
package com.jarvis.assistant

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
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
    private lateinit var sendButton: Button
    private lateinit var scroll: ScrollView
    private lateinit var status: TextView

    private val client = OkHttpClient()

    private val conversation =
        mutableListOf<Pair<String, String>>()

    private var waiting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 25, 20, 15)
            setBackgroundColor(Color.rgb(7, 17, 31))
        }

        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 30f
            setTextColor(Color.rgb(0, 200, 255))
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            text = "PERSONAL AI ASSISTANT\n● SYSTEM ONLINE"
            textSize = 14f
            setTextColor(Color.GREEN)
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 20)
        }

        scroll = ScrollView(this)

        chatBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(5, 10, 5, 10)
        }

        scroll.addView(chatBox)

        addMessage(
            "JARVIS",
            "Hello bhai! I am JARVIS 2.0. Your AI brain is ready. Ask me anything!"
        )

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        input = EditText(this).apply {
            hint = "Message JARVIS..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 15f
            setSingleLine(true)
            setPadding(12, 10, 12, 10)
            setBackgroundColor(Color.rgb(20, 35, 52))
        }

        sendButton = Button(this).apply {
            text = "SEND"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(0, 130, 190))
        }

        bottom.addView(
            input,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        bottom.addView(sendButton)

        sendButton.setOnClickListener {
            sendMessage()
        }

        root.addView(title)
        root.addView(status)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        root.addView(bottom)

        setContentView(root)
    }

    private fun sendMessage() {

        if (waiting) return

        val question = input.text.toString().trim()

        if (question.isEmpty()) return

        val apiKey = BuildConfig.OPENROUTER_API_KEY

        if (apiKey.isBlank()) {
            addMessage(
                "JARVIS",
                "API key missing. Please check GitHub Actions Secret."
            )
            return
        }

        input.text.clear()

        addMessage("YOU", question)

        conversation.add(Pair("user", question))

        waiting = true
        sendButton.isEnabled = false
        sendButton.text = "WAIT..."
        status.text = "● JARVIS IS THINKING..."

        val thinkingView = addMessage(
            "JARVIS",
            "Thinking..."
        )

        val messages = JSONArray()

        messages.put(
            JSONObject()
                .put("role", "system")
                .put(
                    "content",
                    """
                    You are JARVIS, a personal AI assistant.
                    Address the user as bhai when appropriate.
                    Reply in Hindi, Hinglish or English based
                    on the language used by the user.
                    Give helpful, clear and accurate answers.
                    Never pretend to perform phone actions
                    unless they are actually available.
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
                    thinkingView.text =
                        "JARVIS\nConnection failed: ${e.message}"

                    finishLoading()
                }
            }

            override fun onResponse(
                call: Call,
                response: Response
            ) {
                val responseText = response.body?.string()

                runOnUiThread {

                    if (!response.isSuccessful) {

                        thinkingView.text =
                            "JARVIS\nAI error (${response.code}). Please try again."

                    } else {

                        try {
                            val result = JSONObject(responseText ?: "")
                            val answer = result
                                .getJSONArray("choices")
                                .getJSONObject(0)
                                .getJSONObject("message")
                                .getString("content")

                            thinkingView.text =
                                "JARVIS\n${answer.trim()}"

                            conversation.add(
                                Pair("assistant", answer.trim())
                            )

                        } catch (e: Exception) {

                            thinkingView.text =
                                "JARVIS\nCould not read AI response. Please try again."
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
        sendButton.text = "SEND"
        status.text = "● SYSTEM ONLINE"
        scroll.post {
            scroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun addMessage(
        sender: String,
        message: String
    ): TextView {

        val text = TextView(this).apply {
            this.text = "$sender\n$message"
            textSize = 16f

            setTextColor(
                if (sender == "JARVIS")
                    Color.rgb(0, 200, 255)
                else Color.WHITE
            )

            setPadding(12, 12, 12, 12)
        }

        chatBox.addView(text)

        scroll.post {
            scroll.fullScroll(View.FOCUS_DOWN)
        }

        return text
    }
}
