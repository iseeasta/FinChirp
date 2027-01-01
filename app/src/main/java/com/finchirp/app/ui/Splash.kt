package com.finchirp.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

const val SLOGAN = "Connect · Share · Grow"
const val SPLASH_BLURB = "A modern space for developers, creators and curious minds."

/**
 * The FinChirp mark with no background tile: a chat bubble with two pill eyes, lightly 3D
 * (top highlight, depth gradient) over a soft shadow. Colours come from the active theme.
 */
@Composable
fun BrandMark(size: Dp, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.onBackground
    val top = lerp(dark, scheme.primary, 0.38f)
    val eye = scheme.background
    Canvas(modifier.size(size)) {
        val w = this.size.width
        fun bubble(inflate: Float = 0f): Path = Path().apply {
            val l = w * 0.06f - inflate; val t = w * 0.14f - inflate
            val r = w * 0.94f + inflate; val b = w * 0.72f + inflate
            addRoundRect(androidx.compose.ui.geometry.RoundRect(l, t, r, b, androidx.compose.ui.geometry.CornerRadius(w * 0.3f)))
            moveTo(w * 0.22f, w * 0.66f)
            lineTo(w * 0.12f, w * 0.92f)
            lineTo(w * 0.42f, w * 0.72f)
            close()
        }
        // soft shadow: a few widening, fading copies pushed down
        for (i in 4 downTo 1) {
            translate(top = w * (0.035f + 0.02f * i)) { drawPath(bubble(w * 0.012f * i), Color.Black.copy(alpha = 0.05f)) }
        }
        drawPath(bubble(), Brush.verticalGradient(listOf(top, dark), startY = w * 0.1f, endY = w * 0.95f))
        // glossy highlight along the top edge
        drawPath(
            Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(w * 0.14f, w * 0.17f, w * 0.86f, w * 0.40f, androidx.compose.ui.geometry.CornerRadius(w * 0.2f)))
            },
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), startY = w * 0.17f, endY = w * 0.40f),
        )
        for (x in listOf(0.355f, 0.585f)) {
            drawRoundRect(eye, Offset(w * x, w * 0.30f), Size(w * 0.075f, w * 0.22f), androidx.compose.ui.geometry.CornerRadius(w * 0.04f))
        }
    }
}

private fun DrawScope.sparkle(c: Offset, r: Float, color: Color) {
    val p = Path().apply {
        moveTo(c.x, c.y - r)
        quadraticBezierTo(c.x, c.y, c.x + r, c.y)
        quadraticBezierTo(c.x, c.y, c.x, c.y + r)
        quadraticBezierTo(c.x, c.y, c.x - r, c.y)
        quadraticBezierTo(c.x, c.y, c.x, c.y - r)
        close()
    }
    drawPath(p, color)
}

@Composable
private fun OrbitChip(icon: ImageVector, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.size(46.dp).shadow(8.dp, RoundedCornerShape(15.dp), ambientColor = scheme.primary.copy(alpha = 0.3f), spotColor = scheme.primary.copy(alpha = 0.3f))
            .clip(RoundedCornerShape(15.dp)).background(lerp(scheme.surface, scheme.primary, 0.08f))
            .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(15.dp)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = scheme.onSurface.copy(alpha = 0.85f), modifier = Modifier.size(22.dp)) }
}

