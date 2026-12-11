
package com.ultone.assistant.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.R
import kotlinx.coroutines.launch

@Composable
fun SplashScreen() {

    val scale = remember {
        Animatable(0.65f)
    }

    val alpha = remember {
        Animatable(0f)
    }

    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 900
                )
            )
        }

        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 1000
                )
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080A12)),
        contentAlignment = Alignment.Center
    ) {

        Column(
            modifier = Modifier
                .graphicsLayer {
                    this.alpha = alpha.value
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            Image(
                painter = painterResource(
                    id = R.drawable.app_logo
                ),
                contentDescription = "Ultron x Luna Crown Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(165.dp)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    }
            )

            Spacer(
                modifier = Modifier.height(24.dp)
            )

            Text(
                text = "ULTRON X LUNA",
                color = Color(0xFFD9AE50),
                fontSize = 24.sp,
                letterSpacing = 3.sp,
                style = MaterialTheme.typography.headlineSmall
            )

            Spacer(
                modifier = Modifier.height(10.dp)
            )

            Text(
                text = "YOUR PERSONAL AI ASSISTANT",
                color = Color(0xFFB8BBC5),
                fontSize = 10.sp,
                letterSpacing = 2.sp
            )
        }
    }
}
