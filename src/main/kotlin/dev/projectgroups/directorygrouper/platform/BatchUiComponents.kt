package dev.projectgroups.directorygrouper.platform

import com.intellij.ui.ColorUtil
import com.intellij.ui.JBColor
import com.intellij.util.ui.JBFont
import com.intellij.util.ui.JBUI
import com.intellij.util.ui.UIUtil
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Component
import java.awt.Cursor
import java.awt.Dimension
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.geom.Path2D
import java.awt.geom.RoundRectangle2D
import javax.swing.Icon
import javax.swing.JButton
import javax.swing.JComponent

internal val BATCH_CHECK_ACCENT: Color = JBColor(Color(0x16A34A), Color(0x4ADE80))
internal val BATCH_CHECK_MARK: Color = JBColor(Color.WHITE, Color(0x0F172A))
internal val WELCOME_GROUP_ACTION_ACCENT: Color = JBColor(Color(0x2563EB), Color(0x6EA8FE))

internal object BatchSelectionCheckIcon : Icon {
    override fun getIconWidth(): Int = JBUI.scale(14)

    override fun getIconHeight(): Int = JBUI.scale(14)

    override fun paintIcon(component: Component?, graphics: Graphics, x: Int, y: Int) {
        val g2 = graphics.create() as Graphics2D
        try {
            applyCrispRendering(g2)
            val size = iconWidth.toFloat()
            val arc = size * 0.36f
            g2.color = BATCH_CHECK_ACCENT
            g2.fill(RoundRectangle2D.Float(x + 0.5f, y + 0.5f, size - 1f, size - 1f, arc, arc))

            val check = Path2D.Float().apply {
                moveTo(x + size * 0.25f, y + size * 0.52f)
                lineTo(x + size * 0.44f, y + size * 0.71f)
                lineTo(x + size * 0.76f, y + size * 0.31f)
            }
            g2.color = BATCH_CHECK_MARK
            g2.stroke = BasicStroke(maxOf(1.8f, size * 0.15f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            g2.draw(check)
        } finally {
            g2.dispose()
        }
    }
}

internal class CompositeRowIcon(
    private val first: Icon,
    private val second: Icon,
    private val gap: Int = JBUI.scale(4),
) : Icon {
    override fun getIconWidth(): Int = first.iconWidth + gap + second.iconWidth

    override fun getIconHeight(): Int = maxOf(first.iconHeight, second.iconHeight)

    override fun paintIcon(component: Component?, graphics: Graphics, x: Int, y: Int) {
        val height = iconHeight
        first.paintIcon(component, graphics, x, y + (height - first.iconHeight) / 2)
        second.paintIcon(component, graphics, x + first.iconWidth + gap, y + (height - second.iconHeight) / 2)
    }
}

internal class OpenWindowMiniIcon(private val color: Color) : Icon {
    override fun getIconWidth(): Int = JBUI.scale(11)

    override fun getIconHeight(): Int = JBUI.scale(11)

    override fun paintIcon(component: Component?, graphics: Graphics, x: Int, y: Int) {
        val g2 = graphics.create() as Graphics2D
        try {
            applyCrispRendering(g2)
            val s = iconWidth.toFloat()
            val strokeWidth = maxOf(1.15f, s * 0.11f)
            val pad = strokeWidth / 2f + 0.5f
            val left = x + pad
            val top = y + pad
            val right = x + s - pad
            val bottom = y + s - pad

            g2.color = color
            g2.stroke = BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)

            // Open rounded frame (top-right corner left open for the arrow)
            val box = Path2D.Float().apply {
                moveTo(left + (right - left) * 0.48f, top + (bottom - top) * 0.14f)
                lineTo(left, top + (bottom - top) * 0.14f)
                lineTo(left, bottom)
                lineTo(right - (right - left) * 0.14f, bottom)
                lineTo(right - (right - left) * 0.14f, top + (bottom - top) * 0.52f)
            }
            g2.draw(box)

            // Outward arrow to top-right
            val arrow = Path2D.Float().apply {
                moveTo(left + (right - left) * 0.44f, bottom - (bottom - top) * 0.44f)
                lineTo(right, top)
                moveTo(right - (right - left) * 0.36f, top)
                lineTo(right, top)
                lineTo(right, top + (bottom - top) * 0.36f)
            }
            g2.draw(arrow)
        } finally {
            g2.dispose()
        }
    }
}

internal data class BatchPillPalette(
    val fill: Color,
    val border: Color,
    val foreground: Color,
)

internal fun resolveBatchPillPalette(
    surface: Color,
    accent: Color,
    enabled: Boolean,
    selected: Boolean,
    hovered: Boolean,
    pressed: Boolean,
): BatchPillPalette {
    if (!enabled) {
        val disabledFg = UIUtil.getLabelDisabledForeground()
        return BatchPillPalette(
            fill = surface,
            border = ColorUtil.mix(surface, disabledFg, 0.32),
            foreground = disabledFg,
        )
    }
    val effectiveAccent = if (selected) BATCH_CHECK_ACCENT else accent
    val fillRatio = when {
        pressed -> if (selected) 0.32 else 0.26
        hovered -> if (selected) 0.24 else 0.18
        else -> if (selected) 0.16 else 0.10
    }
    val borderRatio = when {
        pressed -> if (selected) 0.92 else 0.78
        hovered -> if (selected) 0.80 else 0.65
        else -> if (selected) 0.60 else 0.42
    }
    return BatchPillPalette(
        fill = ColorUtil.mix(surface, effectiveAccent, fillRatio),
        border = ColorUtil.mix(surface, effectiveAccent, borderRatio),
        foreground = effectiveAccent,
    )
}

internal class BatchActionPill(
    private val label: String,
    private val surface: Color,
    private val accent: Color,
    private val enabledState: Boolean,
    private val selectedState: Boolean,
    private val hoveredState: Boolean,
) : JComponent() {
    init {
        isOpaque = true
        background = surface
        font = if (selectedState) JBFont.small().asBold() else JBFont.small()
    }

    override fun getPreferredSize(): Dimension = measureBatchPill(
        component = this,
        font = font,
        text = label,
        outerHorizontalPadding = JBUI.scale(OUTER_HORIZONTAL_PADDING),
        outerVerticalPadding = 0,
    )

    override fun paintComponent(graphics: Graphics) {
        val g2 = graphics.create() as Graphics2D
        try {
            g2.color = surface
            g2.fillRect(0, 0, width, height)
            val padX = JBUI.scale(OUTER_HORIZONTAL_PADDING)
            val palette = resolveBatchPillPalette(
                surface = surface,
                accent = accent,
                enabled = enabledState,
                selected = selectedState,
                hovered = hoveredState,
                pressed = false,
            )
            paintBatchPill(
                g2 = g2,
                component = this,
                x = padX,
                y = 0,
                width = (width - padX * 2).coerceAtLeast(0),
                height = height,
                font = font,
                text = label,
                palette = palette,
                focused = false,
            )
        } finally {
            g2.dispose()
        }
    }

    private companion object {
        const val OUTER_HORIZONTAL_PADDING = 4
    }
}

internal open class BatchPillButton(
    accent: Color = WELCOME_GROUP_ACTION_ACCENT,
    selectedStyle: Boolean = false,
    private val surfaceProvider: () -> Color = { UIUtil.getPanelBackground() },
) : JButton() {
    var pillAccent: Color = accent
        set(value) {
            if (field != value) {
                field = value
                repaint()
            }
        }

    var selectedStyle: Boolean = selectedStyle
        set(value) {
            if (field != value) {
                field = value
                font = if (value) JBFont.small().asBold() else JBFont.small()
                revalidate()
                repaint()
            }
        }

    init {
        isContentAreaFilled = false
        isBorderPainted = false
        isFocusPainted = false
        isOpaque = false
        isRolloverEnabled = true
        font = if (selectedStyle) JBFont.small().asBold() else JBFont.small()
        cursor = Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        cursor = if (enabled) Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) else Cursor.getDefaultCursor()
        repaint()
    }

