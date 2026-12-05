package com.yn.bilisearchunlock

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(32))
            setBackgroundColor(Color.WHITE)
        }

        content.addView(
            TextView(this).apply {
                text = getString(R.string.app_name)
                textSize = 26f
                setTextColor(Color.rgb(20, 24, 35))
                gravity = Gravity.START
            },
        )

        content.addView(
            TextView(this).apply {
                text = getString(R.string.main_instructions)
                textSize = 16f
                setTextColor(Color.rgb(55, 61, 72))
                setLineSpacing(0f, 1.35f)
                setPadding(0, dp(28), 0, 0)
                movementMethod = LinkMovementMethod.getInstance()
            },
        )

        setContentView(
            ScrollView(this).apply {
                addView(
                    content,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ),
                )
            },
        )
    }
}
