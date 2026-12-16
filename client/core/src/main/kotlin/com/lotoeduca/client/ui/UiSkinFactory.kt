package com.lotoeduca.client.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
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
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Disposable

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

        // Drawables
        val cardBg = createBorderedDrawable(COLOR_CARD, COLOR_BORDER, 2, 16)
        val panelBg = createBorderedDrawable(COLOR_SURFACE, COLOR_BORDER, 1, 12)
        val bannerBg = createBorderedDrawable(COLOR_BANNER, COLOR_PRIMARY, 2, 18)
        val overlayBg = createSolidDrawable(Color(0.05f, 0.08f, 0.14f, 0.88f))
        skin.add("card-bg", cardBg, Drawable::class.java)
        skin.add("panel-bg", panelBg, Drawable::class.java)
        skin.add("banner-bg", bannerBg, Drawable::class.java)
        skin.add("overlay-bg", overlayBg, Drawable::class.java)

        // Label styles
        skin.add("default", Label.LabelStyle(bodyFont, COLOR_TEXT_PRIMARY))
        skin.add("title", Label.LabelStyle(titleFont, COLOR_TEXT_PRIMARY))
        skin.add("subtitle", Label.LabelStyle(subtitleFont, COLOR_TEXT_PRIMARY))
        skin.add("code", Label.LabelStyle(codeFont, COLOR_ACCENT_GOLD))
        skin.add("muted", Label.LabelStyle(smallFont, COLOR_TEXT_MUTED))
        skin.add("error", Label.LabelStyle(smallFont, COLOR_DANGER_TEXT))
        skin.add("success", Label.LabelStyle(smallFont, COLOR_SUCCESS))
        skin.add("host-badge", Label.LabelStyle(smallFont, COLOR_ACCENT_GOLD))

        // Button styles
        skin.add("default", createButtonStyle(bodyFont, COLOR_PRIMARY, COLOR_PRIMARY_DOWN, COLOR_DISABLED))
        skin.add("primary", createButtonStyle(bodyFont, COLOR_PRIMARY, COLOR_PRIMARY_DOWN, COLOR_DISABLED))
        skin.add("secondary", createButtonStyle(bodyFont, COLOR_SUCCESS_DARK, COLOR_SUCCESS_DOWN, COLOR_DISABLED))
        skin.add("danger", createButtonStyle(bodyFont, COLOR_DANGER, COLOR_DANGER_DOWN, COLOR_DISABLED))
        skin.add("chip", createButtonStyle(smallFont, COLOR_SURFACE, COLOR_BORDER, COLOR_DISABLED))
        skin.add("chip-selected", createButtonStyle(smallFont, COLOR_PRIMARY, COLOR_PRIMARY_DOWN, COLOR_DISABLED))
        skin.add("cell", createCellButtonStyle(smallFont, COLOR_CARD, COLOR_SURFACE, COLOR_BORDER, COLOR_TEXT_PRIMARY))
        skin.add("cell-marked", createCellButtonStyle(smallFont, COLOR_SUCCESS_DARK, COLOR_SUCCESS_DOWN, COLOR_SUCCESS, COLOR_TEXT_PRIMARY))
        skin.add("cell-winner", createCellButtonStyle(smallFont, COLOR_WINNER_BG, COLOR_WINNER_BG, COLOR_ACCENT_GOLD, COLOR_TEXT_PRIMARY))
        skin.add("cell-error", createCellButtonStyle(smallFont, COLOR_DANGER, COLOR_DANGER_DOWN, COLOR_DANGER_TEXT, COLOR_TEXT_PRIMARY))

        // TextField style
        val fieldStyle = TextField.TextFieldStyle().apply {
            font = bodyFont
            fontColor = COLOR_TEXT_PRIMARY
            messageFont = bodyFont
            messageFontColor = COLOR_TEXT_MUTED
            background = createBorderedDrawable(COLOR_INPUT_BG, COLOR_BORDER, 2, 12)
            focusedBackground = createBorderedDrawable(COLOR_INPUT_BG, COLOR_PRIMARY, 2, 12)
            disabledBackground = createBorderedDrawable(COLOR_DISABLED, COLOR_BORDER, 2, 12)
            cursor = createSolidDrawable(COLOR_TEXT_PRIMARY, width = 2, height = 24)
            selection = createSolidDrawable(Color(0.23f, 0.51f, 0.96f, 0.45f))
        }
        skin.add("default", fieldStyle)

        // SelectBox style
        val listStyle = GdxList.ListStyle().apply {
            font = bodyFont
            fontColorSelected = COLOR_TEXT_PRIMARY
            fontColorUnselected = COLOR_TEXT_MUTED
            background = createBorderedDrawable(COLOR_CARD, COLOR_BORDER, 2, 8)
            selection = createSolidDrawable(COLOR_PRIMARY).apply {
                topHeight = 8f
                bottomHeight = 8f
                leftWidth = 10f
                rightWidth = 10f
            }
        }
        val scrollStyle = ScrollPane.ScrollPaneStyle().apply {
            background = createBorderedDrawable(COLOR_CARD, COLOR_BORDER, 1, 4)
        }
        val selectBoxStyle = SelectBox.SelectBoxStyle().apply {
            font = bodyFont
            fontColor = COLOR_TEXT_PRIMARY
            disabledFontColor = COLOR_TEXT_MUTED
            background = createBorderedDrawable(COLOR_INPUT_BG, COLOR_BORDER, 2, 12)
            backgroundOver = createBorderedDrawable(COLOR_INPUT_BG, COLOR_PRIMARY, 2, 12)
            backgroundOpen = createBorderedDrawable(COLOR_INPUT_BG, COLOR_PRIMARY, 2, 12)
            backgroundDisabled = createBorderedDrawable(COLOR_DISABLED, COLOR_BORDER, 2, 12)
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
        disabledColor: Color
    ): TextButton.TextButtonStyle =
        TextButton.TextButtonStyle().apply {
            this.font = font
            fontColor = COLOR_TEXT_PRIMARY
            downFontColor = COLOR_TEXT_PRIMARY
            disabledFontColor = COLOR_TEXT_MUTED
            up = createBorderedDrawable(upColor, Color(1f, 1f, 1f, 0.12f), 1, 14)
            down = createBorderedDrawable(downColor, Color(1f, 1f, 1f, 0.2f), 1, 14)
            disabled = createBorderedDrawable(disabledColor, COLOR_BORDER, 1, 14)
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
            up = createBorderedDrawable(fillColor, borderColor, 2, 8)
            down = createBorderedDrawable(downColor, borderColor, 2, 8)
            disabled = createBorderedDrawable(fillColor, borderColor, 2, 8)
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
        val texture = Texture(pixmap)
        pixmap.dispose()
        managedTextures.add(texture)
        return TextureRegionDrawable(TextureRegion(texture))
    }

    private fun createBorderedDrawable(
        fillColor: Color,
        borderColor: Color,
        borderPx: Int,
        padding: Int
    ): TextureRegionDrawable {
        val size = 24
        val pixmap = Pixmap(size, size, Pixmap.Format.RGBA8888)
        pixmap.setColor(borderColor)
        pixmap.fill()
        pixmap.setColor(fillColor)
        pixmap.fillRectangle(borderPx, borderPx, size - borderPx * 2, size - borderPx * 2)
        val texture = Texture(pixmap)
        pixmap.dispose()
        managedTextures.add(texture)
        return TextureRegionDrawable(TextureRegion(texture)).apply {
            topHeight = padding.toFloat()
            bottomHeight = padding.toFloat()
            leftWidth = padding.toFloat()
            rightWidth = padding.toFloat()
        }
    }

    override fun dispose() {
        skin.dispose()
        managedFonts.forEach { runCatching { it.dispose() } }
        managedFonts.clear()
        managedTextures.forEach { runCatching { it.dispose() } }
        managedTextures.clear()
    }

    companion object {
        val COLOR_BACKGROUND: Color = Color.valueOf("0F172A")
        val COLOR_CARD: Color = Color.valueOf("1E293B")
        val COLOR_BANNER: Color = Color.valueOf("172554")
        val COLOR_SURFACE: Color = Color.valueOf("293548")
        val COLOR_WINNER_BG: Color = Color.valueOf("B45309")
        val COLOR_INPUT_BG: Color = Color.valueOf("0B1220")
        val COLOR_BORDER: Color = Color.valueOf("475569")
        val COLOR_PRIMARY: Color = Color.valueOf("3B82F6")
        val COLOR_PRIMARY_DOWN: Color = Color.valueOf("2563EB")
        val COLOR_SUCCESS: Color = Color.valueOf("34D399")
        val COLOR_SUCCESS_DARK: Color = Color.valueOf("059669")
        val COLOR_SUCCESS_DOWN: Color = Color.valueOf("047857")
        val COLOR_DANGER: Color = Color.valueOf("DC2626")
        val COLOR_DANGER_DOWN: Color = Color.valueOf("B91C1C")
        val COLOR_DANGER_TEXT: Color = Color.valueOf("FCA5A5")
        val COLOR_DISABLED: Color = Color.valueOf("334155")
        val COLOR_ACCENT_GOLD: Color = Color.valueOf("FBBF24")
        val COLOR_TEXT_PRIMARY: Color = Color.valueOf("F8FAFC")
        val COLOR_TEXT_MUTED: Color = Color.valueOf("CBD5E1")
    }
}
