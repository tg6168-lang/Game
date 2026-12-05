package com.example.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Factory
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SolarPower
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ArmBlue
import com.example.ui.theme.ArmBlueLight
import com.example.ui.theme.CoreRed
import com.example.ui.theme.NanoGreen
import com.example.ui.theme.TaBevelDark
import com.example.ui.theme.TaBevelLight
import com.example.ui.theme.TaDrainRed
import com.example.ui.theme.TaEnergyBar
import com.example.ui.theme.TaEnergyGlow
import com.example.ui.theme.TaIncomeGreen
import com.example.ui.theme.TaMetalBar
import com.example.ui.theme.TaMetalGlow
import com.example.ui.theme.TaPanelSurface
import com.example.ui.theme.TaPanelSurfaceElevated
import com.example.ui.theme.TaTextPrimary
import com.example.ui.theme.TaTextSecondary
import kotlin.math.roundToInt

@Composable
fun TacticalHudOverlay(
    hud: HudUiState,
    snapshot: RenderSnapshot,
    cameraX: Float,
    cameraY: Float,
    zoom: Float,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    onMinimapNavigate: (Float, Float) -> Unit,
    onSelectBuildingType: (BuildingType) -> Unit,
    onCancelBuildPlacement: () -> Unit,
    onQueueUnit: (UnitType) -> Unit,
    onCancelLastQueued: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleTool: (InteractionTool) -> Unit,
    onSelectCommander: () -> Unit,
    onSelectAllArmy: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onToggleSpeed: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePause: () -> Unit,
    onRestartMatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val isCompactWidth = maxWidth < 740.dp
        val minimapWidth = if (isCompactWidth) 144.dp else 180.dp
        val minimapHeight = if (isCompactWidth) 96.dp else 120.dp

        // --- TOP STATUS BAR (TA Style: Minimap top-left + METAL / ENERGY streaming bars + Controls) ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Top-Left Interactive Minimap
            MinimapWidget(
                snapshot = snapshot,
                cameraX = cameraX,
                cameraY = cameraY,
                zoom = zoom,
                viewportWidthPx = viewportWidthPx,
                viewportHeightPx = viewportHeightPx,
                onNavigateWorld = onMinimapNavigate,
                modifier = Modifier
                    .size(minimapWidth, minimapHeight)
                    .testTag("minimap_panel")
            )

            Spacer(modifier = Modifier.width(6.dp))

            // Top Resource & Command Strip
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(listOf(TaPanelSurfaceElevated, TaPanelSurface)),
                            RoundedCornerShape(4.dp)
                        )
                        .border(1.5.dp, TaBevelLight, RoundedCornerShape(4.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // METAL BAR
                    ResourceFlowBar(
                        label = "METAL",
                        current = hud.armEconomy.metal,
                        max = hud.armEconomy.metalMax,
                        income = hud.armEconomy.metalIncome,
                        drain = hud.armEconomy.metalDrain,
                        barColor = TaMetalBar,
                        barGlow = TaMetalGlow,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("metal_resource_bar")
                    )

                    // Divider
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(30.dp)
                            .background(TaBevelLight.copy(alpha = 0.5f))
                    )

                    // ENERGY BAR
                    ResourceFlowBar(
                        label = "ENERGY",
                        current = hud.armEconomy.energy,
                        max = hud.armEconomy.energyMax,
                        income = hud.armEconomy.energyIncome,
                        drain = hud.armEconomy.energyDrain,
                        barColor = TaEnergyBar,
                        barGlow = TaEnergyGlow,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("energy_resource_bar")
                    )

                    // Compact Tactical Controls (Top-Right)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!isCompactWidth) {
                            val mins = hud.elapsedSeconds / 60
                            val secs = hud.elapsedSeconds % 60
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Text(
                                    text = "%02d:%02d".format(mins, secs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TaTextPrimary
                                )
                                Text(
                                    text = "ARM ${hud.armUnitCount} : ${hud.coreUnitCount} CORE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TaTextSecondary
                                )
                            }
                        }

                        HudSmallActionButton(
                            icon = Icons.Default.FastForward,
                            label = if (hud.gameSpeed > 1.5f) "2x" else "1x",
                            active = hud.gameSpeed > 1.5f,
                            contentDescription = "Tốc độ game",
                            testTag = "speed_toggle_button",
                            onClick = onToggleSpeed
                        )

                        HudSmallActionButton(
                            icon = if (hud.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            label = null,
                            active = !hud.isMuted,
                            contentDescription = "Bật/Tắt âm thanh",
                            testTag = "mute_toggle_button",
                            onClick = onToggleMute
                        )

                        HudSmallActionButton(
                            icon = if (hud.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                            label = null,
                            active = hud.isPaused,
                            contentDescription = "Tạm dừng",
                            testTag = "pause_toggle_button",
                            onClick = onTogglePause
                        )
                    }
                }

                // Placement hint or status banner
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (hud.pendingBuildType != null) {
                        Row(
                            modifier = Modifier
                                .background(Color(0xE6111A22), RoundedCornerShape(6.dp))
                                .border(1.dp, NanoGreen, RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (hud.pendingBuildType == BuildingType.METAL_EXTRACTOR) {
                                    "Chạm lên điểm mỏ kim loại sáng để đặt ${hud.pendingBuildType.titleVi}"
                                } else {
                                    "Chạm lên bản đồ để xây ${hud.pendingBuildType.titleVi}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = NanoGreen
                            )
                            Surface(
                                color = TaDrainRed.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onCancelBuildPlacement() }
                                    .testTag("cancel_placement_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Hủy xây dựng", tint = TaDrainRed, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("Hủy", style = MaterialTheme.typography.labelSmall, color = TaDrainRed)
                                }
                            }
                        }
                    } else if (hud.statusBanner != null) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xCC0D131A), RoundedCornerShape(4.dp))
                                .border(1.dp, TaBevelLight, RoundedCornerShape(4.dp))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = hud.statusBanner,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TaTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // --- BOTTOM-LEFT: COMMANDER BUILD MENU OR VEHICLE PLANT FACTORY MENU ---
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, bottom = 6.dp)
        ) {
            if (hud.isCommanderSelected) {
                CommanderBuildMenu(
                    pendingBuildType = hud.pendingBuildType,
                    onSelectBuildingType = onSelectBuildingType
                )
            } else if (hud.selectedPlant != null) {
                VehiclePlantMenu(
                    plant = hud.selectedPlant,
                    onQueueUnit = onQueueUnit,
                    onCancelLastQueued = onCancelLastQueued,
                    onToggleRepeat = onToggleRepeat
                )
            } else if (hud.selectedUnitCount > 0) {
                // Selected squad badge
                Row(
                    modifier = Modifier
                        .background(Color(0xE6131A22), RoundedCornerShape(6.dp))
                        .border(1.5.dp, ArmBlueLight, RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.MilitaryTech, contentDescription = null, tint = ArmBlueLight, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Đã chọn ${hud.selectedUnitCount} đơn vị — Chạm đất để đi, chạm địch để bắn",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TaTextPrimary
                    )
                }
            }
        }

        // --- BOTTOM-RIGHT: TOUCH / MOUSE TACTICAL TOOLBAR ---
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 6.dp)
                .background(Color(0xE6141B23), RoundedCornerShape(6.dp))
                .border(1.5.dp, TaBevelLight, RoundedCornerShape(6.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TacticalToolChip(
                icon = Icons.Default.GridOn,
                label = "Chọn",
                selected = hud.activeTool == InteractionTool.SELECT_AND_ORDER,
                testTag = "tool_box_select",
                onClick = { onToggleTool(InteractionTool.SELECT_AND_ORDER) }
            )
            TacticalToolChip(
                icon = Icons.Default.OpenWith,
                label = "Camera",
                selected = hud.activeTool == InteractionTool.PAN_CAMERA,
                testTag = "tool_pan_camera",
                onClick = { onToggleTool(InteractionTool.PAN_CAMERA) }
            )
            TacticalToolChip(
                icon = Icons.Default.GpsFixed,
                label = "Chỉ Huy",
                selected = hud.isCommanderSelected,
                enabled = hud.commanderAlive,
                testTag = "quick_select_commander",
                onClick = onSelectCommander
            )
            TacticalToolChip(
                icon = Icons.Default.SelectAll,
                label = "Quân",
                selected = false,
                testTag = "quick_select_army",
                onClick = onSelectAllArmy
            )
            HudSmallActionButton(
                icon = Icons.Default.Remove,
                label = null,
                active = false,
                contentDescription = "Thu nhỏ",
                testTag = "zoom_out_button",
                onClick = onZoomOut
            )
            HudSmallActionButton(
                icon = Icons.Default.Add,
                label = null,
                active = false,
                contentDescription = "Phóng to",
                testTag = "zoom_in_button",
                onClick = onZoomIn
            )
        }

        // --- PAUSE / VICTORY / DEFEAT OVERLAY ---
        AnimatedVisibility(
            visible = hud.isPaused || hud.outcome != GameOutcome.PLAYING,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA070A0F))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .width(340.dp)
                        .background(TaPanelSurface, RoundedCornerShape(8.dp))
                        .border(2.dp, if (hud.outcome == GameOutcome.VICTORY) NanoGreen else if (hud.outcome == GameOutcome.DEFEAT) CoreRed else TaBevelLight, RoundedCornerShape(8.dp))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val title = when (hud.outcome) {
                        GameOutcome.VICTORY -> "CHIẾN THẮNG TUYỆT ĐỐI!"
                        GameOutcome.DEFEAT -> "CHỈ HUY ĐÃ BỊ PHÁ HỦY"
                        GameOutcome.PLAYING -> "TẠM DỪNG TÁC CHIẾN"
                    }
                    val subtitle = when (hud.outcome) {
                        GameOutcome.VICTORY -> "Commander phe Đỏ (CORE) đã bị tiêu diệt hoàn toàn."
                        GameOutcome.DEFEAT -> "Commander ARM đã gục ngã trên chiến trường."
                        GameOutcome.PLAYING -> "Kéo khung vuông để chọn quân, hoặc chạm Minimap để chuyển góc nhìn."
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = when (hud.outcome) {
                            GameOutcome.VICTORY -> NanoGreen
                            GameOutcome.DEFEAT -> CoreRed
                            GameOutcome.PLAYING -> TaEnergyBar
                        }
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TaTextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (hud.outcome == GameOutcome.PLAYING) {
                            Button(
                                onClick = onTogglePause,
                                colors = ButtonDefaults.buttonColors(containerColor = ArmBlue),
                                modifier = Modifier.testTag("resume_match_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Tiếp tục")
                            }
                        }
                        Button(
                            onClick = onRestartMatch,
                            colors = ButtonDefaults.buttonColors(containerColor = if (hud.outcome == GameOutcome.PLAYING) TaPanelSurfaceElevated else ArmBlue),
                            modifier = Modifier.testTag("restart_match_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Trận mới")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MinimapWidget(
    snapshot: RenderSnapshot,
    cameraX: Float,
    cameraY: Float,
    zoom: Float,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
    onNavigateWorld: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF1A2814))
            .border(2.dp, TaBevelLight, RoundedCornerShape(4.dp))
            .pointerInput(snapshot.worldWidth, snapshot.worldHeight) {
                detectTapGestures { offset ->
                    val wx = (offset.x / size.width) * snapshot.worldWidth
                    val wy = (offset.y / size.height) * snapshot.worldHeight
                    onNavigateWorld(wx, wy)
                }
            }
            .pointerInput(snapshot.worldWidth, snapshot.worldHeight) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val wx = (change.position.x / size.width).coerceIn(0f, 1f) * snapshot.worldWidth
                    val wy = (change.position.y / size.height).coerceIn(0f, 1f) * snapshot.worldHeight
                    onNavigateWorld(wx, wy)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val sx = size.width / snapshot.worldWidth
            val sy = size.height / snapshot.worldHeight

            // Terrain patches
            drawRect(Color(0xFF2B4318))
            for (d in snapshot.deposits) {
                drawCircle(
                    color = Color(0xFF7DD3FC),
                    radius = 2.2f,
                    center = Offset(d.x * sx, d.y * sy)
                )
            }
            for (b in snapshot.buildings) {
                val c = if (b.faction == Faction.ARM) Color(0xFF60A5FA) else Color(0xFFEF4444)
                drawRect(
                    color = c,
                    topLeft = Offset(b.x * sx - 3f, b.y * sy - 3f),
                    size = Size(6f, 6f)
                )
            }
            for (u in snapshot.units) {
                val c = if (u.faction == Faction.ARM) Color(0xFF93C5FD) else Color(0xFFFCA5A5)
                val r = if (u.type == UnitType.COMMANDER) 3.8f else 2.1f
                drawCircle(color = c, radius = r, center = Offset(u.x * sx, u.y * sy))
            }

            // Camera viewport rectangle
            val viewWorldW = (viewportWidthPx / zoom) * sx
            val viewWorldH = (viewportHeightPx / zoom) * sy
            val left = (cameraX * sx) - viewWorldW / 2f
            val top = (cameraY * sy) - viewWorldH / 2f
            drawRect(
                color = Color.White,
                topLeft = Offset(left, top),
                size = Size(viewWorldW, viewWorldH),
                style = Stroke(width = 1.6f)
            )
        }
    }
}

