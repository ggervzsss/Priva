@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package app.priva.vault

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import app.priva.vault.icons.*
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import kotlinx.coroutines.delay
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doAfterTextChanged

val LocalSession = staticCompositionLocalOf<Session> { error("Session") }
val LocalUi = compositionLocalOf<Ui> { error("State") }
val vm @Composable get() = LocalSession.current
val ui @Composable get() = LocalUi.current
val colors @Composable get() = MaterialTheme.colorScheme
val type @Composable get() = MaterialTheme.typography
val edge = 20.dp
val round = RoundedCornerShape(16.dp)
val Soft = Color(0xfff3f6fc)
val Ink = Color(0xff101c38)
val Blue = Color(0xff164de8)
val Slate = Color(0xff50607a)
val Frost = Color(0xffdce8ff)
val dark @Composable get() = colors.background.luminance() < .4

@Composable fun PrivaTheme(a: Appearance, body: @Composable () -> Unit) {
    val night = when (a.theme) { "Dark" -> true; "Light" -> false; else -> isSystemInDarkTheme() }
    val c = when {
        a.dynamic -> if (night) dynamicDarkColorScheme(LocalContext.current) else dynamicLightColorScheme(LocalContext.current)
        night -> darkColorScheme(primary = Color(0xffaec7ff), onPrimary = Color(0xff06265e),
            primaryContainer = Color(0xff233f78), onPrimaryContainer = Frost, background = Color(0xff0d1423),
            onBackground = Soft, surface = Color(0xff182238), onSurface = Soft,
            onSurfaceVariant = Color(0xffbecbe1), surfaceContainer = Color(0xff202d45),
            surfaceContainerHigh = Color(0xff293754), outline = Color(0xff97a8c5), outlineVariant = Color(0xff354564))
        else -> lightColorScheme(primary = Blue, onPrimary = Color.White, primaryContainer = Frost,
            onPrimaryContainer = Color(0xff09359d), background = Soft, onBackground = Ink, surface = Color.White,
            onSurface = Ink, onSurfaceVariant = Slate, surfaceContainer = Color(0xffe9effa),
            surfaceContainerHigh = Color(0xffe2eafa), outline = Color(0xff667694), outlineVariant = Color(0xffdae2ef))
    }
    val family = remember { FontFamily(Font(R.font.manrope,FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(745)))) }
    val t = Typography()
    fun TextStyle.head() = copy(fontFamily = family,fontWeight = FontWeight.Bold,letterSpacing = (-0.45).sp)
    MaterialExpressiveTheme(colorScheme = c, motionScheme = MotionScheme.expressive(),
        typography = t.copy(displaySmall = t.displaySmall.head(),headlineLarge = t.headlineLarge.head(),
            headlineMedium = t.headlineMedium.head(),headlineSmall = t.headlineSmall.head(),
            titleLarge = t.titleLarge.head(),titleMedium = t.titleMedium.head().copy(letterSpacing = 0.sp),
            labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold)),
        content = body)
}

@Composable fun Mark(size: Dp = 34.dp) = Image(painterResource(R.drawable.priva),null,Modifier.size(size))
@Composable fun Gap(h: Int = 12) = Spacer(Modifier.height(h.dp))
@Composable fun Action(icon: ImageVector, label: String, tint: Color = colors.onSurface, click: () -> Unit) {
    IconButton(onClick = click,modifier = Modifier.size(48.dp)) { Icon(icon,label,tint = tint) }
}
@Composable fun Heading(text: String) {
    Text(text,Modifier.padding(top = 16.dp,bottom = 10.dp).semantics { heading() },style = type.titleLarge)
}
@Composable fun Note(text: String) = Text(text,style = type.bodyMedium,color = colors.onSurfaceVariant)
@Composable fun Problem(s: String?) {
    if (s != null) Text(s,Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        color = colors.error,style = type.bodyMedium)
}
@Composable private fun actionShapes() = ButtonDefaults.shapes(
    RoundedCornerShape(24.dp),if (ui.appearance.reduced) RoundedCornerShape(24.dp) else round
)

@Composable fun Primary(text: String, icon: ImageVector? = null, action: () -> Unit) {
    Button(onClick = action,enabled = !ui.busy,modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),shapes = actionShapes()) {
        if (icon != null) { Icon(icon,null); Spacer(Modifier.width(10.dp)) }
        Text(text,style = type.titleMedium,textAlign = TextAlign.Center)
    }
}
@Composable fun Alternative(text: String, action: () -> Unit) {
    OutlinedButton(onClick = action,enabled = !ui.busy,modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).frosted(RoundedCornerShape(24.dp)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onPrimaryContainer),
        border = null,shapes = actionShapes()) {
        Text(text,style = type.titleMedium)
    }
}
@Composable fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth().raised(round,3),shape = round,color = colors.surface) { Column(content = content) }
}
@Composable fun Option(icon: ImageVector,title: String,sub: String? = null,click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button,onClick = click).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(44.dp).frosted(CircleShape),contentAlignment = Alignment.Center) {
            Icon(icon,null,tint = colors.primary)
        }
        Column(Modifier.weight(1f)) {
            Text(title,style = type.titleMedium)
            if (sub != null) { Gap(3); Note(sub) }
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight,null,tint = colors.onSurfaceVariant)
    }
}
@Composable fun Top(title: String,back: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Glass {
        IconButton(onClick = back,modifier = Modifier.size(48.dp)) {
            Box(Modifier.size(38.dp).frosted(CircleShape),contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack,"Back",tint = colors.onSurface)
            }
        }
        Text(title,Modifier.weight(1f).padding(horizontal = 6.dp).semantics { heading() },style = type.titleLarge)
        actions()
    }
}
@Composable fun Page(title: String, back: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize(),horizontalAlignment = Alignment.CenterHorizontally) {
        Top(title,back)
        Column(Modifier.weight(1f).widthIn(max = 580.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = edge,vertical = 16.dp),content = body)
    }
}
@Composable fun Confirm(title: String, body: String, yes: String, no: String, cancel: () -> Unit,
                        danger: Boolean = false, dismiss: () -> Unit = cancel, accept: () -> Unit) {
    AlertDialog(onDismissRequest = cancel,properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        shape = RoundedCornerShape(28.dp),containerColor = colors.surface,tonalElevation = 0.dp,
        title = {
            SecureModalFocus()
            Text(title,style = type.headlineSmall)
        },text = { Text(body,style = type.bodyLarge,color = colors.onSurfaceVariant) },
        confirmButton = {
            Button(onClick = accept,shapes = actionShapes(),modifier = Modifier.heightIn(min = 48.dp),
                colors = if (danger) ButtonDefaults.buttonColors(containerColor = colors.error,contentColor = colors.onError)
                         else ButtonDefaults.buttonColors()) { Text(yes) }
        },
        dismissButton = { TextButton(onClick = dismiss,modifier = Modifier.heightIn(min = 48.dp)) { Text(no) } })
}

