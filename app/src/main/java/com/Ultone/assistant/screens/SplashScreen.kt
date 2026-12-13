
package com.ultone.assistant.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultone.assistant.R
import kotlinx.coroutines.delay

@Composable
fun SplashScreen() {

    var showLoading by remember {
        mutableStateOf(false)
    }

    // Pehle 1 second splash
    // Phir loading animation
    LaunchedEffect(Unit) {
        delay(1000)
        showLoading = true
        delay(1500)
    }

    // Logo aur text smoothly upar move honge
    val brandOffset by animateDpAsState(
        targetValue = if (showLoading) (-55).dp else 0.dp,
        animationSpec = tween(
            durationMillis = 700,
            easing = FastOutSlowInEasing
        ),
        label = "BrandMoveUp"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF08090D)),
        contentAlignment = Alignment.Center
    ) {

        // LOGO + TEXT
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(y = brandOffset)
        ) {

            Image(
                painter = painterResource(
                    id = R.drawable.app_logo
                ),
                contentDescription = "Ultron x Luna Crown Logo",
                modifier = Modifier.size(155.dp),
                contentScale = ContentScale.Fit
            )

            Spacer(
                modifier = Modifier.height(20/.dp)
            )

            Text(
                text = "ULTRON X LUNA",
                color = Color(0xFFD9AE50),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center
            )

            Spacer(
                modifier = Modifier.height(10.dp)
            )

            Text(
                text = "PERSONAL AI ASSISTANT",
                color = Color(0xFFB8B8B8),
                fontSize = 15.sp,
                letterSpacing = 3.sp,
                textAlign = TextAlign.Center
            )
        }

        // LOADING
        AnimatedVisibility(
            visible = showLoading,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .height(115.dp),
            enter = fadeIn(
                animationSpec = tween(600)
            ) + slideInVertically(
                animationSpec = tween(600),
                initialOffsetY = { 30 }
            )
        ) {

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {

                CircularProgressIndicator(
                    modifier = Modifier.size(30.dp),
                    color = Color(0xFFD9AE50),
                    strokeWidth = 2.5.dp
                )

                Spacer(
                    modifier = Modifier.height(14.dp)
                )

                Text(
                    text = "INITIALIZING...",
                    color = Color(0xFFB8B8B8),
                    fontSize = 11.sp,
                    letterSpacing = 2.sp
                )
            }
        }
    }
}
