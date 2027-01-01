@file:OptIn(ExperimentalMaterial3Api::class)

package com.finchirp.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.runtime.remember
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finchirp.app.data.Scenery
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ───────────── scenery ─────────────

/**
 * Procedurally drawn Japanese night: sky, stars, moon, mountain ridges, a torii and a few petals.
 * Pure Canvas, so no image files and no cost to app size. Drawn behind content, never over it.
 * [strength] scales everything down; the user's Scenery setting decides it.
 */
@Composable
fun NightBackground(modifier: Modifier = Modifier, fullHeight: Boolean = true) {
    val s = LocalAppSettings.current
    val dark = LocalDark.current
    val base = MaterialTheme.colorScheme.background
    if (!dark || s.scenery == Scenery.Off || s.uiStyle != 0) {
        Box(modifier.background(base))
        return
    }
    val k = if (s.scenery == Scenery.Rich) 1f else 0.55f
    val accent = MaterialTheme.colorScheme.primary
    val sky = LocalPalette.current.sky
    val ridge1 = androidx.compose.ui.graphics.lerp(sky, base, 0.55f)
    val ridge2 = androidx.compose.ui.graphics.lerp(sky, base, 0.8f)
    val toriiC = androidx.compose.ui.graphics.lerp(sky, accent, 0.35f)
    Canvas(modifier.background(base)) {
        val w = size.width
        val h = if (fullHeight) size.height else size.height.coerceAtMost(w * 1.1f)
        // sky wash
        drawRect(
            Brush.verticalGradient(
                listOf(sky.copy(alpha = 0.85f * k), base.copy(alpha = 0f)),
                startY = 0f, endY = h * 0.55f,
            ),
            size = Size(w, h),
        )
        // stars
        var seed = 7L
        fun rnd(): Float { seed = (seed * 1103515245L + 12345L) and 0x7fffffffL; return seed / 2147483647f }
        repeat(if (k > 0.8f) 46 else 24) {
            val x = rnd() * w; val y = rnd() * h * 0.42f; val r = 0.7f + rnd() * 1.5f
            drawCircle(Color.White.copy(alpha = (0.15f + rnd() * 0.45f) * k), r, Offset(x, y))
        }
        // moon + glow
        val mc = Offset(w * 0.78f, h * 0.13f)
        drawCircle(
            Brush.radialGradient(listOf(accent.copy(alpha = 0.30f * k), Color.Transparent), mc, w * 0.30f),
            w * 0.30f, mc,
        )
        drawCircle(Color(0xFFEDE6FF).copy(alpha = 0.92f * k), w * 0.058f, mc)
        drawCircle(sky.copy(alpha = 0.35f * k), w * 0.058f, mc + Offset(w * 0.02f, -w * 0.012f))
        // mountains: two ridges
        fun ridge(top: Float, amp: Float, phase: Float, color: Color) {
            val p = Path()
            p.moveTo(0f, h)
            var x = 0f
            while (x <= w + 8f) {
                val t = x / w
                val y = top + amp * (0.6f * sin(t * 2f * PI.toFloat() * 1.1f + phase) + 0.4f * sin(t * 2f * PI.toFloat() * 2.7f + phase * 1.7f))
                p.lineTo(x, y)
                x += 8f
            }
            p.lineTo(w, h); p.close()
            drawPath(p, color)
        }
        ridge(h * 0.80f, h * 0.035f, 0.6f, ridge1.copy(alpha = 0.9f * k))
        ridge(h * 0.86f, h * 0.03f, 2.1f, ridge2.copy(alpha = 0.95f * k))
        // torii on the near ridge (Rich only)
        if (k > 0.8f) {
            val tx = w * 0.16f; val ty = h * 0.835f; val tw = w * 0.11f; val th = tw * 1.05f
            val c = toriiC.copy(alpha = 0.95f)
            drawRect(c, Offset(tx - tw * 0.40f, ty - th), Size(tw * 0.07f, th))
            drawRect(c, Offset(tx + tw * 0.33f, ty - th), Size(tw * 0.07f, th))
            drawRect(c, Offset(tx - tw * 0.55f, ty - th - tw * 0.05f), Size(tw * 1.10f, tw * 0.08f))
            drawRect(c, Offset(tx - tw * 0.45f, ty - th + tw * 0.14f), Size(tw * 0.90f, tw * 0.05f))
        }
        // petals
        repeat(if (k > 0.8f) 9 else 4) { i ->
            val a = i * 2.4f
            val px = w * (0.08f + 0.84f * ((i * 37 % 100) / 100f))
            val py = h * (0.10f + 0.62f * ((i * 53 % 100) / 100f))
            drawCircle(Color(0xFFF5B8D6).copy(alpha = 0.35f * k), 3.2f, Offset(px + cos(a) * 6f, py + sin(a) * 6f))
        }
    }
}

