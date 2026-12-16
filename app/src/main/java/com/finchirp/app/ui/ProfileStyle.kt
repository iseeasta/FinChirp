package com.finchirp.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.finchirp.app.BuildConfig
import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ───────────── what the server stores ─────────────

val BannerPresets = listOf(
    "night" to "Night", "sakura" to "Sakura", "mountains" to "Mountains", "dusk" to "Dusk",
    "aurora" to "Aurora", "ember" to "Ember", "ocean" to "Ocean",
)

val BorderStyles = listOf(
    "none" to "None", "glow" to "Glow", "pulse" to "Pulse", "spin" to "Spin",
    "sakura" to "Sakura", "neon" to "Neon", "rainbow" to "Rainbow",
)

/** "c:<uid>:<version>" or "@c:<uid>:<version>" -> (uid, version) */
fun parseCustomPhoto(stored: String?): Pair<String, String>? {
    if (stored == null) return null
    val s = stored.removePrefix("@")
    if (!s.startsWith("c:")) return null
    val parts = s.split(":")
    return if (parts.size == 3) parts[1] to parts[2] else null
}

fun customPhotoUrl(uid: String, kind: String, version: String): String =
    "${BuildConfig.SUPABASE_URL.trimEnd('/')}/storage/v1/object/public/profile/$uid/$kind.jpg?v=$version"

// ───────────── banner ─────────────

/**
 * Banner behind a profile. The bottom half fades into the page background, so it never ends in a hard edge.
 * Fill the parent (use matchParentSize / fillMaxSize); the parent decides the height.
 */
@Composable
fun ProfileBanner(banner: String, modifier: Modifier = Modifier, localBytes: android.graphics.Bitmap? = null, fade: Boolean = true) {
    val bg = MaterialTheme.colorScheme.background
    Box(modifier) {
        val custom = parseCustomPhoto(banner)
        when {
            localBytes != null -> androidx.compose.foundation.Image(
                bitmap = localBytes.asImageBitmap(), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
            custom != null -> AsyncImage(
                model = customPhotoUrl(custom.first, "banner", custom.second), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
            else -> PresetBanner(banner.removePrefix("p:"), Modifier.fillMaxSize())
        }
        // smooth fade into the page: clear at the top, solid page colour at the bottom
        if (fade) Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0.00f to Color.Transparent,
                    0.38f to Color.Transparent,
                    0.70f to bg.copy(alpha = 0.72f),
                    1.00f to bg,
                )
            )
        )
        // a little shade at the very top so the status bar stays readable over bright photos
        if (fade) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.35f), 0.18f to Color.Transparent)))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.stars(count: Int, seed0: Long, maxY: Float, alpha: Float) {
    var seed = seed0
    fun rnd(): Float { seed = (seed * 1103515245L + 12345L) and 0x7fffffffL; return seed / 2147483647f }
    repeat(count) { drawCircle(Color.White.copy(alpha = (0.2f + rnd() * 0.6f) * alpha), 0.8f + rnd() * 1.6f, Offset(rnd() * size.width, rnd() * maxY)) }
}

