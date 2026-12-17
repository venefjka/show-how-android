package app.showhow

import android.content.res.AssetManager
import app.showhow.data.repo.StarterGuidePhoto
import app.showhow.data.repo.StarterGuideSection
import app.showhow.data.repo.StarterGuideStep
import app.showhow.render.EditModel
import app.showhow.render.EditObject
import app.showhow.render.NPoint


internal const val WELCOME_GUIDE_TITLE = "Как пользоваться Show How"
internal const val WELCOME_GUIDE_FOLDER = "Важное"
internal const val WELCOME_GUIDE_DESCRIPTION =
    "Создайте инструкцию с фотографиями, добавьте пояснения и отправьте её в PDF.\n\n" +
        "Эту инструкцию можно редактировать, копировать и удалять в библиотеке."

internal fun welcomeGuideSections(assets: AssetManager): List<StarterGuideSection> {
    fun photo(file: String, vararg marks: EditObject) = StarterGuidePhoto(
        open = { assets.open("welcome/$file") },
        editJson = EditModel(objects = marks.toList()).toJson(),
    )

    return listOf(
        StarterGuideSection("Начало работы", listOf(
            StarterGuideStep(
                "Создайте свою первую инструкцию",
                "В библиотеке нажмите «Создать». В открывшемся меню выберите «Новый шаг».",
                listOf(
                    photo("1-1-1.jpg", arrow(.408f, .415f, .746f, .649f)),
                    photo("1-1-2.JPG", underline(.282f, .472f, .48f)),
                ),
            ),
            StarterGuideStep(
                "Опишите шаг и добавьте фото",
                "Напишите, что нужно сделать. Чтобы показать действие, нажмите «Снять» или «Из галереи».\n\n" +
                    "Нажмите «Новый шаг», чтобы добавить следующее действие.",
                listOf(
                    photo("1-2-1.JPG", edge(), underline(.048f, .733f, .613f)),
                    photo("1-2-2.JPG", edge(), underline(.261f, .682f, .749f, pale = true)),
                    photo("1-2-3.JPG", arrow(.386f, .211f, .723f, .452f)),
                ),
            ),
            StarterGuideStep(
                "Уточните детали и завершите инструкцию",
                "Нажмите на выбранное фото в редакторе шага. Добавьте стрелку, обводку или подпись. " +
                    "Нажмите галочку, чтобы применить правки и вернуться к шагу.\n\n" +
                    "Нажмите «Все шаги», введите название инструкции и нажмите «Готово». Откроется оглавление.",
                listOf(
                    photo("1-3-1.jpg", edge(), underline(.34f, .526f, .664f)),
                    photo("1-3-2.jpg", underline(.838f, .121f, .942f, pale = true)),
                    photo("1-3-3.jpg", edge(), underline(.264f, .468f, .553f, pale = true)),
                    photo("1-3-4.JPEG", underline(.049f, .240f, .635f), arrow(.437f, .655f, .771f, .792f, id = 2)),
                ),
            ),
        )),
        StarterGuideSection("Когда шагов много", listOf(
            StarterGuideStep(
                "Создайте шаги из серии фото",
                "В меню «Шаги из фото» выберите «Снять серию» или «Из галереи». Из каждого снимка получится отдельный шаг.",
                listOf(photo("2-4-1.jpg", underline(.281f, .661f, .528f))),
            ),
            StarterGuideStep(
                "Разбейте инструкцию на разделы",
                "В меню «Добавить» выберите «Новый раздел». Например, в инструкции по очистке кофемашины " +
                    "можно отделить «Подготовку», «Очистку» и «Сборку».",
                listOf(photo("2-5-1.jpg", underline(.284f, .484f, .553f))),
            ),
            StarterGuideStep(
                "Вставьте пропущенный шаг",
                "Удерживайте нужный шаг и выберите «Шаг ниже». Номера обновятся автоматически.",
                listOf(photo("2-6-1.jpg", underline(.282f, .472f, .461f))),
            ),
        )),
        StarterGuideSection("Перед отправкой", listOf(
            StarterGuideStep(
                "Перепроверьте инструкцию",
                "Нажмите значок документа в оглавлении, чтобы открыть предпросмотр PDF. Проверьте три вещи: " +
                    "шаги идут по порядку, важные детали видны, а по тексту понятно, что делать.",
                listOf(photo("3-7-1.jpg", underline(.704f, .111f, .805f, pale = true))),
            ),
            StarterGuideStep(
                "Сохраните или отправьте PDF",
                "В предпросмотре нажмите «Сохранить» и выберите, куда сохранить файл. " +
                    "Чтобы отправить PDF, нажмите «Поделиться» и выберите приложение.\n\n" +
                    "Получатель сможет открыть PDF без Show How.",
                listOf(photo("3-8-1.jpg",
                    underline(.198f, .939f, .397f),
                    underline(.647f, .939f, .870f, pale = true, id = 2),
                )),
            ),
        )),
    )
}

// Normalized coordinates on the supplied screenshots. Marks remain editable in the photo editor.
private const val MARK_WIDTH = .006f
private val markColor = 0xD8CF5148.toInt()

private fun arrow(x: Float, y: Float, toX: Float, toY: Float, id: Long = 1): EditObject.Pen {
    val dx = toX - x
    val dy = toY - y
    val tip = NPoint(toX, toY)
    val stroke = buildList {
        for (i in 0..28) {
            val t = i / 28f
            // A shallow initial sweep turns towards the control at the end.
            add(NPoint(x + dx * (1.7f * t - .7f * t * t), y + dy * t * t))
        }
        // Repeat the corners so pen smoothing preserves the open arrowhead.
        val left = NPoint(toX - dx * .107f, toY - dy * .102f)
        add(tip)
        add(left)
        add(left)
        add(tip)
        add(tip)
        add(NPoint(toX + dx * .018f, toY - dy * .204f))
    }
    return EditObject.Pen(id, stroke, markColor, MARK_WIDTH)
}

private fun underline(left: Float, y: Float, right: Float, pale: Boolean = false, id: Long = 1): EditObject.Pen {
    val span = right - left
    val waves = (span * 6f).coerceIn(1.25f, 3f)
    val amplitude = minOf(.008f, span * .024f)
    val points = List(33) { i ->
        val t = i / 32f
        val taper = kotlin.math.sin(Math.PI * t)
        val oscillation = kotlin.math.sin(2 * Math.PI * waves * t)
        NPoint(left + span * t, y + (amplitude * taper * oscillation).toFloat())
    }
    return EditObject.Pen(id, points, if (pale) 0xDDF6EDE7.toInt() else markColor, MARK_WIDTH)
}

// Single translucent hairline on the dark editor captures that meet the reader stage.
private fun edge() = EditObject.Pen(
    100, listOf(
        NPoint(.002f, .002f), NPoint(.998f, .002f), NPoint(.998f, .002f),
        NPoint(.998f, .998f), NPoint(.998f, .998f), NPoint(.002f, .998f),
        NPoint(.002f, .998f), NPoint(.002f, .002f), NPoint(.002f, .002f),
    ), 0x687D8084, .004f,
)
