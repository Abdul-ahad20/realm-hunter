package com.example.game.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.game.GameUiState
import com.example.game.GameViewModel
import com.example.game.engine.GameRenderer
import com.example.game.maps.MapCatalog
import com.example.game.model.GameConstants
import com.example.game.model.PlayerRole
import com.example.game.model.RoomPhase
import com.example.ui.theme.RealmAmber
import com.example.ui.theme.RealmBgDark
import com.example.ui.theme.RealmCoral
import com.example.ui.theme.RealmCyan
import com.example.ui.theme.RealmEmerald
import com.example.ui.theme.RealmSurface
import com.example.ui.theme.RealmSurfaceStroke
import com.example.ui.theme.RealmTextPrimary
import com.example.ui.theme.RealmTextSecondary
import kotlin.math.hypot

@Composable
fun GameHudScreen(
    viewModel: GameViewModel,
    state: GameUiState,
    onToggleMic: () -> Unit,
    onPttChanged: (Boolean) -> Unit,
    onToggleSpeaker: () -> Unit,
    onOpenSettings: () -> Unit,
    onLeaveRoom: () -> Unit,
) {
    BackHandler { onOpenSettings() }

    val hud = state.hud
    val controlScale = state.settings.controlScale.coerceIn(0.75f, 1.35f)
    val initialMap = remember(state.selectedMap) { MapCatalog.get(state.selectedMap) }
    val renderer = remember { GameRenderer(initialMap, viewModel.frameState) }

    DisposableEffect(viewModel) {
        viewModel.onMapChangedForRenderer = { newMap -> renderer.setMap(newMap) }
        onDispose { viewModel.onMapChangedForRenderer = null }
    }

    val pressedKeys = remember { mutableStateSetOf<Key>() }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            focusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    fun pushKeyboardVector() {
        var kx = 0f
        var ky = 0f
        if (Key.A in pressedKeys || Key.DirectionLeft in pressedKeys) kx -= 1f
        if (Key.D in pressedKeys || Key.DirectionRight in pressedKeys) kx += 1f
        if (Key.W in pressedKeys || Key.DirectionUp in pressedKeys) ky -= 1f
        if (Key.S in pressedKeys || Key.DirectionDown in pressedKeys) ky += 1f
        val mag = hypot(kx, ky)
        if (mag > 1f) { kx /= mag; ky /= mag }
        viewModel.setJoystick(kx, ky)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RealmBgDark)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                val isDown = event.type == KeyEventType.KeyDown
                val isUp = event.type == KeyEventType.KeyUp
                if (!isDown && !isUp) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.W, Key.A, Key.S, Key.D,
                    Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight -> {
                        if (isDown) pressedKeys.add(event.key) else pressedKeys.remove(event.key)
                        pushKeyboardVector()
                        true
                    }
                    Key.ShiftLeft, Key.ShiftRight -> {
                        viewModel.setSprint(isDown)
                        true
                    }
                    Key.Spacebar -> {
                        if (isDown) viewModel.triggerJump()
                        true
                    }
                    Key.C, Key.CtrlLeft, Key.CtrlRight -> {
                        if (isDown) viewModel.setKeyboardCrouch(true)
                        else if (isUp) viewModel.setKeyboardCrouch(false)
                        true
                    }
                    Key.E, Key.F -> {
                        if (isDown) {
                            if (hud.canCatchTargetName != null) viewModel.triggerCatch()
                            else viewModel.triggerInteract()
                        }
                        true
                    }
                    Key.M -> {
                        if (isDown) onToggleMic()
                        true
                    }
                    Key.L -> {
                        if (isDown) onToggleSpeaker()
                        true
                    }
                    Key.Equals, Key.Plus -> {
                        if (isDown) viewModel.addCameraZoom(-0.5f)
                        true
                    }
                    Key.Minus -> {
                        if (isDown) viewModel.addCameraZoom(0.5f)
                        true
                    }
                    else -> false
                }
            }
    ) {
        // FULL-BLEED LIVE 3D WORLD VIEWPORT
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle stealth vignette frame when peeking from inside a hiding place
        if (hud.isHidden && hud.role == PlayerRole.HIDER) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color.Transparent, Color(0xFF04070E).copy(alpha = 0.78f)),
                            radius = 900f,
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF04070E).copy(alpha = 0.72f),
                                Color.Transparent,
                                Color.Transparent,
                                Color.Transparent,
                                Color(0xFF04070E).copy(alpha = 0.72f),
                            )
                        )
                    )
            )
        }

        // Right-half invisible touch/mouse drag camera rotation surface
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.58f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        viewModel.addCameraDrag(dragAmount.x, dragAmount.y)
                    }
                }
        )

        // Seeker locked blindfold screen during exact 30s Hiding Phase!
        if (hud.role == PlayerRole.SEEKER && hud.phase == RoomPhase.HIDING) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(RealmBgDark.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = RealmCoral, modifier = Modifier.size(48.dp))
                    Text("YOU ARE THE SEEKER", style = MaterialTheme.typography.displayMedium, color = RealmCoral)
                    Text("Wait while hiders conceal themselves…", style = MaterialTheme.typography.bodyLarge, color = RealmTextSecondary)
                    Text(
                        formatTime(hud.timerSec),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp),
                        color = RealmAmber,
                    )
                }
            }
        }

        // HUD Overlay inside safe display cutouts
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // TOP-LEFT: Role badge, stamina bar, subtle clue/event text
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val roleColor = when (hud.role) {
                    PlayerRole.SEEKER -> RealmCoral
                    PlayerRole.HIDER -> RealmEmerald
                    PlayerRole.SPECTATOR -> RealmCyan
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = RealmSurface.copy(alpha = 0.86f),
                    modifier = Modifier.border(1.5.dp, roleColor.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = when (hud.role) {
                                PlayerRole.SEEKER -> Icons.Rounded.Search
                                PlayerRole.HIDER -> Icons.Rounded.VisibilityOff
                                PlayerRole.SPECTATOR -> Icons.Rounded.Visibility
                            },
                            contentDescription = null,
                            tint = roleColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(hud.role.name, style = MaterialTheme.typography.labelLarge, color = roleColor)
                    }
                }

                // Stamina bar
                if (hud.role != PlayerRole.SPECTATOR) {
                    LinearProgressIndicator(
                        progress = { (hud.stamina / GameConstants.MAX_STAMINA).coerceIn(0f, 1f) },
                        color = if (hud.isSprinting) RealmAmber else RealmCyan,
                        trackColor = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier
                            .width(126.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    )
                }

                if (hud.isHidden) {
                    Surface(shape = RoundedCornerShape(8.dp), color = RealmEmerald.copy(alpha = 0.25f)) {
                        Text(
                            "Hidden: ${hud.hidingLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RealmEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            // TOP-CENTER: Large crisp Timer + Caught / Remaining Counters
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = RealmSurface.copy(alpha = 0.90f),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .border(
                        1.dp,
                        if (hud.timerSec <= 10) RealmCoral else RealmSurfaceStroke,
                        RoundedCornerShape(16.dp),
                    ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (hud.phase == RoomPhase.HIDING) "HIDE" else "SEEK",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hud.phase == RoomPhase.HIDING) RealmAmber else RealmCoral,
                        )
                        Text(
                            formatTime(hud.timerSec),
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (hud.timerSec <= 10) RealmCoral else RealmTextPrimary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("LEFT: ${hud.remainingHiders}", style = MaterialTheme.typography.labelSmall, color = RealmEmerald)
                        Text("CAUGHT: ${hud.caughtCount}", style = MaterialTheme.typography.labelSmall, color = RealmCoral)
                    }
                }
            }

            // TOP-RIGHT: Live Voice Status + Voice (Mic / Speaker), Settings, Leave
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF0A1120).copy(alpha = 0.80f),
                    modifier = Modifier.border(
                        1.dp,
                        if (hud.micEnabled) RealmEmerald.copy(alpha = 0.65f) else RealmSurfaceStroke,
                        RoundedCornerShape(50),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        hud.micEnabled -> RealmEmerald
                                        hud.voiceStatus == "Connected" -> RealmCyan
                                        else -> RealmTextSecondary
                                    }
                                )
                        )
                        Text(
                            hud.voiceStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hud.micEnabled) RealmEmerald else RealmTextSecondary,
                        )
                    }
                }
                IconButton(
                    onClick = onToggleMic,
                    modifier = Modifier
                        .background(
                            if (hud.micEnabled) RealmEmerald.copy(alpha = 0.28f) else RealmSurface.copy(alpha = 0.85f),
                            CircleShape,
                        )
                        .testTag("hud_mic_button"),
                ) {
                    Icon(
                        if (hud.micEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        contentDescription = "Microphone",
                        tint = if (hud.micEnabled) RealmEmerald else RealmTextSecondary,
                    )
                }
                IconButton(
                    onClick = onToggleSpeaker,
                    modifier = Modifier
                        .background(RealmSurface.copy(alpha = 0.85f), CircleShape)
                        .testTag("hud_speaker_button"),
                ) {
                    Icon(
                        if (hud.speakerEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Speaker",
                        tint = if (hud.speakerEnabled) RealmAmber else RealmTextSecondary,
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .background(RealmSurface.copy(alpha = 0.85f), CircleShape)
                        .testTag("hud_settings_button"),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = RealmTextPrimary)
                }
                IconButton(
                    onClick = onLeaveRoom,
                    modifier = Modifier
                        .background(RealmSurface.copy(alpha = 0.85f), CircleShape)
                        .testTag("hud_leave_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = "Leave match", tint = RealmCoral)
                }
            }

            // BOTTOM-CENTER: Contextual Interaction Prompt or Spectator Controls
            if (hud.role == PlayerRole.SPECTATOR) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = RealmSurface.copy(alpha = 0.90f),
                    modifier = Modifier.align(Alignment.BottomCenter).border(1.dp, RealmCyan.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(onClick = { viewModel.cycleSpectatorTarget(-1) }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous player", tint = RealmCyan)
                        }
                        Text(
                            "Spectating ${hud.spectatingName.ifBlank { "Match" }}  •  Spectator Voice",
                            style = MaterialTheme.typography.labelLarge,
                            color = RealmTextPrimary,
                        )
                        IconButton(onClick = { viewModel.cycleSpectatorTarget(1) }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Next player", tint = RealmCyan)
                        }
                    }
                }
            } else {
                val prompt = hud.canCatchTargetName?.let { "CATCH $it!" } ?: hud.interactPrompt
                if (prompt != null) {
                    val isCatch = hud.canCatchTargetName != null
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = (if (isCatch) RealmCoral else RealmAmber).copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                            .height(48.dp)
                            .clickable { if (isCatch) viewModel.triggerCatch() else viewModel.triggerInteract() }
                            .testTag("hud_prompt_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                if (isCatch) Icons.Rounded.PanTool else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = RealmBgDark,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(prompt, style = MaterialTheme.typography.labelLarge, color = RealmBgDark, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // LEFT BOTTOM: Responsive Virtual Movement Joystick
            if (hud.role != PlayerRole.SPECTATOR) {
                VirtualJoystick(
                    sizeDp = (132f * controlScale).dp,
                    modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
                    onMove = { x, y -> viewModel.setJoystick(x, y) },
                )
            }

            // RIGHT BOTTOM: Mobile Thumb Action Cluster
            if (hud.role != PlayerRole.SPECTATOR) {
                Column(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (state.settings.pushToTalkEnabled) {
                            HoldActionCircle(
                                sizeDp = (54f * controlScale).dp,
                                color = if (hud.pttHeld) RealmEmerald else RealmSurface,
                                contentColor = if (hud.pttHeld) RealmBgDark else RealmEmerald,
                                icon = Icons.Rounded.RecordVoiceOver,
                                label = "PTT",
                                testTag = "hud_ptt_button",
                                onPressChange = { onPttChanged(it) },
                            )
                        }
                        ActionCircleButton(
                            sizeDp = (56f * controlScale).dp,
                            color = if (hud.isCrouching) RealmCyan else RealmSurface.copy(alpha = 0.88f),
                            contentColor = if (hud.isCrouching) RealmBgDark else RealmTextPrimary,
                            icon = Icons.Rounded.Compress,
                            label = "Crouch",
                            testTag = "hud_crouch_button",
                            onClick = { viewModel.toggleCrouch() },
                        )
                        ActionCircleButton(
                            sizeDp = (58f * controlScale).dp,
                            color = if (hud.isHidden) RealmEmerald else RealmAmber,
                            contentColor = RealmBgDark,
                            icon = if (hud.role == PlayerRole.SEEKER) Icons.Rounded.Search else Icons.Rounded.VisibilityOff,
                            label = when {
                                hud.isHidden -> "Exit"
                                hud.role == PlayerRole.SEEKER -> "Check"
                                else -> "Hide"
                            },
                            testTag = "hud_interact_button",
                            onClick = { viewModel.triggerInteract() },
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (hud.role == PlayerRole.SEEKER) {
                            ActionCircleButton(
                                sizeDp = (64f * controlScale).dp,
                                color = if (hud.canCatchTargetName != null) RealmCoral else RealmCoral.copy(alpha = 0.55f),
                                contentColor = RealmBgDark,
                                icon = Icons.Rounded.PanTool,
                                label = "Catch",
                                testTag = "hud_catch_button",
                                onClick = { viewModel.triggerCatch() },
                            )
                        }
                        HoldActionCircle(
                            sizeDp = (58f * controlScale).dp,
                            color = if (hud.isSprinting) RealmAmber else RealmSurface.copy(alpha = 0.88f),
                            contentColor = if (hud.isSprinting) RealmBgDark else RealmAmber,
                            icon = Icons.AutoMirrored.Rounded.DirectionsRun,
                            label = "Sprint",
                            testTag = "hud_sprint_button",
                            onPressChange = { viewModel.setSprint(it) },
                        )
                        ActionCircleButton(
                            sizeDp = (64f * controlScale).dp,
                            color = RealmCyan.copy(alpha = 0.90f),
                            contentColor = RealmBgDark,
                            icon = Icons.Rounded.ArrowUpward,
                            label = "Jump",
                            testTag = "hud_jump_button",
                            onClick = { viewModel.triggerJump() },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    sizeDp: Dp,
    modifier: Modifier = Modifier,
    onMove: (Float, Float) -> Unit,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .size(sizeDp)
            .pointerInput(Unit) {
                val maxR = size.width * 0.34f
                detectDragGestures(
                    onDragStart = { offset ->
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val delta = offset - center
                        val dist = hypot(delta.x, delta.y).coerceAtLeast(1f)
                        val clamped = if (dist > maxR) delta * (maxR / dist) else delta
                        knobOffset = clamped
                        onMove(clamped.x / maxR, clamped.y / maxR)
                    },
                    onDrag = { change, drag ->
                        change.consume()
                        val next = knobOffset + drag
                        val dist = hypot(next.x, next.y).coerceAtLeast(1f)
                        val clamped = if (dist > maxR) next * (maxR / dist) else next
                        knobOffset = clamped
                        onMove(clamped.x / maxR, clamped.y / maxR)
                    },
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                )
            }
            .testTag("virtual_joystick"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val outerR = size.minDimension * 0.47f
            // Translucent glass base
            drawCircle(Color(0xFF0A1120).copy(alpha = 0.52f), radius = outerR, center = c)
            drawCircle(
                Color.White.copy(alpha = 0.22f),
                radius = outerR,
                center = c,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5f),
            )
            // Subtle directional notches (N/S/E/W)
            val tickInner = outerR * 0.72f
            val tickOuter = outerR * 0.88f
            val tickCol = Color.White.copy(alpha = 0.35f)
            drawLine(tickCol, c + Offset(0f, -tickInner), c + Offset(0f, -tickOuter), strokeWidth = 3f)
            drawLine(tickCol, c + Offset(0f, tickInner), c + Offset(0f, tickOuter), strokeWidth = 3f)
            drawLine(tickCol, c + Offset(-tickInner, 0f), c + Offset(-tickOuter, 0f), strokeWidth = 3f)
            drawLine(tickCol, c + Offset(tickInner, 0f), c + Offset(tickOuter, 0f), strokeWidth = 3f)
            // Layered glowing thumbstick knob
            val knobCenter = c + knobOffset
            drawCircle(Color(0xFFFFB84D).copy(alpha = 0.28f), radius = size.minDimension * 0.24f, center = knobCenter)
            drawCircle(Color(0xFFFFC15E).copy(alpha = 0.94f), radius = size.minDimension * 0.175f, center = knobCenter)
            drawCircle(Color.White.copy(alpha = 0.65f), radius = size.minDimension * 0.08f, center = knobCenter)
        }
    }
}

@Composable
private fun ActionCircleButton(
    sizeDp: Dp,
    color: Color,
    contentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = color,
        modifier = Modifier
            .size(sizeDp.coerceAtLeast(48.dp))
            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = contentColor, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HoldActionCircle(
    sizeDp: Dp,
    color: Color,
    contentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    onPressChange: (Boolean) -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = color,
        modifier = Modifier
            .size(sizeDp.coerceAtLeast(48.dp))
            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPressChange(true)
                        tryAwaitRelease()
                        onPressChange(false)
                    }
                )
            }
            .testTag(testTag),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = contentColor, fontWeight = FontWeight.Bold)
        }
    }
}

fun formatTime(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
