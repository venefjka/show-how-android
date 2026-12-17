package app.showhow.navigation

import kotlinx.serialization.Serializable

/* One route per screen. S03 is a state of the library, not a route. */
@Serializable data object Library                          // S02 (S03 folder view inside)
@Serializable data class Onboarding(val replay: Boolean = false) // S01
@Serializable data class Capture(val guideId: String, val stepId: String? = null, val anchorId: String? = null, val before: Boolean = false) // S04
@Serializable data class Constructor(val guideId: String)  // S05
@Serializable data class StepEditor(
    val guideId: String,
    val stepId: String? = null,
    val newStep: Boolean = false,
    val anchorId: String? = null,
    val before: Boolean = false,
    val fromConstructor: Boolean = false,
) // S06
@Serializable data class PhotoEditor(val photoId: String)  // S07
@Serializable data class Reader(val guideId: String)       // S08
@Serializable data object Settings                         // S10
@Serializable data object PrivacyPolicy                    // S10
@Serializable data object Licenses                         // S10
@Serializable data class LicenseDetails(val id: String)     // S10
@Serializable data object DebugSettings
@Serializable data object ComponentGallery                 // debug: foundation components
@Serializable data object RenderSpike                      // debug render check
