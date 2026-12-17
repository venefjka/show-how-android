package app.showhow.designsystem.component

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.theme.ShowHow

/**
 * S02 bottom capsule at rest: «Поиск · Папки · Создать» (Figma «Library Capsule», Idle / Idle Narrow).
 * Labels of the two tools drop to icons as soon as the three do not fit side by side — on 360 dp
 * screens, with a large font, or with longer translations. «Создать» always keeps its label.
 */
@Composable
fun LibraryCapsule(
    onSearch: () -> Unit,
    onFolders: () -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
    /** Hooks for the capsule transitions: the surface, the trigger, «Создать», the rest. */
    surfaceModifier: Modifier = Modifier,
    foldersModifier: Modifier = Modifier,
    createModifier: Modifier = Modifier,
    searchModifier: Modifier = Modifier,
    /** The folder chooser is open: the capsule pulls in around «Папки». */
    hugging: Boolean = false,
) {
    val hug = rememberCapsuleHug()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val t = ShowHow.type
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val full = with(density) {
            fun w(s: String, style: androidx.compose.ui.text.TextStyle) = measurer.measure(s, style).size.width.toDp()
            val tools = (14 + 20 + 8 + 14).dp * 2 + w("Поиск", t.labelMedium) + w("Папки", t.labelMedium)
            val create = (16 + 20 + 8 + 20).dp + w("Создать", t.labelLarge)
            // Full labels only when all three fit by their own width (no squeezing of «Создать»);
            // then the visible gap of EvenVisualGaps is at least (0 + 28 + 14 + 8) / 2 = 25 dp.
            maxWidth - 16.dp - tools - create >= 0.dp
        }
        // Narrower still (large text, large display size): «Создать» keeps only its «+», as in S03.
        val createLabel = full || with(density) {
            maxWidth - 16.dp - 48.dp * 2 - (16 + 20 + 8 + 20).dp - measurer.measure("Создать", t.labelLarge).size.width.toDp() - 16.dp >= 0.dp
        }
        Capsule(surfaceModifier.fillMaxWidth(), arrangement = EvenVisualGaps(), hug = hug, hugging = hugging) {
            CapsuleTool("Поиск", onSearch, searchModifier.hugAway(hugging), icon = ShIcons.Search, showLabel = full, ripple = false)
            CapsuleTool("Папки", onFolders, foldersModifier.hugTarget(hug), icon = ShIcons.Folder, showLabel = full, ripple = false)
            if (createLabel) PrimaryButton("Создать", onCreate, createModifier.hugAway(hugging), leadingIcon = ShIcons.Plus, iconSidePadding = 16.dp)
            else RoundIconButton(ShIcons.Plus, "Создать", onCreate, createModifier.hugAway(hugging), style = RoundButtonStyle.Accent)
        }
    }
}
