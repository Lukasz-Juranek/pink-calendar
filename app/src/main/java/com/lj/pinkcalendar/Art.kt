package com.lj.pinkcalendar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Day cells: a leaf, round everywhere but at the bottom right. */
val Leaf = RoundedCornerShape(topStart = 17.dp, topEnd = 17.dp, bottomStart = 17.dp, bottomEnd = 0.dp)

/** A petal pointing up from [base]. */
private fun petal(base: Offset, length: Float, width: Float) = Path().apply {
    moveTo(base.x, base.y)
    cubicTo(base.x - width, base.y - length * .35f, base.x - width * .75f, base.y - length * .8f, base.x, base.y - length)
    cubicTo(base.x + width * .75f, base.y - length * .8f, base.x + width, base.y - length * .35f, base.x, base.y)
    close()
}

/** Three overlapping petals: a fertile day when [strong], an ordinary one when not. */
fun DrawScope.lotus(center: Offset, size: Float, strong: Boolean, turn: Float = 0f) = rotate(turn, center) {
    val base = Offset(center.x, center.y + size * .36f)
    val alpha = if (strong) .72f else .34f
    for (a in listOf(-48f, 48f, 0f)) rotate(a, base) {
        drawPath(petal(base, size * .7f, size * .25f), Violet, alpha)
    }
}

fun DrawScope.ovulationFlower(center: Offset, size: Float) {
    val base = Offset(center.x, center.y - size * .1f)
    for (i in 0 until 8) rotate(i * 45f, center) { drawPath(petal(base, size * .4f, size * .12f), Violet, .85f) }
    drawCircle(Color(0xFFF7C948), size * .11f, center)
}

fun DrawScope.heart(center: Offset, size: Float, filled: Boolean = true) {
    val w = size / 2
    val p = Path().apply {
        moveTo(center.x, center.y + w * .85f)
        cubicTo(center.x - w * 1.5f, center.y - w * .1f, center.x - w * .8f, center.y - w * 1.15f, center.x, center.y - w * .4f)
        cubicTo(center.x + w * .8f, center.y - w * 1.15f, center.x + w * 1.5f, center.y - w * .1f, center.x, center.y + w * .85f)
        close()
    }
    drawPath(p, Brush.verticalGradient(listOf(Color(0xFFF06BB8), HeartPink), center.y - w, center.y + w))
    if (!filled) drawPath(p, Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(size * .08f))
}

/** Horizontal stripes: an estimated period day. */
fun DrawScope.stripes(path: Path, color: Color, count: Int, top: Float = 0f, height: Float = size.height) = clipPath(path) {
    drawPath(path, Color.White)
    val step = height / (count * 2 - 1)
    for (i in 0 until count) drawRect(color, Offset(0f, top + i * 2 * step), Size(size.width, step))
}

/** Big pale flowers behind a page. */
fun Modifier.floral(p: Palette) = clipToBounds().drawBehind {
    drawRect(p.body)
    fun flower(x: Float, y: Float, r: Float, turn: Float, alpha: Float) {
        val c = Offset(size.width * x, size.height * y)
        for (i in 0 until 8) rotate(turn + i * 45f, c) {
            drawPath(petal(Offset(c.x, c.y - r * .12f), r * .88f, r * .2f), p.flower, alpha)
        }
        drawCircle(p.flower, r * .1f, c, alpha)
    }
    val w = size.width
    flower(.10f, .17f, w * .36f, 12f, .75f)
    flower(.95f, .42f, w * .30f, 0f, .55f)
    flower(.25f, .78f, w * .34f, 25f, .7f)
    flower(.92f, .90f, w * .33f, 8f, .8f)
}

@Composable
fun Marker(kind: Kind, modifier: Modifier) = Canvas(modifier) { marker(kind, center, size.minDimension) }

fun DrawScope.marker(kind: Kind, c: Offset, s: Float, turn: Float = 0f) = when (kind) {
    Kind.NONE -> Unit
    Kind.PERIOD -> drawCircle(DotRed, s * .5f, c)
    Kind.PREDICTED -> stripes(Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(c, s * .5f))
    }, DotRed, 5, c.y - s * .5f, s)
    Kind.OVULATION -> ovulationFlower(c, s * 1.15f)
    Kind.FERTILE -> lotus(c, s, true, turn)
    Kind.LOW -> lotus(c, s, false, turn)
}

@Composable
fun Glyph(icon: ImageVector, description: String?, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) =
    Icon(icon, description, modifier, tint)

/** Line icons on a 24-unit grid. */
object Glyphs {
    private fun line(name: String, vararg paths: String, width: Float = 1.6f) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach {
                addPath(addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = width,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            }
        }.build()

    private const val PAGE = "M6 4.8H18A3 3 0 0 1 21 7.8V18A3 3 0 0 1 18 21H6A3 3 0 0 1 3 18V7.8A3 3 0 0 1 6 4.8Z"
    private const val RINGS = "M8 2.8V6.2M16 2.8V6.2M3 9.8H21"

