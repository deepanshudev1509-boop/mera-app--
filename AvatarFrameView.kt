package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AvatarFrame
import com.example.data.CustomFrameAsset
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberGoldBright
import com.example.ui.theme.ElectricLavender
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.FrameCrimsonRuby
import com.example.ui.theme.FrameNovaIce
import com.example.ui.theme.FrameRoyalViolet
import com.example.ui.theme.FrameSapphire
import com.example.ui.theme.LoungeBorder
import com.example.ui.theme.LoungeCardSurface
import com.example.ui.theme.ObsidianNight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SpriteSheetSpec(
    @DrawableRes val resId: Int,
    val columns: Int,
    val rows: Int,
    val frameCount: Int,
    val durationMs: Int,
    val ratioWidth: Float,
    val ratioHeight: Float,
    val avatarYOffsetFactor: Float,
    val dpScaleFactor: Float = 1f
)

private object FrameBitmapCache {
    private val cache = mutableMapOf<Int, ImageBitmap>()

    @Synchronized
    fun getOrLoad(context: Context, @DrawableRes resId: Int): ImageBitmap? {
        cache[resId]?.let { return it }
        val opts = BitmapFactory.Options().apply {
            inScaled = false
        }
        val decoded = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
        val imageBitmap = decoded.asImageBitmap()
        cache[resId] = imageBitmap
        return imageBitmap
    }
}

private fun spriteSpecForFrame(frame: AvatarFrame): SpriteSheetSpec? = when (frame) {
    AvatarFrame.HOSTING_FRAME -> SpriteSheetSpec(
        resId = R.drawable.frame_host_sheet,
        columns = 3,
        rows = 3,
        frameCount = 9,
        durationMs = 1260,
        ratioWidth = 1.88f,
        ratioHeight = 1.73f,
        avatarYOffsetFactor = -0.048f,
        dpScaleFactor = 0.94f
    )
    AvatarFrame.FRAME_130209 -> SpriteSheetSpec(
        resId = R.drawable.frame_130209_sheet,
        columns = 3,
        rows = 3,
        frameCount = 9,
        durationMs = 1260,
        ratioWidth = 2.04f,
        ratioHeight = 1.82f,
        avatarYOffsetFactor = -0.048f,
        dpScaleFactor = 0.92f
    )
    AvatarFrame.GORILLA_FRAME -> SpriteSheetSpec(
        resId = R.drawable.frame_gorilla_sheet,
        columns = 6,
        rows = 3,
        frameCount = 18,
        durationMs = 2400,
        ratioWidth = 2.00f,
        ratioHeight = 2.00f,
        avatarYOffsetFactor = -0.008f,
        dpScaleFactor = 0.94f
    )
    AvatarFrame.ROSE_WING_FRAME -> SpriteSheetSpec(
        resId = R.drawable.frame_rose_wing_sheet,
        columns = 5,
        rows = 4,
        frameCount = 20,
        durationMs = 2000,
        ratioWidth = 1.92f,
        ratioHeight = 1.92f,
        avatarYOffsetFactor = -0.015f,
        dpScaleFactor = 0.94f
    )
    else -> null
}

