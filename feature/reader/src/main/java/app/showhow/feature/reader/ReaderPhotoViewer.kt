package app.showhow.feature.reader

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.showhow.designsystem.component.*
import app.showhow.designsystem.theme.ShowHow
import app.showhow.designsystem.theme.StageColors
import app.showhow.model.StepPhoto
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import java.io.File
import kotlinx.coroutines.launch

@Composable
internal fun ReaderPhotoViewer(
    photos: List<StepPhoto>,
    index: Int,
    source: Rect,
    onSelect: (Int) -> Unit,
    onClose: () -> Unit,
    isCover: Boolean = false,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val entrance = remember { Animatable(0f) }
    val settle = remember { Animatable(1f) }
    var closing by remember { mutableStateOf(false) }
    var chrome by rememberSaveable { mutableStateOf(true) }
    var viewport by remember { mutableStateOf(Rect.Zero) }
    var root by remember { mutableStateOf(Rect.Zero) }
    val imageSizes = remember { mutableStateMapOf<String, Size>() }
    val imageErrors = remember { mutableStateMapOf<String, Boolean>() }
    val imagePath = photos[index].imagePath
    val imageSize = imageSizes[imagePath] ?: Size.Zero
    val imageFailed = imageErrors[imagePath] == true
    var zoom by remember(index) { mutableFloatStateOf(1f) }
    var pan by remember(index) { mutableStateOf(Offset.Zero) }
    var drag by remember { mutableStateOf(Offset.Zero) }
    var settleFrom by remember { mutableStateOf(Offset.Zero) }
    var busy by remember { mutableStateOf(false) }
    val fitted = fittedPhoto(viewport.size, imageSize)
    val motion = drag + settleFrom * (1f - settle.value)
    val gap = with(LocalDensity.current) { 16.dp.toPx() }
    val dismissDistance = with(LocalDensity.current) { 110.dp.toPx() }
    val travel = viewport.width + gap

    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(300, easing = EaseOutCubic)) }
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightNavigationBars = false
        onDispose { if (before != null) controller.isAppearanceLightNavigationBars = before }
    }

    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            entrance.animateTo(0f, tween(260, easing = EaseOutCubic))
            onClose()
        }
    }

    fun finishDrag(next: Int = index) {
        busy = true
        scope.launch {
            settle.snapTo(0f)
            if (next != index) {
                val end = Offset((index - next) * travel, 0f)
                settleFrom = drag - end
                drag = end
                settle.animateTo(1f, tween(320, easing = EaseOutCubic))
                onSelect(next)
            } else {
                settleFrom = drag
                drag = Offset.Zero
                settle.animateTo(1f, tween(260, easing = EaseOutCubic))
            }
            drag = Offset.Zero
            settleFrom = Offset.Zero
            busy = false
        }
    }

    BackHandler { close() }
    var saving by remember { mutableStateOf(false) }
    var documentSource by rememberSaveable { mutableStateOf<String?>(null) }
    fun save(path: String, uri: Uri? = null) {
        saving = true
        scope.launch {
            val saved = saveReaderPhoto(context.applicationContext, path, uri)
            saving = false
            val message = if (saved) "Фото сохранено"
                else "Не удалось сохранить фото. Проверьте, хватает ли места на телефоне."
            Toast.makeText(context, message, if (saved) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
        }
    }
    // On Android 8–9 the system picker provides write access to one file without storage permission.
    val createDocument = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val path = documentSource
        documentSource = null
        val uri = result.data?.data.takeIf { result.resultCode == Activity.RESULT_OK }
        if (uri != null && path != null) save(path, uri)
    }

    val currentImageSize by rememberUpdatedState(imageSize)
    val touch = Modifier
        .pointerInput(index, busy, closing) {
            detectTapGestures(
                onTap = { if (!closing) chrome = !chrome },
                onDoubleTap = { point ->
                    if (!closing && !busy) {
                        val target = if (zoom > 1f) 1f else 2.5f
                        val center = point - Offset(size.width / 2f, size.height / 2f)
                        pan = photoPan(photoZoomPan(pan, center, zoom, target), viewport.size, fittedPhoto(viewport.size, currentImageSize), target)
                        zoom = target
                    }
                },
            )
        }
        .readerPhotoGestures(
            key = photos[index].id,
            enabled = !busy && !closing,
            isZoomed = { zoom > 1f },
            onTransform = { center, delta, factor ->
                val target = (zoom * factor).coerceIn(1f, 4f)
                pan = photoPan(photoZoomPan(pan, center - Offset(viewport.width / 2, viewport.height / 2), zoom, target) + delta,
                    viewport.size, fittedPhoto(viewport.size, currentImageSize), target)
                zoom = target
                drag = Offset.Zero
            },
            onDrag = { distance, horizontal ->
                drag = if (horizontal) {
                    val atEnd = (distance.x > 0 && index == 0) || (distance.x < 0 && index == photos.lastIndex)
                    Offset(distance.x * if (atEnd) .25f else 1f, 0f)
                } else Offset(0f, distance.y.coerceAtLeast(0f))
            },
            onRelease = { horizontal, velocity, flick ->
                if (!horizontal && (drag.y > dismissDistance || drag.y > 0 && velocity > flick)) close()
                else {
                    val direction = if (horizontal) pageDirection(drag.x, velocity, viewport.width, flick) else 0
                    finishDrag((index + direction).coerceIn(photos.indices))
                }
            },
            onCancel = { if (drag != Offset.Zero) finishDrag() },
        )

    val progress = entrance.value
    val dismissFraction = (motion.y / viewport.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val backgroundAlpha = (1f - dismissFraction / .6f).coerceAtLeast(0f)
    BoxWithConstraints(
        Modifier.fillMaxSize().clipToBounds()
            .onGloballyPositioned { root = it.boundsInRoot() }
            .background(Color.Black.copy(alpha = progress * backgroundAlpha))
            .semantics { paneTitle = if (isCover) "Обложка инструкции" else "Фото шага" },
    ) {
        // The entire overlay owns pointer input, including the compact layout's chrome bands.
        Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { chrome = !chrome } })
        val compact = maxHeight < 700.dp
        val multiple = photos.size > 1
        val bars = WindowInsets.systemBars.asPaddingValues()
        val top = if (compact) bars.calculateTopPadding() + 48.dp else 0.dp
        val bottom = if (compact) bars.calculateBottomPadding() + if (multiple) 56.dp else 16.dp else 0.dp
        val localViewport = viewport.translate(-root.topLeft)
        val (originOffset, originScale) = photoOrigin(source, localViewport, fitted)
        Box(Modifier.fillMaxSize().padding(top = top, bottom = bottom)
            .onGloballyPositioned { viewport = it.boundsInRoot() }.then(touch)
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(if (chrome) "Скрыть кнопки" else "Показать кнопки") {
                        chrome = !chrome
                        true
                    },
                    CustomAccessibilityAction(if (zoom > 1f) "Исходный масштаб" else "Увеличить фото") {
                        pan = Offset.Zero
                        zoom = if (zoom > 1f) 1f else 2.5f
                        true
                    },
                )
            }) {
            for (position in (index - 1).coerceAtLeast(0)..(index + 1).coerceAtMost(photos.lastIndex)) {
                val current = position == index
                val path = photos[position].imagePath
                AsyncImage(
                    model = remember(context, path) { ImageRequest.Builder(context).data(File(path)).size(3072).build() },
                    contentDescription = when {
                        !current -> null
                        isCover -> "Обложка инструкции"
                        else -> "Фото ${index + 1} из ${photos.size}"
                    },
                    onSuccess = {
                        imageSizes[path] = Size(it.result.image.width.toFloat(), it.result.image.height.toFloat())
                        imageErrors.remove(path)
                    },
                    onError = { imageErrors[path] = true },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.matchParentSize().graphicsLayer {
                        if (current) {
                            val scale = originScale + (zoom * (1f - .3f * dismissFraction) - originScale) * progress
                            scaleX = scale
                            scaleY = scale
                            translationX = originOffset.x * (1f - progress) + (motion.x + pan.x) * progress
                            translationY = originOffset.y * (1f - progress) + (motion.y + pan.y) * progress
                        } else {
                            alpha = if (motion.y == 0f && zoom == 1f && !closing) progress else 0f
                            translationX = (position - index) * travel + motion.x
                        }
                    },
                )
            }
            if (imageFailed) Text("Фото недоступно", Modifier.align(Alignment.Center), color = Color.White,
                style = ShowHow.type.bodyDefault)
        }

        if (chrome && motion.y == 0f && !closing) {
            ViewerHeader(
                index, photos.size, compact, Modifier.align(Alignment.TopCenter).alpha(progress),
                canSave = !saving && documentSource == null && !imageFailed && !imageSize.isEmpty(),
                close = ::close,
                save = {
                    val path = photos[index].imagePath
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) save(path)
                    else {
                        documentSource = path
                        createDocument.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = readerPhotoMimeType(path)
                            putExtra(Intent.EXTRA_TITLE, readerPhotoName(path))
                        })
                    }
                },
            )
            if (multiple) ViewerThumbs(photos, index, compact, Modifier.align(Alignment.BottomCenter).alpha(progress)) {
                if (!busy && it != index) onSelect(it)
            }
        }
    }
}

