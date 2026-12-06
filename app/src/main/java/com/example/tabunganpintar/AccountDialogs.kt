package com.example.tabunganpintar

import android.content.DialogInterface
import android.text.method.HideReturnsTransformationMethod
import android.text.method.PasswordTransformationMethod
import android.util.Patterns
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.tabunganpintar.online.OnlineAccount
import com.example.tabunganpintar.online.OnlineResult
import com.example.tabunganpintar.online.SessionManager
import com.example.tabunganpintar.online.runOnline
import kotlinx.coroutines.launch

/**
 * Account dialogs for Rekor Online, built on res/layout/dialog_account.xml (EditText fields). Input is
 * checked here first; the server's answer is shown in the dialog, which stays open on errors so the
 * player can correct and try again.
 */
internal object AccountDialogs {
    private enum class Mode { SIGN_IN, SIGN_UP, RESET, NEW_PASSWORD }

    fun showSignIn(activity: AppCompatActivity) = show(activity, Mode.SIGN_IN, null)

    fun showSignUp(activity: AppCompatActivity) = show(activity, Mode.SIGN_UP, null)

    /** After a reset-password link: the account is signed in for the moment and picks a new password. */
    fun showNewPassword(activity: AppCompatActivity) = show(activity, Mode.NEW_PASSWORD, null)

    private fun show(activity: AppCompatActivity, mode: Mode, prefillEmail: String?) {
        val view = activity.layoutInflater.inflate(R.layout.dialog_account, null)
        val note = view.findViewById<TextView>(R.id.accountNote)
        val email = view.findViewById<EditText>(R.id.accountEmail)
        val password = view.findViewById<EditText>(R.id.accountPassword)
        val repeat = view.findViewById<EditText>(R.id.accountPasswordRepeat)
        val passwordRow = view.findViewById<View>(R.id.accountPasswordRow)
        val showPassword = view.findViewById<ImageButton>(R.id.accountShowPassword)
        val remember = view.findViewById<CheckBox>(R.id.accountRemember)
        val message = view.findViewById<TextView>(R.id.accountMessage)
        listOf(email, password, repeat).forEach { it.stylePixelField() }

        fun showNote(@StringRes text: Int) {
            note.setText(text)
            note.visibility = View.VISIBLE
        }
        when (mode) {
            Mode.SIGN_IN -> {
                repeat.visibility = View.GONE
                remember.isChecked = SessionManager.remember(activity)
            }
            Mode.SIGN_UP -> showNote(R.string.online_sign_up_note)
            Mode.RESET -> {
                passwordRow.visibility = View.GONE
                repeat.visibility = View.GONE
                showNote(R.string.online_reset_note)
            }
            Mode.NEW_PASSWORD -> {
                email.visibility = View.GONE
                password.setHint(R.string.online_new_password_hint)
                showNote(R.string.online_new_password_note)
            }
        }
        // Ingat saya belongs to signing in; other modes sign in later through an email link.
        if (mode != Mode.SIGN_IN) remember.visibility = View.GONE
        prefillEmail?.let(email::setText)

        // The eye ImageButton shows or hides what was typed in both password fields.
        var passwordShown = false
        showPassword.setOnClickListener {
            passwordShown = !passwordShown
            val method = if (passwordShown) HideReturnsTransformationMethod.getInstance() else PasswordTransformationMethod.getInstance()
            for (field in listOf(password, repeat)) {
                field.transformationMethod = method
                field.setSelection(field.text.length)
            }
            showPassword.setImageResource(if (passwordShown) R.drawable.ic_eye_off_pixel else R.drawable.ic_eye_pixel)
            showPassword.contentDescription =
                activity.getString(if (passwordShown) R.string.online_hide_password else R.string.online_show_password)
        }

        val title = when (mode) {
            Mode.SIGN_IN -> R.string.online_dialog_sign_in_title
            Mode.SIGN_UP -> R.string.online_dialog_sign_up_title
            Mode.RESET -> R.string.online_dialog_reset_title
            Mode.NEW_PASSWORD -> R.string.online_dialog_new_password_title
        }
        val positive = when (mode) {
            Mode.SIGN_IN -> R.string.online_sign_in
            Mode.SIGN_UP -> R.string.online_sign_up
            Mode.RESET -> R.string.online_send_link
            Mode.NEW_PASSWORD -> R.string.online_save
        }
        val builder = pixelDialogBuilder(activity)
            .setTitle(title)
            .setView(view)
            .setPositiveButton(positive, null)
            .setNegativeButton(R.string.online_cancel, null)
        if (mode == Mode.SIGN_IN) builder.setNeutralButton(R.string.online_forgot_password, null)
        val dialog = builder.create()

        fun say(text: String, colorId: Int) {
            message.text = text
            message.setTextColor(activity.getColor(colorId))
            message.visibility = View.VISIBLE
        }

        dialog.setOnShowListener {
            val positiveButton = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            // Replaces the default listener so a failed attempt keeps the dialog open.
            positiveButton.setOnClickListener {
                val emailText = email.text.toString().trim()
                val passwordText = password.text.toString()
                val problem = validate(mode, emailText, passwordText, repeat.text.toString())
                if (problem != null) {
                    say(problem.let { (res, arg) -> if (arg == null) activity.getString(res) else activity.getString(res, arg) }, R.color.red)
                    return@setOnClickListener
                }
                positiveButton.isEnabled = false
                say(activity.getString(R.string.online_working), R.color.muted)
                activity.lifecycleScope.launch {
                    val result = runOnline {
                        when (mode) {
                            Mode.SIGN_IN -> OnlineAccount.signIn(emailText, passwordText).let { false }
                            Mode.SIGN_UP -> OnlineAccount.signUp(emailText, passwordText)
                            Mode.RESET -> OnlineAccount.sendPasswordReset(emailText).let { false }
                            Mode.NEW_PASSWORD -> OnlineAccount.updatePassword(passwordText).let { false }
                        }
                    }
                    positiveButton.isEnabled = true
                    when (result) {
                        is OnlineResult.Failure -> {
                            say(activity.getString(result.message), R.color.red)
                            // The input was fine but the connection or server failed: say plainly that
                            // pressing the button again is the way forward.
                            if (result.retryable) positiveButton.setText(R.string.online_retry)
                        }
                        is OnlineResult.Success -> {
                            // The session is noted only now, after every check and the server's answer.
                            when {
                                mode == Mode.SIGN_IN -> SessionManager.saveLogin(activity, remember.isChecked)
                                mode == Mode.SIGN_UP && result.value ->
                                    SessionManager.saveLogin(activity, SessionManager.remember(activity))
                            }
                            dialog.dismiss()
                            onSuccess(activity, mode, emailText, signedInAtOnce = result.value)
                        }
                    }
                }
            }
            dialog.getButton(DialogInterface.BUTTON_NEUTRAL)?.setOnClickListener {
                dialog.dismiss()
                show(activity, Mode.RESET, email.text.toString().trim().ifEmpty { null })
            }
        }
        dialog.show()
    }