@Composable
fun FramedAvatar(
    displayName: String,
    frame: AvatarFrame,
    modifier: Modifier = Modifier,
    avatarBitmap: ImageBitmap? = null,
    size: Dp = 44.dp,
    showWings: Boolean = true,
    customFrameId: String = "",
    customFrameAssetOverride: CustomFrameAsset? = null,
    animateFrame: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val resolvedCustomFrame = customFrameAssetOverride
        ?: if (customFrameId.isNotBlank()) LocalCustomFramesMap.current[customFrameId]?.takeIf { it.enabled } else null
    val spriteSpec = if (resolvedCustomFrame == null) spriteSpecForFrame(frame) else null
    val isSawanCustom = resolvedCustomFrame == null && frame == AvatarFrame.SAWAN_FRAME
    val hasCustomArtwork = resolvedCustomFrame != null || spriteSpec != null || isSawanCustom

    val ringColors: List<Color> = when (frame) {
        AvatarFrame.NONE -> listOf(LoungeBorder, LoungeBorder)
        AvatarFrame.HOSTING_FRAME -> listOf(FrameRoyalViolet, AmberGoldBright, ElectricLavender, FrameRoyalViolet)
        AvatarFrame.FRAME_130209 -> listOf(AmberGoldBright, FrameRoyalViolet, ElectricLavender, AmberGoldBright)
        AvatarFrame.GORILLA_FRAME -> listOf(FrameCrimsonRuby, AmberGoldBright, FrameCrimsonRuby, AmberGold)
        AvatarFrame.ROSE_WING_FRAME -> listOf(Color(0xFFFF72B6), AmberGoldBright, ElectricLavender, Color(0xFFFF72B6))
        AvatarFrame.SAWAN_FRAME -> listOf(AmberGoldBright, Color(0xFFFF7A18), EmeraldLive, AmberGoldBright)
        AvatarFrame.AGENCY_FRAME -> listOf(FrameRoyalViolet, ElectricLavender, AmberGold, FrameRoyalViolet)
        AvatarFrame.BD_FRAME -> listOf(FrameSapphire, FrameNovaIce, ElectricLavender, FrameSapphire)
        AvatarFrame.BD_LEADER_FRAME -> listOf(AmberGoldBright, AmberGold, FrameRoyalViolet, AmberGoldBright)
        AvatarFrame.ADMIN_FRAME -> listOf(FrameCrimsonRuby, AmberGold, FrameCrimsonRuby, FrameRoyalViolet)
        AvatarFrame.SUPER_ADMIN_FRAME -> listOf(FrameNovaIce, ElectricLavender, AmberGoldBright, FrameNovaIce)
        AvatarFrame.OWNER_FRAME -> listOf(AmberGoldBright, FrameCrimsonRuby, AmberGold, FrameNovaIce, AmberGoldBright)
    }

    val hasAnimatedFrame = frame != AvatarFrame.NONE || resolvedCustomFrame != null
    val hasWings = !hasCustomArtwork && hasAnimatedFrame && showWings && size >= 30.dp

    val infiniteTransition = rememberInfiniteTransition(label = "frameAnimation")
    val animRingRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ringRotation"
    )
    val animWingFlapDeg by infiniteTransition.animateFloat(
        initialValue = -5.5f,
        targetValue = 5.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wingFlap"
    )
    val animGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.68f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )
    val ringRotation = if (animateFrame) animRingRotation else 0f
    val wingFlapDeg = if (animateFrame) animWingFlapDeg else 0f
    val glowAlpha = if (animateFrame) animGlowAlpha else 0.42f

    val clickableMod = if (onClick != null) modifier.clickable(onClick = onClick) else modifier

    if (resolvedCustomFrame != null) {
        val dpDiameter = if (size < 40.dp) size * 0.90f else size * 0.92f
        val aspect = if (resolvedCustomFrame.height > 0 && resolvedCustomFrame.width > 0) {
            (resolvedCustomFrame.width.toFloat() / resolvedCustomFrame.height.toFloat()).coerceIn(0.75f, 1.45f)
        } else {
            1f
        }
        val frameHeight = dpDiameter * 1.92f
        val frameWidth = frameHeight * aspect
        Box(
            modifier = clickableMod.size(width = frameWidth, height = frameHeight),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val haloRadius = dpDiameter.toPx() * 0.78f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AmberGoldBright.copy(alpha = glowAlpha), Color.Transparent),
                        center = center,
                        radius = haloRadius
                    ),
                    radius = haloRadius,
                    center = center
                )
            }
            Box(
                modifier = Modifier
                    .size(dpDiameter)
                    .clip(CircleShape)
                    .background(LoungeCardSurface),
                contentAlignment = Alignment.Center
            ) {
                AvatarInnerContent(
                    displayName = displayName,
                    frame = AvatarFrame.OWNER_FRAME,
                    avatarBitmap = avatarBitmap,
                    size = dpDiameter
                )
            }
            CustomAssetVisual(
                collection = "custom_frames",
                assetId = resolvedCustomFrame.id,
                updatedAtMs = resolvedCustomFrame.updatedAtMs,
                mimeType = resolvedCustomFrame.mimeType,
                inlineBase64 = resolvedCustomFrame.inlineBase64,
                chunkCount = resolvedCustomFrame.chunkCount,
                animate = animateFrame,
                contentDescription = "Custom frame",
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    if (spriteSpec != null) {
        val context = LocalContext.current
        val sheetBitmap = remember(spriteSpec.resId) {
            FrameBitmapCache.getOrLoad(context, spriteSpec.resId)
        }
        val animFrameProgress by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = spriteSpec.frameCount.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = spriteSpec.durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spriteFrameProgress"
        )
        val frameProgress = if (animateFrame) animFrameProgress else 0f
        val dpDiameter = if (size < 40.dp) size * 0.90f else size * spriteSpec.dpScaleFactor
        val frameWidth = dpDiameter * spriteSpec.ratioWidth
        val frameHeight = dpDiameter * spriteSpec.ratioHeight
        val avatarYOffset = frameHeight * spriteSpec.avatarYOffsetFactor

        Box(
            modifier = clickableMod.size(width = frameWidth, height = frameHeight),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, (this.size.height / 2f) + avatarYOffset.toPx())
                val haloRadius = dpDiameter.toPx() * 0.78f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ringColors.first().copy(alpha = glowAlpha), Color.Transparent),
                        center = center,
                        radius = haloRadius
                    ),
                    radius = haloRadius,
                    center = center
                )
            }

            Box(
                modifier = Modifier
                    .offset(y = avatarYOffset)
                    .size(dpDiameter)
                    .clip(CircleShape)
                    .background(LoungeCardSurface),
                contentAlignment = Alignment.Center
            ) {
                AvatarInnerContent(
                    displayName = displayName,
                    frame = frame,
                    avatarBitmap = avatarBitmap,
                    size = dpDiameter
                )
            }

            if (sheetBitmap != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val idx = frameProgress.toInt().coerceIn(0, spriteSpec.frameCount - 1)
                    val col = idx % spriteSpec.columns
                    val row = idx / spriteSpec.columns
                    val cellW = sheetBitmap.width / spriteSpec.columns
                    val cellH = sheetBitmap.height / spriteSpec.rows
                    drawImage(
                        image = sheetBitmap,
                        srcOffset = IntOffset(col * cellW, row * cellH),
                        srcSize = IntSize(cellW, cellH),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(
                            width = this.size.width.roundToInt().coerceAtLeast(1),
                            height = this.size.height.roundToInt().coerceAtLeast(1)
                        )
                    )
                }
            }
        }
        return
    }

    if (isSawanCustom) {
        val animSawanBreath by infiniteTransition.animateFloat(
            initialValue = 0.985f,
            targetValue = 1.032f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sawanBreath"
        )
        val sawanBreath = if (animateFrame) animSawanBreath else 1f
        val dpDiameter = if (size < 40.dp) size * 0.88f else size * 0.92f
        val frameSize = dpDiameter * 2.18f
        val avatarYOffset = frameSize * 0.015f

        Box(
            modifier = clickableMod.size(frameSize),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, (this.size.height / 2f) + avatarYOffset.toPx())
                val haloRadius = dpDiameter.toPx() * 0.86f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AmberGoldBright.copy(alpha = glowAlpha), Color.Transparent),
                        center = center,
                        radius = haloRadius
                    ),
                    radius = haloRadius,
                    center = center
                )
                rotate(degrees = ringRotation, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(colors = ringColors, center = center),
                        radius = (dpDiameter.toPx() / 2f) + 3.dp.toPx(),
                        center = center
                    )
                }
            }

            Box(
                modifier = Modifier
                    .offset(y = avatarYOffset)
                    .size(dpDiameter)
                    .clip(CircleShape)
                    .background(LoungeCardSurface),
                contentAlignment = Alignment.Center
            ) {
                AvatarInnerContent(
                    displayName = displayName,
                    frame = frame,
                    avatarBitmap = avatarBitmap,
                    size = dpDiameter
                )
            }

            Image(
                painter = painterResource(id = R.drawable.frame_sawan),
                contentDescription = frame.label,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = sawanBreath
                        scaleY = sawanBreath
                    }
            )

            // Orbiting golden & saffron sparkles around Sawan Royal frame
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val orbitR = this.size.minDimension * 0.43f
                val starCount = 8
                for (i in 0 until starCount) {
                    val angleRad = ((ringRotation + (i * (360f / starCount))) * (PI / 180.0))
                    val sx = center.x + (orbitR * cos(angleRad)).toFloat()
                    val sy = center.y + (orbitR * sin(angleRad)).toFloat()
                    val sparkleRadius = (1.6f + ((i % 2) * 1.1f)).dp.toPx()
                    val starColor = when (i % 3) {
                        0 -> AmberGoldBright
                        1 -> Color(0xFFFF8C2B)
                        else -> Color.White
                    }
                    drawCircle(
                        color = starColor.copy(alpha = (glowAlpha + 0.25f).coerceAtMost(1f)),
                        radius = sparkleRadius,
                        center = Offset(sx, sy)
                    )
                }
            }
        }
        return
    }

    val wingExtraWidth = if (hasWings) (size * 0.62f) else 0.dp
    val ringSize = size + if (hasAnimatedFrame) 6.dp else 0.dp
    val boxWidth = ringSize + wingExtraWidth
    val boxHeight = ringSize + if (hasWings) 6.dp else 0.dp

    Box(
        modifier = clickableMod.size(width = boxWidth, height = boxHeight),
        contentAlignment = Alignment.Center
    ) {
        if (hasAnimatedFrame) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val avatarRadius = (size.toPx() / 2f)

                if (hasWings) {
                    val primaryWing = ringColors.first()
                    val secondaryWing = ringColors[1]
                    drawAnimatedWings(
                        center = center,
                        avatarRadius = avatarRadius,
                        flapDegrees = wingFlapDeg,
                        primary = primaryWing,
                        secondary = secondaryWing,
                        glowAlpha = glowAlpha
                    )
                }

                // Pulsing aura + rotating sweep halo around frame
                val ringRadius = (ringSize.toPx() / 2f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ringColors.first().copy(alpha = glowAlpha), Color.Transparent),
                        center = center,
                        radius = ringRadius + 10.dp.toPx()
                    ),
                    radius = ringRadius + 8.dp.toPx(),
                    center = center
                )

                rotate(degrees = ringRotation, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(colors = ringColors, center = center),
                        radius = ringRadius,
                        center = center
                    )
                }
            }
        }

        val innerCircleBorder = if (hasAnimatedFrame) Modifier else Modifier.border(1.dp, LoungeBorder, CircleShape)
        Box(
            modifier = Modifier
                .size(size)
                .then(innerCircleBorder)
                .clip(CircleShape)
                .background(LoungeCardSurface),
            contentAlignment = Alignment.Center
        ) {
            AvatarInnerContent(
                displayName = displayName,
                frame = frame,
                avatarBitmap = avatarBitmap,
                size = size
            )
        }

        if (frame.badgeEmoji.isNotEmpty() && size >= 28.dp) {
            val badgeSize = (size * 0.36f).coerceIn(14.dp, 28.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = size * 0.56f, bottom = 0.dp)
                    .size(badgeSize)
                    .clip(CircleShape)
                    .background(ObsidianNight)
                    .border(1.dp, ringColors.first(), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = frame.badgeEmoji,
                    fontSize = (badgeSize.value * 0.55f).sp
                )
            }
        }
    }
}

