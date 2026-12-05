package com.example.game

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

@Immutable
data class RenderSnapshot(
    val tick: Long = 0L,
    val worldWidth: Float = 2400f,
    val worldHeight: Float = 1600f,
    val deposits: List<MetalDeposit> = emptyList(),
    val trees: List<TreeCluster> = emptyList(),
    val terrainPatches: List<TerrainPatch> = emptyList(),
    val wreckages: List<Wreckage> = emptyList(),
    val buildings: List<GameBuilding> = emptyList(),
    val units: List<GameUnit> = emptyList(),
    val projectiles: List<Projectile> = emptyList(),
    val particles: List<Particle> = emptyList(),
    val nanoBeams: List<NanoBeam> = emptyList(),
    val commandMarkers: List<CommandMarker> = emptyList(),
    val selectedBuildingId: Int? = null
)

@Immutable
data class HudUiState(
    val armEconomy: EconomyState = EconomyState(),
    val selectedUnitCount: Int = 0,
    val isCommanderSelected: Boolean = false,
    val commanderAlive: Boolean = true,
    val selectedPlant: GameBuilding? = null,
    val pendingBuildType: BuildingType? = null,
    val activeTool: InteractionTool = InteractionTool.SELECT_AND_ORDER,
    val isPaused: Boolean = false,
    val gameSpeed: Float = 1f,
    val isMuted: Boolean = false,
    val outcome: GameOutcome = GameOutcome.PLAYING,
    val armUnitCount: Int = 1,
    val coreUnitCount: Int = 1,
    val elapsedSeconds: Int = 0,
    val statusBanner: String? = null
)

class GameViewModel : ViewModel() {

    companion object {
        const val WORLD_WIDTH = 2400f
        const val WORLD_HEIGHT = 1600f
        const val COMMANDER_BUILD_RANGE = 185f
        const val COMMANDER_BUILD_POWER = 1.0f
    }

    val soundEngine = SoundEngine()

    private val _hudState = MutableStateFlow(HudUiState())
    val hudState: StateFlow<HudUiState> = _hudState.asStateFlow()

    private val _snapshot = MutableStateFlow(RenderSnapshot())
    val snapshot: StateFlow<RenderSnapshot> = _snapshot.asStateFlow()

    // Camera state in world coordinates (center of screen)
    private val _cameraX = MutableStateFlow(440f)
    val cameraX: StateFlow<Float> = _cameraX.asStateFlow()

    private val _cameraY = MutableStateFlow(800f)
    val cameraY: StateFlow<Float> = _cameraY.asStateFlow()

    private val _zoom = MutableStateFlow(0.95f)
    val zoom: StateFlow<Float> = _zoom.asStateFlow()

    private var viewportWidthPx = 1280f
    private var viewportHeightPx = 720f

    // Mutable simulation world
    private var nextEntityId = 1
    private val deposits = mutableListOf<MetalDeposit>()
    private val trees = mutableListOf<TreeCluster>()
    private val terrainPatches = mutableListOf<TerrainPatch>()
    private val wreckages = mutableListOf<Wreckage>()
    private val buildings = mutableListOf<GameBuilding>()
    private val units = mutableListOf<GameUnit>()
    private val projectiles = mutableListOf<Projectile>()
    private val particles = mutableListOf<Particle>()
    private val nanoBeams = mutableListOf<NanoBeam>()
    private val commandMarkers = mutableListOf<CommandMarker>()

    private var armEconomy = EconomyState()
    private var coreEconomy = EconomyState()
    private var selectedBuildingId: Int? = null
    private var pendingBuildType: BuildingType? = null
    private var activeTool = InteractionTool.SELECT_AND_ORDER
    private var isPaused = false
    private var gameSpeed = 1f
    private var outcome = GameOutcome.PLAYING
    private var elapsedTime = 0f
    private var tickCount = 0L
    private var bannerTimer = 0f
    private var statusBanner: String? = null

    // AI brain timers
    private var aiThinkTimer = 0f
    private var aiWaveTimer = 0f

    private var loopJob: Job? = null

    init {
        startNewMatch()
    }

    fun updateViewportSize(widthPx: Float, heightPx: Float) {
        if (widthPx > 0f && heightPx > 0f) {
            viewportWidthPx = widthPx
            viewportHeightPx = heightPx
            clampCamera()
        }
    }

