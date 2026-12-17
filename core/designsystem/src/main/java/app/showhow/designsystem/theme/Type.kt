package app.showhow.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.showhow.designsystem.R

/* Onest (SIL OFL 1.1), static weights as used by the Figma text styles. */
val Onest = FontFamily(
    Font(R.font.onest_regular, FontWeight.Normal),
    Font(R.font.onest_medium, FontWeight.Medium),
    Font(R.font.onest_semibold, FontWeight.SemiBold),
    Font(R.font.onest_bold, FontWeight.Bold),
)

private fun style(weight: FontWeight, size: Float, lineHeight: Float, trackingPercent: Float = 0f) = TextStyle(
    fontFamily = Onest,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = (trackingPercent / 100f).em,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/*
 * App text styles, one per Figma text style («Group/Name» → groupName).
 * PDF styles live with the PDF renderer (points, not sp). Not ported: «Body/Instruction» and
 * «Caption/Default» (unused in Figma). System status bar and keyboard styles are platform-drawn.
 */
@Immutable
data class ShowHowTypography(
    val headingDialog: TextStyle = style(FontWeight.SemiBold, 20f, 26f, -1f),
    val bodyDefault: TextStyle = style(FontWeight.Normal, 16f, 24f),
    val labelLarge: TextStyle = style(FontWeight.SemiBold, 16f, 20f),
    val labelMedium: TextStyle = style(FontWeight.SemiBold, 15f, 20f),
    val labelSmall: TextStyle = style(FontWeight.SemiBold, 14f, 20f),
    val labelBadge: TextStyle = style(FontWeight.Bold, 12f, 16f),
    val listTitle: TextStyle = style(FontWeight.SemiBold, 16f, 19f),
    val listMeta: TextStyle = style(FontWeight.Normal, 13f, 18f),
    val listMetaStrong: TextStyle = style(FontWeight.SemiBold, 13f, 18f),
    val menuTitle: TextStyle = style(FontWeight.SemiBold, 17f, 22f),
    val menuCaption: TextStyle = style(FontWeight.Normal, 13f, 18f),
    val editorStepTitle: TextStyle = style(FontWeight.Bold, 24f, 30f, -1f),
    val editorStepText: TextStyle = style(FontWeight.Normal, 17f, 25f),
    val editorFieldLabel: TextStyle = style(FontWeight.Medium, 13f, 18f),
    val constructorGuideTitle: TextStyle = style(FontWeight.Bold, 28f, 34f, -2f),
    val constructorDescription: TextStyle = style(FontWeight.Normal, 16f, 23f),
    val constructorSection: TextStyle = style(FontWeight.SemiBold, 20f, 26f, -1f),
    val constructorCount: TextStyle = style(FontWeight.Medium, 14f, 18f),
    val constructorStepNumber: TextStyle = style(FontWeight.Bold, 15f, 20f),
    val constructorStepHint: TextStyle = style(FontWeight.Normal, 16f, 20f),
    val settingsWordmark: TextStyle = style(FontWeight.Bold, 15f, 20f, -1f),
    val infoTitle: TextStyle = style(FontWeight.Bold, 22f, 28f, -1f),
    val infoLead: TextStyle = style(FontWeight.Medium, 18f, 26f),
    val infoMeta: TextStyle = style(FontWeight.Normal, 15f, 20f),
    val infoNotice: TextStyle = style(FontWeight.Normal, 13f, 20f),
    val brandLogo: TextStyle = style(FontWeight.Bold, 44f, 52f, -2f),
    val onboardingTitle: TextStyle = style(FontWeight.Bold, 28f, 34f, -2f),
    val onboardingText: TextStyle = style(FontWeight.Normal, 17f, 25f),
    val onboardingTitleCompact: TextStyle = style(FontWeight.Bold, 24f, 30f, -2f),
    val onboardingTextCompact: TextStyle = style(FontWeight.Normal, 16f, 23f),
    val illustrationCardTitle: TextStyle = style(FontWeight.Bold, 14f, 18f),
    val illustrationBadge: TextStyle = style(FontWeight.Bold, 13f, 16f),
    val illustrationCaption: TextStyle = style(FontWeight.SemiBold, 11f, 14f),
    val illustrationTagTitle: TextStyle = style(FontWeight.Bold, 15f, 19f),
    val illustrationChip: TextStyle = style(FontWeight.SemiBold, 13f, 16f),
    val illustrationPageTitle: TextStyle = style(FontWeight.Bold, 11f, 13f, -1f),
    val illustrationPageStep: TextStyle = style(FontWeight.Bold, 6.5f, 8f),
    val illustrationPageFooter: TextStyle = style(FontWeight.Normal, 5f, 6f),
    val photoEditorLabel: TextStyle = style(FontWeight.SemiBold, 23f, 25f),
    val photoEditorEntry: TextStyle = style(FontWeight.SemiBold, 18f, 23f),
    val photoEditorRatio: TextStyle = style(FontWeight.Medium, 17f, 22f),
)

val LocalShowHowTypography = staticCompositionLocalOf { ShowHowTypography() }
