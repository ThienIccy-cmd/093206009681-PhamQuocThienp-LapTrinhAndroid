package com.example.uthtodo.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.uthtodo.components.AppLogoIcon
import com.example.uthtodo.model.AppMetaData
import com.example.uthtodo.model.OnboardingRepository
import com.example.uthtodo.ui.theme.EX1_W4Theme
import com.example.uthtodo.ui.theme.PrimaryBlue

@Composable
fun StartScreen(
    metaData: AppMetaData,
    onNavigateNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    val contentAlpha = remember { Animatable(0f) }
    var navigated by remember { mutableStateOf(false) }

    fun goNext() {
        if (!navigated) {
            navigated = true
            onNavigateNext()
        }
    }

    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, tween(durationMillis = 450))
    }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 1800, easing = FastOutSlowInEasing))
        goNext()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PrimaryBlue)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { goNext() }
    ) {
        // Logo + tên app + slogan ở giữa màn hình
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .alpha(contentAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppLogoIcon(isLarge = true)
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) {
                        append(metaData.appNamePrefix)
                    }
                    append(" ")
                    withStyle(SpanStyle(fontWeight = FontWeight.Medium)) {
                        append(metaData.appNameSuffix)
                    }
                },
                fontSize = 36.sp,
                color = Color.White,
                letterSpacing = (-0.5).sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = metaData.slogan,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                color = Color.White.copy(alpha = 0.92f),
                textAlign = TextAlign.Center
            )
        }

        // Thanh tải + phiên bản ở cuối màn hình
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.28f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.value)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = metaData.version,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                color = Color.White.copy(alpha = 0.8f)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun StartScreenPreview() {
    EX1_W4Theme {
        StartScreen(
            metaData = OnboardingRepository().getMetaData(),
            onNavigateNext = {}
        )
    }
}
