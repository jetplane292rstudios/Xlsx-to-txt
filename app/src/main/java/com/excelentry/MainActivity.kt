package com.excelentry

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.animation.OvershootInterpolator
import android.widget.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private var source: Uri? = null
    private var output = ""
    private var count = 0
    private var outName = "workden_report.txt"
    private lateinit var status: TextView
    private lateinit var fileLabel: TextView
    private lateinit var go: Button
    private lateinit var fName: EditText
    private lateinit var fEmail: EditText
    private lateinit var fMobile: EditText
    private lateinit var fUid: EditText
    private lateinit var fDate: EditText
    private lateinit var fStart: EditText
    private lateinit var fEnd: EditText
    private lateinit var fGen: EditText
    private lateinit var fReward: EditText
    private lateinit var fRow: EditText

    private val dark get() = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    private val bgColor get() = if (dark) 0xFF0E1124.toInt() else 0xFFEAEEFA.toInt()
    private val cardColor get() = if (dark) 0xFF1A1F3C.toInt() else Color.WHITE
    private val fieldColor get() = if (dark) 0xFF262C52.toInt() else 0xFFEEF1FB.toInt()
    private val txtColor get() = if (dark) Color.WHITE else 0xFF1A1F3C.toInt()
    private val subColor get() = if (dark) 0xFF9AA0C8.toInt() else 0xFF6B7194.toInt()
    private val accent = 0xFF6C63FF.toInt()
    private val accent2 = 0xFF38BDF8.toInt()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
    private fun gradient(r: Int) = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(accent, accent2))
        .apply { cornerRadius = dp(r).toFloat() }

    private fun spaced(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { setMargins(0, 0, 0, dp(16)) }

    private fun card(title: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(cardColor, 22)
        setPadding(dp(18), dp(16), dp(18), dp(18))
        elevation = dp(10).toFloat()
        layoutParams = spaced()
        addView(TextView(context).apply {
            text = title; textSize = 17f; typeface = Typeface.DEFAULT_BOLD; setTextColor(accent)
        })
    }

    private fun field(parent: LinearLayout, label: String, value: String = "", hint: String = "",
                      type: Int = InputType.TYPE_CLASS_TEXT): EditText {
        parent.addView(TextView(this).apply {
            text = label; textSize = 12f; setTextColor(subColor); setPadding(dp(4), dp(12), 0, dp(4))
        })
        val e = EditText(this).apply {
            setText(value); this.hint = hint; inputType = type; setSingleLine()
            setTextColor(txtColor); setHintTextColor(subColor); textSize = 15f
            background = rounded(fieldColor, 12); setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        parent.addView(e)
        return e
    }

    private fun press3d(v: View) {
        v.cameraDistance = 16000f
        v.setOnTouchListener { view, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.96f).scaleY(0.96f).rotationX(10f).setDuration(110).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.animate().scaleX(1f).scaleY(1f).rotationX(0f)
                    .setDuration(260).setInterpolator(OvershootInterpolator()).start()
            }
            false
        }
    }

    private fun button(label: String, filled: Boolean) = Button(this).apply {
        text = label; isAllCaps = false; textSize = 16f; typeface = Typeface.DEFAULT_BOLD
        stateListAnimator = null
        setTextColor(if (filled) Color.WHITE else accent)
        background = if (filled) gradient(16) else rounded(fieldColor, 16)
        elevation = dp(8).toFloat()
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, dp(54)).apply { setMargins(0, dp(10), 0, dp(6)) }
        press3d(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("p", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(28))
        }

        val icon = ImageView(this).apply {
            setImageResource(R.drawable.icon); layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))
            cameraDistance = 16000f
        }
        ObjectAnimator.ofFloat(icon, "translationY", 0f, -dp(6).toFloat()).apply {
            duration = 1500; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE; start()
        }
        ObjectAnimator.ofFloat(icon, "rotationY", -14f, 14f).apply {
            duration = 2600; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE; start()
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = gradient(26); setPadding(dp(20), dp(18), dp(20), dp(18))
            elevation = dp(14).toFloat(); layoutParams = spaced()
            addView(icon)
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(16), 0, 0, 0)
                addView(TextView(context).apply {
                    text = "Excel Entry Generator"; textSize = 20f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
                })
                addView(TextView(context).apply {
                    text = "WorkDen task report maker"; textSize = 13f; setTextColor(0xCCFFFFFF.toInt())
                })
            })
        }

        val cFile = card("1  Excel file")
        val pick = button("Choose Excel file (.xlsx)", false)
        fileLabel = TextView(this).apply { text = "No file selected"; textSize = 14f; setTextColor(subColor) }
        cFile.addView(pick); cFile.addView(fileLabel)

        val cUser = card("2  User details")
        fName = field(cUser, "Full name", prefs.getString("name", "Durgesh")!!)
        fEmail = field(cUser, "Email address", prefs.getString("email", "dgaud778@gmail.com")!!,
            type = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        fMobile = field(cUser, "Mobile number", prefs.getString("mobile", "9120599914")!!, type = InputType.TYPE_CLASS_PHONE)
        fUid = field(cUser, "User ID", prefs.getString("uid", "dgaud778@gmail.com")!!)

        val cTask = card("3  Task details")
        fDate = field(cTask, "Date (from file name, editable)", hint = "DD/MM/YYYY")
        fStart = field(cTask, "Start time", hint = "10:30:00 am")
        fEnd = field(cTask, "End time", hint = "11:45:00 am")
        fGen = field(cTask, "Generated time (optional)", hint = "Empty = end time + up to 5 min")
        fReward = field(cTask, "Reward amount", prefs.getString("reward", "₹400")!!)

        val cRows = card("4  Entries")
        fRow = field(cRows, "Starting row (2-151)", "2", type = InputType.TYPE_CLASS_NUMBER)

        go = button("Generate and save report", true)
        status = TextView(this).apply { textSize = 15f; setTextColor(subColor); gravity = Gravity.CENTER; setPadding(0, dp(8), 0, 0) }
        listOf(header, cFile, cUser, cTask, cRows, go, status).forEach { root.addView(it) }
        setContentView(ScrollView(this).apply { setBackgroundColor(bgColor); fitsSystemWindows = true; addView(root) })

        listOf(header, cFile, cUser, cTask, cRows, go, status).forEachIndexed { i, v ->
            v.alpha = 0f; v.translationY = dp(60).toFloat(); v.rotationX = -18f; v.cameraDistance = 16000f
            v.animate().alpha(1f).translationY(0f).rotationX(0f).setStartDelay(i * 90L).setDuration(600)
                .setInterpolator(OvershootInterpolator(0.8f)).start()
        }

        pick.setOnClickListener {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), 1)
        }
        go.setOnClickListener { run() }
    }

    private fun displayName(uri: Uri): String = runCatching {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null
        }
    }.getOrNull() ?: ""

    private fun run() {
        val uri = source ?: return say("Please choose an Excel file first.")
        val start = fRow.text.toString().toIntOrNull() ?: return say("Enter a starting row.")
        val date = runCatching { LocalDate.parse(fDate.text.toString().trim(), DateTimeFormatter.ofPattern("d/M/uuuu", Locale.US)) }
            .getOrNull() ?: return say("Date must look like 15/12/2026.")
        val s = parseTime(fStart.text.toString()) ?: return say("Start time must look like 10:30:00 am.")
        val e = parseTime(fEnd.text.toString()) ?: return say("End time must look like 11:45:00 am.")
        val gText = fGen.text.toString().trim()
        val g = if (gText.isEmpty()) null else (parseTime(gText) ?: return say("Generated time must look like 11:48:20 am."))
        getSharedPreferences("p", MODE_PRIVATE).edit()
            .putString("name", fName.text.toString()).putString("email", fEmail.text.toString())
            .putString("mobile", fMobile.text.toString()).putString("uid", fUid.text.toString())
            .putString("reward", fReward.text.toString()).apply()
        val meta = Meta(fName.text.toString().trim(), fEmail.text.toString().trim(), fMobile.text.toString().trim(),
            fUid.text.toString().trim(), date, s, e, g, fReward.text.toString().trim())
        go.isEnabled = false
        say("Working…")
        thread {
            val result = runCatching {
                val (entries, n) = contentResolver.openInputStream(uri)!!.use { generate(it, start) }
                buildReport(meta, entries, n) to n
            }
            runOnUiThread {
                go.isEnabled = true
                result.onSuccess { (text, n) ->
                    output = text; count = n
                    outName = "workden_report_${date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy", Locale.US))}.txt"
                    startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("text/plain").putExtra(Intent.EXTRA_TITLE, outName), 2)
                }.onFailure { say("Could not generate: ${it.message}") }
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        if (requestCode == 1) {
            source = uri
            val name = displayName(uri)
            fileLabel.text = name.ifEmpty { "Excel file selected" }
            fDate.setText(fmtDate(dateFromName(name) ?: LocalDate.now()))
            say("Excel file selected.")
        } else {
            runCatching { contentResolver.openOutputStream(uri)!!.use { it.write(output.toByteArray()) } }
                .onSuccess { say("Saved $count entries.") }
                .onFailure { say("Could not save: ${it.message}") }
        }
    }

    private fun say(message: String) { status.text = message }
}