@Composable
private fun ResourceFlowBar(
    label: String,
    current: Float,
    max: Float,
    income: Float,
    drain: Float,
    barColor: Color,
    barGlow: Color,
    modifier: Modifier = Modifier
) {
    val ratio = (current / max.coerceAtLeast(1f)).coerceIn(0f, 1f)
    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = barGlow,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "+${"%.1f".format(income)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TaIncomeGreen
                )
                Text(
                    text = "-${"%.1f".format(drain)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (drain > 0.05f) TaDrainRed else TaTextSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        // TA Bevelled progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(TaBevelDark, RoundedCornerShape(2.dp))
                .border(1.dp, TaBevelLight.copy(alpha = 0.7f), RoundedCornerShape(2.dp))
                .padding(1.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(ratio)
                    .background(
                        Brush.horizontalGradient(listOf(barColor, barGlow)),
                        RoundedCornerShape(1.dp)
                    )
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${current.roundToInt()}",
                style = MaterialTheme.typography.labelSmall,
                color = TaTextPrimary
            )
            Text(
                text = "/${max.roundToInt()}",
                style = MaterialTheme.typography.labelSmall,
                color = TaTextSecondary
            )
        }
    }
}

@Composable
private fun CommanderBuildMenu(
    pendingBuildType: BuildingType?,
    onSelectBuildingType: (BuildingType) -> Unit
) {
    Column(
        modifier = Modifier
            .background(Color(0xEB131A22), RoundedCornerShape(6.dp))
            .border(1.5.dp, TaBevelLight, RoundedCornerShape(6.dp))
            .padding(6.dp)
            .testTag("commander_build_menu"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "CHỈ HUY ARM • XÂY DỰNG",
            style = MaterialTheme.typography.labelSmall,
            color = ArmBlueLight,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BuildSlotButton(
                type = BuildingType.METAL_EXTRACTOR,
                icon = Icons.Default.Hexagon,
                selected = pendingBuildType == BuildingType.METAL_EXTRACTOR,
                testTag = "build_metal_extractor",
                onClick = { onSelectBuildingType(BuildingType.METAL_EXTRACTOR) }
            )
            BuildSlotButton(
                type = BuildingType.SOLAR_COLLECTOR,
                icon = Icons.Default.SolarPower,
                selected = pendingBuildType == BuildingType.SOLAR_COLLECTOR,
                testTag = "build_solar_collector",
                onClick = { onSelectBuildingType(BuildingType.SOLAR_COLLECTOR) }
            )
            BuildSlotButton(
                type = BuildingType.VEHICLE_PLANT,
                icon = Icons.Default.Factory,
                selected = pendingBuildType == BuildingType.VEHICLE_PLANT,
                testTag = "build_vehicle_plant",
                onClick = { onSelectBuildingType(BuildingType.VEHICLE_PLANT) }
            )
            BuildSlotButton(
                type = BuildingType.LASER_TOWER,
                icon = Icons.Default.Security,
                selected = pendingBuildType == BuildingType.LASER_TOWER,
                testTag = "build_laser_tower",
                onClick = { onSelectBuildingType(BuildingType.LASER_TOWER) }
            )
        }
    }
}

