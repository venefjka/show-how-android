package app.showhow.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import app.showhow.designsystem.theme.ShowHowTheme
import app.showhow.designsystem.theme.ThemeMode
import app.showhow.model.Folder
import app.showhow.model.FolderNameProblem
import app.showhow.model.GuideStatus
import app.showhow.model.GuideSummary
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * S02/S03 states in both themes (Figma «S02 — Library», «S03 — Folder»). Record with
 * `./gradlew :feature:library:recordRoborazziDebug`, compare with `verifyRoborazziDebug`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class LibraryScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val now = 1_765_300_000_000L // fixed, so the dates do not change between runs
    private val hour = 3_600_000L
    private val home = Folder("f1", "Дом", 2)
    private val work = Folder("f2", "Компьютер", 1)
    private val folders = listOf(FolderItem(home, null), FolderItem(work, null))
    private val guides = listOf(
        GuideSummary("g1", "Смена пароля Wi-Fi", GuideStatus.READY, "f1", "Дом", now - hour, null, 5),
        GuideSummary("g2", "Сборка компьютера", GuideStatus.DRAFT, "f2", "Компьютер", now - 3 * hour, null, 8, hasRestorePoint = true),
        GuideSummary("g3", "", GuideStatus.DRAFT, null, null, now - 26 * hour, null, 2),
        GuideSummary("g4", "Очистка кофемашины", GuideStatus.READY, "f1", "Дом", now - 50 * hour, null, 6),
    )
    private val base = LibraryState(loading = false, items = guides, folders = folders)
    private val inFolder = base.copy(folder = home, items = guides.filter { it.folderId == "f1" })

    @Test fun library() = both("library", base)
    @Test fun scrolledLibrary() = both("scrolled", base.copy(
        items = List(12) { index -> guides[index % guides.size].copy(id = "scroll-$index") },
    ), scrollTo = 4)
    @Test fun empty() = both("empty", base.copy(items = emptyList(), isEmpty = true, folders = emptyList()))
    @Test fun search() = both("search", base.copy(searching = true, query = "смена", items = guides.take(1)))
    @Test fun chooser() = both("chooser", base.copy(overlay = Overlay.CHOOSER))
    @Test fun newFolderError() = both("new_folder_error", base.copy(overlay = Overlay.NEW_FOLDER, nameDraft = "Дом", nameProblem = FolderNameProblem.DUPLICATE))
    @Test fun cardMenu() = both("card_menu", base.copy(overlay = Overlay.GUIDE_MENU, menuGuide = guides[1]))
    @Test fun moveGuide() = both("move_guide", base.copy(overlay = Overlay.MOVE_GUIDE, menuGuide = guides[1]))
    @Test fun folderMenuKeepsItsContentsDuringClose() {
        val moving = base.copy(overlay = Overlay.MOVE_GUIDE, menuGuide = guides[1])
        var state by mutableStateOf(moving)
        var mode by mutableStateOf(ThemeMode.Light)
        compose.setContent { ShowHowTheme(mode) { LibraryContent(state, LibraryActions(), now = now) } }
        for ((theme, suffix) in listOf(ThemeMode.Light to "light", ThemeMode.Dark to "dark")) {
            compose.mainClock.autoAdvance = true
            compose.runOnIdle {
                mode = theme
                state = moving
            }
            compose.onNodeWithText("Без папки").assertExists()
            compose.mainClock.autoAdvance = false
            compose.runOnIdle { state = base }
            compose.mainClock.advanceTimeBy(80)
            compose.onNodeWithText("Без папки").assertExists()
            compose.onRoot().captureRoboImage("src/test/screenshots/s02_card_menu_closing_${suffix}.png")
            compose.mainClock.autoAdvance = true
            compose.onNodeWithText("Без папки").assertDoesNotExist()
        }
    }
    @Test fun switchingCardsHidesOldMenuWhileWaitingForNewAnchor() {
        val oldCard = guides[1]
        val newCard = guides[0]
        val row = Rect(0f, 240f, 1000f, 492f)
        var state by mutableStateOf(base.copy(overlay = Overlay.MOVE_GUIDE, menuGuide = oldCard))
        var anchor by mutableStateOf<Rect?>(row)
        compose.setContent {
            ShowHowTheme(ThemeMode.Light) {
                Box(Modifier.fillMaxSize()) {
                    LibraryCardMenu(true, anchor, state, LibraryActions(), now)
                }
            }
        }

        compose.onNodeWithText("Без папки").assertExists()
        compose.runOnIdle {
            state = base.copy(overlay = Overlay.GUIDE_MENU, menuGuide = newCard)
            anchor = null
        }
        compose.onNodeWithText("Без папки").assertDoesNotExist()
        compose.onNodeWithText("Экспортировать").assertDoesNotExist()

        compose.runOnIdle { anchor = row.translate(0f, 260f) }
        compose.onNodeWithText(newCard.title, useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Экспортировать").assertExists()
        compose.onNodeWithText(oldCard.title, useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun deleteGuide() = both("delete_guide", base.copy(overlay = Overlay.DELETE_GUIDE, menuGuide = guides[1]))
    @Test fun selection() = both("selection", base.copy(selecting = true, selected = setOf("g1", "g4")))
    @Test fun selectionMove() = both("selection_move", base.copy(selecting = true, selected = setOf("g1"), overlay = Overlay.MOVE_SELECTION))
    @Test fun writeError() = both("write_error", base, notice = "Не удалось переместить. Проверьте, хватает ли места на телефоне.")
    @Test fun folder() = both("folder", inFolder)
    @Test fun folderSwitch() = both("folder_switch", inFolder.copy(overlay = Overlay.CHOOSER))
    @Test fun folderDelete() = both("folder_delete", inFolder.copy(overlay = Overlay.DELETE_FOLDER))

    @Test fun cardMenuOpensFromBothGesturesAndDeleteCanBeCancelled() {
        val guide = guides.first()
        var state by mutableStateOf(base)
        val actions = LibraryActions(
            openMenu = { id -> state = base.copy(overlay = Overlay.GUIDE_MENU, menuGuide = guides.first { it.id == id }) },
            requestDeleteGuide = { state = state.copy(overlay = Overlay.DELETE_GUIDE) },
            closeOverlay = { state = base },
        )
        compose.setContent { ShowHowTheme(ThemeMode.Light) { LibraryContent(state, actions, now = now) } }

        compose.onNodeWithContentDescription("Действия: ${guide.title}").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.onNodeWithText("Отмена").performClick()
        compose.onNodeWithText("Отмена").assertDoesNotExist()

        compose.onNodeWithText(guide.title).performTouchInput { longClick() }
        compose.onNodeWithText("Удалить").assertExists()
    }

    @Test fun selectionDeleteCanFoldBackToSelectionOrLibrary() {
        val selected = base.copy(selecting = true, selected = setOf("g1", "g2"))
        var state by mutableStateOf(selected)
        val actions = LibraryActions(
            requestDeleteSelection = { state = selected.copy(overlay = Overlay.DELETE_SELECTION) },
            closeOverlay = { state = selected },
            deleteSelection = { state = base.copy(items = guides.drop(2)) },
        )
        compose.setContent { ShowHowTheme(ThemeMode.Dark) { LibraryContent(state, actions, now = now) } }
        compose.onNodeWithText("Удалить").performClick()
        val inPanel = hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
        compose.onNode(hasText("Отмена") and inPanel).performClick()
        compose.onNodeWithText("В папку").assertExists()
        compose.onNodeWithText("Удалить").performClick()
        compose.onNodeWithText("Удалить").performClick()
        compose.onNodeWithText("Создать").assertExists()
        compose.onNodeWithText(guides.first().title).assertDoesNotExist()
    }

    private fun both(name: String, state: LibraryState, notice: String? = null, scrollTo: Int? = null) {
        // One setContent per test (the rule allows no more); the theme switches in place.
        var mode by mutableStateOf(ThemeMode.Light)
        compose.setContent { ShowHowTheme(mode) { LibraryContent(state, LibraryActions(), notice = notice, now = now) } }
        if (scrollTo != null) {
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(scrollTo)
            compose.onNodeWithContentDescription("Настройки").assertExists()
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/s02_${name}_light.png")
        mode = ThemeMode.Dark
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("src/test/screenshots/s02_${name}_dark.png")
    }
}
