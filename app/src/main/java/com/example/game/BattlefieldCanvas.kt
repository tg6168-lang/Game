package com.example.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

@Composable
fun BattlefieldCanvas(
    snapshot: RenderSnapshot,
    cameraX: Float,
    cameraY: Float,
    zoom: Float,
    activeTool: InteractionTool,
    pendingBuildType: BuildingType?,
    onViewportSizeChanged: (Float, Float) -> Unit,
    onTap: (Float, Float) -> Unit,
    onBoxSelect: (Float, Float, Float, Float) -> Unit,
    onPanDelta: (Float, Float) -> Unit,
    onZoomFactor: (Float) -> Unit,
    resolvePlacementPreview: (Float, Float, BuildingType) -> Triple<Float, Float, Boolean>,
    modifier: Modifier = Modifier
) {
    var boxStart by remember { mutableStateOf<Offset?>(null) }
    var boxCurrent by remember { mutableStateOf<Offset?>(null) }
    var hoverScreenPos by remember { mutableStateOf<Offset?>(null) }
    var viewportSize by remember { mutableStateOf(Size(1280f, 720f)) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { intSize ->
                viewportSize = Size(intSize.width.toFloat(), intSize.height.toFloat())
                onViewportSizeChanged(viewportSize.width, viewportSize.height)
            }
            .pointerInput(activeTool, pendingBuildType) {
                awaitPointerEventScope {
                    var dragStart: Offset? = null
                    var lastSinglePos: Offset? = null
                    var isDraggingBox = false
                    var isPanning = false
                    var prevPinchDist: Float? = null
                    var prevCentroid: Offset? = null

                    while (true) {
                        val event = awaitPointerEvent()
                        val changes = event.changes
                        val pressed = changes.filter { it.pressed }

                        if (event.type == PointerEventType.Move && pressed.isEmpty()) {
                            hoverScreenPos = changes.firstOrNull()?.position
                        }

                        if (event.type == PointerEventType.Scroll) {
                            val scrollDelta = changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (scrollDelta != 0f) {
                                onZoomFactor(if (scrollDelta < 0f) 1.1f else 0.91f)
                            }
                        }

                        if (pressed.size >= 2) {
                            // Two-finger pan & pinch zoom
                            boxStart = null
                            boxCurrent = null
                            isDraggingBox = false
                            isPanning = true
                            val p0 = pressed[0].position
                            val p1 = pressed[1].position
                            val centroid = Offset((p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f)
                            val dist = hypot(p0.x - p1.x, p0.y - p1.y)

                            prevCentroid?.let { pc ->
                                onPanDelta(centroid.x - pc.x, centroid.y - pc.y)
                            }
                            prevPinchDist?.let { pd ->
                                if (pd > 10f && dist > 10f) {
                                    onZoomFactor(dist / pd)
                                }
                            }
                            prevCentroid = centroid
                            prevPinchDist = dist
                            pressed.forEach { it.consume() }
                            continue
                        } else {
                            prevCentroid = null
                            prevPinchDist = null
                        }

                        if (pressed.size == 1) {
                            val ch = pressed[0]
                            hoverScreenPos = ch.position
                            val mousePanButtons = event.buttons.isSecondaryPressed || event.buttons.isTertiaryPressed

                            if (dragStart == null) {
                                dragStart = ch.position
                                lastSinglePos = ch.position
                                isDraggingBox = false
                                isPanning = mousePanButtons || (activeTool == InteractionTool.PAN_CAMERA && pendingBuildType == null)
                            } else {
                                val distFromStart = hypot(ch.position.x - dragStart!!.x, ch.position.y - dragStart!!.y)
                                if (isPanning) {
                                    lastSinglePos?.let { prev ->
                                        onPanDelta(ch.position.x - prev.x, ch.position.y - prev.y)
                                    }
                                    lastSinglePos = ch.position
                                } else if (distFromStart > 14f && pendingBuildType == null) {
                                    isDraggingBox = true
                                    boxStart = dragStart
                                    boxCurrent = ch.position
                                }
                            }
                            ch.consume()
                        } else if (dragStart != null) {
                            // Released
                            val endPos = changes.firstOrNull()?.position ?: lastSinglePos ?: dragStart!!
                            if (isDraggingBox && boxStart != null && boxCurrent != null) {
                                onBoxSelect(boxStart!!.x, boxStart!!.y, boxCurrent!!.x, boxCurrent!!.y)
                            } else if (!isPanning || hypot(endPos.x - dragStart!!.x, endPos.y - dragStart!!.y) <= 14f) {
                                onTap(endPos.x, endPos.y)
                            }
                            dragStart = null
                            lastSinglePos = null
                            isDraggingBox = false
                            isPanning = false
                            boxStart = null
                            boxCurrent = null
                        }
                    }
                }
            }
    ) {
        val halfW = size.width / 2f
        val halfH = size.height / 2f

        // Background void outside map
        drawRect(Color(0xFF0A0F14))

        withTransform({
            translate(left = halfW - cameraX * zoom, top = halfH - cameraY * zoom)
            scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
        }) {
            drawTerrain(snapshot)
            drawMetalDeposits(snapshot)
            drawWreckages(snapshot)
            drawBuildings(snapshot)
            drawCommandMarkers(snapshot)
            drawUnits(snapshot)
            drawNanoBeams(snapshot)
            drawProjectiles(snapshot)
            drawParticles(snapshot)
            drawTrees(snapshot)

            // Placement ghost preview
            if (pendingBuildType != null) {
                val screenPos = hoverScreenPos ?: Offset(halfW, halfH)
                val wx = cameraX + (screenPos.x - halfW) / zoom
                val wy = cameraY + (screenPos.y - halfH) / zoom
                val (px, py, valid) = resolvePlacementPreview(wx, wy, pendingBuildType)
                drawPlacementGhost(pendingBuildType, px, py, valid)
            }
        }

        // Screen-space box selection rectangle
        val bs = boxStart
        val bc = boxCurrent
        if (bs != null && bc != null) {
            val left = min(bs.x, bc.x)
            val top = min(bs.y, bc.y)
            val width = max(1f, kotlin.math.abs(bc.x - bs.x))
            val height = max(1f, kotlin.math.abs(bc.y - bs.y))
            drawRect(
                color = Color(0x284ADE80),
                topLeft = Offset(left, top),
                size = Size(width, height)
            )
            drawRect(
                color = Color(0xFF4ADE80),
                topLeft = Offset(left, top),
                size = Size(width, height),
                style = Stroke(width = 2.2f)
            )
        }
    }
}

private fun DrawScope.drawTerrain(snapshot: RenderSnapshot) {
    // Rich TA mossy grassland base gradient
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(Color(0xFF39591D), Color(0xFF476926), Color(0xFF334E19)),
            start = Offset.Zero,
            end = Offset(snapshot.worldWidth, snapshot.worldHeight)
        ),
        topLeft = Offset.Zero,
        size = Size(snapshot.worldWidth, snapshot.worldHeight)
    )

    // Subtle tactical grid lines
    val step = 120f
    var x = 0f
    while (x <= snapshot.worldWidth) {
        drawLine(
            color = Color(0x16000000),
            start = Offset(x, 0f),
            end = Offset(x, snapshot.worldHeight),
            strokeWidth = 1f
        )
        x += step
    }
    var y = 0f
    while (y <= snapshot.worldHeight) {
        drawLine(
            color = Color(0x16000000),
            start = Offset(0f, y),
            end = Offset(snapshot.worldWidth, y),
            strokeWidth = 1f
        )
        y += step
    }

    // Natural soil patches & battle craters
    for (p in snapshot.terrainPatches) {
        rotate(degrees = p.angle, pivot = Offset(p.x, p.y)) {
            if (p.isCrater) {
                drawOval(
                    color = Color(0x44252E19),
                    topLeft = Offset(p.x - p.rx * 0.5f, p.y - p.ry * 0.5f),
                    size = Size(p.rx, p.ry)
                )
                drawOval(
                    color = Color(0x331B2012),
                    topLeft = Offset(p.x - p.rx * 0.34f, p.y - p.ry * 0.34f),
                    size = Size(p.rx * 0.68f, p.ry * 0.68f)
                )
            } else {
                drawOval(
                    color = Color(0x2A668334),
                    topLeft = Offset(p.x - p.rx * 0.5f, p.y - p.ry * 0.5f),
                    size = Size(p.rx, p.ry)
                )
            }
        }
    }

    // Map border frame
    drawRect(
        color = Color(0xFF5D768F),
        topLeft = Offset.Zero,
        size = Size(snapshot.worldWidth, snapshot.worldHeight),
        style = Stroke(width = 4f)
    )
}

