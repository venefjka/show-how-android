package app.showhow.render

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The editable photo edit. Everything is in **normalized original-photo
 * coordinates**: x and y in 0…1 of the original's width and height, so one model renders at any size.
 * Widths and text sizes are fractions of the original's width (the prototype's pixel values ÷ 1280).
 * Crop, rotation and mirror only change what is shown; objects stay where they are on the photo.
 */
@Serializable
data class EditModel(
    val version: Int = VERSION,
    val crop: NRect = NRect.Full,
    /** Clockwise quarter turns, 0…3. */
    val rotation: Int = 0,
    val mirror: Boolean = false,
    val objects: List<EditObject> = emptyList(),
) {
    fun toJson(): String = JSON.encodeToString(serializer(), this)

    companion object {
        const val VERSION = 1
        internal val JSON = Json { ignoreUnknownKeys = true; encodeDefaults = false; classDiscriminator = "t" }
        /** Older versions keep opening after app updates (migrate here when VERSION grows). */
        fun fromJson(json: String): EditModel = JSON.decodeFromString(serializer(), json)
    }
}

@Serializable data class NPoint(val x: Float, val y: Float)

@Serializable
data class NRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
    companion object { val Full = NRect(0f, 0f, 1f, 1f) }
}

/** Colour as ARGB. */
@Serializable
sealed interface EditObject {
    val id: Long

    @Serializable @SerialName("pen")
    data class Pen(override val id: Long, val points: List<NPoint>, val color: Int, val width: Float) : EditObject

    /** Removes parts of pen strokes only; stored as geometry, applied in order (§6.1). */
    @Serializable @SerialName("erase")
    data class Eraser(override val id: Long, val points: List<NPoint>, val width: Float) : EditObject

    @Serializable @SerialName("arrow")
    data class Arrow(override val id: Long, val from: NPoint, val to: NPoint, val color: Int, val width: Float) : EditObject

    @Serializable @SerialName("rect")
    data class Rect(
        override val id: Long, val box: NRect, val color: Int, val width: Float,
        val filled: Boolean = false, val angleDegrees: Float = 0f,
    ) : EditObject

    @Serializable @SerialName("ellipse")
    data class Ellipse(
        override val id: Long, val box: NRect, val color: Int, val width: Float,
        val filled: Boolean = false, val angleDegrees: Float = 0f,
    ) : EditObject

    /** [at] is the top-left of the label in photo space; [size] is the text height as a fraction of the photo width. */
    @Serializable @SerialName("text")
    data class Text(
        override val id: Long,
        val at: NPoint,
        val text: String,
        val color: Int,
        val size: Float,
        val background: Boolean = false,
        /** Clockwise quarter turns in original-photo space. */
        val rotation: Int = 0,
        val angleDegrees: Float = 0f,
    ) : EditObject
}