    fun startNewMatch() {
        nextEntityId = 1
        deposits.clear()
        trees.clear()
        terrainPatches.clear()
        wreckages.clear()
        buildings.clear()
        units.clear()
        projectiles.clear()
        particles.clear()
        nanoBeams.clear()
        commandMarkers.clear()

        armEconomy = EconomyState(metal = 720f, metalMax = 1000f, energy = 950f, energyMax = 1000f)
        coreEconomy = EconomyState(metal = 720f, metalMax = 1000f, energy = 950f, energyMax = 1000f)
        selectedBuildingId = null
        pendingBuildType = null
        activeTool = InteractionTool.SELECT_AND_ORDER
        isPaused = false
        gameSpeed = 1f
        outcome = GameOutcome.PLAYING
        elapsedTime = 0f
        tickCount = 0L
        aiThinkTimer = 0.6f
        aiWaveTimer = 18f
        showBanner("Chỉ huy ARM sẵn sàng! Khai thác Metal và xây Nhà Máy Xe.")

        generateMap()
        spawnCommanders()
        centerCameraOn(340f, 800f)
        publishSnapshot()

        loopJob?.cancel()
        loopJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (isActive) {
                delay(16L)
                val nowNs = System.nanoTime()
                val rawDt = ((nowNs - lastNs) / 1_000_000_000.0).toFloat().coerceIn(0.001f, 0.05f)
                lastNs = nowNs
                if (!isPaused && outcome == GameOutcome.PLAYING) {
                    stepSimulation(rawDt * gameSpeed)
                }
            }
        }
    }

    private fun generateMap() {
        val rng = Random(1997)
        // Terrain patches & ancient craters
        repeat(28) { i ->
            terrainPatches.add(
                TerrainPatch(
                    x = rng.nextFloat() * (WORLD_WIDTH - 240f) + 120f,
                    y = rng.nextFloat() * (WORLD_HEIGHT - 200f) + 100f,
                    rx = 55f + rng.nextFloat() * 110f,
                    ry = 40f + rng.nextFloat() * 85f,
                    angle = rng.nextFloat() * 360f,
                    isCrater = i % 3 == 0
                )
            )
        }

        // Symmetric + mid contested metal deposits
        val depositCoords = listOf(
            // ARM home sector (left)
            Triple(180f, 520f, 3.1f),
            Triple(230f, 1080f, 3.1f),
            Triple(490f, 440f, 3.0f),
            Triple(520f, 1180f, 3.0f),
            Triple(670f, 790f, 3.4f),
            // Contested central ridge
            Triple(1120f, 320f, 3.8f),
            Triple(1200f, 640f, 4.0f),
            Triple(1200f, 960f, 4.0f),
            Triple(1280f, 1280f, 3.8f),
            // CORE home sector (right)
            Triple(1730f, 810f, 3.4f),
            Triple(1880f, 420f, 3.0f),
            Triple(1910f, 1160f, 3.0f),
            Triple(2170f, 520f, 3.1f),
            Triple(2220f, 1080f, 3.1f)
        )
        for ((x, y, richness) in depositCoords) {
            deposits.add(MetalDeposit(id = nextEntityId++, x = x, y = y, richness = richness))
        }

        // Tree clusters avoiding spawn zones & metal deposits
        var attempts = 0
        while (trees.size < 44 && attempts < 300) {
            attempts++
            val tx = 90f + rng.nextFloat() * (WORLD_WIDTH - 180f)
            val ty = 90f + rng.nextFloat() * (WORLD_HEIGHT - 180f)
            val nearSpawn = hypot(tx - 280f, ty - 800f) < 170f || hypot(tx - 2120f, ty - 800f) < 170f
            val nearDeposit = deposits.any { hypot(tx - it.x, ty - it.y) < 85f }
            if (!nearSpawn && !nearDeposit) {
                trees.add(
                    TreeCluster(
                        x = tx,
                        y = ty,
                        radius = 20f + rng.nextFloat() * 14f,
                        seed = rng.nextInt()
                    )
                )
            }
        }
    }

    private fun spawnCommanders() {
        units.add(
            GameUnit(
                id = nextEntityId++,
                faction = Faction.ARM,
                type = UnitType.COMMANDER,
                x = 280f,
                y = 800f,
                angle = 0f,
                turretAngle = 0f,
                hp = UnitType.COMMANDER.maxHp,
                maxHp = UnitType.COMMANDER.maxHp,
                selected = true
            )
        )
        units.add(
            GameUnit(
                id = nextEntityId++,
                faction = Faction.CORE,
                type = UnitType.COMMANDER,
                x = 2120f,
                y = 800f,
                angle = PI.toFloat(),
                turretAngle = PI.toFloat(),
                hp = UnitType.COMMANDER.maxHp,
                maxHp = UnitType.COMMANDER.maxHp,
                selected = false
            )
        )
    }

    private fun showBanner(msg: String) {
        statusBanner = msg
        bannerTimer = 3.5f
    }

    // --- Camera & Input API ---

    fun panCameraByScreenDelta(dxPx: Float, dyPx: Float) {
        val z = _zoom.value
        _cameraX.value -= dxPx / z
        _cameraY.value -= dyPx / z
        clampCamera()
    }

    fun centerCameraOn(worldX: Float, worldY: Float) {
        _cameraX.value = worldX
        _cameraY.value = worldY
        clampCamera()
    }

    fun adjustZoom(factor: Float) {
        _zoom.value = (_zoom.value * factor).coerceIn(0.6f, 1.55f)
        clampCamera()
    }

    private fun clampCamera() {
        val halfW = (viewportWidthPx / 2f) / _zoom.value
        val halfH = (viewportHeightPx / 2f) / _zoom.value
        _cameraX.value = if (halfW * 2f >= WORLD_WIDTH) {
            WORLD_WIDTH / 2f
        } else {
            _cameraX.value.coerceIn(halfW - 80f, WORLD_WIDTH - halfW + 80f)
        }
        _cameraY.value = if (halfH * 2f >= WORLD_HEIGHT) {
            WORLD_HEIGHT / 2f
        } else {
            _cameraY.value.coerceIn(halfH - 80f, WORLD_HEIGHT - halfH + 80f)
        }
    }

    fun screenToWorld(screenX: Float, screenY: Float): Pair<Float, Float> {
        val z = _zoom.value
        val wx = _cameraX.value + (screenX - viewportWidthPx / 2f) / z
        val wy = _cameraY.value + (screenY - viewportHeightPx / 2f) / z
        return wx to wy
    }

    fun toggleTool(tool: InteractionTool) {
        activeTool = tool
        soundEngine.play(SoundEffect.UI_CLICK)
        publishSnapshot()
    }

    fun togglePause() {
        isPaused = !isPaused
        soundEngine.play(SoundEffect.UI_CLICK)
        publishSnapshot()
    }

    fun toggleSpeed() {
        gameSpeed = if (gameSpeed < 1.5f) 2f else 1f
        soundEngine.play(SoundEffect.UI_CLICK)
        publishSnapshot()
    }

    fun toggleMute() {
        soundEngine.isMuted = !soundEngine.isMuted
        if (!soundEngine.isMuted) soundEngine.play(SoundEffect.UI_CLICK)
        publishSnapshot()
    }

    fun selectCommander() {
        val cmd = units.firstOrNull { it.faction == Faction.ARM && it.type == UnitType.COMMANDER } ?: return
        units.forEach { it.selected = (it.id == cmd.id) }
        selectedBuildingId = null
        pendingBuildType = null
        activeTool = InteractionTool.SELECT_AND_ORDER
        centerCameraOn(cmd.x, cmd.y)
        soundEngine.play(SoundEffect.UI_CLICK)
        publishSnapshot()
    }

    fun selectAllArmy() {
        var count = 0
        units.forEach {
            if (it.faction == Faction.ARM && it.type != UnitType.COMMANDER) {
                it.selected = true
                count++
            } else {
                it.selected = false
            }
        }
        if (count == 0) {
            selectCommander()
            return
        }
        selectedBuildingId = null
        pendingBuildType = null
        activeTool = InteractionTool.SELECT_AND_ORDER
        soundEngine.play(SoundEffect.UI_CLICK)
        publishSnapshot()
    }

    fun startBuildPlacement(type: BuildingType) {
        pendingBuildType = if (pendingBuildType == type) null else type
        activeTool = InteractionTool.SELECT_AND_ORDER
        soundEngine.play(SoundEffect.UI_CLICK)
        publishSnapshot()
    }

    fun cancelBuildPlacement() {
        pendingBuildType = null
        soundEngine.play(SoundEffect.UI_CLICK)
        publishSnapshot()
    }

    fun queueFactoryUnit(unitType: UnitType) {
        val plant = buildings.firstOrNull {
            it.id == selectedBuildingId && it.faction == Faction.ARM && it.type == BuildingType.VEHICLE_PLANT && it.isComplete
        } ?: return
        if (plant.productionQueue.size < 10) {
            plant.productionQueue.add(unitType)
            soundEngine.play(SoundEffect.UI_CLICK)
            publishSnapshot()
        }
    }

    fun cancelFactoryQueueLast() {
        val plant = buildings.firstOrNull {
            it.id == selectedBuildingId && it.faction == Faction.ARM && it.type == BuildingType.VEHICLE_PLANT
        } ?: return
        if (plant.productionQueue.isNotEmpty()) {
            plant.productionQueue.removeAt(plant.productionQueue.lastIndex)
            if (plant.productionQueue.isEmpty()) plant.productionProgress = 0f
            soundEngine.play(SoundEffect.UI_CLICK)
            publishSnapshot()
        }
    }

    fun toggleFactoryRepeat() {
        val plant = buildings.firstOrNull {
            it.id == selectedBuildingId && it.faction == Faction.ARM && it.type == BuildingType.VEHICLE_PLANT
        } ?: return
        plant.repeatProduction = !plant.repeatProduction
        soundEngine.play(SoundEffect.UI_CLICK)
        publishSnapshot()
    }

    /**
     * Resolves snapping and validity for a building placement preview or confirmation.
     */
    fun resolvePlacementPreview(worldX: Float, worldY: Float, type: BuildingType): Triple<Float, Float, Boolean> {
        var px = worldX.coerceIn(type.radius + 20f, WORLD_WIDTH - type.radius - 20f)
        var py = worldY.coerceIn(type.radius + 20f, WORLD_HEIGHT - type.radius - 20f)
        if (type == BuildingType.METAL_EXTRACTOR) {
            val bestDeposit = deposits
                .filter { it.occupiedByBuildingId == null }
                .minByOrNull { hypot(it.x - worldX, it.y - worldY) }
            if (bestDeposit != null && hypot(bestDeposit.x - worldX, bestDeposit.y - worldY) <= 130f) {
                px = bestDeposit.x
                py = bestDeposit.y
                val blocked = buildings.any { hypot(it.x - px, it.y - py) < (it.type.radius + type.radius - 4f) }
                return Triple(px, py, !blocked)
            }
            return Triple(px, py, false)
        }
        val blockedByBuilding = buildings.any { hypot(it.x - px, it.y - py) < (it.type.radius + type.radius + 10f) }
        val blockedByDeposit = deposits.any { hypot(it.x - px, it.y - py) < (type.radius + 18f) }
        return Triple(px, py, !blockedByBuilding && !blockedByDeposit)
    }

    fun handleMapTap(screenX: Float, screenY: Float) {
        if (outcome != GameOutcome.PLAYING) return
        val (wx, wy) = screenToWorld(screenX, screenY)

        // 1. Placement mode
        val buildType = pendingBuildType
        if (buildType != null) {
            val (px, py, valid) = resolvePlacementPreview(wx, wy, buildType)
            if (valid) {
                placeBuildingForFaction(Faction.ARM, buildType, px, py)
                pendingBuildType = null
                soundEngine.play(SoundEffect.COMMAND_ACK)
                publishSnapshot()
            } else {
                showBanner(
                    if (buildType == BuildingType.METAL_EXTRACTOR) {
                        "Hãy đặt Mỏ Kim Loại lên điểm quặng sáng!"
                    } else {
                        "Vị trí bị cản trở, không thể xây dựng!"
                    }
                )
                soundEngine.play(SoundEffect.UI_CLICK)
            }
            return
        }

        // 2. Check tap on friendly unit
        val clickedArmUnit = units.firstOrNull {
            it.faction == Faction.ARM && hypot(it.x - wx, it.y - wy) <= it.type.radius + 16f
        }
        if (clickedArmUnit != null) {
            units.forEach { it.selected = (it.id == clickedArmUnit.id) }
            selectedBuildingId = null
            soundEngine.play(SoundEffect.UI_CLICK)
            publishSnapshot()
            return
        }

        // 3. Check tap on friendly building
        val clickedArmBuilding = buildings.firstOrNull {
            it.faction == Faction.ARM && hypot(it.x - wx, it.y - wy) <= it.type.radius + 14f
        }
        if (clickedArmBuilding != null) {
            val cmdSelected = units.any { it.faction == Faction.ARM && it.selected && it.type == UnitType.COMMANDER }
            if (cmdSelected && !clickedArmBuilding.isComplete) {
                // Commander assists incomplete friendly building!
                val cmd = units.first { it.faction == Faction.ARM && it.type == UnitType.COMMANDER }
                cmd.buildTargetBuildingId = clickedArmBuilding.id
                cmd.attackTargetId = null
                cmd.moveTargetX = null
                cmd.moveTargetY = null
                commandMarkers.add(CommandMarker(clickedArmBuilding.x, clickedArmBuilding.y, isAttack = false))
                soundEngine.play(SoundEffect.COMMAND_ACK)
                publishSnapshot()
                return
            }
            units.forEach { it.selected = false }
            selectedBuildingId = clickedArmBuilding.id
            soundEngine.play(SoundEffect.UI_CLICK)
            publishSnapshot()
            return
        }

        val selectedArmUnits = units.filter { it.faction == Faction.ARM && it.selected }
        if (selectedArmUnits.isEmpty()) {
            selectedBuildingId = null
            publishSnapshot()
            return
        }

        // 4. Check tap on enemy unit or building -> Attack!
        val enemyUnit = units.firstOrNull {
            it.faction == Faction.CORE && hypot(it.x - wx, it.y - wy) <= it.type.radius + 20f
        }
        val enemyBuilding = if (enemyUnit == null) {
            buildings.firstOrNull {
                it.faction == Faction.CORE && hypot(it.x - wx, it.y - wy) <= it.type.radius + 18f
            }
        } else null

        val targetId = enemyUnit?.id ?: enemyBuilding?.id
        if (targetId != null) {
            val tx = enemyUnit?.x ?: enemyBuilding!!.x
            val ty = enemyUnit?.y ?: enemyBuilding!!.y
            selectedArmUnits.forEach { u ->
                u.attackTargetId = targetId
                u.buildTargetBuildingId = null
                u.moveTargetX = null
                u.moveTargetY = null
            }
            commandMarkers.add(CommandMarker(tx, ty, isAttack = true))
            soundEngine.play(SoundEffect.COMMAND_ACK)
            publishSnapshot()
            return
        }

        // 5. Move command with clean grid formation
        val count = selectedArmUnits.size
        val cols = max(1, kotlin.math.ceil(kotlin.math.sqrt(count.toDouble())).toInt())
        val spacing = 36f
        selectedArmUnits.forEachIndexed { idx, unit ->
            val col = idx % cols
            val row = idx / cols
            val offsetX = (col - (cols - 1) / 2f) * spacing
            val offsetY = (row - ((count - 1) / cols) / 2f) * spacing
            unit.moveTargetX = (wx + offsetX).coerceIn(24f, WORLD_WIDTH - 24f)
            unit.moveTargetY = (wy + offsetY).coerceIn(24f, WORLD_HEIGHT - 24f)
            unit.attackTargetId = null
            unit.buildTargetBuildingId = null
        }
        commandMarkers.add(CommandMarker(wx, wy, isAttack = false))
        soundEngine.play(SoundEffect.COMMAND_ACK)
        publishSnapshot()
    }

    fun handleBoxSelection(startScreenX: Float, startScreenY: Float, endScreenX: Float, endScreenY: Float) {
        if (outcome != GameOutcome.PLAYING) return
        val (wx1, wy1) = screenToWorld(startScreenX, startScreenY)
        val (wx2, wy2) = screenToWorld(endScreenX, endScreenY)
        val minX = min(wx1, wx2)
        val maxX = max(wx1, wx2)
        val minY = min(wy1, wy2)
        val maxY = max(wy1, wy2)

        var selectedCount = 0
        units.forEach { unit ->
            if (unit.faction == Faction.ARM &&
                unit.x in (minX - unit.type.radius)..(maxX + unit.type.radius) &&
                unit.y in (minY - unit.type.radius)..(maxY + unit.type.radius)
            ) {
                unit.selected = true
                selectedCount++
            } else {
                unit.selected = false
            }
        }
        if (selectedCount > 0) {
            selectedBuildingId = null
            pendingBuildType = null
            soundEngine.play(SoundEffect.UI_CLICK)
        }
        publishSnapshot()
    }

    private fun placeBuildingForFaction(faction: Faction, type: BuildingType, x: Float, y: Float): GameBuilding? {
        val commander = units.firstOrNull { it.faction == faction && it.type == UnitType.COMMANDER } ?: return null
        val deposit = if (type == BuildingType.METAL_EXTRACTOR) {
            deposits.filter { it.occupiedByBuildingId == null }
                .minByOrNull { hypot(it.x - x, it.y - y) }
        } else null

        if (type == BuildingType.METAL_EXTRACTOR && deposit == null) return null

        val bx = deposit?.x ?: x
        val by = deposit?.y ?: y
        val building = GameBuilding(
            id = nextEntityId++,
            faction = faction,
            type = type,
            x = bx,
            y = by,
            hp = max(30f, type.maxHp * 0.08f),
            maxHp = type.maxHp,
            buildProgress = 0.02f,
            depositId = deposit?.id,
            metalRichness = deposit?.richness ?: type.metalProd
        )
        deposit?.occupiedByBuildingId = building.id
        buildings.add(building)

        commander.buildTargetBuildingId = building.id
        commander.attackTargetId = null
        commander.moveTargetX = null
        commander.moveTargetY = null
        return building
    }

    // --- Core Simulation Loop ---

    private fun stepSimulation(dt: Float) {
        tickCount++
        elapsedTime += dt
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) statusBanner = null
        }

        nanoBeams.clear()

        // 1. Update AI Commander decisions
        updateCoreAi(dt)

        // 2. Compute & stream Metal / Energy economy for both factions
        armEconomy = stepEconomyForFaction(Faction.ARM, armEconomy, dt)
        coreEconomy = stepEconomyForFaction(Faction.CORE, coreEconomy, dt)

        // 3. Update Buildings (turrets, solar animation)
        updateBuildings(dt)

        // 4. Update Units (movement, combat, commander nano-beam)
        updateUnits(dt)

        // 5. Update Projectiles & Damage
        updateProjectiles(dt)

        // 6. Update Particles & Markers
        updateParticlesAndMarkers(dt)

        // 7. Check Win / Loss (Commander destroyed)
        checkVictoryConditions()

        publishSnapshot()
    }

    private fun stepEconomyForFaction(faction: Faction, econ: EconomyState, dt: Float): EconomyState {
        var mIncome = 0f
        var eIncome = 0f
        var mDrainTarget = 0f
        var eDrainTarget = 0f

        // Base Commander output
        val cmdAlive = units.any { it.faction == faction && it.type == UnitType.COMMANDER }
        if (cmdAlive) {
            mIncome += 2.2f
            eIncome += 28f
        }

        // Completed buildings income & passive drain
        for (b in buildings) {
            if (b.faction != faction || !b.isComplete) continue
            when (b.type) {
                BuildingType.METAL_EXTRACTOR -> {
                    mIncome += b.metalRichness
                    eDrainTarget += b.type.energyDrain
                }
                BuildingType.SOLAR_COLLECTOR -> {
                    eIncome += b.type.energyProd
                }
                BuildingType.LASER_TOWER -> {
                    eDrainTarget += b.type.energyDrain
                }
                BuildingType.VEHICLE_PLANT -> Unit
            }
        }

        // Active Commander construction jobs
        val activeBuilders = mutableListOf<Pair<GameUnit, GameBuilding>>()
        for (u in units) {
            if (u.faction == faction && u.type == UnitType.COMMANDER && u.buildTargetBuildingId != null) {
                val target = buildings.firstOrNull { it.id == u.buildTargetBuildingId && it.faction == faction }
                if (target != null && !target.isComplete) {
                    val dist = hypot(target.x - u.x, target.y - u.y)
                    if (dist <= COMMANDER_BUILD_RANGE) {
                        activeBuilders.add(u to target)
                        mDrainTarget += target.type.metalCost / target.type.buildTimeSec
                        eDrainTarget += target.type.energyCost / target.type.buildTimeSec
                    }
                } else {
                    u.buildTargetBuildingId = null
                }
            }
        }

        // Active Vehicle Plant production jobs
        val activePlants = mutableListOf<GameBuilding>()
        for (b in buildings) {
            if (b.faction == faction && b.type == BuildingType.VEHICLE_PLANT && b.isComplete && b.productionQueue.isNotEmpty()) {
                val unitType = b.productionQueue.first()
                activePlants.add(b)
                mDrainTarget += unitType.metalCost / unitType.buildTimeSec
                eDrainTarget += unitType.energyCost / unitType.buildTimeSec
            }
        }

        // Add income first
        var metal = (econ.metal + mIncome * dt).coerceAtMost(econ.metalMax)
        var energy = (econ.energy + eIncome * dt).coerceAtMost(econ.energyMax)

        // Compute streaming efficiency (Total Annihilation style!)
        val metalWanted = mDrainTarget * dt
        val energyWanted = eDrainTarget * dt
        val metalEfficiency = if (metalWanted <= 0.0001f || metal >= metalWanted) 1f else (metal / metalWanted).coerceIn(0.08f, 1f)
        val energyEfficiency = if (energyWanted <= 0.0001f || energy >= energyWanted) 1f else (energy / energyWanted).coerceIn(0.08f, 1f)
        val efficiency = min(metalEfficiency, energyEfficiency)

        val actualMetalUsed = min(metal, metalWanted * efficiency)
        val actualEnergyUsed = min(energy, energyWanted * efficiency)
        metal = (metal - actualMetalUsed).coerceIn(0f, econ.metalMax)
        energy = (energy - actualEnergyUsed).coerceIn(0f, econ.energyMax)

        val actualMDrain = if (dt > 0f) actualMetalUsed / dt else 0f
        val actualEDrain = if (dt > 0f) actualEnergyUsed / dt else 0f

        // Advance construction
        for ((builder, target) in activeBuilders) {
            val deltaProgress = (COMMANDER_BUILD_POWER * efficiency * dt) / target.type.buildTimeSec
            val wasComplete = target.isComplete
            target.buildProgress = (target.buildProgress + deltaProgress).coerceAtMost(1f)
            target.hp = min(target.maxHp, target.hp + target.maxHp * deltaProgress)

            nanoBeams.add(
                NanoBeam(
                    fromX = builder.x + cos(builder.turretAngle) * 14f,
                    fromY = builder.y + sin(builder.turretAngle) * 14f,
                    toX = target.x,
                    toY = target.y,
                    isCore = faction == Faction.CORE
                )
            )
            if (tickCount % 3L == 0L) {
                spawnNanoSpark(target.x, target.y, faction == Faction.CORE)
            }

            if (!wasComplete && target.isComplete) {
                builder.buildTargetBuildingId = null
                if (faction == Faction.ARM) {
                    soundEngine.play(SoundEffect.BUILD_COMPLETE)
                    showBanner("${target.type.titleVi} hoàn thành!")
                }
            }
        }

        // Advance factory production
        for (plant in activePlants) {
            val producing = plant.productionQueue.firstOrNull() ?: continue
            plant.productionProgress += (efficiency * dt) / producing.buildTimeSec
            if (plant.productionProgress >= 1f) {
                plant.productionProgress = 0f
                plant.productionQueue.removeAt(0)
                if (plant.repeatProduction) {
                    plant.productionQueue.add(producing)
                }
                spawnUnitFromPlant(plant, producing)
                if (faction == Faction.ARM) {
                    soundEngine.play(SoundEffect.BUILD_COMPLETE, 0.7f)
                }
            }
        }

        return econ.copy(
            metal = metal,
            energy = energy,
            metalIncome = mIncome,
            metalDrain = actualMDrain,
            energyIncome = eIncome,
            energyDrain = actualEDrain
        )
    }

    private fun spawnUnitFromPlant(plant: GameBuilding, unitType: UnitType) {
        val dir = if (plant.faction == Faction.ARM) 1f else -1f
        val angle = if (plant.faction == Faction.ARM) 0f else PI.toFloat()
        val jitterY = (Random.nextFloat() - 0.5f) * 34f
        val spawnX = (plant.x + dir * (plant.type.radius + 20f)).coerceIn(30f, WORLD_WIDTH - 30f)
        val spawnY = (plant.y + jitterY).coerceIn(30f, WORLD_HEIGHT - 30f)
        val rallyX = (plant.x + dir * 135f).coerceIn(40f, WORLD_WIDTH - 40f)
        val rallyY = (plant.y + jitterY * 1.5f).coerceIn(40f, WORLD_HEIGHT - 40f)

        units.add(
            GameUnit(
                id = nextEntityId++,
                faction = plant.faction,
                type = unitType,
                x = spawnX,
                y = spawnY,
                angle = angle,
                turretAngle = angle,
                hp = unitType.maxHp,
                maxHp = unitType.maxHp,
                moveTargetX = rallyX,
                moveTargetY = rallyY
            )
        )
    }

    private fun updateBuildings(dt: Float) {
        for (b in buildings) {
            if (!b.isComplete) continue
            b.spinPhase += dt * 1.8f
            if (b.type == BuildingType.LASER_TOWER) {
                b.cooldown = max(0f, b.cooldown - dt)
                val enemyPos = findNearestEnemyPosition(b.faction, b.x, b.y, 265f)
                if (enemyPos != null) {
                    val targetAngle = atan2(enemyPos.second - b.y, enemyPos.first - b.x)
                    b.turretAngle = lerpAngle(b.turretAngle, targetAngle, dt * 8f)
                    if (b.cooldown <= 0f) {
                        b.cooldown = 0.55f
                        fireProjectile(
                            faction = b.faction,
                            kind = if (b.faction == Faction.ARM) ProjectileKind.LASER_BLUE else ProjectileKind.LASER_RED,
                            startX = b.x + cos(b.turretAngle) * 18f,
                            startY = b.y + sin(b.turretAngle) * 18f,
                            targetX = enemyPos.first,
                            targetY = enemyPos.second,
                            speed = 680f,
                            damage = 28f,
                            splashRadius = 0f
                        )
                    }
                }
            }
        }
    }

    private fun updateUnits(dt: Float) {
        val snapshotUnits = units.toList()
        for (u in units) {
            u.cooldown = max(0f, u.cooldown - dt)

            // 1. Handle construction target (Commander)
            if (u.type == UnitType.COMMANDER && u.buildTargetBuildingId != null) {
                val b = buildings.firstOrNull { it.id == u.buildTargetBuildingId }
                if (b == null || b.isComplete) {
                    u.buildTargetBuildingId = null
                } else {
                    val dist = hypot(b.x - u.x, b.y - u.y)
                    val desiredAngle = atan2(b.y - u.y, b.x - u.x)
                    u.turretAngle = lerpAngle(u.turretAngle, desiredAngle, dt * 7f)
                    if (dist > COMMANDER_BUILD_RANGE - 14f) {
                        moveUnitToward(u, b.x, b.y, dt, snapshotUnits)
                    }
                    continue
                }
            }

            // 2. Explicit attack target
            var combatTargetPos: Pair<Float, Float>? = null
            if (u.attackTargetId != null) {
                val targetUnit = units.firstOrNull { it.id == u.attackTargetId }
                val targetBuilding = if (targetUnit == null) buildings.firstOrNull { it.id == u.attackTargetId } else null
                if (targetUnit != null) {
                    combatTargetPos = targetUnit.x to targetUnit.y
                } else if (targetBuilding != null) {
                    combatTargetPos = targetBuilding.x to targetBuilding.y
                } else {
                    u.attackTargetId = null
                }
            }

            if (combatTargetPos != null) {
                val dist = hypot(combatTargetPos.first - u.x, combatTargetPos.second - u.y)
                val targetAngle = atan2(combatTargetPos.second - u.y, combatTargetPos.first - u.x)
                u.turretAngle = lerpAngle(u.turretAngle, targetAngle, dt * 8f)
                if (dist <= u.type.range) {
                    fireUnitWeapon(u, combatTargetPos.first, combatTargetPos.second)
                } else {
                    moveUnitToward(u, combatTargetPos.first, combatTargetPos.second, dt, snapshotUnits)
                }
                continue
            }

            // 3. Movement order (and fire on the move / nearby enemies)
            val mx = u.moveTargetX
            val my = u.moveTargetY
            if (mx != null && my != null) {
                val dist = hypot(mx - u.x, my - u.y)
                if (dist <= 12f) {
                    u.moveTargetX = null
                    u.moveTargetY = null
                } else {
                    moveUnitToward(u, mx, my, dt, snapshotUnits)
                }
                val nearbyEnemy = findNearestEnemyPosition(u.faction, u.x, u.y, u.type.range)
                if (nearbyEnemy != null) {
                    val aim = atan2(nearbyEnemy.second - u.y, nearbyEnemy.first - u.x)
                    u.turretAngle = lerpAngle(u.turretAngle, aim, dt * 8f)
                    fireUnitWeapon(u, nearbyEnemy.first, nearbyEnemy.second)
                } else {
                    u.turretAngle = lerpAngle(u.turretAngle, u.angle, dt * 6f)
                }
                continue
            }

            // 4. Idle: auto-acquire enemy within weapon range
            val autoEnemy = findNearestEnemyPosition(u.faction, u.x, u.y, u.type.range)
            if (autoEnemy != null) {
                val aim = atan2(autoEnemy.second - u.y, autoEnemy.first - u.x)
                u.turretAngle = lerpAngle(u.turretAngle, aim, dt * 8f)
                fireUnitWeapon(u, autoEnemy.first, autoEnemy.second)
            }
        }
    }

    private fun moveUnitToward(
        u: GameUnit,
        tx: Float,
        ty: Float,
        dt: Float,
        allUnits: List<GameUnit>
    ) {
        val dx = tx - u.x
        val dy = ty - u.y
        val dist = hypot(dx, dy).coerceAtLeast(0.001f)
        var vx = dx / dist
        var vy = dy / dist

        // Soft unit-to-unit separation steering so armies spread naturally
        var sepX = 0f
        var sepY = 0f
        for (other in allUnits) {
            if (other.id == u.id) continue
            val ox = u.x - other.x
            val oy = u.y - other.y
            val d = hypot(ox, oy)
            val minSep = u.type.radius + other.type.radius + 7f
            if (d in 0.01f..minSep) {
                val push = (minSep - d) / minSep
                sepX += (ox / d) * push
                sepY += (oy / d) * push
            }
        }
        vx += sepX * 1.1f
        vy += sepY * 1.1f
        val vLen = hypot(vx, vy).coerceAtLeast(0.001f)
        vx /= vLen
        vy /= vLen

        u.x = (u.x + vx * u.type.speed * dt).coerceIn(22f, WORLD_WIDTH - 22f)
        u.y = (u.y + vy * u.type.speed * dt).coerceIn(22f, WORLD_HEIGHT - 22f)
        val moveAngle = atan2(vy, vx)
        u.angle = lerpAngle(u.angle, moveAngle, dt * 9f)
        u.walkPhase += dt * (u.type.speed * 0.14f)
    }

    private fun fireUnitWeapon(u: GameUnit, targetX: Float, targetY: Float) {
        if (u.cooldown > 0f) return
        u.cooldown = u.type.cooldownSec
        val muzzleDist = u.type.radius + 6f
        val sx = u.x + cos(u.turretAngle) * muzzleDist
        val sy = u.y + sin(u.turretAngle) * muzzleDist

        when (u.type) {
            UnitType.COMMANDER -> fireProjectile(
                u.faction,
                if (u.faction == Faction.ARM) ProjectileKind.LASER_BLUE else ProjectileKind.LASER_RED,
                sx, sy, targetX, targetY, speed = 660f, damage = u.type.damage, splashRadius = 0f
            )
            UnitType.SCOUT -> fireProjectile(
                u.faction, ProjectileKind.LIGHT_BULLET,
                sx, sy, targetX, targetY, speed = 560f, damage = u.type.damage, splashRadius = 0f
            )
            UnitType.MEDIUM_TANK -> fireProjectile(
                u.faction, ProjectileKind.TANK_SHELL,
                sx, sy, targetX, targetY, speed = 430f, damage = u.type.damage, splashRadius = u.type.splashRadius
            )
            UnitType.ARTILLERY -> fireProjectile(
                u.faction, ProjectileKind.ARTILLERY_SHELL,
                sx, sy, targetX, targetY, speed = 300f, damage = u.type.damage, splashRadius = u.type.splashRadius
            )
        }
    }

    private fun fireProjectile(
        faction: Faction,
        kind: ProjectileKind,
        startX: Float,
        startY: Float,
        targetX: Float,
        targetY: Float,
        speed: Float,
        damage: Float,
        splashRadius: Float
    ) {
        val dx = targetX - startX
        val dy = targetY - startY
        val dist = hypot(dx, dy).coerceAtLeast(1f)
        val vx = (dx / dist) * speed
        val vy = (dy / dist) * speed
        val life = (dist / speed) + 0.08f
        projectiles.add(
            Projectile(
                id = nextEntityId++,
                faction = faction,
                kind = kind,
                startX = startX,
                startY = startY,
                x = startX,
                y = startY,
                targetX = targetX,
                targetY = targetY,
                vx = vx,
                vy = vy,
                damage = damage,
                splashRadius = splashRadius,
                maxLife = life
            )
        )

        val onScreen = isNearCamera(startX, startY)
        if (onScreen) {
            when (kind) {
                ProjectileKind.LASER_BLUE, ProjectileKind.LASER_RED -> soundEngine.play(SoundEffect.LASER, 0.65f)
                ProjectileKind.LIGHT_BULLET -> soundEngine.play(SoundEffect.LIGHT_SHOT, 0.55f)
                ProjectileKind.TANK_SHELL -> soundEngine.play(SoundEffect.CANNON, 0.78f)
                ProjectileKind.ARTILLERY_SHELL -> soundEngine.play(SoundEffect.ARTILLERY, 0.9f)
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.age += dt
            p.x += p.vx * dt
            p.y += p.vy * dt

            if (p.kind == ProjectileKind.ARTILLERY_SHELL && tickCount % 2L == 0L) {
                particles.add(
                    Particle(
                        x = p.x,
                        y = p.y,
                        vx = (Random.nextFloat() - 0.5f) * 14f,
                        vy = (Random.nextFloat() - 0.5f) * 14f,
                        life = 0.42f,
                        maxLife = 0.42f,
                        size = 7f,
                        kind = ParticleKind.SMOKE,
                        colorArgb = 0x998899A6
                    )
                )
            }

            // Direct hit check against enemy units/buildings
            val hitUnit = units.firstOrNull {
                it.faction != p.faction && hypot(it.x - p.x, it.y - p.y) <= it.type.radius + 6f
            }
            val hitBuilding = if (hitUnit == null) {
                buildings.firstOrNull {
                    it.faction != p.faction && hypot(it.x - p.x, it.y - p.y) <= it.type.radius + 4f
                }
            } else null

            val reachedEnd = p.age >= p.maxLife
            if (hitUnit != null || hitBuilding != null || reachedEnd) {
                applyImpactDamage(p, hitUnit, hitBuilding)
                iter.remove()
            }
        }
    }

    private fun applyImpactDamage(p: Projectile, directUnit: GameUnit?, directBuilding: GameBuilding?) {
        if (p.splashRadius > 0f) {
            for (u in units) {
                if (u.faction == p.faction) continue
                val d = hypot(u.x - p.x, u.y - p.y)
                if (d <= p.splashRadius + u.type.radius) {
                    val falloff = (1f - (d / (p.splashRadius + u.type.radius)) * 0.65f).coerceIn(0.25f, 1f)
                    u.hp -= p.damage * falloff
                }
            }
            for (b in buildings) {
                if (b.faction == p.faction) continue
                val d = hypot(b.x - p.x, b.y - p.y)
                if (d <= p.splashRadius + b.type.radius) {
                    val falloff = (1f - (d / (p.splashRadius + b.type.radius)) * 0.65f).coerceIn(0.25f, 1f)
                    b.hp -= p.damage * falloff
                }
            }
            spawnExplosion(p.x, p.y, scale = if (p.kind == ProjectileKind.ARTILLERY_SHELL) 1.35f else 0.75f, playSound = isNearCamera(p.x, p.y))
        } else {
            if (directUnit != null) directUnit.hp -= p.damage
            if (directBuilding != null) directBuilding.hp -= p.damage
            // Spark impact
            repeat(4) {
                val ang = Random.nextFloat() * 2f * PI.toFloat()
                val spd = 35f + Random.nextFloat() * 65f
                particles.add(
                    Particle(
                        x = p.x, y = p.y,
                        vx = cos(ang) * spd, vy = sin(ang) * spd,
                        life = 0.22f, maxLife = 0.22f,
                        size = 4f,
                        kind = ParticleKind.SPARK,
                        colorArgb = if (p.kind == ProjectileKind.LASER_BLUE) 0xFF60A5FA else 0xFFFFB74D
                    )
                )
            }
        }

        // Destroy dead units & spawn Wreckage!
        val unitIter = units.iterator()
        while (unitIter.hasNext()) {
            val u = unitIter.next()
            if (u.hp <= 0f) {
                val isCmd = u.type == UnitType.COMMANDER
                spawnExplosion(u.x, u.y, scale = if (isCmd) 3.2f else 1.15f, playSound = true)
                wreckages.add(
                    Wreckage(
                        id = nextEntityId++,
                        x = u.x,
                        y = u.y,
                        angle = u.angle,
                        radius = u.type.radius,
                        isBuilding = false,
                        metalValue = u.type.metalCost * 0.5f
                    )
                )
                unitIter.remove()
            }
        }

        // Destroy dead buildings & free metal deposits
        val bIter = buildings.iterator()
        while (bIter.hasNext()) {
            val b = bIter.next()
            if (b.hp <= 0f) {
                if (b.depositId != null) {
                    deposits.firstOrNull { it.id == b.depositId }?.occupiedByBuildingId = null
                }
                if (selectedBuildingId == b.id) selectedBuildingId = null
                spawnExplosion(b.x, b.y, scale = 1.8f, playSound = true)
                wreckages.add(
                    Wreckage(
                        id = nextEntityId++,
                        x = b.x,
                        y = b.y,
                        angle = Random.nextFloat() * 360f,
                        radius = b.type.radius * 0.78f,
                        isBuilding = true,
                        metalValue = b.type.metalCost * 0.45f
                    )
                )
                bIter.remove()
            }
        }
    }

    private fun spawnExplosion(x: Float, y: Float, scale: Float, playSound: Boolean) {
        if (playSound) {
            soundEngine.play(if (scale >= 1.4f) SoundEffect.EXPLOSION_BIG else SoundEffect.EXPLOSION_SMALL)
        }
        particles.add(
            Particle(
                x = x, y = y, vx = 0f, vy = 0f,
                life = 0.36f * scale.coerceAtMost(1.8f),
                maxLife = 0.36f * scale.coerceAtMost(1.8f),
                size = 26f * scale,
                kind = ParticleKind.SHOCKWAVE,
                colorArgb = 0xFFFFD54F
            )
        )
        val count = (7 * scale).toInt().coerceIn(5, 22)
        repeat(count) { i ->
            val ang = Random.nextFloat() * 2f * PI.toFloat()
            val spd = (25f + Random.nextFloat() * 95f) * scale.coerceAtMost(1.6f)
            val isFire = i % 2 == 0
            particles.add(
                Particle(
                    x = x, y = y,
                    vx = cos(ang) * spd, vy = sin(ang) * spd,
                    life = (if (isFire) 0.38f else 0.78f) * scale.coerceAtMost(1.5f),
                    maxLife = (if (isFire) 0.38f else 0.78f) * scale.coerceAtMost(1.5f),
                    size = (if (isFire) 11f else 15f) * scale.coerceAtMost(1.8f),
                    kind = if (isFire) ParticleKind.FIRE else ParticleKind.SMOKE,
                    colorArgb = if (isFire) 0xFFFF7043 else 0xAA374151
                )
            )
        }
    }

    private fun spawnNanoSpark(x: Float, y: Float, isCore: Boolean) {
        val ang = Random.nextFloat() * 2f * PI.toFloat()
        val spd = 24f + Random.nextFloat() * 48f
        particles.add(
            Particle(
                x = x + (Random.nextFloat() - 0.5f) * 20f,
                y = y + (Random.nextFloat() - 0.5f) * 20f,
                vx = cos(ang) * spd,
                vy = sin(ang) * spd,
                life = 0.32f,
                maxLife = 0.32f,
                size = 4.5f,
                kind = ParticleKind.NANO_SPARK,
                colorArgb = if (isCore) 0xFFFB7185 else 0xFF34D399
            )
        )
    }

    private fun updateParticlesAndMarkers(dt: Float) {
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val pt = pIter.next()
            pt.life -= dt
            pt.x += pt.vx * dt
            pt.y += pt.vy * dt
            pt.vx *= 0.94f
            pt.vy *= 0.94f
            if (pt.life <= 0f) pIter.remove()
        }
        val mIter = commandMarkers.iterator()
        while (mIter.hasNext()) {
            val m = mIter.next()
            m.age += dt
            if (m.age >= 0.85f) mIter.remove()
        }
    }

    // --- CORE AI Commander ---

    private fun updateCoreAi(dt: Float) {
        val coreCmd = units.firstOrNull { it.faction == Faction.CORE && it.type == UnitType.COMMANDER } ?: return
        aiThinkTimer -= dt
        aiWaveTimer -= dt

        if (aiThinkTimer <= 0f) {
            aiThinkTimer = 2.0f

            // If idle and nothing being built, decide next construction
            if (coreCmd.buildTargetBuildingId == null) {
                val coreBuildings = buildings.filter { it.faction == Faction.CORE }
                val mexCount = coreBuildings.count { it.type == BuildingType.METAL_EXTRACTOR }
                val solarCount = coreBuildings.count { it.type == BuildingType.SOLAR_COLLECTOR }
                val plantCount = coreBuildings.count { it.type == BuildingType.VEHICLE_PLANT }
                val lltCount = coreBuildings.count { it.type == BuildingType.LASER_TOWER }

                // Check if energy is tight or needs expansion
                if (coreEconomy.energyIncome - coreEconomy.energyDrain < 15f && solarCount < 6) {
                    val sx = (coreCmd.x + (Random.nextFloat() - 0.5f) * 190f).coerceIn(1650f, WORLD_WIDTH - 90f)
                    val sy = (coreCmd.y + (Random.nextFloat() - 0.5f) * 260f).coerceIn(140f, WORLD_HEIGHT - 140f)
                    val (_, _, ok) = resolvePlacementPreview(sx, sy, BuildingType.SOLAR_COLLECTOR)
                    if (ok) placeBuildingForFaction(Faction.CORE, BuildingType.SOLAR_COLLECTOR, sx, sy)
                } else if (mexCount < 4) {
                    val nearestOpen = deposits
                        .filter { it.occupiedByBuildingId == null && it.x > 1400f }
                        .minByOrNull { hypot(it.x - coreCmd.x, it.y - coreCmd.y) }
                    if (nearestOpen != null) {
                        placeBuildingForFaction(Faction.CORE, BuildingType.METAL_EXTRACTOR, nearestOpen.x, nearestOpen.y)
                    }
                } else if (plantCount < 1) {
                    val px = (2020f + (Random.nextFloat() - 0.5f) * 120f).coerceIn(1700f, WORLD_WIDTH - 140f)
                    val py = (800f + (Random.nextFloat() - 0.5f) * 220f).coerceIn(220f, WORLD_HEIGHT - 220f)
                    val (_, _, ok) = resolvePlacementPreview(px, py, BuildingType.VEHICLE_PLANT)
                    if (ok) placeBuildingForFaction(Faction.CORE, BuildingType.VEHICLE_PLANT, px, py)
                } else if (lltCount < 3) {
                    val lx = (1820f + (Random.nextFloat() - 0.5f) * 140f).coerceIn(1550f, WORLD_WIDTH - 140f)
                    val ly = (800f + (Random.nextFloat() - 0.5f) * 440f).coerceIn(180f, WORLD_HEIGHT - 180f)
                    val (_, _, ok) = resolvePlacementPreview(lx, ly, BuildingType.LASER_TOWER)
                    if (ok) placeBuildingForFaction(Faction.CORE, BuildingType.LASER_TOWER, lx, ly)
                } else if (mexCount < 6) {
                    val nearestOpen = deposits
                        .filter { it.occupiedByBuildingId == null }
                        .minByOrNull { hypot(it.x - coreCmd.x, it.y - coreCmd.y) }
                    if (nearestOpen != null) {
                        placeBuildingForFaction(Faction.CORE, BuildingType.METAL_EXTRACTOR, nearestOpen.x, nearestOpen.y)
                    }
                }
            }

            // Keep CORE Vehicle Plant producing balanced squads
            val corePlant = buildings.firstOrNull {
                it.faction == Faction.CORE && it.type == BuildingType.VEHICLE_PLANT && it.isComplete
            }
            if (corePlant != null && corePlant.productionQueue.size < 3) {
                val roll = Random.nextFloat()
                val nextType = when {
                    roll < 0.38f -> UnitType.SCOUT
                    roll < 0.78f -> UnitType.MEDIUM_TANK
                    else -> UnitType.ARTILLERY
                }
                corePlant.productionQueue.add(nextType)
            }
        }

        // Launch attack waves periodically
        if (aiWaveTimer <= 0f) {
            aiWaveTimer = 15f
            val idleCoreArmy = units.filter {
                it.faction == Faction.CORE && it.type != UnitType.COMMANDER && it.attackTargetId == null && it.moveTargetX == null
            }
            if (idleCoreArmy.size >= 3) {
                val target = findNearestEnemyPosition(Faction.CORE, 1200f, 800f, 3000f)
                if (target != null) {
                    idleCoreArmy.forEach { u ->
                        u.moveTargetX = (target.first + (Random.nextFloat() - 0.5f) * 120f).coerceIn(40f, WORLD_WIDTH - 40f)
                        u.moveTargetY = (target.second + (Random.nextFloat() - 0.5f) * 140f).coerceIn(40f, WORLD_HEIGHT - 40f)
                    }
                }
            }
        }
    }

    private fun checkVictoryConditions() {
        val armCmdAlive = units.any { it.faction == Faction.ARM && it.type == UnitType.COMMANDER }
        val coreCmdAlive = units.any { it.faction == Faction.CORE && it.type == UnitType.COMMANDER }
        if (!coreCmdAlive && armCmdAlive) {
            outcome = GameOutcome.VICTORY
            soundEngine.play(SoundEffect.BUILD_COMPLETE, 1f)
        } else if (!armCmdAlive) {
            outcome = GameOutcome.DEFEAT
        }
    }

    private fun findNearestEnemyPosition(faction: Faction, x: Float, y: Float, maxRange: Float): Pair<Float, Float>? {
        var bestDist = maxRange
        var bestPos: Pair<Float, Float>? = null
        for (u in units) {
            if (u.faction == faction) continue
            val d = hypot(u.x - x, u.y - y)
            if (d < bestDist) {
                bestDist = d
                bestPos = u.x to u.y
            }
        }
        for (b in buildings) {
            if (b.faction == faction) continue
            val d = hypot(b.x - x, b.y - y)
            if (d < bestDist) {
                bestDist = d
                bestPos = b.x to b.y
            }
        }
        return bestPos
    }

    private fun isNearCamera(wx: Float, wy: Float): Boolean {
        val halfW = (viewportWidthPx / 2f) / _zoom.value + 140f
        val halfH = (viewportHeightPx / 2f) / _zoom.value + 140f
        return kotlin.math.abs(wx - _cameraX.value) <= halfW && kotlin.math.abs(wy - _cameraY.value) <= halfH
    }

    private fun lerpAngle(current: Float, target: Float, t: Float): Float {
        var diff = (target - current) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return current + diff * t.coerceIn(0f, 1f)
    }

    private fun publishSnapshot() {
        val selectedArmUnits = units.filter { it.faction == Faction.ARM && it.selected }
        val cmdSelected = selectedArmUnits.any { it.type == UnitType.COMMANDER }
        val selectedPlantObj = buildings.firstOrNull {
            it.id == selectedBuildingId && it.faction == Faction.ARM && it.type == BuildingType.VEHICLE_PLANT
        }?.let { it.copy(productionQueue = it.productionQueue.toMutableList()) }

        _snapshot.value = RenderSnapshot(
            tick = tickCount,
            worldWidth = WORLD_WIDTH,
            worldHeight = WORLD_HEIGHT,
            deposits = deposits.map { it.copy() },
            trees = trees.toList(),
            terrainPatches = terrainPatches.toList(),
            wreckages = wreckages.toList(),
            buildings = buildings.map { it.copy(productionQueue = it.productionQueue.toMutableList()) },
            units = units.map { it.copy() },
            projectiles = projectiles.map { it.copy() },
            particles = particles.map { it.copy() },
            nanoBeams = nanoBeams.toList(),
            commandMarkers = commandMarkers.map { it.copy() },
            selectedBuildingId = selectedBuildingId
        )

        _hudState.value = HudUiState(
            armEconomy = armEconomy,
            selectedUnitCount = selectedArmUnits.size,
            isCommanderSelected = cmdSelected,
            commanderAlive = units.any { it.faction == Faction.ARM && it.type == UnitType.COMMANDER },
            selectedPlant = selectedPlantObj,
            pendingBuildType = pendingBuildType,
            activeTool = activeTool,
            isPaused = isPaused,
            gameSpeed = gameSpeed,
            isMuted = soundEngine.isMuted,
            outcome = outcome,
            armUnitCount = units.count { it.faction == Faction.ARM },
            coreUnitCount = units.count { it.faction == Faction.CORE },
            elapsedSeconds = elapsedTime.toInt(),
            statusBanner = statusBanner
        )
    }

    override fun onCleared() {
        super.onCleared()
        loopJob?.cancel()
        soundEngine.release()
    }
}