/** Theme-synced loading screen: glass logo tile, orbiting chips, staggered text, cycling dots. */
@Composable
fun SplashScreen() {
    val scheme = MaterialTheme.colorScheme
    val logoScale = remember { Animatable(0.5f) }
    val logoAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleShift = remember { Animatable(18f) }
    val subAlpha = remember { Animatable(0f) }
    val subShift = remember { Animatable(18f) }
    val blurbAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, tween(400)) }
        launch { logoScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
        kotlinx.coroutines.delay(350)
        launch { titleShift.animateTo(0f, tween(450, easing = FastOutSlowInEasing)) }
        launch { titleAlpha.animateTo(1f, tween(450)) }
        kotlinx.coroutines.delay(200)
        launch { subShift.animateTo(0f, tween(450, easing = FastOutSlowInEasing)) }
        launch { subAlpha.animateTo(1f, tween(450)) }
        kotlinx.coroutines.delay(250)
        blurbAlpha.animateTo(1f, tween(500))
    }

    val inf = rememberInfiniteTransition(label = "splash")
    val orbit by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(16000, easing = LinearEasing)), label = "orbit")
    val bob by inf.animateFloat(-6f, 6f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    val twinkle by inf.animateFloat(0.55f, 1f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "twinkle")
    val dot by inf.animateFloat(0f, 3f, infiniteRepeatable(tween(1500, easing = LinearEasing)), label = "dot")

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(scheme.background, lerp(scheme.background, scheme.primary, 0.10f), scheme.background)),
        ),
    ) {
        // big soft discs in the corners, tinted by the accent
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(scheme.primary.copy(alpha = 0.09f), size.width * 0.62f, Offset(-size.width * 0.05f, -size.height * 0.02f))
            drawCircle(Brush.radialGradient(listOf(scheme.primary.copy(alpha = 0.22f), Color.Transparent), Offset(size.width * 0.95f, size.height * 1.02f), size.width * 0.8f), size.width * 0.8f, Offset(size.width * 0.95f, size.height * 1.02f))
        }
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            val chips = listOf(Icons.Default.Code, Icons.Default.Forum, Icons.Default.Link, Icons.Default.Group)
            BoxWithConstraints(Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.Center) {
                val density = LocalDensity.current
                val rx = with(density) { (maxWidth * 0.43f).toPx() }
                val ry = rx * 0.42f
                val tilt = (-22f) * PI.toFloat() / 180f
                fun pos(deg: Float): IntOffset {
                    val a = deg * PI.toFloat() / 180f
                    val x = rx * cos(a); val y = ry * sin(a)
                    return IntOffset((x * cos(tilt) - y * sin(tilt)).roundToInt(), (x * sin(tilt) + y * cos(tilt)).roundToInt())
                }
                Canvas(Modifier.fillMaxSize().alpha(logoAlpha.value)) {
                    rotate(-22f, center) {
                        drawOval(scheme.primary.copy(alpha = 0.28f), Offset(center.x - rx, center.y - ry), Size(rx * 2, ry * 2), style = Stroke(1.5.dp.toPx()))
                    }
                }
                // chips on the far half of the ellipse sit behind the logo, near ones in front
                val degs = chips.indices.map { (orbit + it * 90f) % 360f }
                chips.forEachIndexed { i, ic -> if (sin(degs[i] * PI.toFloat() / 180f) < 0) OrbitChip(ic, Modifier.offset { pos(degs[i]) }.alpha(logoAlpha.value * 0.85f)) }
                Box(
                    Modifier.offset(y = bob.dp).scale(logoScale.value).alpha(logoAlpha.value).size(124.dp)
                        .shadow(24.dp, RoundedCornerShape(38.dp), ambientColor = scheme.primary.copy(alpha = 0.35f), spotColor = scheme.primary.copy(alpha = 0.35f))
                        .clip(RoundedCornerShape(38.dp))
                        .background(Brush.linearGradient(listOf(lerp(scheme.surface, Color.White, 0.5f), lerp(scheme.surface, scheme.primary, 0.14f))))
                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(38.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    BrandMark(76.dp)
                    Canvas(Modifier.fillMaxSize()) { sparkle(Offset(size.width * 0.86f, size.height * 0.14f), 13.dp.toPx() * twinkle, scheme.primary) }
                }
                chips.forEachIndexed { i, ic -> if (sin(degs[i] * PI.toFloat() / 180f) >= 0) OrbitChip(ic, Modifier.offset { pos(degs[i]) }.alpha(logoAlpha.value)) }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "FinChirp", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = scheme.onBackground,
                modifier = Modifier.alpha(titleAlpha.value).offset(y = titleShift.value.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                SLOGAN, fontSize = 18.sp, color = scheme.onSurfaceVariant, letterSpacing = 0.5.sp,
                modifier = Modifier.alpha(subAlpha.value).offset(y = subShift.value.dp),
            )
            Spacer(Modifier.height(22.dp))
            Row(Modifier.alpha(blurbAlpha.value), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(64.dp).height(1.dp).background(scheme.primary.copy(alpha = 0.4f)))
                Canvas(Modifier.padding(horizontal = 10.dp).size(16.dp)) { sparkle(center, 7.dp.toPx() * twinkle, scheme.primary) }
                Box(Modifier.width(64.dp).height(1.dp).background(scheme.primary.copy(alpha = 0.4f)))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                SPLASH_BLURB, fontSize = 15.sp, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 56.dp).alpha(blurbAlpha.value),
            )
            Spacer(Modifier.height(56.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.alpha(blurbAlpha.value)) {
                for (i in 0..2) {
                    val active = dot.toInt() == i
                    Box(
                        Modifier.size(if (active) 12.dp else 8.dp).clip(CircleShape)
                            .background(if (active) scheme.primary else scheme.onSurface.copy(alpha = 0.18f)),
                    )
                }
            }
        }
    }
}
