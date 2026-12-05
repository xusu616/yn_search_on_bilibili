package com.yn.bilisearchunlock

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.text.method.LinkMovementMethod
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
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

        content.addView(titleTextView(R.string.app_name, 26f, Color.rgb(20, 24, 35)))
        content.addView(
            paragraphTextView(R.string.main_instructions).apply {
                setPadding(0, dp(24), 0, 0)
            },
        )

        lateinit var fallbackSwitch: Switch
        val searchSwitch = settingSwitch(
            titleRes = R.string.search_enabled_title,
            checked = SettingsStore.searchEnabled(this),
        ) { enabled ->
            SettingsStore.setSearchEnabled(this, enabled)
            fallbackSwitch.isEnabled = enabled
        }

        fallbackSwitch = settingSwitch(
            titleRes = R.string.fallback_enabled_title,
            checked = SettingsStore.fallbackEnabled(this),
        ) { enabled ->
            SettingsStore.setFallbackEnabled(this, enabled)
        }
        fallbackSwitch.isEnabled = searchSwitch.isChecked

        content.addView(
            settingBlock(
                searchSwitch,
                getString(R.string.search_enabled_summary),
            ),
        )
        content.addView(
            settingBlock(
                fallbackSwitch,
                getString(R.string.fallback_enabled_summary),
            ),
        )
        content.addView(
            paragraphTextView(R.string.settings_hint).apply {
                setPadding(0, dp(24), 0, 0)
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

    private fun titleTextView(textRes: Int, size: Float, color: Int): TextView {
        return TextView(this).apply {
            text = getString(textRes)
            textSize = size
            setTextColor(color)
            gravity = Gravity.START
        }
    }

    private fun paragraphTextView(textRes: Int): TextView {
        return TextView(this).apply {
            text = getString(textRes)
            textSize = 16f
            setTextColor(Color.rgb(55, 61, 72))
            setLineSpacing(0f, 1.35f)
            movementMethod = LinkMovementMethod.getInstance()
        }
    }

    private fun settingSwitch(
        titleRes: Int,
        checked: Boolean,
        onChanged: (Boolean) -> Unit,
    ): Switch {
        val density = resources.displayMetrics.density
        return Switch(this).apply {
            text = getString(titleRes)
            textSize = 17f
            isChecked = checked
            setPadding(0, (12 * density).toInt(), 0, (12 * density).toInt())
            setOnCheckedChangeListener { _, enabled -> onChanged(enabled) }
        }
    }

    private fun settingBlock(switch: Switch, summary: String): LinearLayout {
        val density = resources.displayMetrics.density
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, (20 * density).toInt(), 0, 0)
            addView(switch)
            addView(
                TextView(this@MainActivity).apply {
                    text = summary
                    textSize = 14f
                    setTextColor(Color.rgb(105, 110, 120))
                    setLineSpacing(0f, 1.25f)
                    setPadding(
                        (12 * density).toInt(),
                        0,
                        (12 * density).toInt(),
                        0,
                    )
                },
            )
        }
    }
}
