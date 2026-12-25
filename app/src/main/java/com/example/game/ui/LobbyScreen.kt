package com.example.game.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.GameUiState
import com.example.game.model.GameConstants
import com.example.game.model.MapId
import com.example.game.model.RoomMember
import com.example.ui.theme.PlayerColorNames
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

/**
 * Sleek private friends-only lobby with Room ID copy/share, map preview card,
 * voice chat controls, and zero public room toggles or spot counts.
 */
@Composable
fun LobbyScreen(
    state: GameUiState,
    currentUserId: String,
    onToggleReady: () -> Unit,
    onStartMatch: () -> Unit,
    onSelectMap: (MapId) -> Unit,
    onToggleMic: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleMutePlayer: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onLeaveRoom: () -> Unit,
) {
    BackHandler { onLeaveRoom() }
    val room = state.activeRoom ?: return
    val isHost = room.hostId == currentUserId
    val me = state.members.firstOrNull { it.userId == currentUserId }
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1120), Color(0xFF070C17))))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 22.dp, vertical = 14.dp)
        ) {
            // Header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(
                        onClick = onLeaveRoom,
                        modifier = Modifier
                            .background(RealmSurfaceHigh, CircleShape)
                            .border(1.dp, RealmSurfaceStroke, CircleShape)
                            .testTag("lobby_leave_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = "Leave room", tint = RealmCoral)
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("ROOM ${room.roomCode}", style = MaterialTheme.typography.headlineMedium, color = RealmAmber)
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = RealmCoral.copy(alpha = 0.16f),
                                modifier = Modifier.border(1.dp, RealmCoral.copy(alpha = 0.55f), RoundedCornerShape(50)),
                            ) {
                                Row(Modifier.padding(horizontal = 9.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Lock, contentDescription = "Private Room", tint = RealmCoral, modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PRIVATE", style = MaterialTheme.typography.labelSmall, color = RealmCoral)
                                }
                            }
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Room ID", room.roomCode))
                                },
                                modifier = Modifier.size(48.dp).testTag("copy_room_code_button"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Room ID", tint = RealmCyan, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            "${state.members.size}/${room.maxPlayers} players  •  Next Seeker: ${
                                state.members.firstOrNull { it.userId == room.nextSeekerId }?.displayName ?: "Random"
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = RealmTextSecondary,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = RealmSurfaceHigh,
                        modifier = Modifier.border(
                            1.dp,
                            if (state.hud.micEnabled) RealmEmerald.copy(alpha = 0.65f) else RealmSurfaceStroke,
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
                                            state.hud.micEnabled -> RealmEmerald
                                            state.hud.voiceStatus == "Connected" -> RealmCyan
                                            else -> RealmTextSecondary
                                        }
                                    )
                            )
                            Text(
                                state.hud.voiceStatus,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.hud.micEnabled) RealmEmerald else RealmTextSecondary,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Join my private Realm Hunters room!\nRoom ID: ${room.roomCode}\nRealm: ${room.parsedMap.title}\n(Ask me for the password)"
                                )
                            }
                            context.startActivity(Intent.createChooser(send, "Share Room ID"))
                        },
                        modifier = Modifier
                            .background(RealmSurfaceHigh, CircleShape)
                            .border(1.dp, RealmSurfaceStroke, CircleShape)
                            .testTag("invite_friends_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share Room ID", tint = RealmCyan)
                    }
                    IconButton(
                        onClick = onToggleMic,
                        modifier = Modifier
                            .background(if (state.hud.micEnabled) RealmEmerald.copy(alpha = 0.25f) else RealmSurfaceHigh, CircleShape)
                            .border(1.dp, if (state.hud.micEnabled) RealmEmerald else RealmSurfaceStroke, CircleShape)
                            .testTag("lobby_mic_button"),
                    ) {
                        Icon(
                            if (state.hud.micEnabled) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                            contentDescription = "Toggle microphone",
                            tint = if (state.hud.micEnabled) RealmEmerald else RealmTextSecondary,
                        )
                    }
                    IconButton(
                        onClick = onToggleSpeaker,
                        modifier = Modifier
                            .background(RealmSurfaceHigh, CircleShape)
                            .border(1.dp, RealmSurfaceStroke, CircleShape)
                            .testTag("lobby_speaker_button"),
                    ) {
                        Icon(
                            if (state.hud.speakerEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Toggle speaker",
                            tint = if (state.hud.speakerEnabled) RealmAmber else RealmTextSecondary,
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .background(RealmSurfaceHigh, CircleShape)
                            .border(1.dp, RealmSurfaceStroke, CircleShape),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = RealmTextPrimary)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // Player roster grid
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = RealmSurface.copy(alpha = 0.94f),
                    modifier = Modifier.weight(1.32f).fillMaxHeight().border(1.dp, RealmSurfaceStroke, RoundedCornerShape(22.dp)),
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        items(state.members, key = { it.userId }) { member ->
                            LobbyPlayerCard(
                                member = member,
                                isHost = member.userId == room.hostId,
                                isMe = member.userId == currentUserId,
                                isMuted = member.userId in state.mutedUids,
                                onMuteToggle = { onToggleMutePlayer(member.userId) },
                            )
                        }
                    }
                }

                // Right column: Visual realm card + controls
                Column(
                    modifier = Modifier.weight(0.88f).fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = RealmSurface,
                        modifier = Modifier.fillMaxWidth().weight(1f).border(1.dp, RealmSurfaceStroke, RoundedCornerShape(22.dp)),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            val imgRes = if (room.parsedMap == MapId.VILLAGE) R.drawable.img_map_village_1798139256055 else R.drawable.img_map_mansion_1798139255916
                            val prev = if (LocalInspectionMode.current) painterResource(imgRes) else null
                            AsyncImage(
                                model = imgRes,
                                contentDescription = room.parsedMap.title,
                                placeholder = prev,
                                error = prev,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier.fillMaxSize().background(
                                    Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF070C17).copy(alpha = 0.92f)))
                                )
                            )
                            Column(
                                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp),
                            ) {
                                Text(room.parsedMap.difficultyLabel.uppercase(), style = MaterialTheme.typography.labelSmall, color = RealmAmber)
                                Text(room.parsedMap.title, style = MaterialTheme.typography.headlineMedium, color = RealmTextPrimary)
                                Text(room.parsedMap.subtitle, style = MaterialTheme.typography.bodyMedium, color = RealmTextSecondary, maxLines = 1)
                                if (isHost) {
                                    Spacer(Modifier.height(8.dp))
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(MapId.entries) { m ->
                                            val sel = m == room.parsedMap
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (sel) RealmAmber else Color(0xFF0D1426).copy(alpha = 0.85f),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .border(1.dp, if (sel) RealmAmber else RealmSurfaceStroke, RoundedCornerShape(10.dp))
                                                    .clickable { onSelectMap(m) },
                                            ) {
                                                Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                                    Text(
                                                        m.title.substringBefore(" "),
                                                        color = if (sel) RealmBgDark else RealmTextPrimary,
                                                        style = MaterialTheme.typography.labelLarge,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onToggleReady,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("lobby_ready_button"),
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (me?.readyState == true) RealmEmerald else RealmTextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (me?.readyState == true) "Ready!" else "Mark Ready",
                                color = if (me?.readyState == true) RealmEmerald else RealmTextPrimary,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        if (isHost) {
                            Button(
                                onClick = onStartMatch,
                                enabled = state.members.size >= GameConstants.MIN_PLAYERS,
                                colors = ButtonDefaults.buttonColors(containerColor = RealmAmber, contentColor = RealmBgDark),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("lobby_start_match_button"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (state.members.size < GameConstants.MIN_PLAYERS) "Waiting for Friends (2+)" else "START MATCH",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = RealmSurfaceHigh,
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("Waiting for host to start…", color = RealmTextSecondary, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LobbyPlayerCard(
    member: RoomMember,
    isHost: Boolean,
    isMe: Boolean,
    isMuted: Boolean,
    onMuteToggle: () -> Unit,
) {
    val col = PlayerPaletteColors.getOrElse(member.colorIndex.toInt()) { RealmCyan }
    val colName = PlayerColorNames.getOrElse(member.colorIndex.toInt()) { "Cyan" }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = RealmSurfaceHigh,
        modifier = Modifier
            .border(
                width = if (member.speakingState) 2.dp else 1.dp,
                color = if (member.speakingState) RealmEmerald else if (isMe) RealmAmber.copy(alpha = 0.65f) else RealmSurfaceStroke,
                shape = RoundedCornerShape(16.dp),
            )
            .padding(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(28.dp).clip(CircleShape).background(col)
                        .border(2.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                )
                if (isHost) {
                    Icon(Icons.Rounded.Star, contentDescription = "Host", tint = RealmAmber, modifier = Modifier.size(18.dp))
                } else if (!isMe) {
                    IconButton(onClick = onMuteToggle, modifier = Modifier.size(48.dp)) {
                        Icon(
                            if (isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = "Mute player",
                            tint = if (isMuted) RealmCoral else RealmTextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Text(member.displayName, style = MaterialTheme.typography.labelLarge, color = RealmTextPrimary, maxLines = 1)
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(colName, style = MaterialTheme.typography.labelSmall, color = RealmTextSecondary)
                Text(
                    if (member.readyState) "READY" else "WAIT",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (member.readyState) RealmEmerald else RealmAmber,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