    val Home = line("home", "M2.8 12.6L12 3.5L21.2 12.6M6 13.5V18.5A2 2 0 0 0 8 20.5H16A2 2 0 0 0 18 18.5V13.5")
    val Calendar = line("calendar", PAGE, RINGS, "M8 13.7h.01M12 13.7h.01M16 13.7h.01M8 17.2h.01M12 17.2h.01M16 17.2h.01")
    val History = line("history", "M5 4.6H16.5A2.5 2.5 0 0 1 19 7.1V16.5A2.5 2.5 0 0 1 16.5 19H5A2.5 2.5 0 0 1 2.5 16.5V7.1A2.5 2.5 0 0 1 5 4.6Z",
        "M7 2.8V6M14.5 2.8V6M2.5 9.4H19", "M7 14h.01M10.75 14h.01M14.5 14h.01", "M21.6 8V18.2A3.4 3.4 0 0 1 18.2 21.6H7")
    val Search = line("search", "M10.3 3.3A7 7 0 1 0 10.31 3.3ZM15.4 15.4L21.2 21.2")
    val Bell = line("bell", "M12 4.4A6 6 0 0 0 6 10.4V15L3.8 18.4H20.2L18 15V10.4A6 6 0 0 0 12 4.4ZM12 4.4V2.8M9.6 18.6A2.4 2.4 0 0 0 14.4 18.6")
    val Chart = line("chart", "M3.4 3.2V17.6A3 3 0 0 0 6.4 20.6H21M6.6 16.4H7.4C13 16 14.5 11.5 18.8 5.6M13.8 5.8L19.2 4.8L20.4 10")
    val Settings = line("settings", "M12 8.7A3.3 3.3 0 1 0 12.01 8.7Z",
        "M19.14 12.94c.04-.3 .06-.61 .06-.94c0-.32-.02-.64-.07-.94l2.03-1.58c.18-.14 .23-.41 .12-.61l-1.92-3.32c-.12-.22-.37-.29-.59-.22l-2.39 .96c-.5-.38-1.03-.7-1.62-.94L14.4 2.81c-.04-.24-.24-.41-.48-.41h-3.84c-.24 0-.43 .17-.47 .41L9.25 5.35C8.66 5.59 8.12 5.92 7.63 6.29L5.24 5.33c-.22-.08-.47 0-.59 .22L2.74 8.87C2.62 9.08 2.66 9.34 2.86 9.48l2.03 1.58C4.84 11.36 4.8 11.69 4.8 12s.02 .64 .07 .94l-2.03 1.58c-.18 .14-.23 .41-.12 .61l1.92 3.32c.12 .22 .37 .29 .59 .22l2.39-.96c.5 .38 1.03 .7 1.62 .94l.36 2.54c.05 .24 .24 .41 .48 .41h3.84c.24 0 .44-.17 .47-.41l.36-2.54c.59-.24 1.13-.56 1.62-.94l2.39 .96c.22 .08 .47 0 .59-.22l1.92-3.32c.12-.22 .07-.47-.12-.61Z")
    val Pencil = line("pencil", "M4 20L5 15.4L15.6 4.8L19.2 8.4L8.6 19ZM13.2 7.2L16.8 10.8", width = 2f)
    val Back = line("back", "M15 4.5L7.5 12L15 19.5", width = 2f)
    val Forward = line("forward", "M9 4.5L16.5 12L9 19.5", width = 2f)
    val More = line("more", "M12 5h.01M12 12h.01M12 19h.01", width = 3.6f)
    val Plus = line("plus", "M12 5V19M5 12H19", width = 2f)
    val Minus = line("minus", "M5 12H19", width = 2f)
    val Trash = line("trash", "M4 6.5H20M9 6.5V4H15V6.5M6 6.5L7 20.5H17L18 6.5M10 10.5V16.5M14 10.5V16.5")
    val Thermometer = line("thermometer", "M8 13.6V5.5A2.5 2.5 0 0 1 13 5.5V13.6A4.2 4.2 0 1 1 8 13.6ZM10.5 8V17.2M10.5 17.2h.01M16 5H19M16 8H18M16 11H19")
    val Body = line("body", "M12 2.6A2 2 0 1 0 12.01 2.6Z", "M9.3 21.4L10 14.5L7.6 13.4L8.6 8.6H15.4L16.4 13.4L14 14.5L14.7 21.4M12 15.5V21")
    val Drop = line("drop", "M12 3C15 7.5 18 10.8 18 14.6A6 6 0 0 1 6 14.6C6 10.8 9 7.5 12 3ZM9 15A3 3 0 0 0 11.4 17.8")
    val Smile = line("smile", "M12 3A9 9 0 1 0 12.01 3Z", "M7.8 14A4.6 4.6 0 0 0 16.2 14M7.6 10.2A1.3 1.3 0 0 1 10 10.2M14 10.2A1.3 1.3 0 0 1 16.4 10.2")
    val Heart = line("heart", "M12 20C5 15 3 11.8 3 8.8A4.6 4.6 0 0 1 12 7.4A4.6 4.6 0 0 1 21 8.8C21 11.8 19 15 12 20Z")
    val Scale = line("scale", "M6 4H18A2.5 2.5 0 0 1 20.5 6.5V17.5A2.5 2.5 0 0 1 18 20H6A2.5 2.5 0 0 1 3.5 17.5V6.5A2.5 2.5 0 0 1 6 4Z", "M7.5 10A5 5 0 0 1 16.5 10L14 11.6H10ZM12 11.4L13.2 8.4")
    val PeriodStart = line("period-start", "M15 4.5H6.5A2 2 0 0 0 4.5 6.5V17.5A2 2 0 0 0 6.5 19.5H15M12 8.5V15.5M15.5 7V17M19.5 4.5V19.5")
    val PeriodEnd = line("period-end", "M9 4.5H17.5A2 2 0 0 1 19.5 6.5V17.5A2 2 0 0 1 17.5 19.5H9M12 8.5V15.5M8.5 7V17M4.5 4.5V19.5")
    val Close = line("close", "M6 6L18 18M18 6L6 18", width = 2f)
    val Lock = line("lock", "M7 10.5H17A2 2 0 0 1 19 12.5V18.5A2 2 0 0 1 17 20.5H7A2 2 0 0 1 5 18.5V12.5A2 2 0 0 1 7 10.5Z",
        "M8 10.5V7.5A4 4 0 0 1 16 7.5V10.5M12 14.5V16.5")
}
