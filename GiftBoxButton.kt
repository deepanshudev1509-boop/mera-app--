package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldBright
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.ElectricLavender
import com.example.ui.theme.FrameRoyalViolet
import com.example.ui.theme.ObsidianNight

@Composable
fun GiftBoxButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    elevated: Boolean = false
) {
    val pulseTransition = rememberInfiniteTransition(label = "giftBoxPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "giftBoxScale"
    )

    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = Color.Transparent,
        shadowElevation = if (elevated) 10.dp else 4.dp,
        modifier = modifier
            .size(size)
            .minimumInteractiveComponentSize()
            .scale(pulseScale)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(AmberGoldBright, AmberGold)
                ),
                shape = shape
            )
            .border(1.5.dp, AmberGoldBright, shape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.CardGiftcard,
                contentDescription = stringResource(R.string.gift_box_desc),
                tint = ObsidianNight,
                modifier = Modifier.size(size * 0.52f)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(CoralDanger)
                    .border(1.5.dp, AmberGoldBright, CircleShape)
            )
        }
    }
}

@Composable
fun GameBoxButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    val pulseTransition = rememberInfiniteTransition(label = "gameBoxPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1350),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gameBoxScale"
    )

    val shape = RoundedCornerShape(16.dp)
    Surface(
        shape = shape,
        color = Color.Transparent,
        shadowElevation = 6.dp,
        modifier = modifier
            .size(size)
            .minimumInteractiveComponentSize()
            .scale(pulseScale)
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(ElectricLavender, FrameRoyalViolet)
                ),
                shape = shape
            )
            .border(1.5.dp, ElectricLavender, shape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.SportsEsports,
                contentDescription = stringResource(R.string.room_games_desc),
                tint = ObsidianNight,
                modifier = Modifier.size(size * 0.54f)
            )
        }
    }
}
