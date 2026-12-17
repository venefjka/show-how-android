package app.showhow.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Without backdrop blur, both headers and capsules use a more opaque glass fill.
internal val ShowHowColors.glassWithoutBlur: Color
    get() = bgGlass.copy(alpha = if (isDark) 0.94f else 0.97f)

/*
 * Semantic colours. Names follow the Figma variables «color/…» (collection «Color» for light,
 * «Color — Dark» for dark). In code they are one scheme with two value sets.
 */
@Immutable
data class ShowHowColors(
    val isDark: Boolean,
    // bg
    val bgCanvas: Color,
    val bgSurface: Color,
    val bgRaised: Color,
    val bgSubtle: Color,
    val bgControl: Color,
    val bgPhotoPlaceholder: Color,
    val bgInverse: Color,
    val bgGlass: Color,
    val bgScrim: Color,
    val bgPreview: Color,
    val bgSheetHandle: Color,
    val bgOnboarding: Color,
    val bgCapsuleStrong: Color,
    // accent
    val accentPrimary: Color,
    val accentStrong: Color,
    // text
    val textPrimary: Color,
    val textSecondary: Color,
    val textPlaceholder: Color,
    val textAccent: Color,
    val textActionDestructive: Color,
    val textOnAccent: Color,
    val textOnInverse: Color,
    val textOnCapsuleStrong: Color,
    val textOnCapsuleStrongSecondary: Color,
    // icon
    val iconPrimary: Color,
    val iconSecondary: Color,
    val iconMuted: Color,
    val iconAccent: Color,
    val iconOnAccent: Color,
    val iconOnInverse: Color,
    val iconOnCapsuleStrong: Color,
    // border
    val borderDivider: Color,
    val borderOutline: Color,
    val borderInsert: Color,
    val borderRail: Color,
    val borderMarker: Color,
    // status (planned: errors and recovery messages)
    val statusSuccess: Color,
    val statusError: Color,
    val statusWarning: Color,
    // progress
    val progressTrack: Color,
    val progressTrackOnSubtle: Color,
    // guide cover without a photo
    val coverPage: Color,
    val coverLine: Color,
)

val LightColors = ShowHowColors(
    isDark = false,
    bgCanvas = Color(0xFFFFFFFF),
    bgSurface = Color(0xFFFFFFFF),
    bgRaised = Color(0xFFFFFFFF), // c.css --raised-surface
    bgSubtle = Color(0xFFF5F5F5),
    bgControl = Color(0xFFF0F0EE),
    bgPhotoPlaceholder = Color(0xFFE7E5E1),
    bgInverse = Color(0xFF151515),
    bgGlass = Color(0xBDFFFFFF),
    bgScrim = Color(0x9EFFFFFF),
    bgPreview = Color(0xFFECECE9),
    bgSheetHandle = Color(0xFFA3A3A0),
    bgOnboarding = Color(0xFFF3F3F1),
    bgCapsuleStrong = Color(0xFF151515),
    accentPrimary = Color(0xFFE75B50),
    accentStrong = Color(0xFFB83B34),
    textPrimary = Color(0xFF151515),
    textSecondary = Color(0xFF696969),
    textPlaceholder = Color(0xFFA3A3A0),
    textAccent = Color(0xFFB83B34),
    textActionDestructive = Color(0xFFE75B50),
    textOnAccent = Color(0xFFFFFFFF),
    textOnInverse = Color(0xFFFFFFFF),
    textOnCapsuleStrong = Color(0xFFFFFFFF),
    textOnCapsuleStrongSecondary = Color(0x9EFFFFFF),
    iconPrimary = Color(0xFF151515),
    iconSecondary = Color(0xFF858585),
    iconMuted = Color(0xFF696969),
    iconAccent = Color(0xFFE75B50),
    iconOnAccent = Color(0xFFFFFFFF),
    iconOnInverse = Color(0xFFFFFFFF),
    iconOnCapsuleStrong = Color(0xFFFFFFFF),
    borderDivider = Color(0xFFE8E8E8),
    borderOutline = Color(0xFF858585),
    borderInsert = Color(0xFFD6D6D3),
    borderRail = Color(0xFFE4E4E1),
    borderMarker = Color(0xFFD6D6D3),
    statusSuccess = Color(0xFF267044),
    statusError = Color(0xFFA62828),
    statusWarning = Color(0xFF875000),
    progressTrack = Color(0xFFEEEEEE),
    progressTrackOnSubtle = Color(0x1A151515),
    coverPage = Color(0xFFFFFFFF),
    coverLine = Color(0xFFE8E8E8),
)

