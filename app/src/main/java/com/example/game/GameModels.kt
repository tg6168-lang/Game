package com.example.game

import androidx.compose.runtime.Immutable

enum class Faction {
    ARM,  // Player (Blue)
    CORE  // AI Enemy (Red)
}

enum class BuildingType(
    val titleVi: String,
    val shortLabel: String,
    val metalCost: Float,
    val energyCost: Float,
    val buildTimeSec: Float,
    val maxHp: Float,
    val radius: Float,
    val metalProd: Float,
    val energyProd: Float,
    val energyDrain: Float
) {
    METAL_EXTRACTOR(
        titleVi = "Mỏ Kim Loại",
        shortLabel = "MEX",
        metalCost = 55f,
        energyCost = 450f,
        buildTimeSec = 4.5f,
        maxHp = 340f,
        radius = 24f,
        metalProd = 3.0f, // Overridden by deposit richness
        energyProd = 0f,
        energyDrain = 3.0f
    ),
    SOLAR_COLLECTOR(
        titleVi = "Pin Mặt Trời",
        shortLabel = "SOLAR",
        metalCost = 120f,
        energyCost = 0f,
        buildTimeSec = 5.0f,
        maxHp = 440f,
        radius = 28f,
        metalProd = 0f,
        energyProd = 22f,
        energyDrain = 0f
    ),
    VEHICLE_PLANT(
        titleVi = "Nhà Máy Xe",
        shortLabel = "PLANT",
        metalCost = 420f,
        energyCost = 750f,
        buildTimeSec = 9.5f,
        maxHp = 1450f,
        radius = 46f,
        metalProd = 0f,
        energyProd = 0f,
        energyDrain = 0f
    ),
    LASER_TOWER(
        titleVi = "Tháp Laser",
        shortLabel = "LLT",
        metalCost = 175f,
        energyCost = 520f,
        buildTimeSec = 5.5f,
        maxHp = 680f,
        radius = 22f,
        metalProd = 0f,
        energyProd = 0f,
        energyDrain = 4.0f
    )
}

enum class UnitType(
    val titleVi: String,
    val shortLabel: String,
    val metalCost: Float,
    val energyCost: Float,
    val buildTimeSec: Float,
    val maxHp: Float,
    val speed: Float,
    val range: Float,
    val damage: Float,
    val cooldownSec: Float,
    val splashRadius: Float,
    val radius: Float
) {
    COMMANDER(
        titleVi = "Chỉ Huy",
        shortLabel = "COM",
        metalCost = 0f,
        energyCost = 0f,
        buildTimeSec = 0f,
        maxHp = 2800f,
        speed = 88f,
        range = 215f,
        damage = 34f,
        cooldownSec = 0.62f,
        splashRadius = 0f,
        radius = 20f
    ),
    SCOUT(
        titleVi = "Xe Trinh Sát",
        shortLabel = "SCOUT",
        metalCost = 65f,
        energyCost = 320f,
        buildTimeSec = 3.2f,
        maxHp = 165f,
        speed = 175f,
        range = 155f,
        damage = 13f,
        cooldownSec = 0.45f,
        splashRadius = 0f,
        radius = 12f
    ),
    MEDIUM_TANK(
        titleVi = "Xe Tăng Trung",
        shortLabel = "TANK",
        metalCost = 195f,
        energyCost = 880f,
        buildTimeSec = 5.5f,
        maxHp = 540f,
        speed = 96f,
        range = 205f,
        damage = 46f,
        cooldownSec = 1.15f,
        splashRadius = 14f,
        radius = 16f
    ),
    ARTILLERY(
        titleVi = "Pháo Tầm Xa",
        shortLabel = "ARTY",
        metalCost = 280f,
        energyCost = 1350f,
        buildTimeSec = 7.2f,
        maxHp = 350f,
        speed = 68f,
        range = 385f,
        damage = 98f,
        cooldownSec = 2.65f,
        splashRadius = 56f,
        radius = 17f
    )
}

@Immutable
data class EconomyState(
    val metal: Float = 650f,
    val metalMax: Float = 1000f,
    val metalIncome: Float = 0f,
    val metalDrain: Float = 0f,
    val energy: Float = 850f,
    val energyMax: Float = 1000f,
    val energyIncome: Float = 0f,
    val energyDrain: Float = 0f
)

data class MetalDeposit(
    val id: Int,
    val x: Float,
    val y: Float,
    val richness: Float,
    var occupiedByBuildingId: Int? = null
)

data class TreeCluster(
    val x: Float,
    val y: Float,
    val radius: Float,
    val seed: Int
)

data class TerrainPatch(
    val x: Float,
    val y: Float,
    val rx: Float,
    val ry: Float,
    val angle: Float,
    val isCrater: Boolean
)

data class GameBuilding(
    val id: Int,
    val faction: Faction,
    val type: BuildingType,
    val x: Float,
    val y: Float,
    var hp: Float,
    val maxHp: Float,
    var buildProgress: Float, // 0f..1f
    val depositId: Int? = null,
    val metalRichness: Float = type.metalProd,
    var turretAngle: Float = 0f,
    var cooldown: Float = 0f,
    var spinPhase: Float = 0f,
    val productionQueue: MutableList<UnitType> = mutableListOf(),
    var productionProgress: Float = 0f,
    var repeatProduction: Boolean = false
) {
    val isComplete: Boolean get() = buildProgress >= 0.999f
}

data class GameUnit(
    val id: Int,
    val faction: Faction,
    val type: UnitType,
    var x: Float,
    var y: Float,
    var angle: Float,
    var turretAngle: Float,
    var hp: Float,
    val maxHp: Float,
    var moveTargetX: Float? = null,
    var moveTargetY: Float? = null,
    var attackTargetId: Int? = null,
    var buildTargetBuildingId: Int? = null,
    var cooldown: Float = 0f,
    var selected: Boolean = false,
    var walkPhase: Float = 0f
)

enum class ProjectileKind {
    LASER_BLUE,
    LASER_RED,
    LIGHT_BULLET,
    TANK_SHELL,
    ARTILLERY_SHELL
}

data class Projectile(
    val id: Int,
    val faction: Faction,
    val kind: ProjectileKind,
    val startX: Float,
    val startY: Float,
    var x: Float,
    var y: Float,
    val targetX: Float,
    val targetY: Float,
    val vx: Float,
    val vy: Float,
    val damage: Float,
    val splashRadius: Float,
    var age: Float = 0f,
    val maxLife: Float
)

enum class ParticleKind {
    FIRE,
    SMOKE,
    SPARK,
    SHOCKWAVE,
    NANO_SPARK
}

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val size: Float,
    val kind: ParticleKind,
    val colorArgb: Long
)

data class Wreckage(
    val id: Int,
    val x: Float,
    val y: Float,
    val angle: Float,
    val radius: Float,
    val isBuilding: Boolean,
    val metalValue: Float
)

data class NanoBeam(
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
    val isCore: Boolean
)

data class CommandMarker(
    val x: Float,
    val y: Float,
    val isAttack: Boolean,
    var age: Float = 0f
)

enum class GameOutcome {
    PLAYING,
    VICTORY,
    DEFEAT
}

enum class InteractionTool {
    SELECT_AND_ORDER,
    PAN_CAMERA
}
