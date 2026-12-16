package com.lotoeduca.client.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.NinePatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.scenes.scene2d.ui.Label
import com.badlogic.gdx.scenes.scene2d.ui.List as GdxList
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox
import com.badlogic.gdx.scenes.scene2d.ui.Skin
import com.badlogic.gdx.scenes.scene2d.ui.TextButton
import com.badlogic.gdx.scenes.scene2d.ui.TextField
import com.badlogic.gdx.scenes.scene2d.ui.Window
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Disposable
import kotlin.math.max

class UiSkinFactory : Disposable {

    private val managedTextures = mutableListOf<Texture>()
    private val managedFonts = mutableListOf<BitmapFont>()

    var supportsExtendedGlyphs: Boolean = false
        private set

    val skin: Skin = buildSkin()

    private fun buildSkin(): Skin {
        val skin = Skin()

        val titleFont = createFont(size = 38, fallbackScale = 2.4f)
        val codeFont = createFont(size = 42, fallbackScale = 2.7f)
        val questionFont = createFont(size = 44, fallbackScale = 2.85f)
        val subtitleFont = createFont(size = 24, fallbackScale = 1.55f)
        val bodyFont = createFont(size = 20, fallbackScale = 1.3f)
        val smallFont = createFont(size = 16, fallbackScale = 1.05f)

        // Adaptive 4x4 card typography (large: 1-4 chars, medium: 5-8 chars, small: 9+ chars)
        val cardLargeFont = createFont(size = 38, fallbackScale = 2.5f)
        val cardMediumFont = createFont(size = 26, fallbackScale = 1.75f)
        val cardSmallFont = createFont(size = 20, fallbackScale = 1.3f)

        skin.add("font-title", titleFont)
        skin.add("font-code", codeFont)
        skin.add("font-question", questionFont)
        skin.add("font-subtitle", subtitleFont)
        skin.add("default-font", bodyFont)
        skin.add("font-small", smallFont)
        skin.add("font-card-large", cardLargeFont)
        skin.add("font-card-medium", cardMediumFont)
        skin.add("font-card-small", cardSmallFont)

        // Festive Mexican Lotería drawables
        val cardBg = createRoundedDrawable(COLOR_CARD, COLOR_BORDER, borderPx = 2, radius = 12, bevelPx = 3, pad = 16)
        val panelBg = createRoundedDrawable(COLOR_SURFACE, COLOR_BORDER, borderPx = 1, radius = 10, bevelPx = 2, pad = 12)
        val hudBg = createRoundedDrawable(COLOR_TALAVERA_DARK, COLOR_TALAVERA_BLUE, borderPx = 2, radius = 12, bevelPx = 3, pad = 12)
        val bannerBg = createRoundedDrawable(COLOR_TALAVERA_BLUE, COLOR_CEMPASUCHIL, borderPx = 2, radius = 14, bevelPx = 3, pad = 14)
        val questionCardBg = createRoundedDrawable(COLOR_AMATE_CREAM, COLOR_CEMPASUCHIL, borderPx = 2, radius = 10, bevelPx = 2, pad = 14)
        val overlayBg = createSolidDrawable(Color(0.05f, 0.04f, 0.06f, 0.88f))
        val progressBg = createRoundedDrawable(COLOR_INPUT_BG, COLOR_TALAVERA_DARK, borderPx = 1, radius = 4, bevelPx = 0, pad = 0)
        val progressFill = createRoundedDrawable(COLOR_CEMPASUCHIL, COLOR_CEMPASUCHIL, borderPx = 0, radius = 4, bevelPx = 0, pad = 0)

        skin.add("card-bg", cardBg, Drawable::class.java)
        skin.add("panel-bg", panelBg, Drawable::class.java)
        skin.add("hud-bg", hudBg, Drawable::class.java)
        skin.add("banner-bg", bannerBg, Drawable::class.java)
        skin.add("question-card-bg", questionCardBg, Drawable::class.java)
        skin.add("overlay-bg", overlayBg, Drawable::class.java)
        skin.add("progress-bg", progressBg, Drawable::class.java)
        skin.add("progress-fill", progressFill, Drawable::class.java)

        // Label styles (high contrast: cream #FFF8E7 on dark/pink/blue, charcoal #1E1B18 on cream/yellow)
        skin.add("default", Label.LabelStyle(bodyFont, COLOR_AMATE_CREAM))
        skin.add("title", Label.LabelStyle(titleFont, COLOR_AMATE_CREAM))
        skin.add("subtitle", Label.LabelStyle(subtitleFont, COLOR_AMATE_CREAM))
        skin.add("code", Label.LabelStyle(codeFont, COLOR_CEMPASUCHIL))
        skin.add("muted", Label.LabelStyle(smallFont, COLOR_TEXT_MUTED))
        skin.add("error", Label.LabelStyle(smallFont, COLOR_ALERT_LIGHT))
        skin.add("success", Label.LabelStyle(smallFont, COLOR_CEMPASUCHIL))
        skin.add("host-badge", Label.LabelStyle(smallFont, COLOR_CEMPASUCHIL))
        skin.add("question-dark", Label.LabelStyle(questionFont, COLOR_CHARCOAL_INK))
        skin.add("card-large", Label.LabelStyle(cardLargeFont, COLOR_CHARCOAL_INK))
        skin.add("card-medium", Label.LabelStyle(cardMediumFont, COLOR_CHARCOAL_INK))
        skin.add("card-small", Label.LabelStyle(cardSmallFont, COLOR_CHARCOAL_INK))

        // Button styles: Primary = Rosa Mexicano (#E4007C), Secondary = Azul Talavera (#1565C0), Danger = Rojo Alerta (#C62828)
        skin.add("default", createButtonStyle(bodyFont, COLOR_ROSA_MEXICANO, COLOR_ROSA_MEXICANO_DOWN, COLOR_DISABLED))
        skin.add("primary", createButtonStyle(bodyFont, COLOR_ROSA_MEXICANO, COLOR_ROSA_MEXICANO_DOWN, COLOR_DISABLED))
        skin.add("secondary", createButtonStyle(bodyFont, COLOR_TALAVERA_BLUE, COLOR_TALAVERA_BLUE_DOWN, COLOR_DISABLED))
        skin.add("danger", createButtonStyle(bodyFont, COLOR_ALERT_RED, COLOR_ALERT_RED_DOWN, COLOR_DISABLED))
        skin.add("chip", createButtonStyle(smallFont, COLOR_SURFACE, COLOR_BORDER, COLOR_DISABLED, pad = 10))
        skin.add("chip-selected", createButtonStyle(smallFont, COLOR_TALAVERA_BLUE, COLOR_TALAVERA_BLUE_DOWN, COLOR_DISABLED, pad = 10))

        // 4x4 Lotería card cell styles for each adaptive typography tier
        registerAdaptiveCellStyles(skin, "large", cardLargeFont)
        registerAdaptiveCellStyles(skin, "medium", cardMediumFont)
        registerAdaptiveCellStyles(skin, "small", cardSmallFont)

        // Default aliases (medium) for any generic lookup
        skin.add("cell", skin.get("cell-medium", TextButton.TextButtonStyle::class.java))
        skin.add("cell-marked", skin.get("cell-marked-medium", TextButton.TextButtonStyle::class.java))
        skin.add("cell-winner", skin.get("cell-winner-medium", TextButton.TextButtonStyle::class.java))
        skin.add("cell-error", skin.get("cell-error-medium", TextButton.TextButtonStyle::class.java))

        // TextField style
        val fieldStyle = TextField.TextFieldStyle().apply {
            font = bodyFont
            fontColor = COLOR_AMATE_CREAM
            messageFont = bodyFont
            messageFontColor = COLOR_TEXT_MUTED
            background = createRoundedDrawable(COLOR_INPUT_BG, COLOR_BORDER, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            focusedBackground = createRoundedDrawable(COLOR_INPUT_BG, COLOR_CEMPASUCHIL, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            disabledBackground = createRoundedDrawable(COLOR_DISABLED, COLOR_BORDER, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            cursor = createSolidDrawable(COLOR_CEMPASUCHIL, width = 2, height = 24)
            selection = createSolidDrawable(Color(0.89f, 0.0f, 0.49f, 0.40f))
        }
        skin.add("default", fieldStyle)

        // SelectBox style
        val listStyle = GdxList.ListStyle().apply {
            font = bodyFont
            fontColorSelected = COLOR_WHITE
            fontColorUnselected = COLOR_TEXT_MUTED
            background = createRoundedDrawable(COLOR_CARD, COLOR_BORDER, borderPx = 2, radius = 8, bevelPx = 0, pad = 8)
            selection = createSolidDrawable(COLOR_TALAVERA_BLUE).apply {
                topHeight = 8f
                bottomHeight = 8f
                leftWidth = 10f
                rightWidth = 10f
            }
        }
        val scrollStyle = ScrollPane.ScrollPaneStyle().apply {
            background = createRoundedDrawable(COLOR_CARD, COLOR_BORDER, borderPx = 1, radius = 8, bevelPx = 0, pad = 4)
        }
        val selectBoxStyle = SelectBox.SelectBoxStyle().apply {
            font = bodyFont
            fontColor = COLOR_AMATE_CREAM
            disabledFontColor = COLOR_TEXT_MUTED
            background = createRoundedDrawable(COLOR_INPUT_BG, COLOR_BORDER, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            backgroundOver = createRoundedDrawable(COLOR_INPUT_BG, COLOR_TALAVERA_BLUE, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            backgroundOpen = createRoundedDrawable(COLOR_INPUT_BG, COLOR_CEMPASUCHIL, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            backgroundDisabled = createRoundedDrawable(COLOR_DISABLED, COLOR_BORDER, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            this.scrollStyle = scrollStyle
            this.listStyle = listStyle
        }
        skin.add("default", selectBoxStyle)

        // Window / Dialog style
        val windowStyle = Window.WindowStyle(subtitleFont, COLOR_CEMPASUCHIL, cardBg).apply {
            stageBackground = overlayBg
        }
        skin.add("default", windowStyle)

        return skin
    }

    private fun registerAdaptiveCellStyles(skin: Skin, tier: String, font: BitmapFont) {
        // Unmarked: Crema papel amate (#FFF8E7) + borde Amarillo cempasúchil (#F9A825) + Tinta carbón (#1E1B18)
        skin.add(
            "cell-$tier",
            createCellButtonStyle(
                font = font,
                fillColor = COLOR_AMATE_CREAM,
                downColor = COLOR_AMATE_CREAM_DOWN,
                borderColor = COLOR_CEMPASUCHIL,
                textColor = COLOR_CHARCOAL_INK
            )
        )
        // Marked: Rosa mexicano (#E4007C) + borde (#FF4DA6) + texto blanco (#FFFFFF)
        skin.add(
            "cell-marked-$tier",
            createCellButtonStyle(
                font = font,
                fillColor = COLOR_ROSA_MEXICANO,
                downColor = COLOR_ROSA_MEXICANO_DOWN,
                borderColor = COLOR_ROSA_BORDER,
                textColor = COLOR_WHITE
            )
        )
        // Winner: Amarillo cempasúchil (#F9A825) + borde crema (#FFF8E7) + Tinta carbón (#1E1B18)
        skin.add(
            "cell-winner-$tier",
            createCellButtonStyle(
                font = font,
                fillColor = COLOR_CEMPASUCHIL,
                downColor = COLOR_CEMPASUCHIL,
                borderColor = COLOR_AMATE_CREAM,
                textColor = COLOR_CHARCOAL_INK
            )
        )
        // Error flash: Rojo alerta (#C62828) + texto blanco (#FFFFFF)
        skin.add(
            "cell-error-$tier",
            createCellButtonStyle(
                font = font,
                fillColor = COLOR_ALERT_RED,
                downColor = COLOR_ALERT_RED_DOWN,
                borderColor = COLOR_ALERT_LIGHT,
                textColor = COLOR_WHITE
            )
        )
    }

    private fun createButtonStyle(
        font: BitmapFont,
        upColor: Color,
        downColor: Color,
        disabledColor: Color,
        pad: Int = 12
    ): TextButton.TextButtonStyle =
        TextButton.TextButtonStyle().apply {
            this.font = font
            fontColor = COLOR_AMATE_CREAM
            downFontColor = COLOR_WHITE
            disabledFontColor = COLOR_TEXT_MUTED
            up = createRoundedDrawable(upColor, darken(upColor, 0.25f), borderPx = 1, radius = 10, bevelPx = 3, pad = pad)
            down = createRoundedDrawable(downColor, darken(downColor, 0.30f), borderPx = 1, radius = 10, bevelPx = 1, pad = pad)
            disabled = createRoundedDrawable(disabledColor, COLOR_BORDER, borderPx = 1, radius = 10, bevelPx = 0, pad = pad)
        }

    private fun createCellButtonStyle(
        font: BitmapFont,
        fillColor: Color,
        downColor: Color,
        borderColor: Color,
        textColor: Color
    ): TextButton.TextButtonStyle =
        TextButton.TextButtonStyle().apply {
            this.font = font
            fontColor = textColor
            downFontColor = textColor
            disabledFontColor = textColor
            up = createRoundedDrawable(fillColor, borderColor, borderPx = 2, radius = 10, bevelPx = 3, pad = 6)
            down = createRoundedDrawable(downColor, borderColor, borderPx = 2, radius = 10, bevelPx = 1, pad = 6)
            disabled = createRoundedDrawable(fillColor, borderColor, borderPx = 2, radius = 10, bevelPx = 2, pad = 6)
        }

    private fun createFont(size: Int, fallbackScale: Float): BitmapFont {
        val candidatePaths = listOf("fonts/Nunito-Regular.ttf", "fonts/Roboto-Regular.ttf", "fonts/default.ttf")
        for (path in candidatePaths) {
            val fileHandle = Gdx.files.internal(path)
            if (fileHandle.exists()) {
                val generator = FreeTypeFontGenerator(fileHandle)
                try {
                    val parameter = FreeTypeFontGenerator.FreeTypeFontParameter().apply {
                        this.size = size
                        characters = FreeTypeFontGenerator.DEFAULT_CHARS + "×÷¿¡áéíóúÁÉÍÓÚñÑüÜ"
                        minFilter = Texture.TextureFilter.Linear
                        magFilter = Texture.TextureFilter.Linear
                    }
                    supportsExtendedGlyphs = true
                    return generator.generateFont(parameter).also { managedFonts.add(it) }
                } finally {
                    generator.dispose()
                }
            }
        }

        return BitmapFont().apply {
            region.texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            data.setScale(fallbackScale)
        }.also { managedFonts.add(it) }
    }

    private fun createSolidDrawable(color: Color, width: Int = 4, height: Int = 4): TextureRegionDrawable {
        val pixmap = Pixmap(width, height, Pixmap.Format.RGBA8888)
        pixmap.setColor(color)
        pixmap.fill()
        val texture = Texture(pixmap).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
        pixmap.dispose()
        managedTextures.add(texture)
        return TextureRegionDrawable(TextureRegion(texture))
    }

    private fun createRoundedDrawable(
        fillColor: Color,
        borderColor: Color,
        borderPx: Int,
        radius: Int,
        bevelPx: Int,
        pad: Int
    ): Drawable {
        val size = 48
        val pixmap = Pixmap(size, size, Pixmap.Format.RGBA8888)
        pixmap.blending = Pixmap.Blending.SourceOver
        pixmap.setColor(0f, 0f, 0f, 0f)
        pixmap.fill()

        drawRoundedRect(pixmap, 0, 0, size, size, radius, borderColor)

        if (bevelPx > 0) {
            val bevelColor = darken(fillColor, 0.22f)
            val innerSize = max(4, size - borderPx * 2)
            drawRoundedRect(pixmap, borderPx, borderPx, innerSize, innerSize, max(2, radius - borderPx), bevelColor)
        }

        val innerW = max(4, size - borderPx * 2)
        val innerH = max(4, size - borderPx * 2 - bevelPx)
        drawRoundedRect(pixmap, borderPx, borderPx, innerW, innerH, max(2, radius - borderPx), fillColor)

        val texture = Texture(pixmap).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
        pixmap.dispose()
        managedTextures.add(texture)

        val split = (radius + borderPx + 2).coerceAtMost(size / 2 - 1)
        val patch = NinePatch(texture, split, split, split, split)
        return NinePatchDrawable(patch).apply {
            topHeight = pad.toFloat()
            bottomHeight = (pad + bevelPx).toFloat()
            leftWidth = pad.toFloat()
            rightWidth = pad.toFloat()
        }
    }

    private fun drawRoundedRect(pixmap: Pixmap, x: Int, y: Int, w: Int, h: Int, r: Int, color: Color) {
        val clampedR = r.coerceIn(0, minOf(w, h) / 2)
        pixmap.setColor(color)
        if (clampedR == 0) {
            pixmap.fillRectangle(x, y, w, h)
            return
        }
        pixmap.fillRectangle(x + clampedR, y, w - clampedR * 2, h)
        pixmap.fillRectangle(x, y + clampedR, w, h - clampedR * 2)
        pixmap.fillCircle(x + clampedR, y + clampedR, clampedR)
        pixmap.fillCircle(x + w - clampedR - 1, y + clampedR, clampedR)
        pixmap.fillCircle(x + clampedR, y + h - clampedR - 1, clampedR)
        pixmap.fillCircle(x + w - clampedR - 1, y + h - clampedR - 1, clampedR)
    }

    private fun darken(color: Color, factor: Float): Color =
        Color(
            (color.r * (1f - factor)).coerceIn(0f, 1f),
            (color.g * (1f - factor)).coerceIn(0f, 1f),
            (color.b * (1f - factor)).coerceIn(0f, 1f),
            color.a
        )

    override fun dispose() {
        skin.dispose()
        managedFonts.forEach { runCatching { it.dispose() } }
        managedFonts.clear()
        managedTextures.forEach { runCatching { it.dispose() } }
        managedTextures.clear()
    }

    companion object {
        // Paleta Clásica Festiva (Lotería Mexicana)
        val COLOR_BACKGROUND: Color = Color.valueOf("161418")
        val COLOR_CARD: Color = Color.valueOf("221F26")
        val COLOR_BORDER: Color = Color.valueOf("3A3542")
        val COLOR_SURFACE: Color = Color.valueOf("2C2832")
        val COLOR_INPUT_BG: Color = Color.valueOf("121015")
        val COLOR_DISABLED: Color = Color.valueOf("3A3542")

        val COLOR_TALAVERA_BLUE: Color = Color.valueOf("1565C0")
        val COLOR_TALAVERA_BLUE_DOWN: Color = Color.valueOf("0D47A1")
        val COLOR_TALAVERA_DARK: Color = Color.valueOf("102A4C")

        val COLOR_ROSA_MEXICANO: Color = Color.valueOf("E4007C")
        val COLOR_ROSA_MEXICANO_DOWN: Color = Color.valueOf("B80063")
        val COLOR_ROSA_BORDER: Color = Color.valueOf("FF4DA6")

        val COLOR_CEMPASUCHIL: Color = Color.valueOf("F9A825")

        val COLOR_AMATE_CREAM: Color = Color.valueOf("FFF8E7")
        val COLOR_AMATE_CREAM_DOWN: Color = Color.valueOf("EFE3C6")
        val COLOR_CHARCOAL_INK: Color = Color.valueOf("1E1B18")

        val COLOR_ALERT_RED: Color = Color.valueOf("C62828")
        val COLOR_ALERT_RED_DOWN: Color = Color.valueOf("8E1B1B")
        val COLOR_ALERT_LIGHT: Color = Color.valueOf("FF8A80")

        val COLOR_WHITE: Color = Color.valueOf("FFFFFF")
        val COLOR_TEXT_MUTED: Color = Color.valueOf("D7CFC4")

        fun cardSizeTier(answerText: String): String = when (answerText.trim().length) {
            in 0..4 -> "large"
            in 5..8 -> "medium"
            else -> "small"
        }
    }
}
