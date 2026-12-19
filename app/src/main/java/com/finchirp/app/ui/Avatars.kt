package com.finchirp.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finchirp.app.R

/**
 * Built-in profile pictures: 15 boys and 16 girls, bundled in the APK (res/drawable-nodpi, 384 px).
 * A preset is stored on the server as "@g01" / "@b01" in the avatar field, so nothing is uploaded for it.
 * Which set a person browses is picked on their phone and never sent anywhere.
 */
/** Bot accounts store their avatar as this prefix plus an emoji; the app draws it on a flower pattern. */
const val BOT_PREFIX = "✿"

class Preset(val key: String, val female: Boolean, val resId: Int)

val Presets: List<Preset> = listOf(
    Preset("b01", false, R.drawable.pfp_b01),
    Preset("b02", false, R.drawable.pfp_b02),
    Preset("b03", false, R.drawable.pfp_b03),
    Preset("b04", false, R.drawable.pfp_b04),
    Preset("b05", false, R.drawable.pfp_b05),
    Preset("b06", false, R.drawable.pfp_b06),
    Preset("b07", false, R.drawable.pfp_b07),
    Preset("b08", false, R.drawable.pfp_b08),
    Preset("b09", false, R.drawable.pfp_b09),
    Preset("b10", false, R.drawable.pfp_b10),
    Preset("b11", false, R.drawable.pfp_b11),
    Preset("b12", false, R.drawable.pfp_b12),
    Preset("b13", false, R.drawable.pfp_b13),
    Preset("b14", false, R.drawable.pfp_b14),
    Preset("b15", false, R.drawable.pfp_b15),
    Preset("g01", true, R.drawable.pfp_g01),
    Preset("g02", true, R.drawable.pfp_g02),
    Preset("g03", true, R.drawable.pfp_g03),
    Preset("g04", true, R.drawable.pfp_g04),
    Preset("g05", true, R.drawable.pfp_g05),
    Preset("g06", true, R.drawable.pfp_g06),
    Preset("g07", true, R.drawable.pfp_g07),
    Preset("g08", true, R.drawable.pfp_g08),
    Preset("g09", true, R.drawable.pfp_g09),
    Preset("g10", true, R.drawable.pfp_g10),
    Preset("g11", true, R.drawable.pfp_g11),
    Preset("g12", true, R.drawable.pfp_g12),
    Preset("g13", true, R.drawable.pfp_g13),
    Preset("g14", true, R.drawable.pfp_g14),
    Preset("g15", true, R.drawable.pfp_g15),
    Preset("g16", true, R.drawable.pfp_g16)
)

fun presetFor(stored: String?): Preset? {
    if (stored == null || !stored.startsWith("@")) return null
    val key = stored.removePrefix("@")
    return Presets.firstOrNull { it.key == key }
}

@Composable
fun AvatarArt(preset: Preset, size: Dp) {
    Image(
        painter = painterResource(preset.resId),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(avatarClip(size)),
    )
}

/** Preset picture when the stored value is "@key", otherwise an emoji on a colour disc. */
@Composable
fun Avatar(emoji: String?, color: Int, size: Dp = 48.dp, circle: Boolean = false) {
    val preset = presetFor(emoji)
    val custom = parseCustomPhoto(emoji)
    if (custom != null) {
        coil.compose.AsyncImage(
            model = customPhotoUrl(custom.first, "avatar", custom.second),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(if (circle) CircleShape else avatarClip(size)).background(avatarColor(color).copy(alpha = 0.3f)),
        )
    } else if (preset != null) {
        if (circle) Image(painterResource(preset.resId), null, contentScale = ContentScale.Crop, modifier = Modifier.size(size).clip(CircleShape))
        else AvatarArt(preset, size)
    } else if (emoji != null && emoji.startsWith(BOT_PREFIX)) {
        // Bot accounts: emoji on a flower-pattern disc.
        FlowerDisc(avatarColor(color), size, if (circle) CircleShape else avatarClip(size)) {
            Text(emoji.removePrefix(BOT_PREFIX), fontSize = (size.value * 0.5f).sp)
        }
    } else {
        Box(Modifier.size(size).clip(if (circle) CircleShape else avatarClip(size)).background(avatarColor(color)), contentAlignment = Alignment.Center) {
            Text(emoji ?: "?", fontSize = (size.value * 0.5f).sp)
        }
    }
}

/** Circle by default, or a rounded square when the user picked that in Appearance. */
@Composable
fun avatarClip(size: Dp): androidx.compose.ui.graphics.Shape =
    if (LocalAppSettings.current.avatarShape == com.finchirp.app.data.AvatarShape.Circle) CircleShape
    else androidx.compose.foundation.shape.RoundedCornerShape(size * 0.28f)
