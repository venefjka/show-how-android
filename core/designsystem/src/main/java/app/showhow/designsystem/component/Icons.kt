package app.showhow.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.R

/* Lucide icons (ISC licence), 24 × 24, stroke 1.8, ported from the prototype set. */
@Immutable
@JvmInline
value class ShIcon(@DrawableRes val res: Int)

object ShIcons {
    val Crop = ShIcon(R.drawable.ic_editor_crop)
    val Mirror = ShIcon(R.drawable.ic_editor_mirror)
    val RotateLeft = ShIcon(R.drawable.ic_editor_rotate_left)
    val RotateRight = ShIcon(R.drawable.ic_editor_rotate_right)
    val ArrowUpRight = ShIcon(R.drawable.ic_editor_arrow_up_right)
    val Rectangle = ShIcon(R.drawable.ic_editor_rectangle)
    val Ellipse = ShIcon(R.drawable.ic_editor_ellipse)
    val Type = ShIcon(R.drawable.ic_editor_type)
    val Pipette = ShIcon(R.drawable.ic_editor_pipette)
    val Redo = ShIcon(R.drawable.ic_editor_redo)
    val EditLabel = ShIcon(R.drawable.ic_editor_edit_label)
    val FillOff = ShIcon(R.drawable.ic_editor_fill_off)
    val FillOn = ShIcon(R.drawable.ic_editor_fill_on)
    val TextBg = ShIcon(R.drawable.ic_editor_text_bg)
    val TextPlain = ShIcon(R.drawable.ic_editor_text_plain)
    val Search = ShIcon(R.drawable.ic_search)
    val Settings = ShIcon(R.drawable.ic_settings)
    val Plus = ShIcon(R.drawable.ic_plus)
    val Back = ShIcon(R.drawable.ic_back)
    val Undo = ShIcon(R.drawable.ic_undo)
    val Forward = ShIcon(R.drawable.ic_forward)
    val ChevronRight = ShIcon(R.drawable.ic_chevron_right)
    val ChevronLeft = ShIcon(R.drawable.ic_chevron_left)
    val ChevronDown = ShIcon(R.drawable.ic_chevron_down)
    val Pencil = ShIcon(R.drawable.ic_pencil)
    /** The Show How mark, not a Lucide icon. */
    val Mark = ShIcon(R.drawable.ic_mark)
    val Trash = ShIcon(R.drawable.ic_trash)
    val Folder = ShIcon(R.drawable.ic_folder)
    val FolderPlus = ShIcon(R.drawable.ic_folder_plus)
    val Image = ShIcon(R.drawable.ic_image)
    val Images = ShIcon(R.drawable.ic_images)
    val Camera = ShIcon(R.drawable.ic_camera)
    val ListPlus = ShIcon(R.drawable.ic_list_plus)
    val Sort = ShIcon(R.drawable.ic_sort)
    val More = ShIcon(R.drawable.ic_more)
    val Copy = ShIcon(R.drawable.ic_copy)
    val Expand = ShIcon(R.drawable.ic_expand)
    val Check = ShIcon(R.drawable.ic_check)
    val CircleCheck = ShIcon(R.drawable.ic_circle_check)
    val X = ShIcon(R.drawable.ic_x)
    val Clock = ShIcon(R.drawable.ic_clock)
    val Az = ShIcon(R.drawable.ic_az)
    val Draft = ShIcon(R.drawable.ic_draft)
    val FilePdf = ShIcon(R.drawable.ic_file_pdf)
    val FileText = ShIcon(R.drawable.ic_file_text)
    val Download = ShIcon(R.drawable.ic_download)
    val Sun = ShIcon(R.drawable.ic_sun)
    val Moon = ShIcon(R.drawable.ic_moon)
    val SunMoon = ShIcon(R.drawable.ic_sun_moon)
    val Replay = ShIcon(R.drawable.ic_replay)
    val Mail = ShIcon(R.drawable.ic_mail)
    val Shield = ShIcon(R.drawable.ic_shield)
    val Info = ShIcon(R.drawable.ic_info)
    val Book = ShIcon(R.drawable.ic_book)
    val Eraser = ShIcon(R.drawable.ic_eraser)
    val Share = ShIcon(R.drawable.ic_share)
    val ExportUp = ShIcon(R.drawable.ic_export_up)
    val List = ShIcon(R.drawable.ic_list)
    val Flash = ShIcon(R.drawable.ic_flash)
    val FlashOff = ShIcon(R.drawable.ic_flash_off)
    val SwitchCam = ShIcon(R.drawable.ic_switch_cam)
}

/** An icon tinted with [tint]. Pass [contentDescription] only when the icon stands alone. */
@Composable
fun Icon(icon: ShIcon, contentDescription: String?, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Icon(painterResource(icon.res), contentDescription, modifier.size(size), tint)
}
