package com.finchirp.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 30 built-in illustrated avatars (15 girls, 15 boys), drawn in code so they are original artwork, weigh
 * nothing in the APK, and need no downloads. A preset is stored on the server as "@g01".."@g15" / "@b01".."@b15"
 * in the avatar field. Which set a person browses is picked on their phone and never sent anywhere.
 */
class Preset(
    val key: String,
    val female: Boolean,
    val skin: Long,
    val hair: Long,
    val style: Int,
    val bgTop: Long,
    val bgBottom: Long,
    val shirt: Long,
    val extra: Int = 0, // 0 none, 1 glasses, 2 beard, 3 earrings, 4 headband
)

private val skins = listOf(0xFFF5D0B0, 0xFFE8B98F, 0xFFC98F63, 0xFF9C6642, 0xFF70462B, 0xFFFBE0C8)
private val hairs = listOf(0xFF1B1411, 0xFF4A2C1A, 0xFF8A5A2B, 0xFFD6A44F, 0xFFB8452E, 0xFF3B3F5C, 0xFF7A4B8F, 0xFF222222)
private val bgs = listOf(
    0xFF6C5CE7 to 0xFFA29BFE, 0xFF0984E3 to 0xFF74B9FF, 0xFFE17055 to 0xFFFAB1A0, 0xFF00B894 to 0xFF55EFC4,
    0xFFFD79A8 to 0xFFFDCB6E, 0xFF2D3436 to 0xFF636E72, 0xFF6D214F to 0xFFB33771, 0xFF1B9CFC to 0xFF9AECDB,
)
private val shirts = listOf(0xFF2D3436, 0xFFF8F9FA, 0xFF6C5CE7, 0xFFE17055, 0xFF00B894, 0xFFFD79A8, 0xFF0984E3, 0xFFFDCB6E)

val Presets: List<Preset> = buildList {
    // girls: styles 0 long, 1 bob, 2 bun, 3 afro, 4 side-swept
    val fStyles = listOf(0, 1, 2, 3, 4)
    for (i in 0 until 15) {
        add(
            Preset(
                key = "g%02d".format(i + 1), female = true,
                skin = skins[(i * 5 + 1) % skins.size], hair = hairs[(i * 3) % hairs.size],
                style = fStyles[i % fStyles.size],
                bgTop = bgs[i % bgs.size].first, bgBottom = bgs[i % bgs.size].second,
                shirt = shirts[(i * 2 + 1) % shirts.size],
                extra = when (i % 5) { 1 -> 3; 3 -> 4; 4 -> 1; else -> 0 },
            )
        )
    }
    // boys: styles 10 short, 11 spiky, 12 side part, 13 afro/curly, 14 buzz
    val mStyles = listOf(10, 11, 12, 13, 14)
    for (i in 0 until 15) {
        add(
            Preset(
                key = "b%02d".format(i + 1), female = false,
                skin = skins[(i * 7 + 2) % skins.size], hair = hairs[(i * 5 + 1) % hairs.size],
                style = mStyles[i % mStyles.size],
                bgTop = bgs[(i + 3) % bgs.size].first, bgBottom = bgs[(i + 3) % bgs.size].second,
                shirt = shirts[(i * 3) % shirts.size],
                extra = when (i % 4) { 1 -> 1; 2 -> 2; else -> 0 },
            )
        )
    }
}

fun presetFor(stored: String?): Preset? {
    if (stored == null || !stored.startsWith("@")) return null
    val key = stored.removePrefix("@")
    return Presets.firstOrNull { it.key == key }
}