private fun DrawScope.drawMetalDeposits(snapshot: RenderSnapshot) {
    val pulse = 0.75f + 0.25f * sin(snapshot.tick * 0.08f)
    for (d in snapshot.deposits) {
        val c = Offset(d.x, d.y)
        // Outer metallic ring
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF9ED8FF).copy(alpha = 0.55f * pulse),
                    Color(0xFF475D70).copy(alpha = 0.75f),
                    Color(0x001D2630)
                ),
                center = c,
                radius = 30f
            ),
            radius = 30f,
            center = c
        )
        // Ore veins star
        for (i in 0 until 6) {
            val a = (i * 60f) * (PI.toFloat() / 180f)
            drawLine(
                color = Color(0xFFD6EEFF).copy(alpha = 0.85f * pulse),
                start = c,
                end = Offset(d.x + cos(a) * 19f, d.y + sin(a) * 19f),
                strokeWidth = 3f,
                cap = StrokeCap.Round
            )
        }
        drawCircle(color = Color(0xFFE0F2FE), radius = 7.5f, center = c)
        drawCircle(color = Color(0xFF1F2937), radius = 19f, center = c, style = Stroke(width = 2f))
    }
}

private fun DrawScope.drawWreckages(snapshot: RenderSnapshot) {
    for (w in snapshot.wreckages) {
        rotate(degrees = (w.angle * 180f / PI.toFloat()), pivot = Offset(w.x, w.y)) {
            val c = Offset(w.x, w.y)
            // Scorch mark underneath
            drawCircle(color = Color(0x55121212), radius = w.radius * 1.25f, center = c)
            // Charred hull scrap
            val hw = w.radius * 1.15f
            val hh = w.radius * 0.78f
            drawRect(
                color = Color(0xFF333942),
                topLeft = Offset(w.x - hw, w.y - hh),
                size = Size(hw * 2f, hh * 2f)
            )
            drawRect(
                color = Color(0xFF1A1E24),
                topLeft = Offset(w.x - hw, w.y - hh),
                size = Size(hw * 2f, hh * 2f),
                style = Stroke(width = 2f)
            )
            // Broken jagged steel girder lines
            drawLine(
                color = Color(0xFF5A6575),
                start = Offset(w.x - hw * 0.8f, w.y - hh * 0.5f),
                end = Offset(w.x + hw * 0.7f, w.y + hh * 0.6f),
                strokeWidth = 2.6f
            )
            if (w.isBuilding) {
                drawCircle(color = Color(0xFF23272D), radius = w.radius * 0.45f, center = c)
            }
        }
    }
}

