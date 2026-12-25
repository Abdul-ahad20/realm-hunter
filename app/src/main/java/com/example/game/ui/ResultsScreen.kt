package com.example.game.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.game.GameUiState
import com.example.game.engine.CharacterPreviewRenderer
import com.example.game.model.AnimState
import com.example.game.model.WinnerSide
import com.example.ui.theme.PlayerPaletteColors
import com.example.ui.theme.RealmAmber
import com.example.ui.theme.RealmBgDark
import com.example.ui.theme.RealmCoral
import com.example.ui.theme.RealmCyan
import com.example.ui.theme.RealmEmerald
import com.example.ui.theme.RealmSurface
import com.example.ui.theme.RealmSurfaceHigh
import com.example.ui.theme.RealmSurfaceStroke
import com.example.ui.theme.RealmTextPrimary
import com.example.ui.theme.RealmTextSecondary

@Composable
fun ResultsScreen(
    state: GameUiState,
    currentUserId: String,
    onRematch: () -> Unit,
    onReturnLobby: () -> Unit,
) {
    BackHandler { onReturnLobby() }
    val room = state.activeRoom ?: return
    val isHost = room.hostId == currentUserId
    val seeker = state.members.firstOrNull { it.userId == room.seekerId }
    val firstCaught = state.members.firstOrNull { it.userId == room.firstCaughtId }
    val nextSeeker = state.members.firstOrNull { it.userId == room.nextSeekerId }
    val caughtList = state.members.filter { it.caughtState && it.userId != room.seekerId }.sortedBy { it.caughtOrder }
    val survivors = state.members.filter { !it.caughtState && it.userId != room.seekerId }
    val elapsedSec = ((room.phaseEndsAtMs - room.roundStartedAtMs) / 1000L).toInt().coerceAtLeast(0)
    val seekerWon = room.parsedWinner == WinnerSide.SEEKER
    val accent = if (seekerWon) RealmCoral else RealmEmerald

    val showcaseColorIdx = (nextSeeker?.colorIndex ?: seeker?.colorIndex ?: 0L).toInt()
    val showcaseAccent = PlayerPaletteColors.getOrElse(showcaseColorIdx) { RealmAmber }
    val previewRenderer = remember { CharacterPreviewRenderer() }
    previewRenderer.colorIndex = showcaseColorIdx
    previewRenderer.previewAnim = AnimState.VICTORY

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        accent.copy(alpha = 0.24f),
                        RealmBgDark,
                        Color(0xFF060A14),
                    )
                )
            )
    ) {
        // Subtle radial spotlight glow behind the champion showcase
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.18f), Color.Transparent),
                        radius = 720f,
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Cinematic Winner Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.12f))
                                )
                            )
                            .border(1.5.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = "Round winner trophy",
                            tint = accent,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Column {
                        Text(
                            if (seekerWon) "SEEKER VICTORY!" else "HIDERS SURVIVE!",
                            style = MaterialTheme.typography.displayMedium.copy(letterSpacing = 1.2.sp),
                            color = accent,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            "Round ${room.roundNumber}  •  ${room.parsedMap.title}  •  Time ${formatTime(elapsedSec)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = RealmTextSecondary,
                        )
                    }
                }

                seeker?.let { s ->
                    val sCol = PlayerPaletteColors.getOrElse(s.colorIndex.toInt()) { RealmCoral }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = RealmSurface.copy(alpha = 0.9f),
                        modifier = Modifier.border(1.dp, sCol.copy(alpha = 0.75f), RoundedCornerShape(14.dp)),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.size(14.dp).clip(CircleShape).background(sCol))
                            Text(
                                "Seeker: ${s.displayName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = RealmTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Center Podium: Live 3D Next Seeker Showcase + Caught & Survived lists
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Live rotating 3D showcase card for the NEXT SEEKER
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xFF0D1426).copy(alpha = 0.92f),
                    modifier = Modifier
                        .weight(1.08f)
                        .fillMaxHeight()
                        .border(
                            width = 1.5.dp,
                            brush = Brush.verticalGradient(
                                listOf(RealmAmber.copy(alpha = 0.85f), showcaseAccent.copy(alpha = 0.5f))
                            ),
                            shape = RoundedCornerShape(22.dp),
                        ),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (!LocalInspectionMode.current) {
                            AndroidView(
                                factory = { ctx ->
                                    GLSurfaceView(ctx).apply {
                                        setEGLContextClientVersion(2)
                                        setRenderer(previewRenderer)
                                        renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                    }
                                },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        // Top badge overlay
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF0A0F1D).copy(alpha = 0.82f))
                                .border(1.dp, RealmAmber.copy(alpha = 0.7f), RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = RealmAmber, modifier = Modifier.size(15.dp))
                            Text(
                                "NEXT SEEKER",
                                style = MaterialTheme.typography.labelSmall,
                                color = RealmAmber,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        // Bottom name gradient strip
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color(0xFF070C17).copy(alpha = 0.94f))
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                nextSeeker?.displayName ?: "Random Hider",
                                style = MaterialTheme.typography.headlineSmall,
                                color = RealmTextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (firstCaught != null) {
                                    "First caught this round"
                                } else {
                                    "No one caught — rotated randomly"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = RealmTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Caught Players Column
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = RealmSurface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .weight(0.96f)
                        .fillMaxHeight()
                        .border(1.dp, RealmCoral.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, tint = RealmCoral, modifier = Modifier.size(16.dp))
                            Text("Caught (${caughtList.size})", style = MaterialTheme.typography.labelLarge, color = RealmCoral)
                        }
                        Spacer(Modifier.height(8.dp))
                        if (caughtList.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No hiders caught", style = MaterialTheme.typography.bodySmall, color = RealmTextSecondary)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(caughtList, key = { it.userId }) { m ->
                                    ResultRow(
                                        m.displayName,
                                        m.colorIndex.toInt(),
                                        if (m.caughtOrder == 1L) "1ST • SEEKER" else "#${m.caughtOrder}",
                                        RealmCoral,
                                    )
                                }
                            }
                        }
                    }
                }

                // Survivors Column
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = RealmSurface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .weight(0.96f)
                        .fillMaxHeight()
                        .border(1.dp, RealmEmerald.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = RealmEmerald, modifier = Modifier.size(16.dp))
                            Text("Survived (${survivors.size})", style = MaterialTheme.typography.labelLarge, color = RealmEmerald)
                        }
                        Spacer(Modifier.height(8.dp))
                        if (survivors.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Everyone was found", style = MaterialTheme.typography.bodySmall, color = RealmTextSecondary)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(survivors, key = { it.userId }) { m ->
                                    ResultRow(m.displayName, m.colorIndex.toInt(), "SAFE", RealmEmerald)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Actions
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onReturnLobby,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("results_lobby_button"),
                ) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = RealmCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Return to Lobby", color = RealmTextPrimary, style = MaterialTheme.typography.labelLarge)
                }
                if (isHost) {
                    Button(
                        onClick = onRematch,
                        colors = ButtonDefaults.buttonColors(containerColor = RealmAmber, contentColor = RealmBgDark),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("results_rematch_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Rematch (Next Round)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(name: String, colorIdx: Int, badge: String, badgeColor: Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = RealmSurfaceHigh,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, RealmSurfaceStroke.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(PlayerPaletteColors.getOrElse(colorIdx) { RealmCyan })
                )
                Text(
                    name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = RealmTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(badge, style = MaterialTheme.typography.labelSmall, color = badgeColor, fontWeight = FontWeight.Bold)
        }
    }
}