private fun DrawScope.drawPerson(p: Preset) {
    val s = size.minDimension
    val skin = Color(p.skin)
    val hair = Color(p.hair)
    val cx = s * 0.5f
    val headCy = s * 0.43f
    val headRx = s * 0.19f
    val headRy = s * 0.22f

    drawRect(Brush.verticalGradient(listOf(Color(p.bgTop), Color(p.bgBottom))))

    // hair that sits behind the head
    when (p.style) {
        0 -> drawRoundRect(hair, Offset(cx - s * 0.26f, headCy - s * 0.2f), Size(s * 0.52f, s * 0.6f), androidx.compose.ui.geometry.CornerRadius(s * 0.24f))
        1 -> drawRoundRect(hair, Offset(cx - s * 0.24f, headCy - s * 0.2f), Size(s * 0.48f, s * 0.42f), androidx.compose.ui.geometry.CornerRadius(s * 0.2f))
        3, 13 -> drawCircle(hair, s * 0.29f, Offset(cx, headCy - s * 0.03f))
        else -> {}
    }
    // shoulders + neck
    drawOval(Color(p.shirt), Offset(s * 0.1f, s * 0.7f), Size(s * 0.8f, s * 0.7f))
    drawRect(skin.copy(alpha = 0.92f), Offset(cx - s * 0.06f, headCy + headRy * 0.7f), Size(s * 0.12f, s * 0.16f))
    // head
    drawOval(skin, Offset(cx - headRx, headCy - headRy), Size(headRx * 2, headRy * 2))

    // hair in front
    val top = Offset(cx - headRx * 1.08f, headCy - headRy * 1.12f)
    val capSize = Size(headRx * 2.16f, headRy * 1.7f)
    when (p.style) {
        0, 1, 4 -> {
            drawArc(hair, 180f, 180f, true, top, capSize)
            if (p.style == 4) drawOval(hair, Offset(cx - headRx * 1.1f, headCy - headRy * 0.95f), Size(headRx * 1.4f, headRy * 0.75f))
        }
        2 -> {
            drawArc(hair, 180f, 180f, true, top, capSize)
            drawCircle(hair, s * 0.08f, Offset(cx, headCy - headRy * 1.15f))
        }
        3, 13 -> drawArc(hair, 190f, 160f, true, top, capSize)
        10, 12, 14 -> {
            drawArc(hair, 180f, 180f, true, Offset(cx - headRx * 1.05f, headCy - headRy * 1.08f), Size(headRx * 2.1f, headRy * (if (p.style == 14) 1.15f else 1.45f)))
            if (p.style == 12) drawOval(hair, Offset(cx - headRx * 1.0f, headCy - headRy * 1.05f), Size(headRx * 1.3f, headRy * 0.7f))
        }
        11 -> {
            drawArc(hair, 180f, 180f, true, Offset(cx - headRx * 1.05f, headCy - headRy * 1.08f), Size(headRx * 2.1f, headRy * 1.4f))
            val path = Path().apply {
                for (k in 0..3) {
                    val x0 = cx - headRx + k * (headRx * 2f / 4f)
                    moveTo(x0, headCy - headRy * 0.95f)
                    lineTo(x0 + headRx * 0.25f, headCy - headRy * 1.45f)
                    lineTo(x0 + headRx * 0.5f, headCy - headRy * 0.95f)
                    close()
                }
            }
            drawPath(path, hair)
        }
    }
    // headband
    if (p.extra == 4) drawRect(Color(0xFFFD79A8), Offset(cx - headRx * 1.02f, headCy - headRy * 0.62f), Size(headRx * 2.04f, headRy * 0.16f))
    // eyes + mouth
    val ink = Color(0xFF2B2B2B)
    drawCircle(ink, s * 0.017f, Offset(cx - headRx * 0.42f, headCy - headRy * 0.05f))
    drawCircle(ink, s * 0.017f, Offset(cx + headRx * 0.42f, headCy - headRy * 0.05f))
    drawArc(ink, 25f, 130f, false, Offset(cx - headRx * 0.32f, headCy + headRy * 0.2f), Size(headRx * 0.64f, headRy * 0.4f), style = Stroke(s * 0.014f))
    // accessories
    when (p.extra) {
        1 -> {
            val st = Stroke(s * 0.011f)
            drawCircle(ink, headRx * 0.32f, Offset(cx - headRx * 0.42f, headCy - headRy * 0.05f), style = st)
            drawCircle(ink, headRx * 0.32f, Offset(cx + headRx * 0.42f, headCy - headRy * 0.05f), style = st)
            drawLine(ink, Offset(cx - headRx * 0.1f, headCy - headRy * 0.05f), Offset(cx + headRx * 0.1f, headCy - headRy * 0.05f), s * 0.011f)
        }
        2 -> drawArc(hair, 10f, 160f, true, Offset(cx - headRx * 0.95f, headCy + headRy * 0.02f), Size(headRx * 1.9f, headRy * 1.05f))
        3 -> {
            drawCircle(Color(0xFFFFD166), s * 0.017f, Offset(cx - headRx * 1.02f, headCy + headRy * 0.3f))
            drawCircle(Color(0xFFFFD166), s * 0.017f, Offset(cx + headRx * 1.02f, headCy + headRy * 0.3f))
        }
    }
}

@Composable
fun AvatarArt(preset: Preset, size: Dp) {
    Canvas(Modifier.size(size).clip(CircleShape)) { drawPerson(preset) }
}

/** Preset art when the stored value is "@key", otherwise an emoji on a colour disc. */
@Composable
fun Avatar(emoji: String?, color: Int, size: Dp = 48.dp) {
    val preset = presetFor(emoji)
    if (preset != null) {
        AvatarArt(preset, size)
    } else {
        Box(Modifier.size(size).clip(CircleShape).background(avatarColor(color)), contentAlignment = Alignment.Center) {
            Text(emoji ?: "?", fontSize = (size.value * 0.5f).sp)
        }
    }
}
