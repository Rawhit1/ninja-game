package com.gojoshadow.arashi.level

import com.gojoshadow.arashi.model.ActTheme
import com.gojoshadow.arashi.model.Enemy
import com.gojoshadow.arashi.model.EnemyType
import com.gojoshadow.arashi.model.Hazard
import com.gojoshadow.arashi.model.HazardType
import com.gojoshadow.arashi.model.ItemType
import com.gojoshadow.arashi.model.LevelData
import com.gojoshadow.arashi.model.LevelItem
import com.gojoshadow.arashi.model.Platform
import com.gojoshadow.arashi.model.PlatformType
import kotlin.random.Random

object LevelGenerator {

    private const val GROUND_Y = 580f
    private const val FLOOR_THICKNESS = 180f

    fun generate(levelNumber: Int): LevelData {
        val lvl = levelNumber.coerceIn(1, 100)
        val act = ActTheme.forLevel(lvl)
        val isBoss = (lvl % 25 == 0)

        if (isBoss) {
            return generateBossLevel(lvl, act)
        }

        val rng = Random(lvl * 7919 + 1337)
        val platforms = mutableListOf<Platform>()
        val hazards = mutableListOf<Hazard>()
        val enemies = mutableListOf<Enemy>()
        val items = mutableListOf<LevelItem>()
        var enemyId = 1

        // Starting safe platform
        platforms.add(Platform(0f, GROUND_Y, 460f, FLOOR_THICKNESS))
        items.add(LevelItem(240f, GROUND_Y - 40f, ItemType.SHARD))

        var curX = 460f
        // Long Ninja Arashi 2-style levels: 10 to 16 distinct segments
        val segmentCount = 10 + (lvl / 16).coerceAtMost(6)

        for (seg in 0 until segmentCount) {
            // Checkpoint every 4 segments so long levels feel fair
            if (seg > 0 && seg % 4 == 0) {
                platforms.add(Platform(curX, GROUND_Y, 320f, FLOOR_THICKNESS))
                items.add(LevelItem(curX + 160f, GROUND_Y - 56f, ItemType.CHECKPOINT))
                curX += 320f
                continue
            }

            val pattern = pickPattern(lvl, seg, rng)
            when (pattern) {
                0 -> { // Guarded Courtyard (Patrol Ronin + optional Shield Samurai + Archer perch)
                    val w = 680f + rng.nextInt(180)
                    platforms.add(Platform(curX, GROUND_Y, w, FLOOR_THICKNESS))
                    // Elevated ninja stealth perch above
                    platforms.add(Platform(curX + 140f, GROUND_Y - 170f, 220f, 26f, PlatformType.ONE_WAY))
                    items.add(LevelItem(curX + 250f, GROUND_Y - 210f, ItemType.SHARD))

                    enemies.add(
                        Enemy(
                            id = enemyId++,
                            x = curX + 220f,
                            y = GROUND_Y - 64f,
                            w = 40f,
                            h = 64f,
                            type = EnemyType.RONIN,
                            patrolMinX = curX + 80f,
                            patrolMaxX = curX + w - 90f,
                            hp = 2 + act.actNumber,
                            maxHp = 2 + act.actNumber,
                            facingRight = rng.nextBoolean()
                        )
                    )

                    if (lvl >= 3) {
                        val secondType = if (lvl >= 6 && rng.nextFloat() < 0.55f) {
                            EnemyType.SHIELD_SAMURAI
                        } else {
                            EnemyType.ARCHER
                        }
                        val ey = if (secondType == EnemyType.ARCHER) GROUND_Y - 170f - 64f else GROUND_Y - 68f
                        val ex = if (secondType == EnemyType.ARCHER) curX + 260f else curX + w - 180f
                        enemies.add(
                            Enemy(
                                id = enemyId++,
                                x = ex,
                                y = ey,
                                w = 42f,
                                h = 64f,
                                type = secondType,
                                patrolMinX = curX + 150f,
                                patrolMaxX = curX + w - 60f,
                                hp = if (secondType == EnemyType.SHIELD_SAMURAI) 4 + act.actNumber else 2 + act.actNumber,
                                maxHp = if (secondType == EnemyType.SHIELD_SAMURAI) 4 + act.actNumber else 2 + act.actNumber,
                                facingRight = false
                            )
                        )
                    }
                    curX += w
                }

                1 -> { // Spike Pit + Stepping Pillars + Saw Blade
                    platforms.add(Platform(curX, GROUND_Y, 150f, FLOOR_THICKNESS))
                    val pitWidth = 420f + (act.actNumber * 40f)
                    // Stepping stones over spikes
                    val stone1X = curX + 185f
                    val stone2X = curX + 370f
                    platforms.add(Platform(stone1X, GROUND_Y - 55f, 110f, 28f))
                    platforms.add(Platform(stone2X, GROUND_Y - 95f, 110f, 28f))
                    items.add(LevelItem(stone1X + 55f, GROUND_Y - 95f, ItemType.SHARD))
                    items.add(LevelItem(stone2X + 55f, GROUND_Y - 135f, ItemType.SHARD))

                    // Floor spikes in the pit
                    hazards.add(Hazard(curX + 150f, GROUND_Y + 40f, pitWidth, 40f, HazardType.SPIKES))
                    // Moving saw above second stone on higher levels
                    if (lvl >= 5) {
                        hazards.add(
                            Hazard(
                                x = stone1X + 40f,
                                y = GROUND_Y - 220f,
                                w = 52f,
                                h = 52f,
                                type = HazardType.SAW_BLADE,
                                moveRange = 160f,
                                speed = 2.0f + act.actNumber * 0.35f
                            )
                        )
                    }
                    curX += 150f + pitWidth
                    platforms.add(Platform(curX, GROUND_Y, 180f, FLOOR_THICKNESS))
                    curX += 180f
                }

                2 -> { // Wall-Jump Chimney + Secret Alcove
                    platforms.add(Platform(curX, GROUND_Y, 220f, FLOOR_THICKNESS))
                    // Left & Right tall walls for wall-jumping up
                    val shaftX = curX + 160f
                    val shaftW = 210f
                    platforms.add(Platform(shaftX - 40f, GROUND_Y - 380f, 40f, 380f))
                    platforms.add(Platform(shaftX + shaftW, GROUND_Y - 290f, 40f, 290f))
                    // Secret scroll alcove on top of left wall
                    platforms.add(Platform(shaftX - 160f, GROUND_Y - 380f, 120f, 28f))
                    items.add(LevelItem(shaftX - 100f, GROUND_Y - 420f, ItemType.SECRET_SCROLL))

                    // Moving saw inside shaft on Act 2+
                    if (lvl >= 8) {
                        hazards.add(
                            Hazard(
                                x = shaftX + 80f,
                                y = GROUND_Y - 210f,
                                w = 46f,
                                h = 46f,
                                type = HazardType.SAW_BLADE,
                                moveRange = 65f,
                                speed = 2.4f
                            )
                        )
                    }

                    // Exit ledge at top-right of chimney leading back down
                    val exitX = shaftX + shaftW
                    platforms.add(Platform(exitX, GROUND_Y - 290f, 240f, 36f))
                    items.add(LevelItem(exitX + 110f, GROUND_Y - 330f, ItemType.SHARD))
                    platforms.add(Platform(exitX + 240f, GROUND_Y - 140f, 180f, 28f, PlatformType.ONE_WAY))
                    platforms.add(Platform(exitX + 240f, GROUND_Y, 320f, FLOOR_THICKNESS))
                    curX = exitX + 560f
                }

                3 -> { // Crumbling Bridge over Chasm
                    platforms.add(Platform(curX, GROUND_Y, 160f, FLOOR_THICKNESS))
                    var bx = curX + 220f
                    val count = 3 + (act.actNumber / 2)
                    for (i in 0 until count) {
                        val by = GROUND_Y - (i % 2) * 45f
                        platforms.add(Platform(bx, by, 120f, 26f, PlatformType.CRUMBLING))
                        items.add(LevelItem(bx + 60f, by - 40f, ItemType.SHARD))
                        bx += 195f
                    }
                    platforms.add(Platform(bx, GROUND_Y, 220f, FLOOR_THICKNESS))
                    curX = bx + 220f
                }

                4 -> { // Moving Platform & Pendulum Blade Gauntlet
                    platforms.add(Platform(curX, GROUND_Y, 160f, FLOOR_THICKNESS))
                    val mx = curX + 210f
                    platforms.add(
                        Platform(
                            x = mx,
                            y = GROUND_Y - 60f,
                            w = 140f,
                            h = 26f,
                            type = PlatformType.MOVING,
                            moveRangeX = 180f,
                            moveSpeed = 1.6f + act.actNumber * 0.25f
                        )
                    )
                    hazards.add(
                        Hazard(
                            x = mx + 120f,
                            y = GROUND_Y - 280f,
                            w = 48f,
                            h = 48f,
                            type = HazardType.PENDULUM,
                            moveRange = 140f,
                            speed = 2.2f + act.actNumber * 0.25f
                        )
                    )
                    val endX = mx + 390f
                    platforms.add(Platform(endX, GROUND_Y, 260f, FLOOR_THICKNESS))
                    if (lvl >= 12) {
                        enemies.add(
                            Enemy(
                                id = enemyId++,
                                x = endX + 140f,
                                y = GROUND_Y - 64f,
                                w = 40f,
                                h = 64f,
                                type = EnemyType.STALKER,
                                patrolMinX = endX + 30f,
                                patrolMaxX = endX + 230f,
                                hp = 2 + act.actNumber,
                                maxHp = 2 + act.actNumber,
                                facingRight = false
                            )
                        )
                    }
                    curX = endX + 260f
                }

                else -> { // Arrow Trap Corridor + Shield Ambush
                    val w = 640f
                    platforms.add(Platform(curX, GROUND_Y, w, FLOOR_THICKNESS))
                    // Wall block with arrow trap
                    platforms.add(Platform(curX + w - 50f, GROUND_Y - 140f, 50f, 140f))
                    hazards.add(
                        Hazard(
                            x = curX + w - 56f,
                            y = GROUND_Y - 56f,
                            w = 24f,
                            h = 24f,
                            type = HazardType.ARROW_TRAP,
                            facingLeft = true,
                            cooldown = (2.4f - act.actNumber * 0.25f).coerceAtLeast(1.2f)
                        )
                    )
                    // Floor spikes in middle (jumpable)
                    hazards.add(Hazard(curX + 210f, GROUND_Y - 24f, 110f, 24f, HazardType.SPIKES))
                    // Upper safe ledge with Shield Samurai
                    platforms.add(Platform(curX + 160f, GROUND_Y - 170f, 260f, 26f, PlatformType.ONE_WAY))
                    enemies.add(
                        Enemy(
                            id = enemyId++,
                            x = curX + 290f,
                            y = GROUND_Y - 170f - 66f,
                            w = 42f,
                            h = 66f,
                            type = if (lvl >= 4) EnemyType.SHIELD_SAMURAI else EnemyType.RONIN,
                            patrolMinX = curX + 180f,
                            patrolMaxX = curX + 390f,
                            hp = 4 + act.actNumber,
                            maxHp = 4 + act.actNumber,
                            facingRight = false
                        )
                    )
                    curX += w
                }
            }
        }

        // Final Exit Portal Platform
        platforms.add(Platform(curX, GROUND_Y, 420f, FLOOR_THICKNESS))
        items.add(LevelItem(curX + 260f, GROUND_Y - 84f, ItemType.EXIT_PORTAL))

        return LevelData(
            levelNumber = lvl,
            act = act,
            isBossLevel = false,
            worldWidth = curX + 420f,
            worldHeight = 820f,
            spawnX = 120f,
            spawnY = GROUND_Y - 70f,
            platforms = platforms,
            hazards = hazards,
            enemies = enemies,
            items = items
        )
    }