@Composable
private fun AvatarInnerContent(
    displayName: String,
    frame: AvatarFrame,
    avatarBitmap: ImageBitmap?,
    size: Dp
) {
    if (avatarBitmap != null) {
        Image(
            bitmap = avatarBitmap,
            contentDescription = stringResource(R.string.profile_photo_desc),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
        )
    } else {
        val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "U"
        Text(
            text = initial,
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = (size.value * 0.42f).sp,
                fontWeight = FontWeight.Bold
            ),
            color = if (frame == AvatarFrame.NONE) {
                MaterialTheme.colorScheme.secondary
            } else {
                AmberGoldBright
            }
        )
    }
}

private fun DrawScope.drawAnimatedWings(
    center: Offset,
    avatarRadius: Float,
    flapDegrees: Float,
    primary: Color,
    secondary: Color,
    glowAlpha: Float
) {
    val spanX = avatarRadius * 0.88f
    val spanY = avatarRadius * 0.85f

    // Left wing
    rotate(degrees = flapDegrees, pivot = Offset(center.x - avatarRadius * 0.72f, center.y)) {
        val leftTop = Path().apply {
            moveTo(center.x - avatarRadius * 0.75f, center.y - avatarRadius * 0.1f)
            cubicTo(
                center.x - avatarRadius - spanX * 0.9f,
                center.y - spanY * 1.15f,
                center.x - avatarRadius - spanX * 1.25f,
                center.y - spanY * 0.35f,
                center.x - avatarRadius - spanX * 0.82f,
                center.y + spanY * 0.12f
            )
            cubicTo(
                center.x - avatarRadius - spanX * 0.55f,
                center.y + spanY * 0.05f,
                center.x - avatarRadius * 0.9f,
                center.y + spanY * 0.25f,
                center.x - avatarRadius * 0.72f,
                center.y + spanY * 0.2f
            )
            close()
        }
        drawPath(
            path = leftTop,
            brush = Brush.linearGradient(
                colors = listOf(primary.copy(alpha = 0.92f), secondary.copy(alpha = glowAlpha + 0.25f))
            )
        )
        val leftLower = Path().apply {
            moveTo(center.x - avatarRadius * 0.78f, center.y + avatarRadius * 0.08f)
            cubicTo(
                center.x - avatarRadius - spanX * 0.92f,
                center.y + spanY * 0.05f,
                center.x - avatarRadius - spanX * 0.95f,
                center.y + spanY * 0.65f,
                center.x - avatarRadius - spanX * 0.5f,
                center.y + spanY * 0.68f
            )
            close()
        }
        drawPath(
            path = leftLower,
            color = secondary.copy(alpha = 0.78f)
        )
    }

    // Right wing (mirrored)
    rotate(degrees = -flapDegrees, pivot = Offset(center.x + avatarRadius * 0.72f, center.y)) {
        val rightTop = Path().apply {
            moveTo(center.x + avatarRadius * 0.75f, center.y - avatarRadius * 0.1f)
            cubicTo(
                center.x + avatarRadius + spanX * 0.9f,
                center.y - spanY * 1.15f,
                center.x + avatarRadius + spanX * 1.25f,
                center.y - spanY * 0.35f,
                center.x + avatarRadius + spanX * 0.82f,
                center.y + spanY * 0.12f
            )
            cubicTo(
                center.x + avatarRadius + spanX * 0.55f,
                center.y + spanY * 0.05f,
                center.x + avatarRadius * 0.9f,
                center.y + spanY * 0.25f,
                center.x + avatarRadius * 0.72f,
                center.y + spanY * 0.2f
            )
            close()
        }
        drawPath(
            path = rightTop,
            brush = Brush.linearGradient(
                colors = listOf(primary.copy(alpha = 0.92f), secondary.copy(alpha = glowAlpha + 0.25f))
            )
        )
        val rightLower = Path().apply {
            moveTo(center.x + avatarRadius * 0.78f, center.y + avatarRadius * 0.08f)
            cubicTo(
                center.x + avatarRadius + spanX * 0.92f,
                center.y + spanY * 0.05f,
                center.x + avatarRadius + spanX * 0.95f,
                center.y + spanY * 0.65f,
                center.x + avatarRadius + spanX * 0.5f,
                center.y + spanY * 0.68f
            )
            close()
        }
        drawPath(
            path = rightLower,
            color = secondary.copy(alpha = 0.78f)
        )
    }
}