/** Page container: scenery behind, content on top. */
@Composable
fun NightScreen(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize()) {
        NightBackground(Modifier.fillMaxSize())
        content()
    }
}

// ───────────── headers ─────────────

/** Large tab header: title on the left, any number of icon actions on the right. */
@Composable
fun TabHeader(title: String, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 0.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
            color = if (LocalDark.current) LocalPalette.current.accent2 else MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        actions()
    }
}

@Composable
fun HeaderAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) { Icon(icon, description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(28.dp)) }
}

// ───────────── chips ─────────────

@Composable
fun FcChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(if (selected) scheme.primary.copy(alpha = 0.22f) else scheme.surfaceVariant, label = "chipBg")
    val chipShape = if (LocalAppSettings.current.uiStyle == 0) RoundedCornerShape(50) else RoundedCornerShape(10.dp)
    Box(
        Modifier.clip(chipShape).background(bg)
            .border(1.dp, if (selected) scheme.primary else scheme.outline, chipShape)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(
            label, style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.primary else scheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (v, label) -> FcChip(label, v == selected) { onSelect(v) } }
    }
}

// ───────────── settings building blocks ─────────────

@Composable
fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val st = LocalAppSettings.current.uiStyle
    val shape = RoundedCornerShape(when (st) { 0 -> 20.dp; 1 -> 14.dp; else -> 10.dp })
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(if (st == 2) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant)
            .then(if (st == 2) Modifier else Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (st == 0) 0.6f else 0.45f), shape)),
        content = content,
    )
}

@Composable
fun IconBadge(icon: ImageVector, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(size * 0.55f)) }
}

/** Navigation row: icon, title, optional subtitle, chevron. */
@Composable
fun NavRow(icon: ImageVector, title: String, subtitle: String?, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (danger) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.error.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(22.dp))
            }
        } else IconBadge(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium, color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!danger) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 70.dp).height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
}

@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, icon: ImageVector? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { IconBadge(icon); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** A labelled option group (title, optional hint, then the chips). */
@Composable
fun <T> OptionRow(title: String, hint: String?, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, fontWeight = FontWeight.Medium)
        if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        ChipRow(options, selected, onSelect)
    }
}

/** A settings sub-page: back header + scrolling content over the scenery (if enabled). */
@Composable
fun SettingsPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    NightScreen {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(title, onBack = onBack)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                content()
                Spacer(Modifier.height(28.dp).navigationBarsPadding())
            }
        }
    }
}

@Composable
fun SubHeading(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp, top = 22.dp, bottom = 8.dp),
    )
}

@Composable
fun Footnote(text: String) {
    Text(
        text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
    )
}

// ───────────── empty state ─────────────

@Composable
fun EmptyState(title: String, body: String, art: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        art()
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** Envelope with a torii and stars: the empty-requests illustration. */
@Composable
fun EnvelopeArt(modifier: Modifier = Modifier.size(150.dp)) {
    val accent = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.outline
    val fill = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.25f), Color.Transparent), center, w * 0.55f), w * 0.55f, center)
        // stars
        listOf(Offset(0.12f, 0.22f), Offset(0.88f, 0.16f), Offset(0.80f, 0.62f), Offset(0.18f, 0.70f)).forEach {
            drawCircle(Color.White.copy(alpha = 0.7f), 2.4f, Offset(it.x * w, it.y * h))
        }
        // envelope body
        val ex = w * 0.14f; val ey = h * 0.34f; val ew = w * 0.72f; val eh = h * 0.46f
        drawRoundRect(fill, Offset(ex, ey), Size(ew, eh), androidx.compose.ui.geometry.CornerRadius(14f, 14f))
        drawRoundRect(accent.copy(alpha = 0.7f), Offset(ex, ey), Size(ew, eh), androidx.compose.ui.geometry.CornerRadius(14f, 14f), style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
        val flap = Path().apply { moveTo(ex, ey + 4f); lineTo(ex + ew / 2f, ey + eh * 0.58f); lineTo(ex + ew, ey + 4f) }
        drawPath(flap, accent.copy(alpha = 0.7f), style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
        // torii seal
        val c = Offset(ex + ew / 2f, ey + eh * 0.66f); val tw = w * 0.16f
        drawRect(accent, Offset(c.x - tw / 2f, c.y - tw * 0.55f), Size(tw, tw * 0.09f))
        drawRect(accent, Offset(c.x - tw * 0.38f, c.y - tw * 0.32f), Size(tw * 0.76f, tw * 0.06f))
        drawRect(accent, Offset(c.x - tw * 0.30f, c.y - tw * 0.55f), Size(tw * 0.07f, tw * 0.9f))
        drawRect(accent, Offset(c.x + tw * 0.23f, c.y - tw * 0.55f), Size(tw * 0.07f, tw * 0.9f))
        drawLine(line, Offset(ex, ey + eh + 14f), Offset(ex + ew, ey + eh + 14f), 2f)
    }
}