private fun DrawScope.drawBuildings(snapshot: RenderSnapshot) {
    for (b in snapshot.buildings) {
        val c = Offset(b.x, b.y)
        val factionColor = if (b.faction == Faction.ARM) Color(0xFF3B82F6) else Color(0xFFEF4444)
        val factionLight = if (b.faction == Faction.ARM) Color(0xFF93C5FD) else Color(0xFFFCA5A5)
        val isSelected = b.id == snapshot.selectedBuildingId

        // Shadow
        drawCircle(color = Color(0x45000000), radius = b.type.radius + 4f, center = Offset(b.x + 4f, b.y + 5f))

        if (!b.isComplete) {
            // Wireframe construction blueprint
            drawCircle(
                color = Color(0x3334D399),
                radius = b.type.radius,
                center = c
            )
            drawCircle(
                color = Color(0xFF34D399),
                radius = b.type.radius,
                center = c,
                style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f))
            )
            // Progress arc
            drawArc(
                color = Color(0xFF4ADE80),
                startAngle = -90f,
                sweepAngle = 360f * b.buildProgress,
                useCenter = false,
                topLeft = Offset(b.x - b.type.radius + 4f, b.y - b.type.radius + 4f),
                size = Size((b.type.radius - 4f) * 2f, (b.type.radius - 4f) * 2f),
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )
        }

        val alpha = if (b.isComplete) 1f else (0.35f + 0.6f * b.buildProgress)
        when (b.type) {
            BuildingType.METAL_EXTRACTOR -> {
                drawCircle(color = Color(0xFF465261).copy(alpha = alpha), radius = 22f, center = c)
                drawCircle(color = Color(0xFF1E242B).copy(alpha = alpha), radius = 22f, center = c, style = Stroke(2.5f))
                rotate(degrees = (b.spinPhase * 45f) % 360f, pivot = c) {
                    for (i in 0 until 4) {
                        rotate(degrees = i * 45f, pivot = c) {
                            drawRect(
                                color = factionColor.copy(alpha = alpha),
                                topLeft = Offset(b.x - 16f, b.y - 4f),
                                size = Size(32f, 8f)
                            )
                        }
                    }
                }
                drawCircle(color = factionLight.copy(alpha = alpha), radius = 7f, center = c)
            }

            BuildingType.SOLAR_COLLECTOR -> {
                // Iconic 4-wing TA Solar Collector!
                val wingOffset = 16f
                val wingColor = if (b.faction == Faction.ARM) Color(0xFF1D4ED8) else Color(0xFFB91C1C)
                val gridColor = Color(0xFF93C5FD).copy(alpha = 0.5f * alpha)
                // North, South, East, West solar petals
                val rects = listOf(
                    Rect(b.x - 11f, b.y - wingOffset - 14f, b.x + 11f, b.y - 7f),
                    Rect(b.x - 11f, b.y + 7f, b.x + 11f, b.y + wingOffset + 14f),
                    Rect(b.x - wingOffset - 14f, b.y - 11f, b.x - 7f, b.y + 11f),
                    Rect(b.x + 7f, b.y - 11f, b.x + wingOffset + 14f, b.y + 11f)
                )
                for (r in rects) {
                    drawRect(color = wingColor.copy(alpha = alpha), topLeft = r.topLeft, size = r.size)
                    drawRect(color = Color(0xFFCBD5E1).copy(alpha = alpha), topLeft = r.topLeft, size = r.size, style = Stroke(1.8f))
                    drawLine(gridColor, Offset(r.left, r.center.y), Offset(r.right, r.center.y), 1f)
                    drawLine(gridColor, Offset(r.center.x, r.top), Offset(r.center.x, r.bottom), 1f)
                }
                drawCircle(color = Color(0xFF334155).copy(alpha = alpha), radius = 10f, center = c)
                drawCircle(color = factionLight.copy(alpha = alpha), radius = 5f, center = c)
            }

            BuildingType.VEHICLE_PLANT -> {
                // Twin armored gantry bays + green construction pad
                drawRect(
                    color = Color(0xFF3A4452).copy(alpha = alpha),
                    topLeft = Offset(b.x - 42f, b.y - 36f),
                    size = Size(84f, 72f)
                )
                // Inner bay floor
                drawRect(
                    color = Color(0xFF1D242D).copy(alpha = alpha),
                    topLeft = Offset(b.x - 22f, b.y - 26f),
                    size = Size(44f, 52f)
                )
                // Side gantry wings
                drawRect(
                    color = factionColor.copy(alpha = alpha),
                    topLeft = Offset(b.x - 42f, b.y - 36f),
                    size = Size(16f, 72f)
                )
                drawRect(
                    color = factionColor.copy(alpha = alpha),
                    topLeft = Offset(b.x + 26f, b.y - 36f),
                    size = Size(16f, 72f)
                )
                drawRect(
                    color = Color(0xFF94A3B8).copy(alpha = alpha),
                    topLeft = Offset(b.x - 42f, b.y - 36f),
                    size = Size(84f, 72f),
                    style = Stroke(2.5f)
                )
                // Nano sphere glow inside bay when producing!
                if (b.isComplete && b.productionQueue.isNotEmpty()) {
                    val pulse = 0.65f + 0.35f * sin(snapshot.tick * 0.2f)
                    drawCircle(
                        color = Color(0xFF22C55E).copy(alpha = 0.55f * pulse),
                        radius = 18f,
                        center = c
                    )
                    drawCircle(color = Color(0xFF86EFAC), radius = 7f, center = c)
                } else {
                    drawCircle(color = Color(0xFF475569).copy(alpha = alpha), radius = 10f, center = c)
                }
            }

            BuildingType.LASER_TOWER -> {
                drawCircle(color = Color(0xFF334155).copy(alpha = alpha), radius = 20f, center = c)
                drawCircle(color = factionColor.copy(alpha = alpha), radius = 14f, center = c)
                drawCircle(color = Color(0xFF0F172A).copy(alpha = alpha), radius = 20f, center = c, style = Stroke(2.2f))
                rotate(degrees = b.turretAngle * 180f / PI.toFloat(), pivot = c) {
                    // Dual laser barrels
                    drawRect(
                        color = Color(0xFFE2E8F0).copy(alpha = alpha),
                        topLeft = Offset(b.x + 2f, b.y - 6f),
                        size = Size(20f, 4f)
                    )
                    drawRect(
                        color = Color(0xFFE2E8F0).copy(alpha = alpha),
                        topLeft = Offset(b.x + 2f, b.y + 2f),
                        size = Size(20f, 4f)
                    )
                    drawCircle(color = factionLight.copy(alpha = alpha), radius = 6f, center = c)
                }
            }
        }

        if (isSelected) {
            drawSelectionBrackets(b.x, b.y, b.type.radius + 6f)
        }
        if (b.hp < b.maxHp || isSelected) {
            drawHealthBar(b.x, b.y - b.type.radius - 10f, b.type.radius * 1.8f, b.hp / b.maxHp)
        }
    }
}

