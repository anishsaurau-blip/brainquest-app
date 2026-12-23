package com.kwire.brainquest

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/** Full screen shown while the bell rings. Only the parent code stops it. */
class BuzzerActivity : AppCompatActivity() {

    companion object { const val ACTION_CLOSE = "com.kwire.brainquest.CLOSE_BELL" }

    private val closer = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { finish() }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun roundBg(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.parseColor("#6A4CFF"), Color.parseColor("#FF5D8F")))
        }
        fun text(s: String, size: Float, bold: Boolean = false, color: Int = Color.WHITE) = TextView(this).apply {
            text = s; textSize = size; setTextColor(color); gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(6), 0, dp(6))
        }
        root.addView(text("⏰", 72f))
        root.addView(text("Quest time is over!", 28f, true))
        val progress = if (BuzzerService.lastTotal > 0)
            "${BuzzerService.lastDone} of ${BuzzerService.lastTotal} quests done today."
        else "Today's quests are not finished."
        root.addView(text("$progress\nFinish your quests, or ask a parent to stop the bell.", 17f))

        val openQuests = Button(this).apply {
            text = "🚀  Open my quests"
            textSize = 18f; setTextColor(Color.parseColor("#1D1B3A")); isAllCaps = false
            background = roundBg(Color.parseColor("#FFD43B"), 18)
            setOnClickListener {
                startActivity(Intent(this@BuzzerActivity, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        root.addView(openQuests, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(58)).apply { topMargin = dp(18) })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(18))
            background = roundBg(Color.WHITE, 22)
        }
        card.addView(text("Parents only", 16f, true, Color.parseColor("#1D1B3A")))
        val codeBox = EditText(this).apply {
            hint = "Parent code"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            textSize = 22f; gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#1D1B3A"))
        }
        card.addView(codeBox, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        val msg = text("", 14f, false, Color.parseColor("#D6336C"))
        val stop = Button(this).apply {
            text = "Stop the bell"; textSize = 17f; isAllCaps = false; setTextColor(Color.WHITE)
            background = roundBg(Color.parseColor("#6A4CFF"), 16)
        }
        stop.setOnClickListener {
            val code = codeBox.text.toString()
            if (code.isBlank()) { msg.text = "Type the parent code."; return@setOnClickListener }
            stop.isEnabled = false; stop.text = "Checking…"
            Thread {
                val ok = Api.isParent(code)
                runOnUiThread {
                    if (ok) {
                        startService(Intent(this, BuzzerService::class.java).setAction(BuzzerService.ACTION_STOP))
                        finish()
                    } else {
                        stop.isEnabled = true; stop.text = "Stop the bell"
                        msg.text = "Wrong code (or no internet). Only a parent can stop the bell."
                        codeBox.setText("")
                    }
                }
            }.start()
        }
        card.addView(stop, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(54)).apply { topMargin = dp(10) })
        card.addView(msg)
        root.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(18) })
        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* the bell screen can't be closed with Back */ }
        })
        ContextCompat.registerReceiver(this, closer, IntentFilter(ACTION_CLOSE), ContextCompat.RECEIVER_NOT_EXPORTED)
        if (!BuzzerService.ringing) finish()
    }

    override fun onDestroy() {
        try { unregisterReceiver(closer) } catch (e: Exception) { }
        super.onDestroy()
    }
}