@Composable fun Field(label: String, value: String, modifier: Modifier = Modifier,
                      issue: String? = null, single: Boolean = true, change: (String) -> Unit) {
    OutlinedTextField(value,change,modifier.fillMaxWidth(), label = { Text(label) },singleLine = single,
        isError = issue != null,shape = round,keyboardOptions = KeyboardOptions(autoCorrectEnabled = false,
            platformImeOptions = PlatformImeOptions(privateImeOptions = "noPersonalizedLearning")),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = colors.surface,focusedContainerColor = colors.surface,
            unfocusedBorderColor = colors.outline,unfocusedLabelColor = colors.onSurfaceVariant))
    Problem(issue)
}

// Native password input keeps paste available while blocking copy, cut, autofill and saved state.
// A multiline field is needed for literal developer values.
private class PrivateInput(context: android.content.Context) : EditText(context) {
    var send: (String) -> Unit = {}
    var binding = false
    init {
        isSaveEnabled = false
        isSaveFromParentEnabled = false
        importantForAutofill = IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        importantForContentCapture = IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        setPadding(0,0,0,0)
        doAfterTextChanged { if (!binding) send(it.toString()) }
    }
    override fun onTextContextMenuItem(id: Int) = when (id) {
        android.R.id.paste,android.R.id.pasteAsPlainText,android.R.id.selectAll -> super.onTextContextMenuItem(id)
        else -> false
    }
    override fun onInitializeAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent) {
        super.onInitializeAccessibilityEvent(event)
        event.isPassword = true
        event.beforeText = null
        event.text.clear()
    }
    override fun dispatchPopulateAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent): Boolean {
        event.isPassword = true
        event.beforeText = null
        event.text.clear()
        return true
    }
    override fun onInitializeAccessibilityNodeInfo(info: android.view.accessibility.AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.isPassword = true
        info.isTextSelectable = false
        info.text = null
        info.stateDescription = if (transformationMethod == null) "Revealed" else "Hidden"
        info.removeAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_COPY)
        info.removeAction(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_CUT)
    }
    override fun onProvideAutofillStructure(structure: android.view.ViewStructure, flags: Int) {}
}
@Composable fun SecretField(label: String,value: String,tag: String,issue: String? = null,
                            multi: Boolean = false,change: (String) -> Unit) {
    val session = vm
    val visible = ui.reveal == tag
    val color = colors.onSurface.toArgb()
    var focused by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(colors.surface,round).border(if (focused) 2.dp else 1.dp,
        when { issue != null -> colors.error; focused -> colors.primary; else -> colors.outline },round).padding(start = 16.dp,end = 4.dp,top = 8.dp,bottom = 4.dp)) {
        Text(label,style = type.labelMedium,color = if (focused) colors.primary else colors.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            AndroidView(factory = { ctx ->
                PrivateInput(ctx).apply {
                    isSingleLine = !multi
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD or
                        InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or (if (multi) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0)
                    imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                        (if (multi) EditorInfo.IME_ACTION_NONE else EditorInfo.IME_ACTION_NEXT)
                    textSize = 16f
                    maxLines = if (multi) 8 else 1
                    hint = label
                    setHintTextColor(android.graphics.Color.TRANSPARENT)
                    setOnFocusChangeListener { _, on -> focused = on }
                }
            }, modifier = Modifier.weight(1f).heightIn(min = 48.dp), update = { field ->
                field.setTextColor(color)
                field.send = change
                field.binding = true
                val method = if (visible) null else PasswordTransformationMethod.getInstance()
                if (field.transformationMethod !== method) {
                    val cursor = field.selectionStart
                    field.transformationMethod = method
                    field.setSelection(cursor.coerceIn(0,field.length()))
                    field.typeface = android.graphics.Typeface.DEFAULT
                }
                if (field.text.toString() != value) {
                    field.setText(value)
                    field.setSelection(value.length)
                }
                field.binding = false
            })
            Reveal(label,visible) { session.reveal(tag) }
        }
    }
    Problem(issue)
}
@Composable fun Reveal(label: String, visible: Boolean, click: () -> Unit) {
    IconButton(onClick = click,modifier = Modifier.size(48.dp).semantics {
        stateDescription = if (visible) "Revealed" else "Hidden"
    }) {
        Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
            if (visible) "Hide $label" else "Reveal $label",tint = colors.onSurfaceVariant)
    }
}
