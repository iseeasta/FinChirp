package com.finchirp.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

const val SLOGAN = "Simple chats, kept private"

/** Logo pops in with a soft overshoot, the slogan fades up under it. Total on-screen time is set by the caller. */
@Composable
fun SplashScreen() {
    val logoScale = remember { Animatable(0.4f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textShift = remember { Animatable(14f) }

    LaunchedEffect(Unit) {
        launch { logoAlpha.animateTo(1f, tween(350)) }
        launch { logoScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
        kotlinx.coroutines.delay(450)
        launch { textShift.animateTo(0f, tween(450, easing = FastOutSlowInEasing)) }
        textAlpha.animateTo(1f, tween(450))
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            val tile = remember { AppIcons.first { it.index == currentIcon(ctx) }.tile }
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(tile), null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.size(104.dp).scale(logoScale.value).alpha(logoAlpha.value).clip(RoundedCornerShape(30.dp)),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                "FinChirp", fontSize = 30.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.alpha(logoAlpha.value),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                SLOGAN, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp,
                modifier = Modifier.alpha(textAlpha.value).scale(1f).then(Modifier),
            )
            Spacer(Modifier.height(textShift.value.dp))
        }
    }
}