private fun DrawScope.drawUnits(snapshot: RenderSnapshot) {
    for (u in snapshot.units) {
        val c = Offset(u.x, u.y)
        val primary = if (u.faction == Faction.ARM) Color(0xFF3B82F6) else Color(0xFFEF4444)
        val accent = if (u.faction == Faction.ARM) Color(0xFF93C5FD) else Color(0xFFFCA5A5)
        val hullDark = Color(0xFF28313D)

        // Ground shadow
        drawCircle(color = Color(0x4A000000), radius = u.type.radius + 2f, center = Offset(u.x + 3f, u.y + 4f))

        when (u.type) {
            UnitType.COMMANDER -> {
                // Heavy Bipedal Mech Commander
                rotate(degrees = u.turretAngle * 180f / PI.toFloat(), pivot = c) {
                    // Legs / feet stride
                    val stride = sin(u.walkPhase) * 4f
                    drawRect(Color(0xFF475569), Offset(u.x - 10f + stride, u.y - 16f), Size(11f, 7f))
                    drawRect(Color(0xFF475569), Offset(u.x - 10f - stride, u.y + 9f), Size(11f, 7f))
                    // Heavy torso & shoulder pauldrons
                    drawRect(hullDark, Offset(u.x - 12f, u.y - 15f), Size(22f, 30f))
                    drawRect(primary, Offset(u.x - 9f, u.y - 17f), Size(14f, 9f))
                    drawRect(primary, Offset(u.x - 9f, u.y + 8f), Size(14f, 9f))
                    // Weapon arm + Nano emitter arm
                    drawRect(Color(0xFFCBD5E1), Offset(u.x + 4f, u.y - 14f), Size(17f, 4.5f))
                    drawRect(Color(0xFF34D399), Offset(u.x + 4f, u.y + 9.5f), Size(16f, 4.5f))
                    // Glowing visor head
                    drawCircle(Color(0xFF1E293B), 8.5f, c)
                    drawRect(Color(0xFF38BDF8), Offset(u.x + 2f, u.y - 5f), Size(5.5f, 10f))
                    drawCircle(accent, 3.2f, c)
                }
            }

            UnitType.SCOUT -> {
                rotate(degrees = u.angle * 180f / PI.toFloat(), pivot = c) {
                    // Sleek fast rover
                    drawRect(hullDark, Offset(u.x - 11f, u.y - 7f), Size(22f, 14f))
                    drawRect(primary, Offset(u.x - 8f, u.y - 5f), Size(14f, 10f))
                    drawRect(Color(0xFF111827), Offset(u.x - 9f, u.y - 9f), Size(6f, 3f))
                    drawRect(Color(0xFF111827), Offset(u.x + 3f, u.y - 9f), Size(6f, 3f))
                    drawRect(Color(0xFF111827), Offset(u.x - 9f, u.y + 6f), Size(6f, 3f))
                    drawRect(Color(0xFF111827), Offset(u.x + 3f, u.y + 6f), Size(6f, 3f))
                }
                rotate(degrees = u.turretAngle * 180f / PI.toFloat(), pivot = c) {
                    drawRect(Color(0xFFE2E8F0), Offset(u.x, u.y - 1.5f), Size(13f, 3f))
                    drawCircle(accent, 4f, c)
                }
            }

            UnitType.MEDIUM_TANK -> {
                rotate(degrees = u.angle * 180f / PI.toFloat(), pivot = c) {
                    // Armored treads
                    drawRect(Color(0xFF1A2029), Offset(u.x - 15f, u.y - 13f), Size(30f, 5f))
                    drawRect(Color(0xFF1A2029), Offset(u.x - 15f, u.y + 8f), Size(30f, 5f))
                    // Hull
                    drawRect(hullDark, Offset(u.x - 13f, u.y - 9f), Size(26f, 18f))
                    drawRect(primary, Offset(u.x - 9f, u.y - 7f), Size(18f, 14f))
                }
                rotate(degrees = u.turretAngle * 180f / PI.toFloat(), pivot = c) {
                    drawRect(Color(0xFFE2E8F0), Offset(u.x + 2f, u.y - 2.2f), Size(18f, 4.4f))
                    drawCircle(hullDark, 7.5f, c)
                    drawCircle(accent, 4.5f, c)
                }
            }

            UnitType.ARTILLERY -> {
                rotate(degrees = u.angle * 180f / PI.toFloat(), pivot = c) {
                    drawRect(Color(0xFF1A2029), Offset(u.x - 16f, u.y - 13f), Size(32f, 5f))
                    drawRect(Color(0xFF1A2029), Offset(u.x - 16f, u.y + 8f), Size(32f, 5f))
                    drawRect(hullDark, Offset(u.x - 14f, u.y - 9f), Size(28f, 18f))
                    drawRect(primary, Offset(u.x - 12f, u.y - 6f), Size(16f, 12f))
                }
                rotate(degrees = u.turretAngle * 180f / PI.toFloat(), pivot = c) {
                    // Long heavy artillery cannon
                    drawRect(Color(0xFFCBD5E1), Offset(u.x - 2f, u.y - 3f), Size(25f, 6f))
                    drawRect(accent, Offset(u.x + 19f, u.y - 3.8f), Size(5f, 7.6f))
                    drawCircle(hullDark, 8f, c)
                }
            }
        }

        if (u.selected) {
            drawSelectionBrackets(u.x, u.y, u.type.radius + 6f)
        }
        if (u.hp < u.maxHp || u.selected) {
            drawHealthBar(u.x, u.y - u.type.radius - 9f, u.type.radius * 2.0f, u.hp / u.maxHp)
        }
    }
}

