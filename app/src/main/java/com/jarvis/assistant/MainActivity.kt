
package com.jarvis.assistant

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {

    private lateinit var chatBox: LinearLayout
    private lateinit var input: EditText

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

        val status = TextView(this).apply {
            text = "PERSONAL AI ASSISTANT\n● SYSTEM ONLINE"
            textSize = 14f
            setTextColor(Color.GREEN)
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 20)
        }

        val scroll = ScrollView(this)

        chatBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(5, 10, 5, 10)
        }

        scroll.addView(chatBox)

        addMessage("JARVIS", "Hello bhai! I am ready. How can I assist you?")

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

        val send = Button(this).apply {
            text = "SEND"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(0, 130, 190))
        }

        bottom.addView(input,
            LinearLayout.LayoutParams(0, -2, 1f))
        bottom.addView(send)

        send.setOnClickListener {
            val message = input.text.toString().trim()

            if (message.isNotEmpty()) {
                addMessage("YOU", message)
                addMessage("JARVIS",
                    "Message received, bhai! AI connection is coming soon.")
                input.text.clear()
            }
        }

        root.addView(title)
        root.addView(status)
        root.addView(scroll,
            LinearLayout.LayoutParams(
                -1, 0, 1f
            ))
        root.addView(bottom)

        setContentView(root)
    }

    private fun addMessage(sender: String, message: String) {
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
    }
}
