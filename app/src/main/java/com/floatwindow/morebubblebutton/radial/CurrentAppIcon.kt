package com.floatwindow.morebubblebutton.radial

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/**
 * 轮盘第 13 格的图标：「当前应用 → 气泡小窗」。
 *
 * 设计（和旁边那些应用图标一致的视觉重量，但一眼能认出不是某个 App）：
 *
 * ```
 *    ┌──────────────┐
 *    │   ▄▄▄▄▄▄▄▄   │   蓝色圆角气泡（白色描边）
 *    │   │  ↑   │   │   气泡里的箭头指向「上面」，表示把当前应用送上去
 *    │   ▀▀▀▀▀▀▀▀   │
 *    └──────────────┘
 *    底部一个小圆点（气泡的尾巴）
 * ```
 *
 * 底色是主题蓝，整张图裁成圆形 —— 和别的应用图标一样落在白色圆盘里，
 * 视觉上不会因为是「功能格」就显眼。图标按 size 现画，可以缓存到和
 * 应用图标相同大小的位图里，不占额外资源。
 */
internal object CurrentAppIcon {

    /** 主题蓝（和 RadialMenuView 的选中光圈同色系）。 */
    private const val ACCENT = 0xFF5AA0FF.toInt()
    private const val ACCENT_DARK = 0xFF3B82E0.toInt()

    /**
     * 画一张 size×size 的圆形图标。
     *
     * @param size 目标边长（px），和 `RadialLayoutSpec.ICON_INSET_RATIO` 算出的图标内径一致
     */
    fun draw(size: Int): Bitmap {
        val s = size.coerceAtLeast(1).toFloat()
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // 圆形底色（蓝），由浅到深一点，看起来不像纯色块。
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT
        }
        canvas.drawCircle(s / 2f, s / 2f, s / 2f, bg)

        // 气泡：圆角矩形，居中偏上，下面带一个小尾巴。
        val pad = s * 0.20f
        val bubbleTop = s * 0.20f
        val bubbleBottom = s * 0.66f
        val bubble = RectF(pad, bubbleTop, s - pad, bubbleBottom)
        val radius = s * 0.13f

        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(bubble, radius, radius, white)

        // 气泡尾巴：小三角，指向下方。
        val tail = Path().apply {
            moveTo(s * 0.36f, bubbleBottom - s * 0.01f)
            lineTo(s * 0.50f, bubbleBottom + s * 0.13f)
            lineTo(s * 0.60f, bubbleBottom - s * 0.01f)
            close()
        }
        canvas.drawPath(tail, white)

        // 箭头：指向「上」，表示把当前应用托起来 / 送进气泡。
        val arrow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ACCENT_DARK
            style = Paint.Style.FILL
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val cx = s / 2f
        val arrowTop = s * 0.30f
        val arrowBottom = s * 0.56f
        val shaftW = s * 0.075f
        val headW = s * 0.17f

        // 箭杆
        canvas.drawRect(
            cx - shaftW / 2f, arrowTop + s * 0.10f,
            cx + shaftW / 2f, arrowBottom, arrow
        )
        // 箭头
        val head = Path().apply {
            moveTo(cx - headW, arrowTop + s * 0.12f)
            lineTo(cx, arrowTop)
            lineTo(cx + headW, arrowTop + s * 0.12f)
            close()
        }
        canvas.drawPath(head, arrow)

        return bitmap
    }
}
