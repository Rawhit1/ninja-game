package com.gojoshadow.arashi.engine

import com.gojoshadow.arashi.audio.GameAudio
import com.gojoshadow.arashi.audio.GameAudio.Sfx
import com.gojoshadow.arashi.model.Enemy
import com.gojoshadow.arashi.model.EnemyType
import com.gojoshadow.arashi.model.FloatingText
import com.gojoshadow.arashi.model.HazardType
import com.gojoshadow.arashi.model.ItemType
import com.gojoshadow.arashi.model.LevelData
import com.gojoshadow.arashi.model.Particle
import com.gojoshadow.arashi.model.PlatformType
import com.gojoshadow.arashi.model.Projectile
import com.gojoshadow.arashi.model.ProjectileType
import com.gojoshadow.arashi.model.UpgradeState
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class InputState {
    @Volatile var left: Boolean = false
    @Volatile var right: Boolean = false
    @Volatile var jumpHeld: Boolean = false
    @Volatile var jumpJustPressed: Boolean = false
    @Volatile var slashJustPressed: Boolean = false
    @Volatile var dashJustPressed: Boolean = false
    @Volatile var redJustPressed: Boolean = false
    @Volatile var counterJustPressed: Boolean = false
    @Volatile var infinityJustPressed: Boolean = false
    @Volatile var purpleJustPressed: Boolean = false
}

