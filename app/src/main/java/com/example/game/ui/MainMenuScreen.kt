package com.example.game.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.R
import com.example.game.GameUiState
import com.example.game.engine.CharacterPreviewRenderer
import com.example.game.model.AnimState
import com.example.game.model.MapId
import com.example.ui.theme.PlayerColorNames
import com.example.ui.theme.PlayerPaletteColors
import com.example.ui.theme.RealmAmber
import com.example.ui.theme.RealmBgDark
import com.example.ui.theme.RealmCyan
import com.example.ui.theme.RealmEmerald
import com.example.ui.theme.RealmSurface
import com.example.ui.theme.RealmSurfaceHigh
import com.example.ui.theme.RealmSurfaceStroke
import com.example.ui.theme.RealmTextPrimary
import com.example.ui.theme.RealmTextSecondary

private enum class MenuModal { NONE, CREATE, JOIN, COLOR, MAPS }

/**
 * High-end landscape Main Menu for private friends-only play:
 * Create Room (auto 6-char ID + required Password) & Join Room (ID + Password ONLY).
 * Zero random matchmaking, zero public lobbies, zero hiding-spot count spoilers.
 */
@Composable
fun MainMenuScreen(
    state: GameUiState,
    onCreateRoom: (MapId, String, Int) -> Unit,
    onJoinRoom: (String, String) -> Unit,
    onSelectColor: (Int) -> Unit,
    onSelectMap: (MapId) -> Unit,
    onOpenSettings: () -> Unit,
    onReconnect: () -> Unit,
) {
    var modal by remember { mutableStateOf(MenuModal.NONE) }
    var previewAnim by remember { mutableStateOf(AnimState.IDLE) }
    val previewRenderer = remember { CharacterPreviewRenderer() }
    previewRenderer.colorIndex = state.settings.preferredColorIndex
    previewRenderer.previewAnim = previewAnim
    val activeSwatch = PlayerPaletteColors.getOrElse(state.settings.preferredColorIndex) { RealmCyan }

    BackHandler(enabled = modal != MenuModal.NONE) { modal = MenuModal.NONE }

    val heroPreviewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_menu_hero_1798139255458)
    } else null

    Box(modifier = Modifier.fillMaxSize().background(RealmBgDark)) {
        AsyncImage(
            model = R.drawable.img_menu_hero_1798139255458,
            contentDescription = "Realm Hunters twilight mansion",
            placeholder = heroPreviewPainter,
            error = heroPreviewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF070C17).copy(alpha = 0.94f),
                            Color(0xFF0B1222).copy(alpha = 0.68f),
                            Color(0xFF070C17).copy(alpha = 0.88f),
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            // Premium top chrome bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.linearGradient(listOf(RealmAmber, Color(0xFFE07D19)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = RealmBgDark, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            "REALM HUNTERS",
                            style = MaterialTheme.typography.headlineLarge.copy(letterSpacing = 1.6.sp),
                            color = RealmTextPrimary,
                        )
                        Text(
                            "PRIVATE HIDE & SEEK  •  FRIENDS ONLY",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                            color = RealmAmber,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.profile?.let { prof ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF10182B).copy(alpha = 0.88f),
                            modifier = Modifier.border(1.dp, activeSwatch.copy(alpha = 0.55f), RoundedCornerShape(50)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(activeSwatch)
                                )
                                Text(prof.displayName, style = MaterialTheme.typography.labelLarge, color = RealmTextPrimary)
                                Text(
                                    "${prof.wins}W  •  ${prof.catches}C",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RealmAmber,
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .background(Color(0xFF10182B).copy(alpha = 0.9f), CircleShape)
                            .border(1.dp, RealmSurfaceStroke, CircleShape)
                            .testTag("menu_settings_button"),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = RealmTextPrimary)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 3-Column High-End Landscape Hub
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // LEFT: Private Room Action Deck (NO Quick Match / NO Random Rooms)
                Column(
                    modifier = Modifier.weight(1.02f),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                ) {
                    if (!state.activeRoomIdForReconnect.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = RealmEmerald.copy(alpha = 0.20f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .border(1.dp, RealmEmerald.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                                .clickable(onClick = onReconnect)
                                .testTag("reconnect_room_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = RealmEmerald, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Rejoin Active Room ${state.activeRoomIdForReconnect}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = RealmEmerald,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    // Primary: Create Private Room
                    PrimaryHeroButton(
                        title = "CREATE ROOM",
                        subtitle = "Host a private room with ID & password",
                        icon = Icons.Rounded.Add,
                        gradient = Brush.horizontalGradient(listOf(RealmAmber, Color(0xFFF29C22))),
                        contentColor = Color(0xFF0A0F1D),
                        modifier = Modifier.testTag("create_room_button"),
                        onClick = { modal = MenuModal.CREATE },
                    )

                    // Primary: Join by Room ID + Password
                    PrimaryHeroButton(
                        title = "JOIN ROOM",
                        subtitle = "Enter Room ID & Password to play",
                        icon = Icons.Rounded.VpnKey,
                        gradient = Brush.horizontalGradient(listOf(Color(0xFF14B8C4), Color(0xFF0E7C9E))),
                        contentColor = Color(0xFF06101C),
                        modifier = Modifier.testTag("join_room_button"),
                        onClick = { modal = MenuModal.JOIN },
                    )

                    Spacer(Modifier.height(2.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MenuSecondaryTile(
                            icon = Icons.Rounded.Palette,
                            label = "Appearance",
                            sub = PlayerColorNames.getOrElse(state.settings.preferredColorIndex) { "Cyan" },
                            accent = activeSwatch,
                            modifier = Modifier.weight(1f).testTag("color_picker_button"),
                            onClick = { modal = MenuModal.COLOR },
                        )
                        MenuSecondaryTile(
                            icon = Icons.Rounded.Map,
                            label = "Realms",
                            sub = state.selectedMap.title.substringBefore(" "),
                            accent = RealmCyan,
                            modifier = Modifier.weight(1f).testTag("map_selection_button"),
                            onClick = { modal = MenuModal.MAPS },
                        )
                    }
                }

                // CENTER: Studio-Lit Live Rotating 3D Character Turntable
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF0D1426).copy(alpha = 0.88f),
                    modifier = Modifier
                        .weight(0.98f)
                        .fillMaxHeight()
                        .border(
                            width = 1.5.dp,
                            brush = Brush.verticalGradient(listOf(activeSwatch.copy(alpha = 0.65f), RealmSurfaceStroke)),
                            shape = RoundedCornerShape(26.dp),
                        ),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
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
                        // Pose toggle pills at top-center
                        Row(
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            PoseChip("Idle", previewAnim == AnimState.IDLE) {
                                previewAnim = AnimState.IDLE
                            }
                            PoseChip("Run", previewAnim == AnimState.RUN) {
                                previewAnim = AnimState.RUN
                            }
                            PoseChip("Win", previewAnim == AnimState.VICTORY) {
                                previewAnim = AnimState.VICTORY
                            }
                        }
                        Surface(
                            color = Color(0xFF070C17).copy(alpha = 0.82f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(12.dp)
                                .border(1.dp, activeSwatch.copy(alpha = 0.45f), RoundedCornerShape(50))
                                .clickable { modal = MenuModal.COLOR },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(Modifier.size(11.dp).clip(CircleShape).background(activeSwatch))
                                Text(
                                    text = "${PlayerColorNames.getOrElse(state.settings.preferredColorIndex) { "Cyan" }}  •  Customize",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = RealmTextPrimary,
                                )
                            }
                        }
                    }
                }

                // RIGHT: Selected Map Showcase Card (Zero hiding-spot counts!)
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = Color(0xFF10182B).copy(alpha = 0.92f),
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .border(1.dp, RealmSurfaceStroke, RoundedCornerShape(26.dp))
                        .clickable { modal = MenuModal.MAPS },
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val mapDrawable = if (state.selectedMap == MapId.VILLAGE) R.drawable.img_map_village_1798139256055 else R.drawable.img_map_mansion_1798139255916
                        val mapPreview = if (LocalInspectionMode.current) painterResource(mapDrawable) else null
                        AsyncImage(
                            model = mapDrawable,
                            contentDescription = state.selectedMap.title,
                            placeholder = mapPreview,
                            error = mapPreview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            Color.Transparent,
                                            Color(0xFF070C17).copy(alpha = 0.30f),
                                            Color(0xFF070C17).copy(alpha = 0.94f),
                                        )
                                    )
                                )
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFF070C17).copy(alpha = 0.72f),
                            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                        ) {
                            Text(
                                text = state.selectedMap.difficultyLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = RealmAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(16.dp),
                        ) {
                            Text("SELECTED REALM", style = MaterialTheme.typography.labelSmall, color = RealmCyan)
                            Spacer(Modifier.height(2.dp))
                            Text(state.selectedMap.title, style = MaterialTheme.typography.headlineMedium, color = RealmTextPrimary)
                            Text(state.selectedMap.subtitle, style = MaterialTheme.typography.bodyMedium, color = RealmTextSecondary, maxLines = 2)
                        }
                    }
                }
            }
        }

        // Modals
        when (modal) {
            MenuModal.CREATE -> CreateRoomModal(
                initialMap = state.selectedMap,
                onDismiss = { modal = MenuModal.NONE },
                onCreate = { mapId, pass, maxP ->
                    modal = MenuModal.NONE
                    onCreateRoom(mapId, pass, maxP)
                },
            )
            MenuModal.JOIN -> JoinRoomModal(
                onDismiss = { modal = MenuModal.NONE },
                onJoin = { code, pass ->
                    modal = MenuModal.NONE
                    onJoinRoom(code, pass)
                },
            )
            MenuModal.COLOR -> ColorPickerModal(
                selectedIndex = state.settings.preferredColorIndex,
                onSelect = { onSelectColor(it) },
                onDismiss = { modal = MenuModal.NONE },
            )
            MenuModal.MAPS -> MapSelectionModal(
                selectedMap = state.selectedMap,
                onSelect = {
                    onSelectMap(it)
                    modal = MenuModal.NONE
                },
                onDismiss = { modal = MenuModal.NONE },
            )
            MenuModal.NONE -> Unit
        }
    }
}

