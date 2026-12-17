package app.showhow.designsystem

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import app.showhow.designsystem.component.FeedRow
import app.showhow.designsystem.component.GuideFeedRow
import app.showhow.designsystem.component.RowActions
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import app.showhow.model.Block
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class GuideFeedRowMotionTest {
    @get:Rule val compose = createComposeRule()

    @Test fun raisedRowInterpolatesItsHorizontalPositionWhenReleased() {
        val selected = mutableStateOf(true)
        val title = "Заголовок шага"
        val row = FeedRow(Block.Step("step", title, "", emptyList()), 1)
        val actions = RowActions({}, {}, {}, {}, {})
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                GuideFeedRow(row, first = true, selected = selected.value, recent = false,
                    offset = 0f, actions = actions, showMenu = true, enabled = true, animateLift = true)
            }
        }
        fun titleLeft() = compose.onNodeWithText(title).fetchSemanticsNode().boundsInRoot.left
        val raised = titleLeft()

        compose.mainClock.autoAdvance = false
        compose.runOnIdle { selected.value = false }
        // Let the host lay out between frames so intermediate padding is observable.
        val positions = List(16) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            titleLeft()
        }
        val resting = titleLeft()
        assertTrue("Expected a visible intermediate offset: $raised, $positions, $resting",
            positions.any { it < raised && it > resting })
    }
}
