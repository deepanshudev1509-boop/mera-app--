package com.example.ui.modals

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CatGameOutcome
import com.example.data.CatRound
import com.example.data.CatTreat
import com.example.data.PartyCatalog
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralDanger
import com.example.ui.theme.EmeraldLive
import com.example.ui.theme.ObsidianNight
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val WheelDeepNavy = Color(0xFF07113B)
private val WheelRoyalBlue = Color(0xFF132973)
private val WheelCardGoldTop = Color(0xFFFFEC8B)
private val WheelCardGoldBottom = Color(0xFFFF9E1B)
private val WheelHubOrange = Color(0xFFFF7A18)
private val WheelHubGold = Color(0xFFFFB932)
private val WheelTrayBlue = Color(0xFF17358F)

@Composable
fun GreedyCatWheelBoard(
    coins: Long,
    isPlaying: Boolean,
    lastCatOutcome: CatGameOutcome?,
    catHistory: List<CatRound>,
    onPlayGreedyCat: (List<CatTreat>, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedChip by rememberSaveable { mutableLongStateOf(50L) }
    var selectedTreats by remember { mutableStateOf(listOf(CatTreat.APPLE)) }
    var soundEnabled by rememberSaveable { mutableStateOf(true) }
    var showRules by rememberSaveable { mutableStateOf(false) }

    var activeWheelIndex by remember { mutableIntStateOf(0) }
    var isWheelSpinning by remember { mutableStateOf(false) }
    var revealedOutcome by remember { mutableStateOf<CatGameOutcome?>(null) }
    var lastAnimatedOutcomeRef by remember { mutableStateOf<CatGameOutcome?>(null) }

    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 45) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { toneGenerator?.release() }
        }
    }

    LaunchedEffect(lastCatOutcome) {
        if (lastCatOutcome == null) {
            revealedOutcome = null
            lastAnimatedOutcomeRef = null
            isWheelSpinning = false
            return@LaunchedEffect
        }
        if (lastCatOutcome == lastAnimatedOutcomeRef) return@LaunchedEffect
        lastAnimatedOutcomeRef = lastCatOutcome

        isWheelSpinning = true
        val targetIndex = CatTreat.entries.indexOf(lastCatOutcome.winningTreat).coerceAtLeast(0)
        val currentIdx = activeWheelIndex
        val stepsToTarget = ((targetIndex - currentIdx) + 8) % 8
        val totalSteps = 16 + stepsToTarget

        for (step in 1..totalSteps) {
            activeWheelIndex = (currentIdx + step) % 8
            if (soundEnabled) {
                runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 28) }
            }
            val delayMs = when {
                step > totalSteps - 3 -> 175L
                step > totalSteps - 7 -> 115L
                else -> 58L
            }
            delay(delayMs)
        }
        revealedOutcome = lastCatOutcome
        isWheelSpinning = false
        if (soundEnabled) {
            runCatching {
                val tone = if (lastCatOutcome.won) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_NACK
                toneGenerator?.startTone(tone, 150)
            }
        }
    }

    val totalStake = selectedChip * selectedTreats.size
    val canSpin = !isPlaying && !isWheelSpinning && selectedTreats.isNotEmpty() && coins >= totalStake
    val todaysWin = remember(catHistory) { catHistory.sumOf { it.payoutCoins } }
    val spinAction = {
        if (canSpin) {
            revealedOutcome = null
            onPlayGreedyCat(selectedTreats, selectedChip)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(WheelRoyalBlue, WheelDeepNavy, Color(0xFF060E31))
                )
            )
            .border(1.5.dp, AmberGold.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header Bar matching reference screenshot
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = ObsidianNight.copy(alpha = 0.75f),
                modifier = Modifier.border(1.dp, AmberGold.copy(alpha = 0.7f), CircleShape)
            ) {
                Text(
                    text = "\uD83E\uDE99 $coins",
                    style = MaterialTheme.typography.labelLarge,
                    color = AmberGold,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }

            Text(
                text = stringResource(R.string.greedy_cat),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    shape = CircleShape,
                    color = WheelTrayBlue,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                        .clickable { soundEnabled = !soundEnabled }
                        .testTag("greedy_cat_sound_toggle")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = if (soundEnabled) "Mute game sound" else "Enable game sound",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = WheelTrayBlue,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)
                        .clickable { showRules = !showRules }
                        .testTag("greedy_cat_rules_toggle")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = "Greedy Cat rules",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = showRules) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianNight.copy(alpha = 0.78f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AmberGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            ) {
                Text(
                    text = "70% Win / 30% Loss • Choose a wager chip below, select 1–6 foods (or Fruit/Feast pot), then tap SPIN. Wins pay chip × food multiplier (up to x45)!",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(8.dp)
                )
            }
        }

        // 8-Slot Circular Wheel
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val wheelSize = minOf(maxWidth, 304.dp)
            val cardWidth = (wheelSize * 0.22f).coerceIn(56.dp, 68.dp)
            val cardHeight = (wheelSize * 0.23f).coerceIn(58.dp, 70.dp)
            val hubSize = (wheelSize * 0.32f).coerceIn(88.dp, 104.dp)
            val density = LocalDensity.current

            val wheelSizePx = with(density) { wheelSize.toPx() }
            val cardHalfPx = with(density) { (maxOf(cardWidth, cardHeight) / 2f).toPx() }
            val ringRadiusPx = (wheelSizePx / 2f) - cardHalfPx - with(density) { 4.dp.toPx() }
            val pointerRadiusPx = with(density) { (hubSize / 2f + 9.dp).toPx() }

            Box(
                modifier = Modifier
                    .size(wheelSize)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                // Starry background, 8 golden spokes, and pointer arrow
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)

                    // Subtle starry sparkle dots
                    val starAngles = listOf(18, 63, 112, 158, 204, 248, 293, 338)
                    starAngles.forEachIndexed { i, deg ->
                        val rad = Math.toRadians(deg.toDouble())
                        val r = size.minDimension * (0.44f - (i % 2) * 0.08f)
                        drawCircle(
                            color = Color.White.copy(alpha = 0.22f),
                            radius = 2.dp.toPx(),
                            center = Offset(
                                center.x + (cos(rad) * r).toFloat(),
                                center.y + (sin(rad) * r).toFloat()
                            )
                        )
                    }

                    // 8 radial wheel spokes from center hub to outer food cards
                    for (idx in 0 until 8) {
                        val rad = Math.toRadians(-90.0 + idx * 45.0)
                        val end = Offset(
                            center.x + (cos(rad) * ringRadiusPx).toFloat(),
                            center.y + (sin(rad) * ringRadiusPx).toFloat()
                        )
                        val isHighlighted = idx == activeWheelIndex && (isWheelSpinning || revealedOutcome != null)
                        drawLine(
                            color = if (isHighlighted) Color(0xFFFFF59D) else WheelHubOrange.copy(alpha = 0.85f),
                            start = center,
                            end = end,
                            strokeWidth = if (isHighlighted) 5.dp.toPx() else 3.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Pointer arrow outside the center hub pointing to activeWheelIndex
                    val pointerRad = Math.toRadians(-90.0 + activeWheelIndex * 45.0)
                    val tip = Offset(
                        center.x + (cos(pointerRad) * (pointerRadiusPx + 9.dp.toPx())).toFloat(),
                        center.y + (sin(pointerRad) * (pointerRadiusPx + 9.dp.toPx())).toFloat()
                    )
                    val perpRad = pointerRad + Math.PI / 2.0
                    val baseCenter = Offset(
                        center.x + (cos(pointerRad) * (pointerRadiusPx - 2.dp.toPx())).toFloat(),
                        center.y + (sin(pointerRad) * (pointerRadiusPx - 2.dp.toPx())).toFloat()
                    )
                    val halfBase = 6.dp.toPx()
                    val left = Offset(
                        baseCenter.x + (cos(perpRad) * halfBase).toFloat(),
                        baseCenter.y + (sin(perpRad) * halfBase).toFloat()
                    )
                    val right = Offset(
                        baseCenter.x - (cos(perpRad) * halfBase).toFloat(),
                        baseCenter.y - (sin(perpRad) * halfBase).toFloat()
                    )
                    val arrowPath = Path().apply {
                        moveTo(tip.x, tip.y)
                        lineTo(left.x, left.y)
                        lineTo(right.x, right.y)
                        close()
                    }
                    drawPath(path = arrowPath, color = Color(0xFF40E0FF))
                }

                // 8 Food Slots around the circle
                CatTreat.entries.forEachIndexed { index, treat ->
                    val angleRad = Math.toRadians(-90.0 + index * 45.0)
                    val offsetX = (cos(angleRad) * ringRadiusPx).roundToInt()
                    val offsetY = (sin(angleRad) * ringRadiusPx).roundToInt()

                    val isSelected = treat in selectedTreats
                    val isPointerHere = activeWheelIndex == index && (isWheelSpinning || revealedOutcome != null)
                    val isWinner = !isWheelSpinning && revealedOutcome?.winningTreat == treat

                    val borderColor = when {
                        isWinner -> EmeraldLive
                        isPointerHere -> Color.White
                        isSelected -> Color(0xFF3DF5FF)
                        else -> Color(0xFFFFD54F)
                    }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(offsetX, offsetY) }
                            .size(width = cardWidth, height = cardHeight)
                            .scale(if (isPointerHere || isWinner) 1.09f else 1f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = if (isSelected) {
                                        listOf(Color(0xFFFFF59D), Color(0xFFFFB300))
                                    } else {
                                        listOf(WheelCardGoldTop, WheelCardGoldBottom)
                                    }
                                )
                            )
                            .border(
                                width = if (isSelected || isPointerHere || isWinner) 2.5.dp else 1.5.dp,
                                color = borderColor,
                                shape = RoundedCornerShape(13.dp)
                            )
                            .clickable(enabled = !isPlaying && !isWheelSpinning) {
                                selectedTreats = if (treat in selectedTreats) {
                                    if (selectedTreats.size > 1) selectedTreats - treat else selectedTreats
                                } else {
                                    if (selectedTreats.size < 6) selectedTreats + treat else selectedTreats
                                }
                            }
                            .testTag("cat_treat_${treat.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(2.dp)
                        ) {
                            Text(text = treat.emoji, fontSize = 23.sp)
                            Text(
                                text = "x${treat.multiplier}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF3E1800),
                                lineHeight = 12.sp
                            )
                        }

                        if (isSelected) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF0B256B),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .border(1.dp, Color(0xFF3DF5FF), CircleShape)
                            ) {
                                Text(
                                    text = formatCompactChip(selectedChip),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF7CF7FF),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }

                // Center Greedy Cat Hub with marquee dots and SPIN trigger
                Box(
                    modifier = Modifier
                        .size(hubSize)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFFFD54F), WheelHubGold, WheelHubOrange)
                            )
                        )
                        .border(2.5.dp, Color(0xFFFFF59D), CircleShape)
                        .clickable(enabled = canSpin, onClick = spinAction)
                        .testTag("greedy_cat_hub_spin"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f - 4.dp.toPx()
                        for (dot in 0 until 12) {
                            val rad = Math.toRadians(dot * 30.0)
                            drawCircle(
                                color = Color.White.copy(alpha = 0.85f),
                                radius = 2.dp.toPx(),
                                center = Offset(
                                    c.x + (cos(rad) * r).toFloat(),
                                    c.y + (sin(rad) * r).toFloat()
                                )
                            )
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_greedy_cat),
                            contentDescription = stringResource(R.string.greedy_cat),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(hubSize * 0.50f)
                                .clip(CircleShape)
                                .border(1.5.dp, Color.White, CircleShape)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (isWheelSpinning || isPlaying) ObsidianNight.copy(alpha = 0.85f) else Color(0xFFB71C1C)
                        ) {
                            Text(
                                text = if (isWheelSpinning || isPlaying) "SPIN..." else "SPIN",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        // Fruit & Pizza Quick-Bet Pots (matching left & right bowls below wheel)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val allFruitsSelected = CatTreat.fruitTreats().all { it in selectedTreats }
            val allFeastSelected = CatTreat.feastTreats().all { it in selectedTreats }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (allFruitsSelected) EmeraldLive.copy(alpha = 0.35f) else WheelTrayBlue,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        1.dp,
                        if (allFruitsSelected) EmeraldLive else Color.White.copy(alpha = 0.45f),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable(enabled = !isPlaying && !isWheelSpinning) {
                        selectedTreats = CatTreat.fruitTreats()
                    }
                    .testTag("greedy_cat_pot_fruit")
            ) {
                Text(
                    text = "\uD83E\uDD57 Fruit (x5)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (allFeastSelected) AmberGold.copy(alpha = 0.28f) else WheelTrayBlue,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        1.dp,
                        if (allFeastSelected) AmberGold else Color.White.copy(alpha = 0.45f),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable(enabled = !isPlaying && !isWheelSpinning) {
                        selectedTreats = CatTreat.feastTreats()
                    }
                    .testTag("greedy_cat_pot_feast")
            ) {
                Text(
                    text = "\uD83C\uDF55 Feast (x10-45)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // TODAY'S WIN Pill
        Surface(
            shape = CircleShape,
            color = Color(0xFF0A174D),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmberGold.copy(alpha = 0.55f), CircleShape)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TODAY'S WIN  ",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "\uD83E\uDE99 $todaysWin",
                    style = MaterialTheme.typography.titleSmall,
                    color = AmberGold,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        // Poker Chip Wager Selector
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = WheelTrayBlue.copy(alpha = 0.85f),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFF4C79FF), RoundedCornerShape(14.dp))
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Choose the amount wager -> Choose food (${selectedTreats.size}/6)",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PartyCatalog.catStakes.forEachIndexed { index, chip ->
                        val active = selectedChip == chip
                        val chipColor = when (index) {
                            0 -> Color(0xFF00ACC1)
                            1 -> Color(0xFF2E7D32)
                            2 -> Color(0xFF1E88E5)
                            3 -> Color(0xFFFB8C00)
                            4 -> Color(0xFFE53935)
                            else -> Color(0xFF8E24AA)
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(chipColor)
                                .border(
                                    width = if (active) 3.dp else 1.5.dp,
                                    color = if (active) Color(0xFFFFF176) else Color.White.copy(alpha = 0.85f),
                                    shape = CircleShape
                                )
                                .clickable(enabled = !isPlaying && !isWheelSpinning) {
                                    selectedChip = chip
                                }
                                .testTag("game_stake_$chip")
                        ) {
                            Text(
                                text = formatCompactChip(chip),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Main Spin Action Button
        Button(
            onClick = spinAction,
            enabled = canSpin,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = AmberGold,
                contentColor = ObsidianNight
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .minimumInteractiveComponentSize()
                .testTag("play_room_game_button")
        ) {
            if (isPlaying || isWheelSpinning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = ObsidianNight,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Spinning Wheel...",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            } else {
                val cta = if (coins < totalStake) {
                    "Need $totalStake coins (Have $coins)"
                } else {
                    "SPIN WHEEL • Bet ${totalStake}c (${selectedTreats.size} food)"
                }
                Text(
                    text = cta,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Outcome Result Card (revealed right after spin finishes)
        revealedOutcome?.let { outcome ->
            val containerCol = if (outcome.won) Color(0xFF0C3B2E) else Color(0xFF44131D)
            val borderCol = if (outcome.won) EmeraldLive else CoralDanger
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = containerCol,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, borderCol, RoundedCornerShape(12.dp))
                    .testTag("greedy_cat_outcome_banner")
            ) {
                val msg = if (outcome.won) {
                    val net = outcome.payoutCoins - outcome.stakeCoins
                    "\uD83C\uDF89 Landed on ${outcome.winningTreat.emoji} ${outcome.winningTreat.label} x${outcome.winningTreat.multiplier}! Won +${outcome.payoutCoins}c (Net ${if (net >= 0) "+$net" else "$net"}c)"
                } else {
                    "\uD83D\uDE3F Landed on ${outcome.winningTreat.emoji} ${outcome.winningTreat.label} • Missed (-${outcome.stakeCoins}c)"
                }
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Bottom Result History Strip matching screenshot
        if (catHistory.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = WheelTrayBlue.copy(alpha = 0.85f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFF4C79FF), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Result",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        catHistory.take(10).forEachIndexed { idx, round ->
                            val treat = CatTreat.fromId(round.winningTreat)
                            Box(contentAlignment = Alignment.TopCenter) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (round.won) Color(0xFF1D4ED8) else Color(0xFF0E2161),
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(38.dp)
                                        .border(
                                            1.dp,
                                            if (round.won) EmeraldLive else Color(0xFF5B86FF),
                                            RoundedCornerShape(10.dp)
                                        )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = treat.emoji, fontSize = 20.sp)
                                    }
                                }
                                if (idx == 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(0xFFFFD600)
                                    ) {
                                        Text(
                                            text = "New",
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ObsidianNight,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatCompactChip(value: Long): String =
    if (value >= 1000L) "${value / 1000L}K" else value.toString()