    /** Returns the message for the first invalid field and its format argument, or null when all is fine. */
    private fun validate(mode: Mode, email: String, password: String, repeat: String): Pair<Int, Int?>? {
        if (mode != Mode.NEW_PASSWORD && !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            return R.string.online_email_invalid_input to null
        }
        when (mode) {
            Mode.SIGN_IN -> if (password.isEmpty()) return R.string.online_password_empty to null
            Mode.SIGN_UP, Mode.NEW_PASSWORD -> {
                if (password.length < OnlineAccount.MIN_PASSWORD_LENGTH) {
                    return R.string.online_password_short to OnlineAccount.MIN_PASSWORD_LENGTH
                }
                if (password != repeat) return R.string.online_password_mismatch to null
            }
            Mode.RESET -> Unit
        }
        return null
    }

    private fun onSuccess(activity: AppCompatActivity, mode: Mode, email: String, signedInAtOnce: Boolean) {
        when (mode) {
            Mode.SIGN_IN -> toast(activity, R.string.online_signed_in_toast)
            Mode.NEW_PASSWORD -> toast(activity, R.string.online_password_updated)
            Mode.SIGN_UP ->
                if (signedInAtOnce) toast(activity, R.string.online_sign_up_signed_in)
                else info(activity, activity.getString(R.string.online_sign_up_sent, email))
            Mode.RESET -> info(activity, activity.getString(R.string.online_reset_sent, email))
        }
    }

    private fun info(activity: AppCompatActivity, text: String) {
        if (activity.isFinishing || activity.isDestroyed) return
        pixelDialogBuilder(activity)
            .setTitle(R.string.online_dialog_check_email_title)
            .setMessage(text)
            .setPositiveButton(R.string.online_ok, null)
            .show()
    }

    private fun toast(activity: AppCompatActivity, @StringRes text: Int) {
        Toast.makeText(activity, text, Toast.LENGTH_SHORT).show()
    }

    /** An email link that could not be used; longer than a toast can show, so it gets a dialog. */
    fun showLinkProblem(activity: AppCompatActivity, @StringRes message: Int) {
        if (activity.isFinishing || activity.isDestroyed) return
        pixelDialogBuilder(activity)
            .setTitle(R.string.online_dialog_link_failed_title)
            .setMessage(message)
            .setPositiveButton(R.string.online_ok, null)
            .show()
    }

    /** Small confirm dialog used before deleting the player's leaderboard row. */
    fun confirmDelete(activity: AppCompatActivity, onConfirm: () -> Unit): AlertDialog =
        pixelDialogBuilder(activity)
            .setTitle(R.string.online_delete_confirm_title)
            .setMessage(R.string.online_delete_confirm_message)
            .setPositiveButton(R.string.online_delete_confirm_button) { _, _ -> onConfirm() }
            .setNegativeButton(R.string.online_cancel, null)
            .show()
}
