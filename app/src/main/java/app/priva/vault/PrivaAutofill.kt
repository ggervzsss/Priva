package app.priva.vault

import android.app.assist.AssistStructure
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.CancellationSignal
import android.service.autofill.*
import android.text.InputType
import android.view.View
import android.view.autofill.AutofillManager
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import kotlinx.coroutines.*

private typealias Node = AssistStructure.ViewNode
private const val PIN = "verifiedPin"
private const val SITE = "verifiedSite"
private const val USER = "usernameField"
private const val PASSWORD = "passwordField"

private fun Node.variation(value: Int) = inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT &&
    inputType and InputType.TYPE_MASK_VARIATION == value

private class LoginForm(val target: Destination, val username: Node?, val password: Node, val newPassword: Boolean) {
    val fields = LoginFields(username?.autofillId,requireNotNull(password.autofillId))
    val ids = listOfNotNull(fields.user,fields.password).toTypedArray()
    fun state() = Bundle().apply {
        putString(PIN,target.pin)
        putString(SITE,target.site)
        putParcelable(USER,fields.user)
        putParcelable(PASSWORD,fields.password)
    }
    fun agrees(state: Bundle) = state.getString(PIN) == target.pin && state.getString(SITE) == target.site &&
        state.getParcelable(USER,android.view.autofill.AutofillId::class.java) == fields.user &&
        state.getParcelable(PASSWORD,android.view.autofill.AutofillId::class.java) == fields.password
}

// Only one unambiguous password and at most one username. Never fill a
// registration field, an OTP, an embedded app WebView or a mixed-origin tree.
private fun Context.loginForm(structure: AssistStructure, saving: Boolean): LoginForm? {
    val pkg = structure.activityComponent.packageName
    val pin = installedPin(pkg) ?: return null
    if (structure.windowNodeCount != 1) return null
    var origin: String? = null
    var user: Node? = null
    var password: Node? = null
    var registration = false
    var visited = 0
    fun visit(node: Node, parent: String?, depth: Int) {
        require(++visited <= 2000 && depth <= 48 && node.childCount <= 2000)
        val site = if (node.webDomain != null || node.webScheme != null) {
            require(node.webScheme == "https" && node.webDomain != null)
            val url = "https://" + node.webDomain
            val verified = requireNotNull(Destination.verified(pin,url)).site!!
            require(origin == null || origin == verified)
            origin = verified
            verified
        } else parent
        val html = node.htmlInfo
        if (html != null || node.className == "android.webkit.WebView") require(pkg == CHROME)
        if (node.autofillType == View.AUTOFILL_TYPE_TEXT && node.isEnabled && node.visibility == View.VISIBLE) {
            val attributes = html?.attributes.orEmpty().associate { it.first.lowercase() to it.second.lowercase() }
            val hints = node.autofillHints.orEmpty().map { it.lowercase() } +
                attributes["autocomplete"].orEmpty().split(' ')
            val fresh = hints.any { it == "newpassword" || it == "new-password" }
            val pass = fresh || hints.any { it == "password" || it == "current-password" } ||
                attributes["type"] == "password" || node.variation(InputType.TYPE_TEXT_VARIATION_PASSWORD) ||
                node.variation(InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)
            val login = hints.any { it in setOf("username","emailaddress","email","newusername") } ||
                attributes["type"] == "email" || node.variation(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS) ||
                (site != null && webUsername(attributes,node.hint,hints))
            if (pass || login) {
                require(pass != login && node.autofillId != null && (pkg != CHROME || site != null))
                require(hints.none { it.contains("otp") || it == "one-time-code" || it == "off" })
                if (pass) {
                    require(password == null)
                    password = node
                    registration = fresh
                } else {
                    require(user == null)
                    user = node
                }
            }
        }
        for (i in 0 until node.childCount) visit(node.getChildAt(i),site,depth+1)
    }
    visit(structure.getWindowNodeAt(0).rootViewNode,null,0)
    val target = Destination.verified(pin,origin) ?: return null
    val secret = password ?: return null
    if (user?.autofillId == secret.autofillId || (!saving && !secret.isFocused && user?.isFocused != true)) return null
    return LoginForm(target,user,secret,registration)
}

private fun Context.presentations() = Presentations.Builder().setMenuPresentation(
    RemoteViews(packageName,android.R.layout.simple_list_item_1).apply {
        setTextViewText(android.R.id.text1,"Unlock Priva")
    }).build()

private fun Dataset.Builder.fields(fields: LoginFields, record: Record?): Dataset.Builder {
    fun value(text: String?) = Field.Builder().apply {
        if (text != null) setValue(AutofillValue.forText(text)) else setFilter(null)
    }.build()
    fields.user?.let { setField(it,value(record?.identifier)) }
    return setField(fields.password,value(record?.password))
}

internal fun Context.filled(fields: LoginFields, record: Record) = Intent()
    .putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT,Dataset.Builder(presentations()).fields(fields,record).build())
    .putExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT_EPHEMERAL_DATASET,true)

class PrivaAutofill : AutofillService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    override fun onDestroy() { scope.cancel(); super.onDestroy() }

    override fun onFillRequest(request: FillRequest, cancellationSignal: CancellationSignal, callback: FillCallback) {
        val job = scope.launch {
            val response = runCatching {
                val form = loginForm(request.fillContexts.last().structure,false) ?: return@runCatching null
                if (form.newPassword && form.username == null) return@runCatching null
                FillResponse.Builder().apply {
                    if (!form.newPassword) {
                        val launch = Handoffs.form(this@PrivaAutofill,PasswordRequest(form.target,fields = form.fields))
                        addDataset(Dataset.Builder(presentations()).fields(form.fields,null)
                            .setAuthentication(launch.intentSender).build())
                    }
                    if (form.username != null) {
                        setClientState(form.state())
                        setSaveInfo(SaveInfo.Builder(SaveInfo.SAVE_DATA_TYPE_USERNAME or
                            SaveInfo.SAVE_DATA_TYPE_PASSWORD,form.ids).build())
                    }
                }.build()
            }.getOrNull()
            if (isActive && !cancellationSignal.isCanceled) callback.onSuccess(response)
        }
        cancellationSignal.setOnCancelListener { job.cancel() }
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        scope.launch {
            val sender = runCatching {
                val form = requireNotNull(loginForm(request.fillContexts.last().structure,true))
                require(form.agrees(requireNotNull(request.clientState)))
                fun read(node: Node) = requireNotNull(node.autofillValue?.textValue).toString()
                val login = Submitted(read(requireNotNull(form.username)),read(form.password))
                Handoffs.form(this@PrivaAutofill,PasswordRequest(form.target,login,form.fields)).intentSender
            }.getOrNull()
            if (sender == null) callback.onFailure("Priva couldn’t verify this sign-in request.") else callback.onSuccess(sender)
        }
    }
}