// ───────────── bottom navigation ─────────────

data class NavItem(val icon: ImageVector, val label: String, val badge: Int = 0, val dot: Boolean = false)

/** Space the floating bar needs at the bottom of scrolling content (bar height + margins, without the system inset). */
val FloatingBarSpace = 124.dp

/**
 * Floating glass pill: two items, a raised centre "+" button, two items. Translucent so content scrolls
 * under it, with a soft light edge. Selected item gets a lavender pill. Sits above the system navigation bar.
 */
val NavStyleNames = listOf("Glass", "Solid pill", "Underline", "Dot", "Outline", "Notch", "Bubble", "Neon")

/** The floating bottom bar. [style] picks one of eight looks (see NavStyleNames); all keep the same four tabs and centre "+". */
@Composable
fun FcBottomBar(
    items: List<NavItem>, selected: Int, showLabels: Boolean,
    onSelect: (Int) -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier,
    style: Int = 0, inset: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDark.current
    if (LocalAppSettings.current.uiStyle != 0) {
        DockedBar(items, selected, showLabels, onSelect, onPlus, modifier, inset)
        return
    }
    val corner = if (style == 4 || style == 3) 28.dp else 32.dp
    val shape = RoundedCornerShape(corner)
    val barH = if (showLabels) 66.dp else 56.dp
    val containerBrush: Brush = when (style) {
        1 -> Brush.verticalGradient(listOf(scheme.surfaceVariant, scheme.surfaceVariant))
        4 -> Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
        7 -> Brush.verticalGradient(listOf(scheme.primary.copy(alpha = 0.18f), scheme.surface.copy(alpha = 0.92f)))
        else -> Brush.verticalGradient(
            listOf(
                androidx.compose.ui.graphics.lerp(scheme.surfaceVariant, scheme.primary, 0.08f).copy(alpha = 0.9f),
                scheme.surface.copy(alpha = 0.94f),
            )
        )
    }
    val borderBrush: Brush = when (style) {
        4 -> Brush.verticalGradient(listOf(scheme.primary.copy(alpha = 0.7f), scheme.primary.copy(alpha = 0.7f)))
        7 -> Brush.linearGradient(listOf(scheme.primary, LocalPalette.current.accent2, scheme.primary))
        1 -> Brush.verticalGradient(listOf(scheme.outline.copy(alpha = 0.5f), scheme.outline.copy(alpha = 0.2f)))
        else -> Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.28f else 0.9f), Color.White.copy(alpha = if (dark) 0.06f else 0.3f)))
    }
    val glow = if (style == 7) scheme.primary else scheme.primary.copy(alpha = 0.4f)
    val outer = if (inset) modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp)
    else modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)
    Box(outer) {
        Row(
            Modifier.fillMaxWidth().height(barH)
                .shadow(if (style == 4) 0.dp else 18.dp, shape, ambientColor = Color.Black, spotColor = glow)
                .clip(shape)
                .background(containerBrush)
                .border(if (style == 7) 1.5.dp else 1.dp, borderBrush, shape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, it ->
                if (i == 2) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        val plusMod = when (style) {
                            1 -> Modifier.size(46.dp).clip(CircleShape).background(scheme.primary.copy(alpha = 0.2f))
                            2, 3 -> Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(scheme.primary.copy(alpha = 0.22f))
                            4 -> Modifier.size(46.dp).clip(CircleShape).border(1.5.dp, scheme.primary, CircleShape)
                            5 -> Modifier.offset(y = (-10).dp).size(54.dp).shadow(10.dp, CircleShape, spotColor = scheme.primary).clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(scheme.primary, scheme.primary.copy(alpha = 0.75f))))
                            7 -> Modifier.size(44.dp).clip(CircleShape).border(1.5.dp, scheme.primary.copy(alpha = 0.8f), CircleShape).background(scheme.primary.copy(alpha = 0.12f))
                            else -> Modifier.size(50.dp).clip(CircleShape)
                                .background(Brush.verticalGradient(listOf(scheme.primary.copy(alpha = 0.95f), scheme.primary.copy(alpha = 0.75f))))
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        }
                        val tint = if (style in listOf(0, 5, 6)) scheme.onPrimary else scheme.primary
                        Box(plusMod.clickable(onClick = onPlus), contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, "New", tint = tint) }
                    }
                }
                val sel = i == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).clickable { onSelect(i) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val pillBg = when {
                        !sel -> Color.Transparent
                        style == 1 -> scheme.primary.copy(alpha = 0.3f)
                        style in listOf(2, 3, 4, 7) -> Color.Transparent
                        else -> scheme.primary.copy(alpha = 0.24f)
                    }
                    val iconShape = if (style == 6) CircleShape else RoundedCornerShape(50)
                    Box(
                        Modifier.clip(iconShape).background(pillBg)
                            .padding(horizontal = if (style == 6) 10.dp else 16.dp, vertical = if (style == 6) 8.dp else 4.dp),
                    ) {
                        androidx.compose.material3.BadgedBox(badge = {
                            if (it.badge > 0) androidx.compose.material3.Badge { Text("${it.badge}") }
                            else if (it.dot) androidx.compose.material3.Badge()
                        }) { Icon(it.icon, it.label, tint = if (sel) scheme.primary else scheme.onSurfaceVariant) }
                    }
                    if (showLabels && style != 6) Text(
                        it.label, style = MaterialTheme.typography.labelSmall,
                        color = if (sel) scheme.primary else scheme.onSurfaceVariant,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    // selection marker for the line / dot / neon looks
                    if (sel && style in listOf(2, 7)) Box(Modifier.padding(top = 2.dp).size(width = 26.dp, height = 3.dp).clip(CircleShape).background(scheme.primary))
                    if (sel && style == 3) Box(Modifier.padding(top = 2.dp).size(5.dp).clip(CircleShape).background(scheme.primary))
                }
            }
        }
    }
}

