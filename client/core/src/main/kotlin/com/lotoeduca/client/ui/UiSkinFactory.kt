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
        val subtitleFont = createFont(size = 24, fallbackScale = 1.55f)
        val bodyFont = createFont(size = 20, fallbackScale = 1.3f)
        val smallFont = createFont(size = 16, fallbackScale = 1.05f)

        skin.add("font-title", titleFont)
        skin.add("font-code", codeFont)
        skin.add("font-subtitle", subtitleFont)
        skin.add("default-font", bodyFont)
        skin.add("font-small", smallFont)

        // Rounded surface & panel drawables
        val cardBg = createRoundedDrawable(COLOR_CARD, COLOR_BORDER, borderPx = 2, radius = 12, bevelPx = 3, pad = 16)
        val panelBg = createRoundedDrawable(COLOR_SURFACE, COLOR_BORDER, borderPx = 1, radius = 10, bevelPx = 2, pad = 12)
        val bannerBg = createRoundedDrawable(COLOR_BANNER, COLOR_SECONDARY, borderPx = 2, radius = 12, bevelPx = 3, pad = 16)
        val overlayBg = createSolidDrawable(Color(0.04f, 0.06f, 0.10f, 0.88f))
        val progressBg = createRoundedDrawable(COLOR_INPUT_BG, COLOR_BORDER, borderPx = 1, radius = 4, bevelPx = 0, pad = 0)
        val progressFill = createRoundedDrawable(COLOR_ACCENT_GOLD, COLOR_ACCENT_GOLD, borderPx = 0, radius = 4, bevelPx = 0, pad = 0)

        skin.add("card-bg", cardBg, Drawable::class.java)
        skin.add("panel-bg", panelBg, Drawable::class.java)
        skin.add("banner-bg", bannerBg, Drawable::class.java)
        skin.add("overlay-bg", overlayBg, Drawable::class.java)
        skin.add("progress-bg", progressBg, Drawable::class.java)
        skin.add("progress-fill", progressFill, Drawable::class.java)

        // Label styles
        skin.add("default", Label.LabelStyle(bodyFont, COLOR_TEXT_PRIMARY))
        skin.add("title", Label.LabelStyle(titleFont, COLOR_TEXT_PRIMARY))
        skin.add("subtitle", Label.LabelStyle(subtitleFont, COLOR_TEXT_PRIMARY))
        skin.add("code", Label.LabelStyle(codeFont, COLOR_ACCENT_GOLD))
        skin.add("muted", Label.LabelStyle(smallFont, COLOR_TEXT_MUTED))
        skin.add("error", Label.LabelStyle(smallFont, COLOR_DANGER_TEXT))
        skin.add("success", Label.LabelStyle(smallFont, COLOR_SUCCESS_TEXT))
        skin.add("host-badge", Label.LabelStyle(smallFont, COLOR_ACCENT_GOLD))

        // Button styles (cohesive palette + 3D bevel relief)
        skin.add("default", createButtonStyle(bodyFont, COLOR_PRIMARY, COLOR_PRIMARY_DOWN, COLOR_DISABLED))
        skin.add("primary", createButtonStyle(bodyFont, COLOR_PRIMARY, COLOR_PRIMARY_DOWN, COLOR_DISABLED))
        skin.add("secondary", createButtonStyle(bodyFont, COLOR_SECONDARY, COLOR_SECONDARY_DOWN, COLOR_DISABLED))
        skin.add("danger", createButtonStyle(bodyFont, COLOR_DANGER, COLOR_DANGER_DOWN, COLOR_DISABLED))
        skin.add("chip", createButtonStyle(smallFont, COLOR_SURFACE, COLOR_BORDER, COLOR_DISABLED, pad = 10))
        skin.add("chip-selected", createButtonStyle(smallFont, COLOR_SECONDARY, COLOR_SECONDARY_DOWN, COLOR_DISABLED, pad = 10))

        // 4x4 Lotería card cell styles (Ivory cards -> Emerald marked -> Gold winner -> Red error)
        skin.add(
            "cell",
            createCellButtonStyle(
                font = smallFont,
                fillColor = COLOR_CARD_IVORY,
                downColor = COLOR_CARD_IVORY_DOWN,
                borderColor = COLOR_CARD_GOLD_BORDER,
                textColor = COLOR_CARD_DARK_TEXT
            )
        )
        skin.add(
            "cell-marked",
            createCellButtonStyle(
                font = smallFont,
                fillColor = COLOR_CELL_MARKED,
                downColor = COLOR_CELL_MARKED_DOWN,
                borderColor = COLOR_SUCCESS_TEXT,
                textColor = COLOR_WHITE
            )
        )
        skin.add(
            "cell-winner",
            createCellButtonStyle(
                font = smallFont,
                fillColor = COLOR_WINNER_BG,
                downColor = COLOR_WINNER_BG,
                borderColor = COLOR_ACCENT_GOLD,
                textColor = COLOR_WHITE
            )
        )
        skin.add(
            "cell-error",
            createCellButtonStyle(
                font = smallFont,
                fillColor = COLOR_DANGER,
                downColor = COLOR_DANGER_DOWN,
                borderColor = COLOR_DANGER_TEXT,
                textColor = COLOR_WHITE
            )
        )

        // TextField style
        val fieldStyle = TextField.TextFieldStyle().apply {
            font = bodyFont
            fontColor = COLOR_TEXT_PRIMARY
            messageFont = bodyFont
            messageFontColor = COLOR_TEXT_MUTED
            background = createRoundedDrawable(COLOR_INPUT_BG, COLOR_BORDER, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            focusedBackground = createRoundedDrawable(COLOR_INPUT_BG, COLOR_SECONDARY, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            disabledBackground = createRoundedDrawable(COLOR_DISABLED, COLOR_BORDER, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            cursor = createSolidDrawable(COLOR_TEXT_PRIMARY, width = 2, height = 24)
            selection = createSolidDrawable(Color(0.15f, 0.39f, 0.92f, 0.45f))
        }
        skin.add("default", fieldStyle)

        // SelectBox style
        val listStyle = GdxList.ListStyle().apply {
            font = bodyFont
            fontColorSelected = COLOR_WHITE
            fontColorUnselected = COLOR_TEXT_MUTED
            background = createRoundedDrawable(COLOR_CARD, COLOR_BORDER, borderPx = 2, radius = 8, bevelPx = 0, pad = 8)
            selection = createSolidDrawable(COLOR_SECONDARY).apply {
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
            fontColor = COLOR_TEXT_PRIMARY
            disabledFontColor = COLOR_TEXT_MUTED
            background = createRoundedDrawable(COLOR_INPUT_BG, COLOR_BORDER, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            backgroundOver = createRoundedDrawable(COLOR_INPUT_BG, COLOR_SECONDARY, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            backgroundOpen = createRoundedDrawable(COLOR_INPUT_BG, COLOR_SECONDARY, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            backgroundDisabled = createRoundedDrawable(COLOR_DISABLED, COLOR_BORDER, borderPx = 2, radius = 10, bevelPx = 0, pad = 12)
            this.scrollStyle = scrollStyle
            this.listStyle = listStyle
        }
        skin.add("default", selectBoxStyle)

        // Window / Dialog style
        val windowStyle = Window.WindowStyle(subtitleFont, COLOR_ACCENT_GOLD, cardBg).apply {
            stageBackground = overlayBg
        }
        skin.add("default", windowStyle)

        return skin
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
            fontColor = COLOR_WHITE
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
            up = createRoundedDrawable(fillColor, borderColor, borderPx = 2, radius = 10, bevelPx = 3, pad = 8)
            down = createRoundedDrawable(downColor, borderColor, borderPx = 2, radius = 10, bevelPx = 1, pad = 8)
            disabled = createRoundedDrawable(fillColor, borderColor, borderPx = 2, radius = 10, bevelPx = 2, pad = 8)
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

        // Outer border / subtle 3D bottom shadow
        drawRoundedRect(pixmap, 0, 0, size, size, radius, borderColor)

        // Bottom 3D bevel shade
        if (bevelPx > 0) {
            val bevelColor = darken(fillColor, 0.22f)
            val innerSize = max(4, size - borderPx * 2)
            drawRoundedRect(pixmap, borderPx, borderPx, innerSize, innerSize, max(2, radius - borderPx), bevelColor)
        }

        // Main inner surface shifted slightly upward to reveal bottom 3D bevel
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
        // Cohesive Game Table Palette (LOT-15)
        val COLOR_BACKGROUND: Color = Color.valueOf("12161F")
        val COLOR_CARD: Color = Color.valueOf("1E2533")
        val COLOR_BORDER: Color = Color.valueOf("303B52")
        val COLOR_SURFACE: Color = Color.valueOf("263042")
        val COLOR_BANNER: Color = Color.valueOf("182235")
        val COLOR_INPUT_BG: Color = Color.valueOf("0D1119")

        val COLOR_PRIMARY: Color = Color.valueOf("2EA043")
        val COLOR_PRIMARY_DOWN: Color = Color.valueOf("238636")
        val COLOR_SECONDARY: Color = Color.valueOf("2563EB")
        val COLOR_SECONDARY_DOWN: Color = Color.valueOf("1D4ED8")
        val COLOR_DANGER: Color = Color.valueOf("DC2626")
        val COLOR_DANGER_DOWN: Color = Color.valueOf("B91C1C")
        val COLOR_DANGER_TEXT: Color = Color.valueOf("FCA5A5")
        val COLOR_DISABLED: Color = Color.valueOf("334155")

        // 4x4 Lotería Ivory & Emerald Cards
        val COLOR_CARD_IVORY: Color = Color.valueOf("FFF8E7")
        val COLOR_CARD_IVORY_DOWN: Color = Color.valueOf("F3E6C8")
        val COLOR_CARD_GOLD_BORDER: Color = Color.valueOf("D4A359")
        val COLOR_CARD_DARK_TEXT: Color = Color.valueOf("1E293B")
        val COLOR_CELL_MARKED: Color = Color.valueOf("16A34A")
        val COLOR_CELL_MARKED_DOWN: Color = Color.valueOf("15803D")

        val COLOR_WINNER_BG: Color = Color.valueOf("D97706")
        val COLOR_ACCENT_GOLD: Color = Color.valueOf("FBBF24")
        val COLOR_SUCCESS_TEXT: Color = Color.valueOf("4ADE80")
        val COLOR_WHITE: Color = Color.valueOf("FFFFFF")
        val COLOR_TEXT_PRIMARY: Color = Color.valueOf("F8FAFC")
        val COLOR_TEXT_MUTED: Color = Color.valueOf("CBD5E1")
    }
}
