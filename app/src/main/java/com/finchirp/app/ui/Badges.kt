package com.finchirp.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Brand colours for the three account marks. */
val BadgeBlue = Color(0xFF1D6BFF)
val BadgeBlueLight = Color(0xFF5AA0FF)
val BotPurple = Color(0xFF7B4FD6)
val OwnerGold = Color(0xFFE8A92B)
val OwnerGoldDark = Color(0xFF6B4A0E)

/** A rounded, scalloped seal outline (the "wavy circle" of the verification badge). */
private fun sealPath(size: Size, lobes: Int = 8): Path {
    val c = Offset(size.width / 2, size.height / 2)
    val r = size.minDimension / 2
    val inner = r * 0.84f
    val path = Path()
    val steps = lobes * 24
    for (i in 0..steps) {
        val a = (2 * PI * i / steps).toFloat()
        val rad = inner + (r - inner) * (0.5f + 0.5f * cos(lobes * a))
        val x = c.x + rad * cos(a)
        val y = c.y + rad * sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

enum class SealStyle { Filled, Outline, Dark }

/** Verified mark: blue scalloped seal with a white wing-check. */
@Composable
fun VerifiedSeal(size: Dp = 16.dp, style: SealStyle = SealStyle.Filled, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val seal = sealPath(this.size)
        when (style) {
            SealStyle.Filled -> drawPath(seal, Brush.linearGradient(listOf(BadgeBlueLight, BadgeBlue)))
            SealStyle.Outline -> {
                drawPath(seal, Color.White)
                drawPath(seal, BadgeBlue, style = Stroke(width = this.size.minDimension * 0.07f))
            }
            SealStyle.Dark -> drawPath(seal, Brush.linearGradient(listOf(Color(0xFF3A4252), Color(0xFF151A24))))
        }
        val mark = if (style == SealStyle.Outline) BadgeBlue else Color.White
        drawWing(mark)
    }
}

/** Two swept wing strokes forming a check, in the spirit of the FinChirp wing logo. */
private fun DrawScope.drawWing(color: Color) {
    val w = size.width
    val h = size.height
    val sw = w * 0.11f
    val check = Path().apply {
        moveTo(w * 0.27f, h * 0.52f)
        lineTo(w * 0.43f, h * 0.67f)
        lineTo(w * 0.74f, h * 0.33f)
    }
    drawPath(check, color, style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    val wing = Path().apply {
        moveTo(w * 0.40f, h * 0.40f)
        quadraticBezierTo(w * 0.52f, h * 0.30f, w * 0.66f, h * 0.30f)
    }
    drawPath(wing, color.copy(alpha = 0.8f), style = Stroke(width = sw * 0.7f, cap = StrokeCap.Round))
}

/** Purple BOT pill. */
@Composable
fun BotPill(modifier: Modifier = Modifier, small: Boolean = true) {
    Text(
        "BOT",
        fontSize = if (small) 10.sp else 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = Color.White,
        modifier = modifier.clip(RoundedCornerShape(8.dp)).background(BotPurple)
            .padding(horizontal = if (small) 6.dp else 8.dp, vertical = if (small) 1.dp else 2.dp),
    )
}

/** Large bot emblem: purple hex with a robot face, for the info sheet. */
@Composable
fun BotEmblem(size: Dp = 72.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val hex = Path().apply {
            for (i in 0..5) {
                val a = (PI / 3 * i - PI / 2).toFloat()
                val x = w / 2 + w * 0.48f * cos(a)
                val y = w / 2 + w * 0.48f * sin(a)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(hex, Brush.linearGradient(listOf(Color(0xFF9B7BEF), BotPurple, Color(0xFF4B2A9E))))
        drawCircle(Color(0xFFF2F4FF), w * 0.05f, Offset(w / 2, w * 0.2f))
        drawLine(Color(0xFFF2F4FF), Offset(w / 2, w * 0.24f), Offset(w / 2, w * 0.3f), strokeWidth = w * 0.03f)
        drawRoundRect(Color(0xFFF2F4FF), Offset(w * 0.26f, w * 0.3f), Size(w * 0.48f, w * 0.34f), androidx.compose.ui.geometry.CornerRadius(w * 0.12f))
        drawRoundRect(Color(0xFF1B1F3B), Offset(w * 0.32f, w * 0.38f), Size(w * 0.36f, w * 0.18f), androidx.compose.ui.geometry.CornerRadius(w * 0.08f))
        drawCircle(Color(0xFF52C8FF), w * 0.045f, Offset(w * 0.42f, w * 0.47f))
        drawCircle(Color(0xFF52C8FF), w * 0.045f, Offset(w * 0.58f, w * 0.47f))
    }
}

/** Gold crown on a gold-rimmed hexagon: the platform owner. */
@Composable
fun OwnerCrown(size: Dp = 16.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val hex = Path().apply {
            for (i in 0..5) {
                val a = (PI / 3 * i - PI / 2).toFloat()
                val x = w / 2 + w * 0.5f * cos(a)
                val y = w / 2 + w * 0.5f * sin(a)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(hex, Brush.linearGradient(listOf(Color(0xFFF7D26B), OwnerGold)))
        val inner = Path().apply {
            for (i in 0..5) {
                val a = (PI / 3 * i - PI / 2).toFloat()
                val x = w / 2 + w * 0.40f * cos(a)
                val y = w / 2 + w * 0.40f * sin(a)
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(inner, OwnerGoldDark)
        val crown = Path().apply {
            moveTo(w * 0.28f, w * 0.64f)
            lineTo(w * 0.24f, w * 0.38f)
            lineTo(w * 0.40f, w * 0.52f)
            lineTo(w * 0.50f, w * 0.34f)
            lineTo(w * 0.60f, w * 0.52f)
            lineTo(w * 0.76f, w * 0.38f)
            lineTo(w * 0.72f, w * 0.64f)
            close()
        }
        drawPath(crown, Color(0xFFFFD968))
        drawRect(Color(0xFFFFD968), Offset(w * 0.28f, w * 0.67f), Size(w * 0.44f, w * 0.06f))
    }
}

/** Soft flower pattern used behind bot avatars: petals on a tinted disc. */
@Composable
fun FlowerDisc(color: Color, size: Dp, shape: androidx.compose.ui.graphics.Shape, content: @Composable () -> Unit) {
    Box(Modifier.size(size).clip(shape), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            drawRect(color.copy(alpha = 0.28f))
            val w = this.size.width
            val petal = w * 0.2f
            // one big flower in the middle, four small ones in the corners
            fun flower(c: Offset, r: Float, a: Float) {
                for (i in 0 until 6) {
                    val ang = (PI / 3 * i).toFloat()
                    drawCircle(color.copy(alpha = a), r, Offset(c.x + r * 1.05f * cos(ang), c.y + r * 1.05f * sin(ang)))
                }
                drawCircle(Color.White.copy(alpha = a + 0.2f), r * 0.7f, c)
            }
            flower(Offset(w / 2, w / 2), petal * 1.1f, 0.35f)
            for ((x, y) in listOf(0.14f to 0.14f, 0.86f to 0.14f, 0.14f to 0.86f, 0.86f to 0.86f)) flower(Offset(w * x, w * y), petal * 0.45f, 0.3f)
        }
        content()
    }
}