    override fun getPreferredSize(): Dimension = measureBatchPill(
        component = this,
        font = font,
        text = text.orEmpty(),
        outerHorizontalPadding = 0,
        outerVerticalPadding = 0,
    )

    override fun paintComponent(graphics: Graphics) {
        val g2 = graphics.create() as Graphics2D
        try {
            val surface = surfaceProvider()
            val palette = resolveBatchPillPalette(
                surface = surface,
                accent = pillAccent,
                enabled = isEnabled,
                selected = selectedStyle,
                hovered = model.isRollover,
                pressed = model.isArmed && model.isPressed,
            )
            paintBatchPill(
                g2 = g2,
                component = this,
                x = 0,
                y = 0,
                width = width,
                height = height,
                font = font,
                text = text.orEmpty(),
                palette = palette,
                focused = hasFocus() && isEnabled,
            )
        } finally {
            g2.dispose()
        }
    }
}

private fun measureBatchPill(
    component: Component,
    font: Font,
    text: String,
    outerHorizontalPadding: Int,
    outerVerticalPadding: Int,
): Dimension {
    val fm = component.getFontMetrics(font)
    val iconSize = JBUI.scale(11)
    val gap = JBUI.scale(4)
    val innerX = JBUI.scale(7)
    val innerY = JBUI.scale(2)
    val contentWidth = iconSize + (if (text.isNotEmpty()) gap + fm.stringWidth(text) else 0)
    val contentHeight = maxOf(fm.height, iconSize)
    return Dimension(
        contentWidth + innerX * 2 + outerHorizontalPadding * 2,
        contentHeight + innerY * 2 + outerVerticalPadding * 2,
    )
}

private fun paintBatchPill(
    g2: Graphics2D,
    component: Component,
    x: Int,
    y: Int,
    width: Int,
    height: Int,
    font: Font,
    text: String,
    palette: BatchPillPalette,
    focused: Boolean,
) {
    if (width <= 2 || height <= 2) return
    applyCrispRendering(g2)
    val arc = JBUI.scale(8).toFloat().coerceAtMost(height.toFloat())
    val shape = RoundRectangle2D.Float(x + 0.5f, y + 0.5f, width - 1f, height - 1f, arc, arc)
    g2.color = palette.fill
    g2.fill(shape)

    g2.color = if (focused) palette.foreground else palette.border
    g2.stroke = BasicStroke(if (focused) 1.4f else 1f)
    g2.draw(shape)

    val icon = OpenWindowMiniIcon(palette.foreground)
    val fm = g2.getFontMetrics(font)
    val gap = JBUI.scale(4)
    val textWidth = fm.stringWidth(text)
    val contentWidth = icon.iconWidth + (if (text.isNotEmpty()) gap + textWidth else 0)
    val startX = x + ((width - contentWidth) / 2).coerceAtLeast(JBUI.scale(4))
    val iconY = y + (height - icon.iconHeight) / 2
    icon.paintIcon(component, g2, startX, iconY)

    if (text.isNotEmpty()) {
        g2.font = font
        g2.color = palette.foreground
        val baseline = y + (height - fm.height) / 2 + fm.ascent
        g2.drawString(text, startX + icon.iconWidth + gap, baseline)
    }
}

private fun applyCrispRendering(g2: Graphics2D) {
    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
    g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
    g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
}