@Composable
private fun PoseChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) RealmAmber else Color(0xFF070C17).copy(alpha = 0.65f),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(32.dp)
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) RealmBgDark else RealmTextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun PrimaryHeroButton(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    gradient: Brush,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(gradient)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(26.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = contentColor, fontWeight = FontWeight.ExtraBold)
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = contentColor.copy(alpha = 0.78f))
            }
        }
    }
}

@Composable
private fun MenuSecondaryTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF10182B).copy(alpha = 0.90f),
        modifier = modifier
            .height(64.dp)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelLarge, color = RealmTextPrimary, maxLines = 1)
                Text(sub, style = MaterialTheme.typography.labelSmall, color = RealmTextSecondary, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CreateRoomModal(
    initialMap: MapId,
    onDismiss: () -> Unit,
    onCreate: (MapId, String, Int) -> Unit,
) {
    var mapId by remember { mutableStateOf(initialMap) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var maxPlayers by remember { mutableIntStateOf(12) }
    val valid = password.trim().length >= 3

    ModalBackdrop(title = "Create Private Room", onDismiss = onDismiss) {
        Text("Choose Map", style = MaterialTheme.typography.labelLarge, color = RealmTextSecondary)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MapId.entries) { m ->
                val sel = m == mapId
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (sel) RealmAmber else RealmSurfaceHigh,
                    modifier = Modifier
                        .height(48.dp)
                        .border(1.dp, if (sel) RealmAmber else RealmSurfaceStroke, RoundedCornerShape(12.dp))
                        .clickable { mapId = m },
                ) {
                    Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        Text(m.title, color = if (sel) RealmBgDark else RealmTextPrimary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it.take(24) },
                label = { Text("Room Password (min 3 chars)") },
                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null, tint = RealmAmber) },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle password visibility",
                            tint = RealmTextSecondary,
                        )
                    }
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RealmAmber,
                    unfocusedBorderColor = RealmSurfaceStroke,
                ),
                modifier = Modifier.weight(1f).testTag("create_room_password_input"),
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = RealmSurfaceHigh,
                modifier = Modifier
                    .height(54.dp)
                    .border(1.dp, RealmCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .clickable { maxPlayers = if (maxPlayers >= 12) 2 else maxPlayers + 2 },
            ) {
                Box(modifier = Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Text("Max: $maxPlayers", color = RealmCyan, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "A unique 6-character Room ID will be created automatically. Share it with your friends along with your password.",
            style = MaterialTheme.typography.labelSmall,
            color = RealmTextSecondary,
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { onCreate(mapId, password, maxPlayers) },
            enabled = valid,
            colors = ButtonDefaults.buttonColors(containerColor = RealmAmber, contentColor = RealmBgDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("confirm_create_room_button"),
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Create Private Room", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun JoinRoomModal(
    onDismiss: () -> Unit,
    onJoin: (String, String) -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    val valid = code.trim().length >= 4 && password.trim().isNotEmpty()

    ModalBackdrop(title = "Join Private Room", onDismiss = onDismiss) {
        Text(
            "Enter the Room ID and Password shared by your host.",
            style = MaterialTheme.typography.bodyMedium,
            color = RealmTextSecondary,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(12) },
                label = { Text("Room ID") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RealmCyan,
                    unfocusedBorderColor = RealmSurfaceStroke,
                ),
                modifier = Modifier.weight(0.95f).testTag("join_room_code_input"),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it.take(24) },
                label = { Text("Password") },
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Toggle password visibility",
                            tint = RealmTextSecondary,
                        )
                    }
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = RealmCyan,
                    unfocusedBorderColor = RealmSurfaceStroke,
                ),
                modifier = Modifier.weight(1.05f).testTag("join_room_password_input"),
            )
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { onJoin(code, password) },
            enabled = valid,
            colors = ButtonDefaults.buttonColors(containerColor = RealmCyan, contentColor = RealmBgDark),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("confirm_join_room_button"),
        ) {
            Icon(Icons.Rounded.VpnKey, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Enter Room", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ColorPickerModal(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBackdrop(title = "Choose Character Color", onDismiss = onDismiss) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.height(152.dp),
        ) {
            itemsIndexed(PlayerPaletteColors) { idx, col ->
                val sel = idx == selectedIndex
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = col,
                    modifier = Modifier
                        .height(64.dp)
                        .border(
                            width = if (sel) 3.dp else 1.dp,
                            color = if (sel) RealmAmber else Color.White.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(14.dp),
                        )
                        .clickable { onSelect(idx) }
                        .testTag("color_swatch_$idx"),
                ) {
                    Box(contentAlignment = Alignment.BottomCenter, modifier = Modifier.padding(bottom = 5.dp)) {
                        Text(
                            text = PlayerColorNames[idx],
                            style = MaterialTheme.typography.labelSmall,
                            color = if (idx == 3 || idx == 8) RealmBgDark else Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MapSelectionModal(
    selectedMap: MapId,
    onSelect: (MapId) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBackdrop(title = "Select Realm", onDismiss = onDismiss) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
            items(MapId.entries) { m ->
                val sel = m == selectedMap
                val imgRes = if (m == MapId.VILLAGE) R.drawable.img_map_village_1798139256055 else R.drawable.img_map_mansion_1798139255916
                val prev = if (LocalInspectionMode.current) painterResource(imgRes) else null
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = RealmSurfaceHigh,
                    modifier = Modifier
                        .width(214.dp)
                        .height(178.dp)
                        .border(if (sel) 2.5.dp else 1.dp, if (sel) RealmAmber else RealmSurfaceStroke, RoundedCornerShape(18.dp))
                        .clickable { onSelect(m) }
                        .testTag("map_card_${m.id}"),
                ) {
                    Column {
                        AsyncImage(
                            model = imgRes,
                            contentDescription = m.title,
                            placeholder = prev,
                            error = prev,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(98.dp),
                        )
                        Column(Modifier.padding(10.dp)) {
                            Text(m.title, style = MaterialTheme.typography.titleMedium, color = RealmTextPrimary, maxLines = 1)
                            Text(m.subtitle, style = MaterialTheme.typography.labelSmall, color = RealmTextSecondary, maxLines = 2)
                            Spacer(Modifier.height(4.dp))
                            Text(m.difficultyLabel, style = MaterialTheme.typography.labelSmall, color = RealmAmber)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ModalBackdrop(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF10182B),
            tonalElevation = 12.dp,
            modifier = Modifier
                .width(610.dp)
                .border(1.dp, RealmSurfaceStroke, RoundedCornerShape(24.dp))
                .clickable(enabled = false) {},
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(title, style = MaterialTheme.typography.headlineMedium, color = RealmTextPrimary)
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("modal_close_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = RealmTextSecondary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                content()
            }
        }
    }
}