private fun DrawScope.drawSelectionBrackets(cx: Float, cy: Float, r: Float) {
    val len = r * 0.48f
    val color = Color(0xFF4ADE80)
    val sw = 2.4f
    // Top-left
    drawLine(color, Offset(cx - r, cy - r), Offset(cx - r + len, cy - r), sw)
    drawLine(color, Offset(cx - r, cy - r), Offset(cx - r, cy - r + len), sw)
    // Top-right
    drawLine(color, Offset(cx + r, cy - r), Offset(cx + r - len, cy - r), sw)
    drawLine(color, Offset(cx + r, cy - r), Offset(cx + r, cy - r + len), sw)
    // Bottom-left
    drawLine(color, Offset(cx - r, cy + r), Offset(cx - r + len, cy + r), sw)
    drawLine(color, Offset(cx - r, cy + r), Offset(cx - r, cy + r - len), sw)
    // Bottom-right
    drawLine(color, Offset(cx + r, cy + r), Offset(cx + r - len, cy + r), sw)
    drawLine(color, Offset(cx + r, cy + r), Offset(cx + r, cy + r - len), sw)
}

private fun DrawScope.drawHealthBar(cx: Float, yTop: Float, width: Float, ratio: Float) {
    val r = ratio.coerceIn(0f, 1f)
    val left = cx - width / 2f
    drawRect(Color(0xCC090D12), Offset(left - 1f, yTop - 1f), Size(width + 2f, 5f))
    val barColor = when {
        r > 0.55f -> Color(0xFF4ADE80)
        r > 0.28f -> Color(0xFFFACC15)
        else -> Color(0xFFEF4444)
    }
    drawRect(barColor, Offset(left, yTop), Size(width * r, 3f))
}

