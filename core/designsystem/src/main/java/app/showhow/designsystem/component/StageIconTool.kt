package app.showhow.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.StageColors

/** Icon-only tool on a dark stage, with a white disc for the active tool. */
@Composable
fun StageIconTool(
    icon: ShIcon,
    label: String,
    selected: Boolean = false,
    width: Dp = 48.dp,
    drawDisc: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    Box(
        Modifier.size(width, 48.dp).clip(CircleShape)
            .background(if (selected && drawDisc) StageColors.iconOnStage else Color.Transparent)
            .then(if (onClick == null) Modifier else Modifier.selectable(selected, role = Role.Button, onClick = onClick))
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (selected) StageColors.bgStageControl else StageColors.iconOnStage, size = 22.dp)
    }
}
