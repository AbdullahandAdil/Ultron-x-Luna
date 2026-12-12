
package com.ultone.assistant.screens

import androidx.compose.animation.AnimatedVisibility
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

    // Pehle 1 second sirf splash screen
    // Agle 1.5 seconds loading
    LaunchedEffect(Unit) {
        delay(1000)
        showLoading = true
        delay(1500)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF08090D)),
        contentAlignment = Alignment.Center
    ) {

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            Spacer(
                modifier = Modifier.weight(1f)
            )

            // Crown Logo
            Image(
                painter = painterResource(
                    id = R.drawable.app_logo
                ),
                contentDescription = "Ultron x Luna Crown Logo",
                modifier = Modifier.size(170.dp),
                contentScale = ContentScale.Fit
            )

            Spacer(
                modifier = Modifier.height(25.dp)
            )

            // App Name
            Text(
                text = "ULTRON X LUNA",
                color = Color(0xFFD9AE50),
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center
            )

            Spacer(
                modifier = Modifier.height(10.dp)
            )

            // Tagline
            Text(
                text = "PERSONAL AI ASSISTANT",
                color = Color(0xFFB8B8B8),
                fontSize = 12.sp,
                letterSpacing = 3.sp,
                textAlign = TextAlign.Center
            )

            Spacer(
                modifier = Modifier.weight(1f)
            )

            // Loading same screen par appear hogi
            AnimatedVisibility(
                visible = showLoading,
                enter = fadeIn() +
                    slideInVertically(
                        initialOffsetY = { 25 }
                    )
            ) {

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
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

            Spacer(
                modifier = Modifier.height(45.dp)
            )
        }
    }
}