class GameEngine(
    val level: LevelData,
    val upgrades: UpgradeState,
    private val audio: GameAudio,
    private val onLevelComplete: (shardsEarned: Int, scrollsFound: Int) -> Unit
) {
    // Player physics
    var px = level.spawnX
    var py = level.spawnY
    val pw = 36f
    val ph = 64f
    var pvx = 0f
    var pvy = 0f
    var facingRight = true

    var respawnX = level.spawnX
    var respawnY = level.spawnY

    var hp = upgrades.maxHp
    var maxHp = upgrades.maxHp
    var shardsEarned = 0
    var scrollsFound = 0

    // Smooth platformer feel timers
    var onGround = false
    var onWallDir = 0 // -1 left wall, 1 right wall, 0 none
    var jumpsLeft = 2
    var coyoteTimer = 0f
    var jumpBufferTimer = 0f

    // Combat & Gojo abilities
    var slashTimer = 0f
    var slashCooldown = 0f
    var dashTimer = 0f
    var dashCooldown = 0f
    var redCooldown = 0f
    var counterCooldown = 0f
    var counterWaveTimer = 0f
    var infinityTimer = 0f
    var infinityCooldown = 0f
    var hurtInvulnTimer = 0f
    var purpleCharge = 0f // 0..100
    var purpleBeamTimer = 0f

    // Juice
    var hitStopTimer = 0f
    var shakeTimer = 0f
    var shakeIntensity = 0f
    var cameraX = 0f
    var cameraY = 0f
    var animTime = 0f
    var levelFinished = false
    var isDead = false
    var deathTimer = 0f

    val projectiles = mutableListOf<Projectile>()
    val particles = mutableListOf<Particle>()
    val floatingTexts = mutableListOf<FloatingText>()

    private val slashHitIds = mutableSetOf<Int>()

    fun update(rawDt: Float, input: InputState, viewW: Float, viewH: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.033f)
        animTime += dt

        if (hitStopTimer > 0f) {
            hitStopTimer -= dt
            updateParticles(dt * 0.35f)
            return
        }

        if (shakeTimer > 0f) shakeTimer -= dt

        if (isDead) {
            deathTimer -= dt
            updateParticles(dt)
            if (deathTimer <= 0f) {
                respawnAtCheckpoint()
            }
            return
        }

        if (levelFinished) {
            updateParticles(dt)
            return
        }

        // Update timers
        if (slashTimer > 0f) slashTimer -= dt
        if (slashCooldown > 0f) slashCooldown -= dt
        if (dashTimer > 0f) dashTimer -= dt
        if (dashCooldown > 0f) dashCooldown -= dt
        if (redCooldown > 0f) redCooldown -= dt
        if (counterCooldown > 0f) counterCooldown -= dt
        if (counterWaveTimer > 0f) counterWaveTimer -= dt
        if (infinityTimer > 0f) infinityTimer -= dt
        if (infinityCooldown > 0f) infinityCooldown -= dt
        if (hurtInvulnTimer > 0f) hurtInvulnTimer -= dt
        if (purpleBeamTimer > 0f) purpleBeamTimer -= dt

        updatePlatforms(dt)
        updateHazards(dt)
        handlePlayerInput(dt, input)
        movePlayerAndCollide(dt)
        updateCombatHitboxes()
        updateEnemies(dt)
        updateProjectiles(dt)
        updateItems()
        updateParticles(dt)

        // Smooth camera follow
        val targetCamX = (px + pw / 2f - viewW * 0.38f).coerceIn(0f, (level.worldWidth - viewW).coerceAtLeast(0f))
        val targetCamY = (py + ph / 2f - viewH * 0.58f).coerceIn(-120f, (level.worldHeight - viewH).coerceAtLeast(0f))
        cameraX += (targetCamX - cameraX) * (1f - kotlin.math.exp(-10f * dt))
        cameraY += (targetCamY - cameraY) * (1f - kotlin.math.exp(-8f * dt))
    }

    private fun handlePlayerInput(dt: Float, input: InputState) {
        if (input.jumpJustPressed) {
            input.jumpJustPressed = false
            jumpBufferTimer = 0.13f
        } else if (jumpBufferTimer > 0f) {
            jumpBufferTimer -= dt
        }

        // Blue Warp Dash
        if (input.dashJustPressed) {
            input.dashJustPressed = false
            if (dashCooldown <= 0f && dashTimer <= 0f) {
                dashTimer = 0.17f
                dashCooldown = upgrades.dashCooldown
                pvx = if (facingRight) 980f else -980f
                pvy = 0f
                slashHitIds.clear()
                audio.play(Sfx.DASH)
                audio.vibrate(25)
                spawnBurst(px + pw / 2f, py + ph / 2f, 0xFF38BDF8.toInt(), 16, 260f)
            }
        }

        // Melee Slash
        if (input.slashJustPressed) {
            input.slashJustPressed = false
            if (slashCooldown <= 0f) {
                slashTimer = 0.22f
                slashCooldown = 0.26f
                slashHitIds.clear()
                audio.play(Sfx.SLASH)
            }
        }

        // Melee Counter / Guard Break Shockwave
        if (input.counterJustPressed) {
            input.counterJustPressed = false
            if (counterCooldown <= 0f) {
                counterCooldown = 2.6f
                counterWaveTimer = 0.28f
                audio.play(Sfx.COUNTER)
                audio.vibrate(40)
                triggerScreenShake(0.18f, 10f)
                executeCounterShockwave()
            }
        }

        // Red Reversal Orb
        if (input.redJustPressed) {
            input.redJustPressed = false
            if (redCooldown <= 0f) {
                redCooldown = upgrades.redCooldown
                val dir = if (facingRight) 1f else -1f
                projectiles.add(
                    Projectile(
                        x = px + pw / 2f + dir * 24f,
                        y = py + ph * 0.42f,
                        vx = dir * 720f,
                        vy = 0f,
                        radius = 16f,
                        type = ProjectileType.RED_ORB,
                        fromPlayer = true,
                        damage = upgrades.redDamage,
                        life = 1.6f
                    )
                )
                audio.play(Sfx.RED_ORB)
            }
        }

        // Infinity Barrier
        if (input.infinityJustPressed) {
            input.infinityJustPressed = false
            if (infinityCooldown <= 0f) {
                infinityTimer = upgrades.infinityDuration
                infinityCooldown = 9.0f
                floatingTexts.add(FloatingText(px, py - 20f, "INFINITY", 0xFF38BDF8.toInt()))
                audio.play(Sfx.PICKUP)
            }
        }

        // Hollow Purple Ultimate
        if (input.purpleJustPressed) {
            input.purpleJustPressed = false
            if (purpleCharge >= 100f) {
                purpleCharge = 0f
                purpleBeamTimer = 0.55f
                audio.play(Sfx.PURPLE)
                audio.vibrate(80)
                triggerScreenShake(0.45f, 18f)
                floatingTexts.add(FloatingText(px, py - 30f, "HOLLOW PURPLE!", 0xFFC084FC.toInt()))
                val dir = if (facingRight) 1f else -1f
                projectiles.add(
                    Projectile(
                        x = px + pw / 2f + dir * 30f,
                        y = py + ph * 0.45f,
                        vx = dir * 920f,
                        vy = 0f,
                        radius = 48f,
                        type = ProjectileType.HOLLOW_PURPLE,
                        fromPlayer = true,
                        damage = 16,
                        life = 1.8f
                    )
                )
            }
        }

        if (dashTimer > 0f) return

        // Horizontal movement (instant snappy response)
        val moveDir = when {
            input.left && !input.right -> -1f
            input.right && !input.left -> 1f
            else -> 0f
        }
        if (moveDir != 0f) {
            facingRight = moveDir > 0f
            val targetVx = moveDir * 390f
            pvx += (targetVx - pvx) * (1f - kotlin.math.exp(-24f * dt))
        } else {
            pvx *= kotlin.math.exp(-26f * dt)
            if (abs(pvx) < 8f) pvx = 0f
        }

        // Coyote & Jump Buffer execution
        if (onGround) {
            coyoteTimer = 0.11f
            jumpsLeft = 2
        } else if (coyoteTimer > 0f) {
            coyoteTimer -= dt
        }

        if (jumpBufferTimer > 0f) {
            if (coyoteTimer > 0f) {
                pvy = -660f
                onGround = false
                coyoteTimer = 0f
                jumpBufferTimer = 0f
                jumpsLeft = 1
                audio.play(Sfx.JUMP)
                spawnBurst(px + pw / 2f, py + ph, 0xFFCBD5E1.toInt(), 6, 110f)
            } else if (onWallDir != 0) {
                // Crisp Ninja Wall-Jump!
                pvy = -640f
                pvx = -onWallDir * 420f
                facingRight = onWallDir < 0
                jumpBufferTimer = 0f
                jumpsLeft = 1
                audio.play(Sfx.JUMP)
                spawnBurst(if (onWallDir > 0) px + pw else px, py + ph / 2f, 0xFF38BDF8.toInt(), 8, 150f)
            } else if (jumpsLeft > 0) {
                pvy = -610f
                jumpsLeft--
                jumpBufferTimer = 0f
                audio.play(Sfx.JUMP)
                spawnBurst(px + pw / 2f, py + ph, 0xFF38BDF8.toInt(), 10, 140f)
            }
        }

        // Variable jump height (short hop when releasing jump early)
        if (!input.jumpHeld && pvy < -240f) {
            pvy *= 0.65f
        }

        // Gravity & Wall-Slide
        val gravity = 1750f
        pvy += gravity * dt
        if (onWallDir != 0 && pvy > 140f && ((onWallDir < 0 && input.left) || (onWallDir > 0 && input.right))) {
            pvy = 140f // Smooth wall-slide
        }
        if (pvy > 1050f) pvy = 1050f
    }

    private fun movePlayerAndCollide(dt: Float) {
        // Move X
        px += pvx * dt
        if (px < 0f) {
            px = 0f
            pvx = 0f
        }
        if (px + pw > level.worldWidth) {
            px = level.worldWidth - pw
            pvx = 0f
        }

        onWallDir = 0
        for (plat in level.platforms) {
            if (plat.crumbleTimer == -2f || plat.type == PlatformType.ONE_WAY) continue
            if (rectsOverlap(px, py + 4f, pw, ph - 8f, plat.currentX, plat.currentY, plat.w, plat.h)) {
                if (pvx > 0f) {
                    px = plat.currentX - pw
                    onWallDir = 1
                } else if (pvx < 0f) {
                    px = plat.currentX + plat.w
                    onWallDir = -1
                }
                pvx = 0f
            }
        }

        // Move Y
        val prevBottom = py + ph
        py += pvy * dt
        onGround = false

        for (plat in level.platforms) {
            if (plat.crumbleTimer == -2f) continue
            if (plat.type == PlatformType.ONE_WAY) {
                if (pvy >= 0f && prevBottom <= plat.currentY + 12f &&
                    rectsOverlap(px + 4f, py, pw - 8f, ph, plat.currentX, plat.currentY, plat.w, plat.h)
                ) {
                    py = plat.currentY - ph
                    pvy = 0f
                    onGround = true
                    px += (plat.currentX - plat.prevX)
                }
                continue
            }

            if (rectsOverlap(px + 2f, py, pw - 4f, ph, plat.currentX, plat.currentY, plat.w, plat.h)) {
                if (pvy > 0f) {
                    py = plat.currentY - ph
                    pvy = 0f
                    onGround = true
                    px += (plat.currentX - plat.prevX)
                    if (plat.type == PlatformType.CRUMBLING && plat.crumbleTimer < 0f) {
                        plat.crumbleTimer = 0.55f
                    }
                } else if (pvy < 0f) {
                    py = plat.currentY + plat.h
                    pvy = 0f
                }
            }
        }

        // Fall into chasm
        if (py > level.worldHeight + 80f) {
            killPlayer()
        }
    }

    private fun updatePlatforms(dt: Float) {
        for (plat in level.platforms) {
            plat.prevX = plat.currentX
            plat.prevY = plat.currentY
            if (plat.type == PlatformType.MOVING) {
                plat.currentX = plat.x + sin(animTime * plat.moveSpeed) * plat.moveRangeX
                plat.currentY = plat.y + cos(animTime * plat.moveSpeed) * plat.moveRangeY
            } else if (plat.type == PlatformType.CRUMBLING) {
                if (plat.crumbleTimer > 0f) {
                    plat.crumbleTimer -= dt
                    if (plat.crumbleTimer <= 0f) {
                        plat.crumbleTimer = -2f
                        plat.respawnTimer = 2.6f
                        spawnBurst(plat.x + plat.w / 2f, plat.y + 10f, 0xFF64748B.toInt(), 10, 140f)
                    }
                } else if (plat.crumbleTimer == -2f) {
                    plat.respawnTimer -= dt
                    if (plat.respawnTimer <= 0f) {
                        plat.crumbleTimer = -1f
                    }
                }
            }
        }
    }

    private fun updateHazards(dt: Float) {
        for (h in level.hazards) {
            when (h.type) {
                HazardType.SAW_BLADE -> {
                    h.phase += dt * h.speed
                    h.currentX = h.x + sin(h.phase) * h.moveRange
                    h.currentY = h.y
                }
                HazardType.PENDULUM -> {
                    h.phase += dt * h.speed
                    h.currentX = h.x + sin(h.phase) * h.moveRange
                    h.currentY = h.y + abs(cos(h.phase)) * 65f
                }
                HazardType.ARROW_TRAP -> {
                    h.cooldown -= dt
                    if (h.cooldown <= 0f) {
                        h.cooldown = 2.1f
                        val dir = if (h.facingLeft) -1f else 1f
                        projectiles.add(
                            Projectile(
                                x = h.x + (if (h.facingLeft) -8f else h.w + 8f),
                                y = h.y + h.h / 2f,
                                vx = dir * 480f,
                                vy = 0f,
                                radius = 7f,
                                type = ProjectileType.ENEMY_ARROW,
                                fromPlayer = false,
                                damage = 1,
                                life = 2.8f
                            )
                        )
                    }
                }
                HazardType.SPIKES -> Unit
            }

            if (h.type != HazardType.ARROW_TRAP && infinityTimer <= 0f && dashTimer <= 0f) {
                if (rectsOverlap(px + 6f, py + 6f, pw - 12f, ph - 10f, h.currentX + 4f, h.currentY + 4f, h.w - 8f, h.h - 8f)) {
                    if (h.type == HazardType.SPIKES || h.type == HazardType.SAW_BLADE || h.type == HazardType.PENDULUM) {
                        damagePlayer(if (h.type == HazardType.SPIKES) 99 else 1)
                    }
                }
            }
        }
    }

    private fun updateCombatHitboxes() {
        val attacking = slashTimer > 0f || dashTimer > 0f
        if (!attacking) return

        val hx = if (dashTimer > 0f) px - 10f else if (facingRight) px + pw * 0.4f else px - 58f
        val hw = if (dashTimer > 0f) pw + 20f else 66f
        val hy = py - 4f
        val hh = ph + 8f

        for (e in level.enemies) {
            if (!e.alive || e.id in slashHitIds) continue
            if (rectsOverlap(hx, hy, hw, hh, e.x, e.y, e.w, e.h)) {
                slashHitIds.add(e.id)
                val playerCenterX = px + pw / 2f
                val enemyCenterX = e.x + e.w / 2f
                val attackingFromBehind = (e.facingRight && playerCenterX < enemyCenterX) ||
                    (!e.facingRight && playerCenterX > enemyCenterX)

                // Direct Stealth Takedown if enemy's back is turned!
                if (attackingFromBehind && e.type != EnemyType.BOSS) {
                    e.hp = 0
                    e.alive = false
                    shardsEarned += 5
                    purpleCharge = (purpleCharge + 22f).coerceAtMost(100f)
                    hitStopTimer = 0.075f
                    triggerScreenShake(0.2f, 12f)
                    audio.play(Sfx.BACKSTAB)
                    audio.vibrate(45)
                    floatingTexts.add(FloatingText(e.x, e.y - 18f, "BACKSTAB!", 0xFF38BDF8.toInt()))
                    spawnBurst(enemyCenterX, e.y + e.h / 2f, 0xFF38BDF8.toInt(), 22, 320f)
                    continue
                }

                // Shield Samurai blocks frontal hits unless guard is broken!
                if (e.hasShield && e.shieldBrokenTimer <= 0f && !attackingFromBehind) {
                    audio.play(Sfx.SHIELD_CLANG)
                    pvx = if (playerCenterX < enemyCenterX) -280f else 280f
                    floatingTexts.add(FloatingText(e.x, e.y - 16f, "SHIELDED! USE COUNTER", 0xFFFBBF24.toInt()))
                    spawnBurst(enemyCenterX, e.y + e.h / 2f, 0xFFFDE047.toInt(), 12, 220f)
                    continue
                }

                // Normal / Dash hit
                val dmg = if (dashTimer > 0f) 3 else 2
                damageEnemy(e, dmg, knockDir = if (playerCenterX < enemyCenterX) 1f else -1f)
            }
        }
    }

    private fun executeCounterShockwave() {
        val cx = px + pw / 2f
        val cy = py + ph / 2f
        val r = upgrades.counterRadius
        spawnBurst(cx, cy, 0xFF38BDF8.toInt(), 26, 360f)

        // Deflect nearby enemy arrows
        projectiles.removeAll { p ->
            !p.fromPlayer && dist(cx, cy, p.x, p.y) <= r
        }

        // Push back & guard-break all enemies in radius
        for (e in level.enemies) {
            if (!e.alive) continue
            val ex = e.x + e.w / 2f
            val ey = e.y + e.h / 2f
            if (dist(cx, cy, ex, ey) <= r) {
                val dir = if (ex >= cx) 1f else -1f
                e.vx = dir * 480f
                e.staggerTimer = upgrades.counterStun
                e.shieldBrokenTimer = upgrades.counterStun
                e.windupTimer = 0f
                floatingTexts.add(FloatingText(e.x, e.y - 20f, "GUARD BREAK!", 0xFF38BDF8.toInt()))
                damageEnemy(e, 1, knockDir = dir)
            }
        }
    }

    private fun damageEnemy(e: Enemy, dmg: Int, knockDir: Float) {
        e.hp -= dmg
        e.vx = knockDir * (if (e.type == EnemyType.BOSS) 140f else 280f)
        e.staggerTimer = if (e.type == EnemyType.BOSS) 0.12f else 0.35f
        hitStopTimer = 0.04f
        triggerScreenShake(0.12f, 7f)
        audio.play(Sfx.SLASH)
        spawnBurst(e.x + e.w / 2f, e.y + e.h / 2f, 0xFFFB7185.toInt(), 14, 240f)

        if (e.hp <= 0) {
            e.alive = false
            val reward = if (e.type == EnemyType.BOSS) 50 else 3
            shardsEarned += reward
            purpleCharge = (purpleCharge + 16f).coerceAtMost(100f)
            floatingTexts.add(FloatingText(e.x, e.y - 20f, "+$reward", 0xFF38BDF8.toInt()))
            spawnBurst(e.x + e.w / 2f, e.y + e.h / 2f, 0xFF0F172A.toInt(), 24, 300f)

            if (e.type == EnemyType.BOSS) {
                level.items.firstOrNull { it.type == ItemType.EXIT_PORTAL }?.activated = true
                floatingTexts.add(FloatingText(e.x, e.y - 45f, "BOSS DEFEATED!", 0xFFC084FC.toInt()))
            }
        }
    }

    private fun updateEnemies(dt: Float) {
        val pcx = px + pw / 2f
        val pcy = py + ph / 2f

        for (e in level.enemies) {
            if (!e.alive) continue
            if (e.staggerTimer > 0f) e.staggerTimer -= dt
            if (e.shieldBrokenTimer > 0f) e.shieldBrokenTimer -= dt
            if (e.attackCooldown > 0f) e.attackCooldown -= dt

            // Apply knockback friction
            e.x += e.vx * dt
            e.vx *= kotlin.math.exp(-12f * dt)
            e.x = e.x.coerceIn(e.patrolMinX, e.patrolMaxX)

            if (e.staggerTimer > 0f) continue

            val ecx = e.x + e.w / 2f
            val ecy = e.y + e.h / 2f
            val dx = pcx - ecx
            val dy = pcy - ecy
            val seesPlayer = abs(dy) < 160f && abs(dx) < (if (e.type == EnemyType.ARCHER) 520f else 340f) &&
                ((e.facingRight && dx > -40f) || (!e.facingRight && dx < 40f))

            if (e.type == EnemyType.BOSS) {
                updateBoss(e, dt, dx, dy)
                continue
            }

            if (seesPlayer || e.alert) {
                e.alert = true
                e.facingRight = dx >= 0f
                when (e.type) {
                    EnemyType.ARCHER -> {
                        if (e.attackCooldown <= 0f) {
                            e.attackCooldown = 1.9f
                            val dir = if (e.facingRight) 1f else -1f
                            projectiles.add(
                                Projectile(
                                    x = ecx + dir * 24f,
                                    y = ecy - 6f,
                                    vx = dir * 460f,
                                    vy = 0f,
                                    radius = 7f,
                                    type = ProjectileType.ENEMY_ARROW,
                                    fromPlayer = false,
                                    damage = 1
                                )
                            )
                        }
                    }
                    EnemyType.STALKER -> {
                        val speed = 230f
                        e.x = (e.x + (if (e.facingRight) speed else -speed) * dt).coerceIn(e.patrolMinX, e.patrolMaxX)
                    }
                    else -> {
                        val speed = if (e.type == EnemyType.SHIELD_SAMURAI) 95f else 145f
                        if (abs(dx) > 36f) {
                            e.x = (e.x + (if (e.facingRight) speed else -speed) * dt).coerceIn(e.patrolMinX, e.patrolMaxX)
                        }
                    }
                }
            } else {
                // Unaware patrol (can be sneaked up on & backstabbed!)
                val speed = 75f
                e.x += (if (e.facingRight) speed else -speed) * dt
                if (e.x <= e.patrolMinX) {
                    e.x = e.patrolMinX
                    e.facingRight = true
                } else if (e.x >= e.patrolMaxX) {
                    e.x = e.patrolMaxX
                    e.facingRight = false
                }
            }

            // Enemy contact damage
            if (infinityTimer <= 0f && dashTimer <= 0f && hurtInvulnTimer <= 0f && e.attackCooldown <= 0.4f) {
                if (rectsOverlap(px + 6f, py + 6f, pw - 12f, ph - 12f, e.x + 4f, e.y + 4f, e.w - 8f, e.h - 8f)) {
                    damagePlayer(1)
                }
            }
        }
    }

    private fun updateBoss(boss: Enemy, dt: Float, dx: Float, dy: Float) {
        if (boss.hp <= boss.maxHp / 2) boss.bossPhase = 2
        boss.facingRight = dx >= 0f
        val speed = if (boss.bossPhase == 2) 210f else 140f

        if (abs(dx) > 55f) {
            boss.x = (boss.x + (if (boss.facingRight) speed else -speed) * dt).coerceIn(boss.patrolMinX, boss.patrolMaxX)
        }

        if (boss.attackCooldown <= 0f) {
            boss.attackCooldown = if (boss.bossPhase == 2) 1.35f else 2.0f
            val dir = if (boss.facingRight) 1f else -1f
            // Boss dash + shockwave slash projectile
            boss.vx = dir * (if (boss.bossPhase == 2) 560f else 420f)
            projectiles.add(
                Projectile(
                    x = boss.x + boss.w / 2f + dir * 30f,
                    y = boss.y + boss.h * 0.55f,
                    vx = dir * 520f,
                    vy = 0f,
                    radius = 20f,
                    type = ProjectileType.BOSS_SLASH,
                    fromPlayer = false,
                    damage = 1,
                    life = 2.4f
                )
            )
            if (boss.bossPhase == 2) {
                // Diagonal upper wave in Phase 2
                projectiles.add(
                    Projectile(
                        x = boss.x + boss.w / 2f + dir * 30f,
                        y = boss.y + boss.h * 0.35f,
                        vx = dir * 480f,
                        vy = -140f,
                        radius = 16f,
                        type = ProjectileType.BOSS_SLASH,
                        fromPlayer = false,
                        damage = 1,
                        life = 2.4f
                    )
                )
            }
        }

        if (infinityTimer <= 0f && dashTimer <= 0f && hurtInvulnTimer <= 0f) {
            if (rectsOverlap(px + 6f, py + 6f, pw - 12f, ph - 12f, boss.x + 8f, boss.y + 8f, boss.w - 16f, boss.h - 16f)) {
                damagePlayer(1)
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt

            if (p.life <= 0f || p.x < -100f || p.x > level.worldWidth + 100f) {
                iter.remove()
                continue
            }

            if (p.fromPlayer) {
                var hit = false
                for (e in level.enemies) {
                    if (!e.alive) continue
                    if (rectsOverlap(p.x - p.radius, p.y - p.radius, p.radius * 2, p.radius * 2, e.x, e.y, e.w, e.h)) {
                        if (p.type == ProjectileType.RED_ORB) {
                            e.shieldBrokenTimer = 2.0f
                            damageEnemy(e, p.damage, if (p.vx >= 0f) 1f else -1f)
                            spawnBurst(p.x, p.y, 0xFFEF4444.toInt(), 20, 300f)
                            hit = true
                            break
                        } else if (p.type == ProjectileType.HOLLOW_PURPLE) {
                            e.shieldBrokenTimer = 3.0f
                            damageEnemy(e, p.damage, if (p.vx >= 0f) 1f else -1f)
                        }
                    }
                }
                if (hit) iter.remove()
            } else {
                // Enemy projectile vs player
                if (rectsOverlap(p.x - p.radius, p.y - p.radius, p.radius * 2, p.radius * 2, px, py, pw, ph)) {
                    if (infinityTimer > 0f) {
                        floatingTexts.add(FloatingText(px, py - 20f, "DEFLECTED", 0xFF38BDF8.toInt()))
                        spawnBurst(p.x, p.y, 0xFF38BDF8.toInt(), 8, 160f)
                        iter.remove()
                    } else if (dashTimer <= 0f) {
                        damagePlayer(p.damage)
                        iter.remove()
                    }
                }
            }
        }
    }

    private fun updateItems() {
        for (item in level.items) {
            if (item.collected) continue
            if (dist(px + pw / 2f, py + ph / 2f, item.x, item.y) < 46f) {
                when (item.type) {
                    ItemType.SHARD -> {
                        item.collected = true
                        shardsEarned += 2
                        purpleCharge = (purpleCharge + 10f).coerceAtMost(100f)
                        audio.play(Sfx.PICKUP)
                        spawnBurst(item.x, item.y, 0xFF38BDF8.toInt(), 10, 150f)
                    }
                    ItemType.SECRET_SCROLL -> {
                        item.collected = true
                        scrollsFound++
                        shardsEarned += 15
                        hp = maxHp
                        audio.play(Sfx.PICKUP)
                        floatingTexts.add(FloatingText(item.x, item.y - 20f, "SECRET SCROLL +15", 0xFFFACC15.toInt()))
                        spawnBurst(item.x, item.y, 0xFFFACC15.toInt(), 20, 220f)
                    }
                    ItemType.CHECKPOINT -> {
                        if (!item.activated) {
                            item.activated = true
                            respawnX = item.x - pw / 2f
                            respawnY = item.y - ph
                            hp = maxHp
                            audio.play(Sfx.PICKUP)
                            floatingTexts.add(FloatingText(item.x, item.y - 24f, "CHECKPOINT", 0xFF34D399.toInt()))
                        }
                    }
                    ItemType.EXIT_PORTAL -> {
                        val bossAlive = level.isBossLevel && level.enemies.any { it.alive && it.type == EnemyType.BOSS }
                        if (!bossAlive) {
                            levelFinished = true
                            audio.play(Sfx.PICKUP)
                            onLevelComplete(shardsEarned + 10 + level.act.actNumber * 5, scrollsFound)
                        }
                    }
                }
            }
        }
    }

    private fun damagePlayer(amount: Int) {
        if (hurtInvulnTimer > 0f || infinityTimer > 0f) return
        hp -= amount
        hurtInvulnTimer = 0.85f
        audio.play(Sfx.HURT)
        audio.vibrate(60)
        triggerScreenShake(0.25f, 14f)
        spawnBurst(px + pw / 2f, py + ph / 2f, 0xFFEF4444.toInt(), 18, 250f)

        if (hp <= 0) {
            killPlayer()
        } else {
            pvy = -320f
        }
    }

    private fun killPlayer() {
        if (isDead) return
        isDead = true
        deathTimer = 0.7f
        hp = 0
        audio.play(Sfx.HURT)
        audio.vibrate(90)
        spawnBurst(px + pw / 2f, py + ph / 2f, 0xFF38BDF8.toInt(), 28, 320f)
    }

    private fun respawnAtCheckpoint() {
        isDead = false
        px = respawnX
        py = respawnY
        pvx = 0f
        pvy = 0f
        hp = maxHp
        hurtInvulnTimer = 1.0f
        projectiles.clear()
    }

    private fun triggerScreenShake(dur: Float, intensity: Float) {
        shakeTimer = dur
        shakeIntensity = intensity
    }

    private fun spawnBurst(x: Float, y: Float, color: Int, count: Int, maxSpeed: Float) {
        for (i in 0 until count) {
            val angle = Random.nextFloat() * 6.283f
            val speed = Random.nextFloat() * maxSpeed
            val life = 0.25f + Random.nextFloat() * 0.35f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 40f,
                    size = 3f + Random.nextFloat() * 5f,
                    color = color,
                    life = life,
                    maxLife = life
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy += 420f * dt
            p.life -= dt
            if (p.life <= 0f) pIter.remove()
        }

        val tIter = floatingTexts.iterator()
        while (tIter.hasNext()) {
            val t = tIter.next()
            t.y -= 45f * dt
            t.life -= dt
            if (t.life <= 0f) tIter.remove()
        }
    }

    private fun rectsOverlap(ax: Float, ay: Float, aw: Float, ah: Float, bx: Float, by: Float, bw: Float, bh: Float): Boolean {
        return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by
    }

    private fun dist(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x1 - x2
        val dy = y1 - y2
        return sqrt(dx * dx + dy * dy)
    }
}
