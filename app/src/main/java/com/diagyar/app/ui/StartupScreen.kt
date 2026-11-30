package com.diagyar.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.diagyar.app.R
import kotlinx.coroutines.delay

/** Decorative artwork only; it is not a diagnostic scan or vehicle identification. */
@Composable
fun StartupScreen(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val latestFinished by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        delay(800)
        progress.animateTo(1f, animationSpec = tween(3600, easing = LinearEasing))
        delay(600)
        latestFinished()
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF0C1D2C))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(vertical = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
            Text("دیاگ‌یار", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Color.White)
            CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1.78f), contentAlignment = Alignment.Center) {
                val imageModifier = Modifier.fillMaxSize()
                Image(painterResource(R.drawable.splash_car_exterior), null, imageModifier, contentScale = ContentScale.FillBounds)
                Image(painterResource(R.drawable.splash_car_xray), null,
                    imageModifier.drawWithContent {
                        // In the artwork the engine is on the left; reveal left to right regardless of RTL.
                        clipRect(right = size.width * progress.value) { this@drawWithContent.drawContent() }
                    }, contentScale = ContentScale.FillBounds)
                if (progress.value > 0f && progress.value < 1f) {
                    Box(Modifier.align(Alignment.CenterStart).offset(x = maxWidth * progress.value - 14.dp)
                        .width(28.dp).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFF39BFFF).copy(alpha = .75f), Color.Transparent))))
                }
            }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(220.dp).height(3.dp).clip(RoundedCornerShape(50)).background(Color(0xFF37516A))) {
                    Box(Modifier.fillMaxWidth(progress.value).fillMaxHeight().background(Color(0xFF40C3FF)))
                }
                Text("عیب‌یابی هوشمند خودرو", Modifier.padding(top = 12.dp), color = Color(0xFFACC5D9), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