private fun DrawScope.drawNanoBeams(snapshot: RenderSnapshot) {
    val flicker = 0.65f + 0.35f * sin(snapshot.tick * 0.65f)
    for (beam in snapshot.nanoBeams) {
        val from = Offset(beam.fromX, beam.fromY)
        val to = Offset(beam.toX, beam.toY)
        val dx = to.x - from.x
        val dy = to.y - from.y
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        val perpX = -dy / dist
        val perpY = dx / dist

        val coneColor = if (beam.isCore) Color(0xFFFB7185) else Color(0xFF34D399)
        val path = Path().apply {
            moveTo(from.x, from.y)
            lineTo(to.x + perpX * 16f, to.y + perpY * 16f)
            lineTo(to.x - perpX * 16f, to.y - perpY * 16f)
            close()
        }
        drawPath(path, color = coneColor.copy(alpha = 0.25f * flicker))
        drawLine(
            color = coneColor.copy(alpha = 0.85f * flicker),
            start = from,
            end = to,
            strokeWidth = 3f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), (snapshot.tick * 4f) % 16f)
        )
        drawCircle(color = coneColor.copy(alpha = 0.7f * flicker), radius = 8f, center = to)
    }
}

private fun DrawScope.drawProjectiles(snapshot: RenderSnapshot) {
    for (p in snapshot.projectiles) {
        val len = hypot(p.vx, p.vy).coerceAtLeast(1f)
        val nx = p.vx / len
        val ny = p.vy / len
        when (p.kind) {
            ProjectileKind.LASER_BLUE -> {
                drawLine(Color(0xFF38BDF8), Offset(p.x - nx * 18f, p.y - ny * 18f), Offset(p.x, p.y), strokeWidth = 4.2f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(p.x - nx * 12f, p.y - ny * 12f), Offset(p.x, p.y), strokeWidth = 1.8f, cap = StrokeCap.Round)
            }
            ProjectileKind.LASER_RED -> {
                drawLine(Color(0xFFF87171), Offset(p.x - nx * 18f, p.y - ny * 18f), Offset(p.x, p.y), strokeWidth = 4.2f, cap = StrokeCap.Round)
                drawLine(Color(0xFFFFE4E6), Offset(p.x - nx * 12f, p.y - ny * 12f), Offset(p.x, p.y), strokeWidth = 1.8f, cap = StrokeCap.Round)
            }
            ProjectileKind.LIGHT_BULLET -> {
                drawLine(Color(0xFFFDE047), Offset(p.x - nx * 9f, p.y - ny * 9f), Offset(p.x, p.y), strokeWidth = 2.4f, cap = StrokeCap.Round)
            }
            ProjectileKind.TANK_SHELL -> {
                drawCircle(Color(0xFFFF9800), radius = 4.5f, center = Offset(p.x, p.y))
                drawCircle(Color(0xFFFFF59D), radius = 2.2f, center = Offset(p.x, p.y))
            }
            ProjectileKind.ARTILLERY_SHELL -> {
                drawCircle(Color(0xFFFF5722), radius = 6.5f, center = Offset(p.x, p.y))
                drawCircle(Color(0xFFFFF176), radius = 3.4f, center = Offset(p.x, p.y))
            }
        }
    }
}