// ───────────── chat bubble styling (shared by the chat screen and the Appearance preview) ─────────────

fun bubbleShapeFor(s: com.finchirp.app.data.AppSettings, mine: Boolean): androidx.compose.ui.graphics.Shape = when (s.bubbleShape) {
    com.finchirp.app.data.BubbleShape.Round -> RoundedCornerShape(20.dp)
    com.finchirp.app.data.BubbleShape.Soft -> RoundedCornerShape(
        topStart = 18.dp, topEnd = 18.dp, bottomStart = if (mine) 18.dp else 4.dp, bottomEnd = if (mine) 4.dp else 18.dp,
    )
    com.finchirp.app.data.BubbleShape.Square -> RoundedCornerShape(6.dp)
}

/** (container, content) colours of a bubble. */
@Composable
fun bubbleColorsFor(s: com.finchirp.app.data.AppSettings, mine: Boolean): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    if (!mine) return c.surfaceVariant to c.onSurface
    return when (s.bubbleColor) {
        com.finchirp.app.data.BubbleColor.Accent -> c.primary.copy(alpha = 0.30f) to c.onSurface
        com.finchirp.app.data.BubbleColor.Neutral -> c.surfaceContainerHigh to c.onSurface
        com.finchirp.app.data.BubbleColor.Solid -> c.primary to c.onPrimary
    }
}

// ───────────── per-chat wallpapers (phone-only) ─────────────

val WallpaperNames = listOf("None", "Night sky", "Mountains", "Sakura", "Dusk", "Midnight")

