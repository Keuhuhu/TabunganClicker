package com.example.tabunganpintar

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged

/**
 * Bagikan Statistik, the app's second Activity (Teori 4 / Praktek 4).
 *
 * Rekor starts it with an explicit Intent and puts the statistics in its extras, read here with
 * getLongExtra/getStringExtra. The player picks the lines to share (CheckBox), the number
 * format (Spinner) and an optional name (EditText, validated with EditText.error). BAGIKAN hands the
 * text to Android's share chooser (implicit Intent) and returns the number of lines to Rekor with
 * setResult; KEMBALI or Back returns RESULT_CANCELED.
 *
 * The figures are a snapshot taken when the screen opened. While it is open the game Activity is
 * stopped, so its one-second tick pauses and catches up through the normal income accrual afterwards.
 */
class ShareStatsActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_BALANCE = "com.example.tabunganpintar.EXTRA_BALANCE"
        const val EXTRA_TOTAL_EARNED = "com.example.tabunganpintar.EXTRA_TOTAL_EARNED"
        const val EXTRA_INCOME = "com.example.tabunganpintar.EXTRA_INCOME"
        const val EXTRA_TAPS = "com.example.tabunganpintar.EXTRA_TAPS"
        const val EXTRA_SPINS = "com.example.tabunganpintar.EXTRA_SPINS"
        const val EXTRA_PLAYER_NAME = "com.example.tabunganpintar.EXTRA_PLAYER_NAME"
        /** Result extra: how many statistics lines were handed to the share chooser. */
        const val EXTRA_SHARED_LINES = "com.example.tabunganpintar.EXTRA_SHARED_LINES"

        /** Spinner positions in R.array.share_number_formats. */
        private const val FORMAT_FULL = 0
    }

    private lateinit var nameField: EditText
    private lateinit var formatSpinner: Spinner
    private lateinit var preview: TextView
    private lateinit var dataError: TextView
    private lateinit var sendButton: PixelButton
    /** Each statistics line: its CheckBox and how to write it with a money formatter. */
    private lateinit var lines: List<Pair<CheckBox, StatLine>>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Closing (KEMBALI, BAGIKAN or Back) drops this screen away like a back-stack screen; see finish() below API 34.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && motionEnabled(this)) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, R.anim.screen_pop_enter, R.anim.screen_pop_exit)
        }
        enableEdgeToEdge()
        setContentView(R.layout.activity_share_stats)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.shareRoot)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // 1) Read the data the Intent brought along; the defaults only apply if an extra is missing.
        val balance = intent.getLongExtra(EXTRA_BALANCE, 0L)
        val totalEarned = intent.getLongExtra(EXTRA_TOTAL_EARNED, 0L)
        val income = intent.getLongExtra(EXTRA_INCOME, 0L)
        val taps = intent.getLongExtra(EXTRA_TAPS, 0L)
        val spins = intent.getLongExtra(EXTRA_SPINS, 0L)
        val playerName = intent.getStringExtra(EXTRA_PLAYER_NAME) ?: ""

        val content = findViewById<LinearLayout>(R.id.shareContent)
        addTitle(LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }.also { content.addView(it, 0) },
            this, getString(R.string.stats_share_button), getString(R.string.share_screen_subtitle), Sprites.TAB_STATS)
        findViewById<View>(R.id.sharePanelName).background = sectionFrame(this, R.color.cyan)
        findViewById<View>(R.id.sharePanelData).background = sectionFrame(this, R.color.gold)
        findViewById<View>(R.id.sharePanelPreview).background = sectionFrame(this, R.color.violet)
        preview = findViewById<TextView>(R.id.tvSharePreview).apply {
            background = insetFrame(this@ShareStatsActivity)
            val unit = pixelUnit()
            setPadding(unit * 4, unit * 3, unit * 4, unit * 3)
        }
        dataError = findViewById(R.id.tvShareDataError)

        // 2) EditText: an optional name, prefilled from the extra.
        nameField = findViewById<EditText>(R.id.etShareName).apply {
            stylePixelField()
            if (savedInstanceState == null) setText(playerName)
            doAfterTextChanged {
                error = null
                updatePreview()
            }
        }

        // 3) CheckBoxes: any number of lines.
        lines = listOf(
            findViewById<CheckBox>(R.id.cbShareBalance) to StatLine { money -> getString(R.string.share_balance, money(balance)) },
            findViewById<CheckBox>(R.id.cbShareTotalEarned) to StatLine { money -> getString(R.string.share_total_earned, money(totalEarned)) },
            findViewById<CheckBox>(R.id.cbShareIncome) to StatLine { money -> getString(R.string.share_income, money(income)) },
            findViewById<CheckBox>(R.id.cbShareTaps) to StatLine { getString(R.string.share_taps, taps) },
            findViewById<CheckBox>(R.id.cbShareSpins) to StatLine { getString(R.string.share_spins, spins) }
        )
        lines.forEach { (box, _) ->
            if (savedInstanceState == null) box.isChecked = true
            box.setOnCheckedChangeListener { _, _ -> updatePreview() }
        }

        // 4) Spinner: one format from the string-array, delivered to the Spinner by an ArrayAdapter.
        formatSpinner = findViewById<Spinner>(R.id.spShareFormat).apply { stylePixelSpinner() }
        ArrayAdapter.createFromResource(this, R.array.share_number_formats, R.layout.item_spinner).also { adapter ->
            adapter.setDropDownViewResource(R.layout.item_spinner_dropdown)
            formatSpinner.adapter = adapter
        }
        formatSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = updatePreview()
            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        // Both keys get their look from styles.xml (Ghost, and Primary in cyan) in activity_share_stats.xml.
        findViewById<PixelButton>(R.id.btnShareBack).apply {
            setOnClickListener {
                animateButtonPress(this@ShareStatsActivity, it)
                setResult(RESULT_CANCELED)
                finish()
            }
        }
        sendButton = findViewById<PixelButton>(R.id.btnShareSend).apply {
            setOnClickListener {
                animateButtonPress(this@ShareStatsActivity, it)
                share()
            }
        }
        updatePreview()
    }

    private fun checkedLines() = lines.filter { (box, _) -> box.isChecked }

    private fun moneyFormat(): (Long) -> String =
        if (formatSpinner.selectedItemPosition == FORMAT_FULL) ::formatMoney else ::formatCompactMoney

    /** The text the share chooser will receive, from the current choices. */
    private fun shareText(): String {
        val money = moneyFormat()
        val name = nameField.text.toString().trim()
        return buildString {
            appendLine(getString(R.string.share_heading))
            if (name.isNotEmpty()) appendLine(getString(R.string.share_player_line, name))
            checkedLines().forEach { (_, line) -> appendLine(line.write(money)) }
            append(getString(R.string.share_virtual_note))
        }
    }

    private fun updatePreview() {
        if (!::lines.isInitialized || !::formatSpinner.isInitialized) return
        val anyChecked = checkedLines().isNotEmpty()
        dataError.visibility = if (anyChecked) View.GONE else View.VISIBLE
        sendButton.isEnabled = anyChecked
        preview.text = shareText()
    }

    /** Checks the input like Praktek 4's formValid(): the first problem gets an error and the focus. */
    private fun formValid(): Boolean {
        nameField.error = null
        val name = nameField.text.toString().trim()
        if (name.isNotEmpty() && !OnlineRecordSection.NICKNAME_PATTERN.matches(name)) {
            nameField.error = getString(R.string.online_nickname_invalid)
            nameField.requestFocus()
            return false
        }
        if (checkedLines().isEmpty()) {
            dataError.visibility = View.VISIBLE
            return false
        }
        return true
    }

    private fun share() {
        if (!formValid()) return
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText())
        }
        try {
            startActivity(Intent.createChooser(sendIntent, getString(R.string.stats_share_chooser)))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.share_no_app, Toast.LENGTH_SHORT).show()
            return
        }
        // Hand the result back to Rekor and close; the chooser stays open above the game.
        setResult(RESULT_OK, Intent().putExtra(EXTRA_SHARED_LINES, checkedLines().size))
        finish()
    }

    /** Below API 34 the closing animation is set here; from 34 onCreate registers it once. */
    override fun finish() {
        super.finish()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE && motionEnabled(this)) {
            @Suppress("DEPRECATION")
            overridePendingTransition(R.anim.screen_pop_enter, R.anim.screen_pop_exit)
        }
    }
}

/** One statistics line of the shared text, written with the chosen money formatter. */
private fun interface StatLine {
    fun write(money: (Long) -> String): String
}
