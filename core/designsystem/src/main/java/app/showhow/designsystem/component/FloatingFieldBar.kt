package app.showhow.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.Elevation
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.StageColors
import app.showhow.designsystem.theme.elevation
import app.showhow.designsystem.theme.innerEdge

@Composable
internal fun floatingFieldEdge(): Color =
    if (ShowHow.colors.isDark) StageColors.borderGlassDarkEdge else Color(0x0D151515)

/** Search and naming variants share the solid 52 dp field and separate cancel control. */
@Composable
fun FloatingFieldBar(
    icon: ShIcon,
    closeLabel: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    field: @Composable (FocusRequester) -> Unit,
) {
    val c = ShowHow.colors
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.weight(1f).height(52.dp).elevation(Elevation.Floating, CircleShape).clip(CircleShape).background(c.bgRaised)
                .innerEdge(CircleShape, floatingFieldEdge())
                .padding(start = 22.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, c.iconSecondary, size = 20.dp)
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) { field(focus) }
        }
        RoundIconButton(ShIcons.X, closeLabel, onClose, style = RoundButtonStyle.Floating)
    }
}

@Composable
fun FloatingNameField(
    name: String,
    placeholder: String,
    inputLabel: String,
    cancelLabel: String,
    maxLength: Int,
    blankMessage: String,
    onNameChange: (String) -> Unit,
    onCancel: () -> Unit,
    onDone: (String) -> Unit,
    validationMessage: String? = null,
) {
    var value by remember { mutableStateOf(TextFieldValue(name, TextRange(name.length))) }
    var showBlankMessage by rememberSaveable { mutableStateOf(false) }
    val c = ShowHow.colors
    Column(Modifier.fillMaxWidth()) {
        val message = if (showBlankMessage) blankMessage else validationMessage
        if (message != null) Notice(message, Modifier.padding(bottom = 8.dp))
        FloatingFieldBar(ShIcons.Pencil, cancelLabel, onCancel) { focus ->
            BasicTextField(
                value = value,
                onValueChange = { next ->
                    if (next.text.length <= maxLength) {
                        if (next.text != value.text) showBlankMessage = false
                        value = next
                        onNameChange(next.text)
                    }
                },
                singleLine = true,
                textStyle = ShowHow.type.bodyDefault.copy(color = c.textPrimary),
                cursorBrush = SolidColor(c.accentPrimary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Sentences),
                keyboardActions = KeyboardActions(onDone = {
                    if (value.text.isBlank()) showBlankMessage = true else onDone(value.text)
                }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = inputLabel },
                decorationBox = { inner -> FloatingFieldPlaceholder(value.text.isEmpty(), placeholder, inner) },
            )
        }
    }
}

@Composable
fun FloatingFieldPlaceholder(show: Boolean, text: String, inner: @Composable () -> Unit) {
    Box(contentAlignment = Alignment.CenterStart) {
        if (show) Text(text, style = ShowHow.type.bodyDefault, color = ShowHow.colors.textPlaceholder)
        inner()
    }
}
