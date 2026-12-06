package ee.local.go3tvplus.tclredirect

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.provider.Settings
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.io.IOException
import java.util.concurrent.Executors

class SetupActivity : Activity() {
    private val executor = Executors.newSingleThreadExecutor()
    private lateinit var status: TextView
    private lateinit var startButton: Button
    private lateinit var restoreButton: Button
    private lateinit var yamahaButton: Button
    private val profile by lazy { RedirectProfile.current() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        setContentView(createContent())

        val configured = AdbRedirectManager(this).isConfigured
        status.text = if (configured) {
            getString(R.string.status_configured)
        } else {
            getString(R.string.status_ready)
        }
        if (profile.usesSystemAccessibilitySettings) {
            status.text = "Luba Androidi juurdepääsetavuse seadetes Go3 Air nupusuunaja. Algse nupu taastamiseks lülita sama teenus välja. Netflix jääb alles."
        }
        startButton.requestFocus()
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun createContent(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(112), dp(72), dp(112), dp(72))
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(4, 19, 39), Color.rgb(10, 53, 96)),
            )
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.brand_name)
            textSize = 20f
            setTextColor(Color.rgb(98, 168, 255))
            typeface = Typeface.DEFAULT_BOLD
        })
        root.addView(TextView(this).apply {
            text = profile.title
            textSize = 38f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(10), 0, 0)
        })
        root.addView(TextView(this).apply {
            text = profile.description
            textSize = 19f
            setTextColor(Color.rgb(203, 220, 239))
            setPadding(0, dp(14), 0, 0)
        })

        status = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.WHITE)
            setPadding(dp(20), dp(16), dp(20), dp(16))
            background = roundedBackground(Color.rgb(9, 35, 64), dp(14).toFloat())
        }
        root.addView(
            status,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(32)
            },
        )

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.START
        }
        startButton = actionButton(getString(R.string.action_setup)).apply {
            if (profile.usesSystemAccessibilitySettings) text = "Ava juurdepääsetavus"
            setOnClickListener { startRedirect() }
        }
        restoreButton = actionButton(getString(R.string.action_restore)).apply {
            text = getString(R.string.action_restore, profile.sourceButtonName)
            setOnClickListener { restoreRedirect() }
        }
        buttons.addView(startButton)
        buttons.addView(
            restoreButton,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(58)).apply {
                marginStart = dp(16)
            },
        )
        if (YamahaSettings.supportsDevice(this)) {
            yamahaButton = actionButton("").apply { setOnClickListener { configureYamaha() } }
            updateYamahaButton()
            buttons.addView(
                yamahaButton,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(58)).apply {
                    marginStart = dp(16)
                },
            )
        }
        root.addView(
            buttons,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(24)
            },
        )
        return root
    }

    private fun updateYamahaButton() {
        yamahaButton.setText(
            if (YamahaSettings.selection(this) == null) R.string.yamaha_disabled else R.string.yamaha_enabled,
        )
    }

    private fun configureYamaha() {
        val preferences = YamahaSettings.preferences(this)
        val input = EditText(this).apply {
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setHint(R.string.yamaha_ip_hint)
            setText(preferences.getString(YamahaSettings.HOST, ""))
        }
        val message = TextView(this).apply { setText(R.string.yamaha_instructions) }
        val find = Button(this).apply { setText(R.string.yamaha_find) }
        val fields = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), 0, dp(24), 0)
            addView(message)
            addView(find)
            addView(input)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.yamaha_title)
            .setView(fields)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(R.string.yamaha_disable) { _, _ ->
                YamahaSettings.disable(this)
                updateYamahaButton()
            }
            .setPositiveButton(R.string.yamaha_enable, null)
            .create()
        dialog.show()
        val save = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        fun setBusy(busy: Boolean, text: Int) {
            find.isEnabled = !busy
            save.isEnabled = !busy
            input.isEnabled = !busy
            message.setText(text)
        }
        fun pair(receiver: YamahaDiscovery.Receiver) {
            YamahaSettings.pair(this, receiver)
            updateYamahaButton()
            dialog.dismiss()
        }
        find.setOnClickListener {
            setBusy(true, R.string.yamaha_searching)
            executor.execute {
                val found = try {
                    YamahaDiscovery.find(this)
                } catch (_: IOException) {
                    emptyList()
                }
                runOnUiThread {
                    if (!dialog.isShowing || isDestroyed) return@runOnUiThread
                    if (found.isEmpty()) {
                        setBusy(false, R.string.yamaha_search_empty)
                    } else {
                        setBusy(false, R.string.yamaha_instructions)
                        val labels = found.map { getString(R.string.yamaha_found_label, it.name, it.host) }
                        AlertDialog.Builder(this)
                            .setTitle(R.string.yamaha_choose)
                            .setItems(labels.toTypedArray()) { _, index -> pair(found[index]) }
                            .setNegativeButton(android.R.string.cancel, null)
                            .show()
                    }
                }
            }
        }
        save.setOnClickListener {
            val host = input.text.toString().trim()
            if (!YamahaSettings.isPrivateIpv4(host)) {
                input.error = getString(R.string.yamaha_invalid_ip)
                return@setOnClickListener
            }
            setBusy(true, R.string.yamaha_checking)
            executor.execute {
                val serial = try {
                    YamahaClient(host).serial()
                } catch (_: IOException) {
                    null
                }
                runOnUiThread {
                    if (!dialog.isShowing || isDestroyed) return@runOnUiThread
                    if (serial == null) {
                        setBusy(false, R.string.yamaha_not_found)
                    } else {
                        pair(YamahaDiscovery.Receiver(host, serial, "R-N301"))
                    }
                }
            }
        }
    }

    private fun actionButton(label: String): Button = Button(this).apply {
        text = label
        textSize = 17f
        isAllCaps = false
        minHeight = dp(58)
        setTextColor(Color.WHITE)
        setPadding(dp(26), 0, dp(26), 0)
        backgroundTintList = android.content.res.ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_focused), intArrayOf()),
            intArrayOf(Color.rgb(22, 117, 209), Color.rgb(11, 49, 92)),
        )
    }

    private fun startRedirect() {
        if (profile.usesSystemAccessibilitySettings) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        setBusy(true, getString(R.string.status_connecting))
        executor.execute {
            val result = runCatching { AdbRedirectManager(this).ensureRedirect(90) }
            runOnUiThread {
                result.onSuccess {
                    RedirectScheduler.schedule(this)
                    status.text = getString(R.string.status_running, profile.sourceButtonName)
                }.onFailure {
                    status.text = getString(R.string.status_setup_failed, it.message ?: it.javaClass.simpleName)
                }
                setBusy(false)
            }
        }
    }

    private fun restoreRedirect() {
        if (profile.usesSystemAccessibilitySettings) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        setBusy(true, getString(R.string.status_restoring, profile.deviceName, profile.sourceButtonName))
        executor.execute {
            val result = runCatching { AdbRedirectManager(this).restoreOriginalButton(20) }
            runOnUiThread {
                result.onSuccess {
                    RedirectScheduler.cancel(this)
                    status.text = getString(R.string.status_restored, profile.deviceName, profile.sourceButtonName)
                }.onFailure {
                    status.text = getString(R.string.status_restore_failed, it.message ?: it.javaClass.simpleName)
                }
                setBusy(false)
            }
        }
    }

    private fun setBusy(busy: Boolean, message: String? = null) {
        startButton.isEnabled = !busy
        restoreButton.isEnabled = !busy
        if (message != null) status.text = message
    }

    private fun roundedBackground(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