@Composable
private fun PresetBanner(key: String, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        fun sky(top: Color, bottom: Color) = drawRect(Brush.verticalGradient(listOf(top, bottom)), size = size)
        fun ridge(top: Float, amp: Float, phase: Float, color: Color) {
            val p = Path(); p.moveTo(0f, h)
            var x = 0f
            while (x <= w + 8f) {
                val t = x / w
                p.lineTo(x, top + amp * (0.6f * sin(t * 6.9f + phase) + 0.4f * sin(t * 17f + phase * 1.7f)))
                x += 8f
            }
            p.lineTo(w, h); p.close(); drawPath(p, color)
        }
        fun moon(cx: Float, cy: Float, r: Float, glow: Color) {
            drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.35f), Color.Transparent), Offset(cx, cy), r * 5f), r * 5f, Offset(cx, cy))
            drawCircle(Color(0xFFEDE6FF), r, Offset(cx, cy))
        }
        fun torii(x: Float, y: Float, tw: Float, c: Color) {
            val th = tw * 1.05f
            drawRect(c, Offset(x - tw * 0.40f, y - th), Size(tw * 0.07f, th))
            drawRect(c, Offset(x + tw * 0.33f, y - th), Size(tw * 0.07f, th))
            drawRect(c, Offset(x - tw * 0.55f, y - th - tw * 0.05f), Size(tw * 1.10f, tw * 0.08f))
            drawRect(c, Offset(x - tw * 0.45f, y - th + tw * 0.14f), Size(tw * 0.90f, tw * 0.05f))
        }
        when (key) {
            "sakura" -> {
                sky(Color(0xFF2A1740), Color(0xFF120D22))
                moon(w * 0.8f, h * 0.2f, w * 0.04f, Color(0xFFFFB8DA))
                // branch with blossoms from the top right
                val branch = Path().apply { moveTo(w, h * 0.05f); quadraticBezierTo(w * 0.78f, h * 0.18f, w * 0.55f, h * 0.16f) }
                drawPath(branch, Color(0xFF1B1030), style = Stroke(w * 0.012f))
                var seed = 9L
                fun rnd(): Float { seed = (seed * 1103515245L + 12345L) and 0x7fffffffL; return seed / 2147483647f }
                repeat(46) {
                    val t = rnd(); val bx = w * (0.55f + 0.45f * t); val by = h * (0.05f + 0.16f * (1 - t)) + (rnd() - 0.5f) * h * 0.12f
                    drawCircle(Color(0xFFF5B8D6).copy(alpha = 0.5f + rnd() * 0.4f), w * (0.006f + rnd() * 0.009f), Offset(bx, by))
                }
                repeat(16) { drawCircle(Color(0xFFF5B8D6).copy(alpha = 0.35f), w * 0.005f, Offset(rnd() * w, h * (0.2f + rnd() * 0.5f))) }
                stars(26, 3, h * 0.35f, 0.8f)
            }
            "mountains" -> {
                sky(Color(0xFF1A1438), Color(0xFF2B1B4D))
                stars(50, 5, h * 0.4f, 1f)
                moon(w * 0.7f, h * 0.22f, w * 0.05f, Color(0xFFB79BFF))
                ridge(h * 0.62f, h * 0.06f, 0.4f, Color(0xFF2A2050))
                ridge(h * 0.72f, h * 0.05f, 2.0f, Color(0xFF1B1538))
                ridge(h * 0.84f, h * 0.04f, 4.0f, Color(0xFF110D26))
            }
            "dusk" -> {
                sky(Color(0xFF3A1F5C), Color(0xFFB4506E))
                drawCircle(Color(0xFFFFC27A).copy(alpha = 0.9f), w * 0.07f, Offset(w * 0.5f, h * 0.62f))
                ridge(h * 0.70f, h * 0.04f, 1f, Color(0xFF241238))
                ridge(h * 0.80f, h * 0.04f, 3f, Color(0xFF150A24))
                torii(w * 0.2f, h * 0.84f, w * 0.1f, Color(0xFF0C0618))
            }
            "aurora" -> {
                sky(Color(0xFF07131F), Color(0xFF0B1B2E))
                stars(60, 8, h * 0.5f, 1f)
                listOf(Color(0xFF3DDC97) to 0.25f, Color(0xFF7A5CFF) to 0.38f, Color(0xFF39B8FF) to 0.5f).forEachIndexed { i, (c, y) ->
                    val p = Path(); p.moveTo(0f, h * y)
                    var x = 0f
                    while (x <= w) { p.lineTo(x, h * y + sin(x / w * 7f + i) * h * 0.07f); x += 10f }
                    p.lineTo(w, h * (y + 0.22f)); p.lineTo(0f, h * (y + 0.22f)); p.close()
                    drawPath(p, Brush.verticalGradient(listOf(c.copy(alpha = 0.5f), Color.Transparent), startY = h * (y - 0.05f), endY = h * (y + 0.25f)))
                }
                ridge(h * 0.85f, h * 0.04f, 1f, Color(0xFF060E18))
            }
            "ember" -> {
                sky(Color(0xFF1A0B10), Color(0xFF4A1A12))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFF7A3C).copy(alpha = 0.55f), Color.Transparent), Offset(w * 0.5f, h * 0.95f), w * 0.6f), w * 0.6f, Offset(w * 0.5f, h * 0.95f))
                var seed = 21L
                fun rnd(): Float { seed = (seed * 1103515245L + 12345L) and 0x7fffffffL; return seed / 2147483647f }
                repeat(40) { drawCircle(Color(0xFFFFB067).copy(alpha = 0.3f + rnd() * 0.5f), 1.2f + rnd() * 2.4f, Offset(rnd() * w, h * (0.3f + rnd() * 0.7f))) }
                ridge(h * 0.86f, h * 0.03f, 2f, Color(0xFF0E0508))
            }
            "ocean" -> {
                sky(Color(0xFF0A1A33), Color(0xFF12365C))
                stars(40, 13, h * 0.35f, 0.9f)
                moon(w * 0.25f, h * 0.2f, w * 0.04f, Color(0xFF7FC8FF))
                repeat(6) { i ->
                    val y = h * (0.55f + i * 0.07f)
                    val p = Path(); p.moveTo(0f, y)
                    var x = 0f
                    while (x <= w) { p.lineTo(x, y + sin(x / w * 12f + i * 1.3f) * h * 0.012f); x += 8f }
                    drawPath(p, Color(0xFF7FC8FF).copy(alpha = 0.10f + i * 0.02f), style = Stroke(2.5f))
                }
            }
            else -> { // night
                sky(Color(0xFF1B1538), Color(0xFF0B0A1C))
                stars(60, 7, h * 0.5f, 1f)
                moon(w * 0.78f, h * 0.22f, w * 0.05f, Color(0xFFA78BFA))
                ridge(h * 0.74f, h * 0.05f, 0.6f, Color(0xFF15122A))
                ridge(h * 0.84f, h * 0.04f, 2.1f, Color(0xFF0D0B1C))
                torii(w * 0.84f, h * 0.86f, w * 0.12f, Color(0xFF3A2A5E))
            }
        }
    }
}

