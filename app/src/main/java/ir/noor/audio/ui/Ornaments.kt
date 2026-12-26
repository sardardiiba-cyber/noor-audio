package ir.noor.audio.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ir.noor.audio.ui.theme.Noor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Eight-pointed star (two overlapping squares), the recurring NOOR motif. */
fun Path.addEightStar(center: Offset, radius: Float) {
    val inner = radius * (cos(PI / 4) / cos(PI / 8)).toFloat()
    for (i in 0 until 16) {
        val angle = -PI / 2 + i * PI / 8
        val r = if (i % 2 == 0) radius else inner
        val x = center.x + r * cos(angle).toFloat()
        val y = center.y + r * sin(angle).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Very faint tessellation of stars, computed once per size. */
fun Modifier.starLattice(color: Color, cell: Dp = 64.dp): Modifier = drawWithCache {
    val step = cell.toPx()
    val path = Path()
    var y = 0f
    while (y <= size.height + step) {
        var x = 0f
        while (x <= size.width + step) {
            path.addEightStar(Offset(x, y), step * 0.34f)
            // Short joints turn neighbouring stars into a continuous lattice.
            path.moveTo(x + step * 0.34f, y)
            path.lineTo(x + step * 0.66f, y)
            path.moveTo(x, y + step * 0.34f)
            path.lineTo(x, y + step * 0.66f)
            x += step
        }
        y += step
    }
    val stroke = Stroke(width = 1.dp.toPx())
    onDrawBehind { drawPath(path, color, style = stroke) }
}

/** Pointed mihrab arch with softly rounded base corners. */
class ArchShape(private val corner: Dp = 24.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = with(density) { corner.toPx() }.coerceAtMost(size.minDimension / 4)
        return Outline.Generic(archPath(size, r, 0f))
    }
}

fun archPath(size: Size, corner: Float, inset: Float): Path {
    val w = size.width - inset * 2
    val h = size.height - inset * 2
    val shoulder = inset + h * 0.42f
    return Path().apply {
        moveTo(inset, shoulder)
        cubicTo(inset, inset + h * 0.16f, inset + w * 0.32f, inset + h * 0.12f, inset + w * 0.5f, inset)
        cubicTo(inset + w * 0.68f, inset + h * 0.12f, inset + w, inset + h * 0.16f, inset + w, shoulder)
        lineTo(inset + w, inset + h - corner)
        quadraticTo(inset + w, inset + h, inset + w - corner, inset + h)
        lineTo(inset + corner, inset + h)
        quadraticTo(inset, inset + h, inset, inset + h - corner)
        close()
    }
}

@Composable
fun StarMark(modifier: Modifier = Modifier, color: Color = Noor.colors.gold, filled: Boolean = false) {
    Canvas(modifier) {
        val path = Path().apply { addEightStar(center, size.minDimension / 2) }
        if (filled) drawPath(path, color) else drawPath(path, color, style = Stroke(1.2.dp.toPx()))
    }
}

/** A thin golden rule with a star in the middle. */
@Composable
fun StarDivider(modifier: Modifier = Modifier) {
    val gold = Noor.colors.gold
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val mid = Offset(size.width / 2, size.height / 2)
        val gap = 16.dp.toPx()
        drawLine(
            Brush.horizontalGradient(listOf(Color.Transparent, gold.copy(alpha = .5f)), 0f, mid.x - gap),
            Offset(0f, mid.y), Offset(mid.x - gap, mid.y), 1.dp.toPx()
        )
        drawLine(
            Brush.horizontalGradient(listOf(gold.copy(alpha = .5f), Color.Transparent), mid.x + gap, size.width),
            Offset(mid.x + gap, mid.y), Offset(size.width, mid.y), 1.dp.toPx()
        )
        drawPath(Path().apply { addEightStar(mid, 6.dp.toPx()) }, gold)
    }
}

/** Medallion used where an audio file has no cover art; turns slowly while playing. */
@Composable
fun Medallion(modifier: Modifier = Modifier, spinning: Boolean) {
    val gold = Noor.colors.gold
    Box(modifier, contentAlignment = Alignment.Center) {
        val ring: Modifier = if (spinning) {
            val transition = rememberInfiniteTransition(label = "medallion")
            val angle by transition.animateFloat(
                0f, 360f,
                infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart),
                label = "angle"
            )
            Modifier.matchParentSize().graphicsLayer { rotationZ = angle }
        } else Modifier.matchParentSize()
        Canvas(ring) {
            val r = size.minDimension / 2
            val stroke = Stroke(1.dp.toPx())
            drawCircle(gold.copy(alpha = .55f), r * .96f, style = stroke)
            drawCircle(gold.copy(alpha = .2f), r * .86f, style = stroke)
            for (k in 0 until 2) {
                rotate(k * 22.5f) {
                    drawPath(
                        Path().apply { addEightStar(center, r * .84f) },
                        gold.copy(alpha = if (k == 0) .75f else .25f),
                        style = stroke
                    )
                }
            }
            drawCircle(gold.copy(alpha = .5f), r * .48f, style = stroke)
        }
    }
}

@Composable
fun NoorLoader(modifier: Modifier = Modifier, size: Dp = 36.dp) {
    val gold = Noor.colors.gold
    val transition = rememberInfiniteTransition(label = "loader")
    val angle by transition.animateFloat(
        0f, 90f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "angle"
    )
    Canvas(modifier.size(size).graphicsLayer { rotationZ = angle }) {
        drawPath(Path().apply { addEightStar(center, this@Canvas.size.minDimension / 2) }, gold, style = Stroke(2.dp.toPx()))
    }
}

/** Animated bars shown beside the track that is playing. */
@Composable
fun PlayingBars(playing: Boolean, modifier: Modifier = Modifier) {
    val gold = Noor.colors.gold
    val phase = if (playing) {
        val transition = rememberInfiniteTransition(label = "bars")
        val v by transition.animateFloat(
            0f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "v"
        )
        v
    } else 0.3f
    Row(modifier) {
        Canvas(Modifier.padding(2.dp).size(16.dp)) {
            val heights = listOf(0.35f + 0.6f * phase, 0.95f - 0.6f * phase, 0.5f + 0.4f * phase)
            val bar = size.width / 5
            heights.forEachIndexed { i, h ->
                drawRect(gold, Offset(i * bar * 2, size.height * (1 - h)), Size(bar, size.height * h))
            }
        }
    }
}