    private fun pickPattern(lvl: Int, seg: Int, rng: Random): Int {
        val maxPattern = when {
            lvl <= 2 -> 3
            lvl <= 5 -> 5
            else -> 6
        }
        return (seg + rng.nextInt(maxPattern)) % maxPattern
    }

    private fun generateBossLevel(lvl: Int, act: ActTheme): LevelData {
        val arenaW = 1480f
        val platforms = listOf(
            Platform(0f, GROUND_Y, arenaW, FLOOR_THICKNESS),
            // Left & right walls to keep combat inside arena
            Platform(-40f, 120f, 40f, GROUND_Y),
            Platform(arenaW, 120f, 40f, GROUND_Y),
            // Two elevated ninja perches for dodging Boss ground waves
            Platform(220f, GROUND_Y - 165f, 220f, 26f, PlatformType.ONE_WAY),
            Platform(arenaW - 440f, GROUND_Y - 165f, 220f, 26f, PlatformType.ONE_WAY)
        )

        val bossHp = when (act.actNumber) {
            1 -> 22
            2 -> 30
            3 -> 38
            else -> 50
        }

        val boss = Enemy(
            id = 999,
            x = arenaW - 300f,
            y = GROUND_Y - 104f,
            w = 66f,
            h = 104f,
            type = EnemyType.BOSS,
            patrolMinX = 80f,
            patrolMaxX = arenaW - 140f,
            hp = bossHp,
            maxHp = bossHp,
            facingRight = false
        )

        val items = listOf(
            LevelItem(arenaW / 2f, GROUND_Y - 84f, ItemType.EXIT_PORTAL, collected = false, activated = false)
        )

        return LevelData(
            levelNumber = lvl,
            act = act,
            isBossLevel = true,
            worldWidth = arenaW,
            worldHeight = 820f,
            spawnX = 160f,
            spawnY = GROUND_Y - 70f,
            platforms = platforms,
            hazards = emptyList(),
            enemies = listOf(boss),
            items = items
        )
    }
}
