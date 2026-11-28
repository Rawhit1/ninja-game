package com.gojoshadow.arashi.model

enum class ActTheme(
    val actNumber: Int,
    val title: String,
    val bossName: String,
    val skyTop: Int,
    val skyBottom: Int,
    val farMountain: Int,
    val midTrees: Int,
    val accentGlow: Int,
    val moonColor: Int
) {
    CRIMSON_FOREST(
        actNumber = 1,
        title = "Act I: Crimson Prison",
        bossName = "Kurogane the Warden",
        skyTop = 0xFF1A060B.toInt(),
        skyBottom = 0xFF5C111E.toInt(),
        farMountain = 0xFF2B0912.toInt(),
        midTrees = 0xFF17050A.toInt(),
        accentGlow = 0xFFFB7185.toInt(),
        moonColor = 0xFFFFE4E6.toInt()
    ),
    CURSED_SWAMP(
        actNumber = 2,
        title = "Act II: Venom Mist",
        bossName = "Orochi Venom Weaver",
        skyTop = 0xFF041412.toInt(),
        skyBottom = 0xFF0F3D36.toInt(),
        farMountain = 0xFF082420.toInt(),
        midTrees = 0xFF041512.toInt(),
        accentGlow = 0xFF34D399.toInt(),
        moonColor = 0xFFD1FAE5.toInt()
    ),
    FROZEN_CITADEL(
        actNumber = 3,
        title = "Act III: Frozen Citadel",
        bossName = "Hyoga Frost Shogun",
        skyTop = 0xFF061024.toInt(),
        skyBottom = 0xFF163561.toInt(),
        farMountain = 0xFF0D2040.toInt(),
        midTrees = 0xFF071226.toInt(),
        accentGlow = 0xFF38BDF8.toInt(),
        moonColor = 0xFFE0F2FE.toInt()
    ),
    INFERNAL_SHRINE(
        actNumber = 4,
        title = "Act IV: Eclipse Domain",
        bossName = "Ryomen Shadow Lord",
        skyTop = 0xFF14051F.toInt(),
        skyBottom = 0xFF4B1152.toInt(),
        farMountain = 0xFF240833.toInt(),
        midTrees = 0xFF13041C.toInt(),
        accentGlow = 0xFFC084FC.toInt(),
        moonColor = 0xFFF3E8FF.toInt()
    );

    companion object {
        fun forLevel(levelNumber: Int): ActTheme {
            return when {
                levelNumber <= 25 -> CRIMSON_FOREST
                levelNumber <= 50 -> CURSED_SWAMP
                levelNumber <= 75 -> FROZEN_CITADEL
                else -> INFERNAL_SHRINE
            }
        }
    }
}

enum class PlatformType { SOLID, MOVING, CRUMBLING, ONE_WAY }

data class Platform(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val type: PlatformType = PlatformType.SOLID,
    val moveRangeX: Float = 0f,
    val moveRangeY: Float = 0f,
    val moveSpeed: Float = 1.5f,
    var currentX: Float = x,
    var currentY: Float = y,
    var prevX: Float = x,
    var prevY: Float = y,
    var crumbleTimer: Float = -1f, // >0 counting down, -2 = broken
    var respawnTimer: Float = 0f
)

enum class HazardType { SPIKES, SAW_BLADE, PENDULUM, ARROW_TRAP }

data class Hazard(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val type: HazardType,
    val moveRange: Float = 0f,
    val speed: Float = 2f,
    val facingLeft: Boolean = true,
    var phase: Float = 0f,
    var currentX: Float = x,
    var currentY: Float = y,
    var cooldown: Float = 2.2f
)

enum class EnemyType { RONIN, ARCHER, SHIELD_SAMURAI, STALKER, BOSS }

data class Enemy(
    val id: Int,
    var x: Float,
    var y: Float,
    val w: Float,
    val h: Float,
    val type: EnemyType,
    val patrolMinX: Float,
    val patrolMaxX: Float,
    var hp: Int,
    val maxHp: Int,
    var facingRight: Boolean = false,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var stateTimer: Float = 0f,
    var attackCooldown: Float = 1.2f,
    var staggerTimer: Float = 0f,
    var windupTimer: Float = 0f,
    var hasShield: Boolean = (type == EnemyType.SHIELD_SAMURAI),
    var shieldBrokenTimer: Float = 0f,
    var alert: Boolean = false,
    var bossPhase: Int = 1,
    var alive: Boolean = true
)

enum class ItemType { SHARD, SECRET_SCROLL, CHECKPOINT, EXIT_PORTAL }

data class LevelItem(
    val x: Float,
    val y: Float,
    val type: ItemType,
    var collected: Boolean = false,
    var activated: Boolean = false
)

enum class ProjectileType { RED_ORB, HOLLOW_PURPLE, ENEMY_ARROW, BOSS_SLASH }

data class Projectile(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val radius: Float,
    val type: ProjectileType,
    val fromPlayer: Boolean,
    val damage: Int,
    var life: Float = 2.5f
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var size: Float,
    val color: Int,
    var life: Float,
    val maxLife: Float
)

data class FloatingText(
    var x: Float,
    var y: Float,
    val text: String,
    val color: Int,
    var life: Float = 0.9f
)

data class LevelData(
    val levelNumber: Int,
    val act: ActTheme,
    val isBossLevel: Boolean,
    val worldWidth: Float,
    val worldHeight: Float,
    val spawnX: Float,
    val spawnY: Float,
    val platforms: List<Platform>,
    val hazards: List<Hazard>,
    val enemies: List<Enemy>,
    val items: List<LevelItem>
)

data class UpgradeState(
    val hpLevel: Int = 1,       // +1 max HP per level (base 3)
    val dashLevel: Int = 1,     // faster Blue dash cooldown
    val redLevel: Int = 1,      // stronger Red orb + faster cooldown
    val infinityLevel: Int = 1, // longer Infinity shield
    val counterLevel: Int = 1   // wider Counter shockwave & longer stun
) {
    val maxHp: Int get() = 2 + hpLevel
    val dashCooldown: Float get() = (1.6f - (dashLevel - 1) * 0.18f).coerceAtLeast(0.75f)
    val redCooldown: Float get() = (2.2f - (redLevel - 1) * 0.22f).coerceAtLeast(1.0f)
    val redDamage: Int get() = 2 + redLevel
    val infinityDuration: Float get() = 2.0f + (infinityLevel - 1) * 0.45f
    val counterRadius: Float get() = 145f + (counterLevel - 1) * 22f
    val counterStun: Float get() = 1.6f + (counterLevel - 1) * 0.35f
}

data class SaveData(
    val highestUnlockedLevel: Int = 1,
    val shards: Int = 0,
    val upgrades: UpgradeState = UpgradeState(),
    val soundEnabled: Boolean = true
)
