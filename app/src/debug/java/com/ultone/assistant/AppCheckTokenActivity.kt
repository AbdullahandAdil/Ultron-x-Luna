
package com.ultone.assistant

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.firebase.appcheck.FirebaseAppCheck

class AppCheckTokenActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var tokenText: TextView
    private lateinit var copyButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 32, 24, 32)
            setBackgroundColor(Color.rgb(8, 11, 20))
        }

        val title = TextView(this).apply {
            text = "ULTRON x LUNA"
            textSize = 25f
            setTextColor(Color.rgb(220, 180, 90))
            gravity = Gravity.CENTER
        }

        statusText = TextView(this).apply {
            text = "Generating Firebase Debug Token..."
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }

        tokenText = TextView(this).apply {
            textSize = 11f
            setTextColor(Color.rgb(100, 220, 190))
            setTextIsSelectable(true)
            setPadding(12, 12, 12, 12)
        }

        copyButton = Button(this).apply {
            text = "Copy Debug Token"
            isEnabled = false
            setOnClickListener {
                val token = tokenText.text.toString()
                if (token.isNotBlank()) {
                    val clipboard =
                        getSystemService(Context.CLIPBOARD_SERVICE)
                            as ClipboardManager

                    clipboard.setPrimaryClip(
                        ClipData.newPlainText(
                            "Firebase Debug Token",
                            token
                        )
                    )

                    Toast.makeText(
                        this@AppCheckTokenActivity,
                        "Token copied",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        val scrollView = ScrollView(this).apply {
            addView(
                tokenText,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        root.addView(title)
        root.addView(statusText)
        root.addView(
            scrollView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        root.addView(copyButton)

        setContentView(root)

        generateToken()
    }

    private fun generateToken() {
        FirebaseAppCheck.getInstance()
            .getAppCheckToken(true)
            .addOnSuccessListener { result ->
                tokenText.text = result.token
                statusText.text =
                    "Debug Token Generated Successfully"
                copyButton.isEnabled = true
            }
            .addOnFailureListener { error ->
                statusText.text =
                    "Token generation failed:\n${error.message}"
            }
    }
}