val DarkColors = ShowHowColors(
    isDark = true,
    bgCanvas = Color(0xFF151515),
    bgSurface = Color(0xFF2C2C2C),
    bgRaised = Color(0xFF3D3D3B),
    bgSubtle = Color(0xFF1C1C1C),
    bgControl = Color(0xFF232323),
    bgPhotoPlaceholder = Color(0xFF2A2A28),
    bgInverse = Color(0xFFF2F2F0),
    bgGlass = Color(0xCC2C2C2C),
    bgScrim = Color(0x8C000000),
    bgPreview = Color(0xFF1C1C1C),
    bgSheetHandle = Color(0xFF5A5A58),
    bgOnboarding = Color(0xFF1C1C1C),
    bgCapsuleStrong = Color(0xFF151515),
    accentPrimary = Color(0xFFE75B50),
    accentStrong = Color(0xFFF57D72),
    textPrimary = Color(0xFFF2F2F0),
    textSecondary = Color(0xFFA8A8A5),
    textPlaceholder = Color(0xFF75756F),
    textAccent = Color(0xFFF57D72),
    textActionDestructive = Color(0xFFE75B50),
    textOnAccent = Color(0xFFFFFFFF),
    textOnInverse = Color(0xFF151515),
    textOnCapsuleStrong = Color(0xFFF2F2F0),
    textOnCapsuleStrongSecondary = Color(0xFFA8A8A5),
    iconPrimary = Color(0xFFF2F2F0),
    iconSecondary = Color(0xFF8F8F8C),
    iconMuted = Color(0xFFA8A8A5),
    iconAccent = Color(0xFFE75B50),
    iconOnAccent = Color(0xFFFFFFFF),
    iconOnInverse = Color(0xFF151515),
    iconOnCapsuleStrong = Color(0xFFF2F2F0),
    borderDivider = Color(0xFF3D3D3B),
    borderOutline = Color(0xFF77777A),
    borderInsert = Color(0xFF3D3D3B),
    borderRail = Color(0xFF3A3A38),
    borderMarker = Color(0xFF7A7A77),
    statusSuccess = Color(0xFF5BC287),
    statusError = Color(0xFFFF7A70),
    statusWarning = Color(0xFFE3A33B),
    progressTrack = Color(0xFF232323),
    progressTrackOnSubtle = Color(0x1FFFFFFF),
    coverPage = Color(0xFFFFFFFF),
    coverLine = Color(0xFFE8E8E8),
)

/*
 * The photo stage (camera, photo editor, photo area of the step editor and reader) is dark
 * in both themes, so these colours have one value set.
 */
object StageColors {
    val bgStage = Color(0xFF151515)
    val bgCamera = Color(0xFF000000)
    val bgStageControl = Color(0xFF232323)
    val bgGlassDark = Color(0x9E2C2C2C)
    val borderGlassDarkEdge = Color(0x24FFFFFF)
    val borderStageOutline = Color(0x4DFFFFFF)
    val bgCameraScrim = Color(0x6B000000)
    val bgStageScrim = Color(0x8C000000)
    val bgEditorBlur = Color(0x29000000)
    val bgTextEntryScrim = Color(0x8C000000)
    val bgCropDim = Color(0x94000000)
    val borderCropGrid = Color(0x73FFFFFF)
    val bgSheetHandleOnStage = Color(0x57FFFFFF)
    val bgRail = Color(0x33FFFFFF)
    val borderRailEdge = Color(0x24000000)
    val textOnStage = Color(0xFFFFFFFF)
    val textOnStageSecondary = Color(0x9EFFFFFF)
    val textOnStageMuted = Color(0xFFA3A3A0)
    val iconOnStage = Color(0xFFFFFFFF)
    val progressTrackOnDark = Color(0x61FFFFFF)
    val annotationDefault = Color(0xFFFF3B2F)
    val annotationCoral = Color(0xFFE75B50)
    val annotationGreen = Color(0xFF34C759)
    val annotationBlue = Color(0xFF0A84FF)
    val annotationWhite = Color(0xFFFFFFFF)
    val annotationBlack = Color(0xFF151515)
}

val LocalShowHowColors = staticCompositionLocalOf { LightColors }
