package app.showhow.feature.constructor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import app.showhow.designsystem.component.HeaderHeight
import app.showhow.designsystem.component.rememberCursorVisibility
import app.showhow.designsystem.theme.ShowHow

@Composable
internal fun ConstructorField(
    value: String,
    change: (String) -> Unit,
    placeholder: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    editingViewportHeight: Int?,
    transformation: VisualTransformation = VisualTransformation.None,
    onNext: (() -> Unit)? = null,
) {
    val colors = ShowHow.colors
    var input by remember { mutableStateOf(TextFieldValue(value)) }
    val fieldValue = input.copy(text = value)
    SideEffect { if (input != fieldValue) input = fieldValue }
    val visibility = rememberCursorVisibility(fieldValue, editingViewportHeight, stickyHeaderHeight = HeaderHeight)
    BasicTextField(
        fieldValue,
        visualTransformation = transformation,
        onValueChange = { edited ->
            input = edited
            if (edited.text != value) change(edited.text)
        },
        modifier = modifier.fillMaxWidth().then(visibility.modifier),
        onTextLayout = visibility::onTextLayout,
        textStyle = style.copy(color = colors.textPrimary),
        cursorBrush = SolidColor(colors.accentStrong),
        keyboardOptions = KeyboardOptions(imeAction = if (onNext == null) ImeAction.Default else ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { onNext?.invoke() }),
        decorationBox = { inputContent ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style, color = colors.textPlaceholder)
                inputContent()
            }
        },
    )
}