@Composable
fun ChatWallpaperLayer(index: Int, modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.background
    if (index <= 0) { Box(modifier.background(base)); return }
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier.background(base)) {
        val w = size.width; val h = size.height
        when (index) {
            1 -> { // night sky
                drawRect(Brush.verticalGradient(listOf(Color(0xFF1B1538), base)), size = size)
                var seed = 11L
                repeat(60) {
                    seed = (seed * 1103515245L + 12345L) and 0x7fffffffL; val x = seed / 2147483647f * w
                    seed = (seed * 1103515245L + 12345L) and 0x7fffffffL; val y = seed / 2147483647f * h
                    drawCircle(Color.White.copy(alpha = 0.35f), 1.6f, Offset(x, y))
                }
            }
            2 -> { // mountains
                drawRect(Brush.verticalGradient(listOf(Color(0xFF181331), base)), size = size)
                val p = Path().apply {
                    moveTo(0f, h); lineTo(0f, h * 0.82f); lineTo(w * 0.25f, h * 0.70f); lineTo(w * 0.45f, h * 0.80f)
                    lineTo(w * 0.70f, h * 0.64f); lineTo(w, h * 0.78f); lineTo(w, h); close()
                }
                drawPath(p, Color(0xFF110E24))
            }
            3 -> { // sakura
                drawRect(Brush.verticalGradient(listOf(Color(0xFF241630), base)), size = size)
                var seed = 5L
                repeat(26) {
                    seed = (seed * 1103515245L + 12345L) and 0x7fffffffL; val x = seed / 2147483647f * w
                    seed = (seed * 1103515245L + 12345L) and 0x7fffffffL; val y = seed / 2147483647f * h
                    drawCircle(Color(0xFFF5B8D6).copy(alpha = 0.22f), 5f, Offset(x, y))
                }
            }
            4 -> drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = 0.28f), base)), size = size) // dusk in the user's accent
            else -> drawRect(Color.Black, size = size) // midnight
        }
    }
}

/** Shown instead of the app while the app lock is active. */
@Composable
fun LockScreen(message: String?, onUnlock: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val icon = remember { runCatching { AppIcons[currentIcon(ctx)].tile }.getOrNull() }
    NightScreen {
        Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) {
                androidx.compose.foundation.Image(
                    painterResource(icon), null,
                    modifier = Modifier.size(84.dp).clip(RoundedCornerShape(24.dp)),
                )
                Spacer(Modifier.height(20.dp))
            }
            Text("FinChirp is locked", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
            Spacer(Modifier.height(6.dp))
            Text(
                message ?: "Your chats are hidden until you unlock",
                style = MaterialTheme.typography.bodyMedium,
                color = if (message != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(32.dp))
            Box(
                Modifier.size(84.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape)
                    .clickable(onClick = onUnlock),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Fingerprint, "Unlock", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp)) }
            Spacer(Modifier.height(12.dp))
            Text("Tap to unlock", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


/** Flat bar attached to the bottom edge, used by the Professional and Minimal interfaces. */
@Composable
private fun DockedBar(
    items: List<NavItem>, selected: Int, showLabels: Boolean,
    onSelect: (Int) -> Unit, onPlus: () -> Unit, modifier: Modifier, inset: Boolean,
) {
    val scheme = MaterialTheme.colorScheme
    val minimal = LocalAppSettings.current.uiStyle == 2
    Column(modifier.fillMaxWidth().background(scheme.surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outline.copy(alpha = 0.4f)))
        Row(
            Modifier.fillMaxWidth().then(if (inset) Modifier.navigationBarsPadding() else Modifier).height(if (showLabels && !minimal) 64.dp else 56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { i, it ->
                if (i == 2) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(scheme.primary).clickable(onClick = onPlus),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Default.Add, "New post", tint = scheme.onPrimary) }
                }
                val sel = i == selected
                Column(
                    Modifier.weight(1f).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { onSelect(i) }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    androidx.compose.material3.BadgedBox(badge = {
                        if (it.badge > 0) androidx.compose.material3.Badge { Text("${it.badge}") }
                        else if (it.dot) androidx.compose.material3.Badge()
                    }) { Icon(it.icon, it.label, tint = if (sel) scheme.primary else scheme.onSurfaceVariant) }
                    if (showLabels && !minimal) Text(
                        it.label, style = MaterialTheme.typography.labelSmall,
                        color = if (sel) scheme.primary else scheme.onSurfaceVariant,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

// ───── popup menus ─────

/** Themed popup menu: rounded, bordered, follows the colour theme. */
@Composable
fun FcMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    androidx.compose.material3.DropdownMenu(
        expanded = expanded, onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(min = 230.dp),
        shape = RoundedCornerShape(20.dp),
        containerColor = scheme.surfaceContainerHigh,
        tonalElevation = 0.dp, shadowElevation = 14.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outline.copy(alpha = 0.55f)),
    ) { Column(Modifier.padding(vertical = 4.dp), content = content) }
}

@Composable
fun FcMenuItem(icon: ImageVector, title: String, subtitle: String? = null, danger: Boolean = false, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (danger) scheme.error else scheme.primary
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = if (danger) scheme.error else scheme.onSurface)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}