private fun DrawScope.drawParticles(snapshot: RenderSnapshot) {
    for (pt in snapshot.particles) {
        val ratio = (pt.life / pt.maxLife).coerceIn(0f, 1f)
        val base = Color(pt.colorArgb)
        when (pt.kind) {
            ParticleKind.SHOCKWAVE -> {
                val r = pt.size * (1.25f - ratio * 0.9f)
                drawCircle(
                    color = base.copy(alpha = ratio * 0.75f),
                    radius = r,
                    center = Offset(pt.x, pt.y),
                    style = Stroke(width = 3.5f * ratio + 1f)
                )
            }
            ParticleKind.SMOKE -> {
                drawCircle(
                    color = base.copy(alpha = ratio * 0.55f),
                    radius = pt.size * (1.3f - ratio * 0.4f),
                    center = Offset(pt.x, pt.y)
                )
            }
            ParticleKind.FIRE, ParticleKind.SPARK, ParticleKind.NANO_SPARK -> {
                drawCircle(
                    color = base.copy(alpha = ratio),
                    radius = pt.size * ratio.coerceAtLeast(0.3f),
                    center = Offset(pt.x, pt.y)
                )
            }
        }
    }
}

private fun DrawScope.drawTrees(snapshot: RenderSnapshot) {
    for (t in snapshot.trees) {
        val c = Offset(t.x, t.y)
        drawCircle(color = Color(0x3D000000), radius = t.radius * 0.95f, center = Offset(t.x + 5f, t.y + 6f))
        drawCircle(color = Color(0xFF1F4D1A), radius = t.radius, center = c)
        drawCircle(color = Color(0xFF2D6A23), radius = t.radius * 0.76f, center = Offset(t.x - 3f, t.y - 3f))
        drawCircle(color = Color(0xFF3E8E2E), radius = t.radius * 0.45f, center = Offset(t.x - 5f, t.y - 5f))
    }
}