@Composable
private fun BuildSlotButton(
    type: BuildingType,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val borderColor = if (selected) NanoGreen else TaBevelLight
    val bgColor = if (selected) Color(0xFF1B3A2C) else TaPanelSurfaceElevated
    Column(
        modifier = Modifier
            .width(84.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(5.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(5.dp))
            .clickable { onClick() }
            .padding(horizontal = 5.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = type.titleVi,
            tint = if (selected) NanoGreen else ArmBlueLight,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = type.titleVi,
            style = MaterialTheme.typography.bodyMedium,
            color = TaTextPrimary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${type.metalCost.toInt()}M ${type.energyCost.toInt()}E",
            style = MaterialTheme.typography.labelSmall,
            color = TaEnergyGlow,
            fontSize = 9.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun VehiclePlantMenu(
    plant: GameBuilding,
    onQueueUnit: (UnitType) -> Unit,
    onCancelLastQueued: () -> Unit,
    onToggleRepeat: () -> Unit
) {
    Column(
        modifier = Modifier
            .background(Color(0xEB131A22), RoundedCornerShape(6.dp))
            .border(1.5.dp, ArmBlueLight, RoundedCornerShape(6.dp))
            .padding(6.dp)
            .testTag("vehicle_plant_menu"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (plant.isComplete) "NHÀ MÁY XE • SẢN XUẤT" else "ĐANG XÂY NHÀ MÁY (${(plant.buildProgress * 100).roundToInt()}%)",
                style = MaterialTheme.typography.labelSmall,
                color = ArmBlueLight
            )
            if (plant.isComplete) {
                Surface(
                    color = if (plant.repeatProduction) NanoGreen.copy(alpha = 0.22f) else TaPanelSurfaceElevated,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .border(1.dp, if (plant.repeatProduction) NanoGreen else TaBevelLight, RoundedCornerShape(4.dp))
                        .clickable { onToggleRepeat() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("factory_repeat_toggle")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Repeat, contentDescription = "Lặp sản xuất", tint = if (plant.repeatProduction) NanoGreen else TaTextSecondary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Lặp", style = MaterialTheme.typography.labelSmall, color = if (plant.repeatProduction) NanoGreen else TaTextSecondary)
                    }
                }
                if (plant.productionQueue.isNotEmpty()) {
                    Surface(
                        color = TaDrainRed.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .border(1.dp, TaDrainRed, RoundedCornerShape(4.dp))
                            .clickable { onCancelLastQueued() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("factory_cancel_queue")
                    ) {
                        Text("Hủy (${plant.productionQueue.size})", style = MaterialTheme.typography.labelSmall, color = TaDrainRed)
                    }
                }
            }
        }

        if (plant.isComplete) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FactoryUnitButton(
                    unitType = UnitType.SCOUT,
                    icon = Icons.Default.Speed,
                    queuedCount = plant.productionQueue.count { it == UnitType.SCOUT },
                    testTag = "produce_scout",
                    onClick = { onQueueUnit(UnitType.SCOUT) }
                )
                FactoryUnitButton(
                    unitType = UnitType.MEDIUM_TANK,
                    icon = Icons.Default.DirectionsCar,
                    queuedCount = plant.productionQueue.count { it == UnitType.MEDIUM_TANK },
                    testTag = "produce_medium_tank",
                    onClick = { onQueueUnit(UnitType.MEDIUM_TANK) }
                )
                FactoryUnitButton(
                    unitType = UnitType.ARTILLERY,
                    icon = Icons.Default.Bolt,
                    queuedCount = plant.productionQueue.count { it == UnitType.ARTILLERY },
                    testTag = "produce_artillery",
                    onClick = { onQueueUnit(UnitType.ARTILLERY) }
                )
            }

            if (plant.productionQueue.isNotEmpty()) {
                val active = plant.productionQueue.first()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Đang chế tạo: ${active.titleVi}",
                        style = MaterialTheme.typography.labelSmall,
                        color = NanoGreen
                    )
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(6.dp)
                            .background(TaBevelDark, RoundedCornerShape(2.dp))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(plant.productionProgress.coerceIn(0f, 1f))
                                .background(NanoGreen, RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FactoryUnitButton(
    unitType: UnitType,
    icon: ImageVector,
    queuedCount: Int,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(92.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(5.dp))
            .background(TaPanelSurfaceElevated)
            .border(1.5.dp, if (queuedCount > 0) NanoGreen else TaBevelLight, RoundedCornerShape(5.dp))
            .clickable { onClick() }
            .padding(horizontal = 5.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = unitType.titleVi, tint = ArmBlueLight, modifier = Modifier.size(18.dp))
            if (queuedCount > 0) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "x$queuedCount",
                    style = MaterialTheme.typography.labelSmall,
                    color = NanoGreen
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = unitType.titleVi,
            style = MaterialTheme.typography.bodyMedium,
            color = TaTextPrimary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${unitType.metalCost.toInt()}M ${unitType.energyCost.toInt()}E",
            style = MaterialTheme.typography.labelSmall,
            color = TaMetalGlow,
            fontSize = 9.sp
        )
    }
}

@Composable
private fun TacticalToolChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    testTag: String,
    onClick: () -> Unit
) {
    val bg = if (selected) ArmBlue.copy(alpha = 0.35f) else TaPanelSurfaceElevated
    val border = if (selected) ArmBlueLight else TaBevelLight
    val tint = if (!enabled) TaTextSecondary.copy(alpha = 0.4f) else if (selected) ArmBlueLight else TaTextPrimary
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(4.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(17.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun HudSmallActionButton(
    icon: ImageVector,
    label: String?,
    active: Boolean,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) ArmBlue.copy(alpha = 0.35f) else TaPanelSurfaceElevated)
            .border(1.dp, if (active) ArmBlueLight else TaBevelLight, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = contentDescription, tint = if (active) ArmBlueLight else TaTextPrimary, modifier = Modifier.size(17.dp))
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) ArmBlueLight else TaTextPrimary)
        }
    }
}