// ───────────── animated avatar border ─────────────

/** Wraps an avatar in one of the animated borders. [avatar] is drawn at [size]; the ring sits just outside it. */
@Composable
fun BorderedAvatar(style: String, size: Dp, avatar: @Composable BoxScope.() -> Unit) {
    val pad = if (style == "none") 0.dp else 8.dp
    val accent = MaterialTheme.colorScheme.primary
    val t = rememberInfiniteTransition(label = "border")
    val turn by t.animateFloat(0f, 360f, infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "turn")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulse")
    val flicker by t.animateFloat(0.55f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "flicker")
    Box(Modifier.size(size + pad * 2), contentAlignment = Alignment.Center) {
        if (style != "none") Canvas(Modifier.fillMaxSize()) {
            val c = center
            val stroke = 3.dp.toPx()
            val r = this.size.minDimension / 2f - stroke / 2f - 1.dp.toPx()
            when (style) {
                "glow" -> {
                    drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.55f), Color.Transparent), c, r * 1.15f), r * 1.15f, c)
                    drawCircle(accent, r, c, style = Stroke(stroke))
                }
                "pulse" -> {
                    drawCircle(accent.copy(alpha = 0.25f * (1f - pulse)), r + 4.dp.toPx() * pulse, c, style = Stroke(stroke * 2f))
                    drawCircle(accent, r, c, style = Stroke(stroke))
                }
                "spin" -> rotate(turn, c) {
                    drawCircle(
                        Brush.sweepGradient(listOf(Color.Transparent, accent.copy(alpha = 0.2f), accent, Color.White, Color.Transparent), c),
                        r, c, style = Stroke(stroke * 1.2f),
                    )
                }
                "rainbow" -> rotate(turn, c) {
                    drawCircle(
                        Brush.sweepGradient(
                            listOf(Color(0xFFFF5F6D), Color(0xFFFFC371), Color(0xFF7BE495), Color(0xFF4FC3F7), Color(0xFFB388FF), Color(0xFFFF5F6D)), c,
                        ),
                        r, c, style = Stroke(stroke * 1.2f),
                    )
                }
                "neon" -> {
                    val a = flicker
                    drawCircle(Color(0xFF00E5FF).copy(alpha = 0.25f * a), r + 2.dp.toPx(), c, style = Stroke(stroke * 2.4f))
                    drawCircle(Color(0xFF00E5FF).copy(alpha = a), r, c, style = Stroke(stroke * 0.7f))
                    drawCircle(Color(0xFFFF2E93).copy(alpha = a), r - 4.dp.toPx(), c, style = Stroke(stroke * 0.6f))
                }
                "sakura" -> {
                    drawCircle(Color(0xFFF5B8D6).copy(alpha = 0.55f), r, c, style = Stroke(stroke * 0.8f))
                    repeat(6) { i ->
                        val ang = (turn + i * 60f) * (PI.toFloat() / 180f)
                        val rr = r + 1.dp.toPx() * sin(ang * 3f)
                        drawCircle(Color(0xFFFFD1E6), 3.2.dp.toPx(), Offset(c.x + cos(ang) * rr, c.y + sin(ang) * rr))
                        drawCircle(Color(0xFFF08DB6), 1.6.dp.toPx(), Offset(c.x + cos(ang) * rr, c.y + sin(ang) * rr))
                    }
                }
            }
        }
        Box(Modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center) { avatar() }
    }
}

// ───────────── picking and preparing photos ─────────────

/**
 * Reads a picked image, centre-crops it to [aspect] (width / height), scales it down to at most [maxWidth] wide
 * and returns a JPEG under about 900 KB (the server limit is 1 MB). Null if it can't be read.
 */
fun prepareJpeg(ctx: Context, uri: Uri, maxWidth: Int, aspect: Float): Pair<ByteArray, Bitmap>? = runCatching {
    val raw: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { dec, info, _ ->
            val s = maxOf(1, minOf(info.size.width, info.size.height) / (maxWidth.coerceAtLeast(1)))
            dec.setTargetSampleSize(s)
            dec.isMutableRequired = false
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val opts = BitmapFactory.Options().apply { inSampleSize = maxOf(1, minOf(bounds.outWidth, bounds.outHeight) / maxWidth) }
        ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, opts)!! }
    }
    // centre crop to the wanted aspect ratio
    val srcAspect = raw.width.toFloat() / raw.height
    val cw: Int; val ch: Int
    if (srcAspect > aspect) { ch = raw.height; cw = (ch * aspect).toInt() } else { cw = raw.width; ch = (cw / aspect).toInt() }
    val cropped = Bitmap.createBitmap(raw, (raw.width - cw) / 2, (raw.height - ch) / 2, cw, ch)
    val outW = minOf(maxWidth, cropped.width)
    val scaled = Bitmap.createScaledBitmap(cropped, outW, (outW / aspect).toInt(), true)
    var q = 88
    var bytes: ByteArray
    do {
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, q, out)
        bytes = out.toByteArray(); q -= 8
    } while (bytes.size > 900_000 && q > 30)
    bytes to scaled
}.getOrNull()