private val topScrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = .60f), .7f to Color.Black.copy(alpha = .35f), 1f to Color.Transparent,
)
private val bottomScrim = Brush.verticalGradient(
    0f to Color.Transparent, .3f to Color.Black.copy(alpha = .35f), 1f to Color.Black.copy(alpha = .60f),
)

@Composable
private fun ViewerHeader(
    index: Int, count: Int, compact: Boolean, modifier: Modifier,
    canSave: Boolean, close: () -> Unit, save: () -> Unit,
) {
    val size = if (compact) 40.dp else 48.dp
    Box(modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.background(topScrim))
        .statusBarsPadding().padding(horizontal = if (compact) 16.dp else 20.dp)
        .padding(bottom = if (compact) 0.dp else 24.dp).height(if (compact) 48.dp else 64.dp)) {
        RoundIconButton(ShIcons.X, "Закрыть", close, Modifier.align(Alignment.CenterStart), RoundButtonStyle.Stage, size)
        if (count > 1) Text("${index + 1} из $count", Modifier.align(Alignment.Center), color = StageColors.textOnStage,
            style = ShowHow.type.labelLarge.copy(fontSize = 15.sp, lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
        RoundIconButton(ShIcons.Download, "Сохранить фото", save, Modifier.align(Alignment.CenterEnd),
            RoundButtonStyle.Stage, size, enabled = canSave)
    }
}

@Composable
private fun ViewerThumbs(photos: List<StepPhoto>, index: Int, compact: Boolean, modifier: Modifier, select: (Int) -> Unit) {
    val shape = RoundedCornerShape(if (compact) 8.dp else 12.dp)
    Row(
        modifier.fillMaxWidth().then(if (compact) Modifier else Modifier.background(bottomScrim))
            .navigationBarsPadding().padding(top = if (compact) 10.dp else 32.dp, bottom = if (compact) 6.dp else 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        photos.forEachIndexed { position, photo ->
            var focused by remember(photo.id) { mutableStateOf(false) }
            Box(Modifier.size(if (compact) 40.dp else 56.dp).clip(shape)
                .then(if (focused) Modifier.border(2.dp, Color.White, shape) else Modifier)
                .onFocusChanged { focused = it.isFocused }
                .clickable(role = Role.Button) { select(position) }
                .semantics { contentDescription = "Фото ${position + 1}"; selected = position == index }) {
                Box(Modifier.matchParentSize().alpha(if (position == index) 1f else .45f)) {
                    StepPhotoThumbImage(photo.imagePath)
                }
            }
        }
    }
}