private fun DrawScope.drawCommandMarkers(snapshot: RenderSnapshot) {
    for (m in snapshot.commandMarkers) {
        val t = (m.age / 0.85f).coerceIn(0f, 1f)
        val alpha = 1f - t
        val color = if (m.isAttack) Color(0xFFEF4444) else Color(0xFF4ADE80)
        val r = 10f + t * 18f
        drawCircle(color = color.copy(alpha = alpha), radius = r, center = Offset(m.x, m.y), style = Stroke(2.2f))
        if (m.isAttack) {
            drawLine(color.copy(alpha = alpha), Offset(m.x - r - 4f, m.y), Offset(m.x + r + 4f, m.y), 2f)
            drawLine(color.copy(alpha = alpha), Offset(m.x, m.y - r - 4f), Offset(m.x, m.y + r + 4f), 2f)
        }
    }
}

private fun DrawScope.drawPlacementGhost(type: BuildingType, x: Float, y: Float, valid: Boolean) {
    val color = if (valid) Color(0xFF4ADE80) else Color(0xFFEF4444)
    drawCircle(color = color.copy(alpha = 0.25f), radius = type.radius, center = Offset(x, y))
    drawCircle(color = color, radius = type.radius, center = Offset(x, y), style = Stroke(2.5f))
    if (type == BuildingType.LASER_TOWER) {
        drawCircle(
            color = color.copy(alpha = 0.4f),
            radius = 265f,
            center = Offset(x, y),
            style = Stroke(1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f))
        )
    }
}
