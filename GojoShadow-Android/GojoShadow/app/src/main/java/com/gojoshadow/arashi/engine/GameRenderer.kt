package com.gojoshadow.arashi.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import com.gojoshadow.arashi.model.Enemy
import com.gojoshadow.arashi.model.EnemyType
import com.gojoshadow.arashi.model.HazardType
import com.gojoshadow.arashi.model.ItemType
import com.gojoshadow.arashi.model.PlatformType
import com.gojoshadow.arashi.model.ProjectileType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class TouchButton(
    val id: String,
    val label: String,
    var cx: Float,
    var cy: Float,
    var radius: Float,
    var pressed: Boolean = false
)

class GameRenderer {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val path = Path()
    private var cachedSkyShader: LinearGradient? = null
    private var cachedAct = -1
    private var cachedH = 0f

    fun render(canvas: Canvas, engine: GameEngine, buttons: List<TouchButton>) {
        val w = canvas.width.toFloat()
        val h = canvas.height.toFloat()
        val scale = h / 720f
        val viewW = w / scale
        val viewH = 720f

        drawBackground(canvas, engine, w, h)

        canvas.save()
        canvas.scale(scale, scale)

        // Screen shake
        var shakeX = 0f
        var shakeY = 0f
        if (engine.shakeTimer > 0f) {
            shakeX = (Random.nextFloat() - 0.5f) * 2f * engine.shakeIntensity
            shakeY = (Random.nextFloat() - 0.5f) * 2f * engine.shakeIntensity
        }
        canvas.translate(-engine.cameraX + shakeX, -engine.cameraY + shakeY)

        drawPlatforms(canvas, engine, viewW)
        drawHazards(canvas, engine)
        drawItems(canvas, engine)
        drawEnemies(canvas, engine)
        if (!engine.isDead) {
            drawGojoPlayer(canvas, engine)
        }
        drawProjectiles(canvas, engine)
        drawParticles(canvas, engine)
        drawFloatingTexts(canvas, engine)

        canvas.restore()

        drawTopHud(canvas, engine, w, scale)
        drawTouchControls(canvas, engine, buttons, scale)
    }

    private fun drawBackground(canvas: Canvas, engine: GameEngine, w: Float, h: Float) {
        val act = engine.level.act
        if (cachedSkyShader == null || cachedAct != act.actNumber || cachedH != h) {
            cachedSkyShader = LinearGradient(
                0f, 0f, 0f, h,
                act.skyTop, act.skyBottom, Shader.TileMode.CLAMP
            )
            cachedAct = act.actNumber
            cachedH = h
        }
        paint.shader = cachedSkyShader
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        // Glowing Moon / Eclipse
        val moonX = w * 0.76f - engine.cameraX * 0.03f
        val moonY = h * 0.24f
        val moonR = h * 0.14f
        paint.color = act.accentGlow
        paint.alpha = 55
        canvas.drawCircle(moonX, moonY, moonR * 1.45f, paint)
        paint.alpha = 230
        paint.color = act.moonColor
        canvas.drawCircle(moonX, moonY, moonR, paint)
        paint.alpha = 255

        // Parallax Far Mountains
        paint.color = act.farMountain
        path.reset()
        path.moveTo(0f, h)
        val mOffset = -(engine.cameraX * 0.12f) % 420f
        var mx = mOffset - 420f
        while (mx < w + 420f) {
            path.lineTo(mx, h * 0.72f)
            path.lineTo(mx + 140f, h * 0.48f)
            path.lineTo(mx + 290f, h * 0.66f)
            path.lineTo(mx + 420f, h * 0.45f)
            mx += 420f
        }
        path.lineTo(w, h)
        path.close()
        canvas.drawPath(path, paint)

        // Parallax Mid Bamboo / Ruins Silhouettes
        paint.color = act.midTrees
        val tOffset = -(engine.cameraX * 0.28f) % 180f
        var tx = tOffset - 180f
        while (tx < w + 180f) {
            canvas.drawRect(tx + 20f, h * 0.35f, tx + 32f, h, paint)
            canvas.drawRect(tx + 95f, h * 0.44f, tx + 104f, h, paint)
            tx += 180f
        }
    }

    private fun drawPlatforms(canvas: Canvas, engine: GameEngine, viewW: Float) {
        val act = engine.level.act
        for (p in engine.level.platforms) {
            if (p.crumbleTimer == -2f) continue
            if (p.currentX + p.w < engine.cameraX - 80f || p.currentX > engine.cameraX + viewW + 80f) continue

            val jitterX = if (p.crumbleTimer > 0f) (Random.nextFloat() - 0.5f) * 6f else 0f
            val px = p.currentX + jitterX
            val py = p.currentY

            paint.color = 0xFF07090E.toInt()
            canvas.drawRect(px, py, px + p.w, py + p.h, paint)

            // Crisp top rim highlight
            paint.color = when (p.type) {
                PlatformType.MOVING -> 0xFF38BDF8.toInt()
                PlatformType.CRUMBLING -> 0xFFF59E0B.toInt()
                PlatformType.ONE_WAY -> act.accentGlow
                PlatformType.SOLID -> 0xFF1E293B.toInt()
            }
            canvas.drawRect(px, py, px + p.w, py + 4f, paint)
        }
    }

    private fun drawHazards(canvas: Canvas, engine: GameEngine) {
        for (hz in engine.level.hazards) {
            when (hz.type) {
                HazardType.SPIKES -> {
                    paint.color = 0xFF07090E.toInt()
                    val count = (hz.w / 18f).toInt().coerceAtLeast(1)
                    val step = hz.w / count
                    path.reset()
                    for (i in 0 until count) {
                        val sx = hz.currentX + i * step
                        path.moveTo(sx, hz.currentY + hz.h)
                        path.lineTo(sx + step / 2f, hz.currentY)
                        path.lineTo(sx + step, hz.currentY + hz.h)
                    }
                    path.close()
                    canvas.drawPath(path, paint)
                    // Metallic tip glint
                    paint.color = 0xFFFB7185.toInt()
                    for (i in 0 until count) {
                        val sx = hz.currentX + i * step + step / 2f
                        canvas.drawCircle(sx, hz.currentY + 3f, 2.2f, paint)
                    }
                }
                HazardType.SAW_BLADE, HazardType.PENDULUM -> {
                    val cx = hz.currentX + hz.w / 2f
                    val cy = hz.currentY + hz.h / 2f
                    val r = hz.w / 2f
                    if (hz.type == HazardType.PENDULUM) {
                        paint.color = 0xFF334155.toInt()
                        paint.strokeWidth = 3f
                        canvas.drawLine(hz.x + hz.w / 2f, hz.y - 120f, cx, cy, paint)
                    }
                    paint.color = 0xFF090D16.toInt()
                    canvas.drawCircle(cx, cy, r, paint)
                    paint.color = 0xFFEF4444.toInt()
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 3f
                    canvas.drawCircle(cx, cy, r - 3f, paint)
                    paint.style = Paint.Style.FILL
                    // Rotating teeth
                    val rot = engine.animTime * 9f
                    for (i in 0 until 8) {
                        val a = rot + i * 0.785f
                        canvas.drawCircle(cx + cos(a) * r, cy + sin(a) * r, 4f, paint)
                    }
                }
                HazardType.ARROW_TRAP -> {
                    paint.color = 0xFF0F172A.toInt()
                    canvas.drawRect(hz.currentX, hz.currentY, hz.currentX + hz.w, hz.currentY + hz.h, paint)
                    paint.color = 0xFFEF4444.toInt()
                    canvas.drawCircle(hz.currentX + hz.w / 2f, hz.currentY + hz.h / 2f, 4f, paint)
                }
            }
        }
    }

    private fun drawItems(canvas: Canvas, engine: GameEngine) {
        for (item in engine.level.items) {
            if (item.collected) continue
            val bob = sin(engine.animTime * 4f + item.x * 0.01f) * 5f
            when (item.type) {
                ItemType.SHARD -> {
                    paint.color = 0xFF38BDF8.toInt()
                    path.reset()
                    path.moveTo(item.x, item.y - 12f + bob)
                    path.lineTo(item.x + 9f, item.y + bob)
                    path.lineTo(item.x, item.y + 12f + bob)
                    path.lineTo(item.x - 9f, item.y + bob)
                    path.close()
                    canvas.drawPath(path, paint)
                }
                ItemType.SECRET_SCROLL -> {
                    paint.color = 0xFFFACC15.toInt()
                    canvas.drawRoundRect(
                        RectF(item.x - 14f, item.y - 10f + bob, item.x + 14f, item.y + 10f + bob),
                        5f, 5f, paint
                    )
                }
                ItemType.CHECKPOINT -> {
                    paint.color = 0xFF090D16.toInt()
                    canvas.drawRect(item.x - 4f, item.y - 10f, item.x + 4f, item.y + 56f, paint)
                    paint.color = if (item.activated) 0xFF34D399.toInt() else 0xFF64748B.toInt()
                    canvas.drawCircle(item.x, item.y - 14f, 13f, paint)
                }
                ItemType.EXIT_PORTAL -> {
                    val bossAlive = engine.level.isBossLevel &&
                        engine.level.enemies.any { it.alive && it.type == EnemyType.BOSS }
                    paint.color = if (bossAlive) 0xFFEF4444.toInt() else 0xFFC084FC.toInt()
                    paint.alpha = 90
                    canvas.drawCircle(item.x, item.y, 44f + sin(engine.animTime * 5f) * 4f, paint)
                    paint.alpha = 255
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 5f
                    canvas.drawCircle(item.x, item.y, 32f, paint)
                    paint.style = Paint.Style.FILL
                }
            }
        }
    }

    private fun drawGojoPlayer(canvas: Canvas, engine: GameEngine) {
        val x = engine.px
        val y = engine.py
        val w = engine.pw
        val h = engine.ph
        val dir = if (engine.facingRight) 1f else -1f
        val cx = x + w / 2f

        // Infinity Barrier Aura
        if (engine.infinityTimer > 0f) {
            paint.color = 0xFF38BDF8.toInt()
            paint.alpha = 70
            canvas.drawCircle(cx, y + h / 2f, 50f, paint)
            paint.alpha = 255
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            canvas.drawCircle(cx, y + h / 2f, 50f, paint)
            paint.style = Paint.Style.FILL
        }

        // Counter Shockwave Ring
        if (engine.counterWaveTimer > 0f) {
            val progress = 1f - (engine.counterWaveTimer / 0.28f)
            paint.color = 0xFF38BDF8.toInt()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 5f
            paint.alpha = ((1f - progress) * 255).toInt()
            canvas.drawCircle(cx, y + h / 2f, engine.upgrades.counterRadius * progress, paint)
            paint.alpha = 255
            paint.style = Paint.Style.FILL
        }

        // Blink when hurt
        if (engine.hurtInvulnTimer > 0f && ((engine.animTime * 20).toInt() % 2 == 0)) return

        // Flowing Gojo Coat / Scarf
        paint.color = 0xFF05070B.toInt()
        path.reset()
        val wave = sin(engine.animTime * 12f) * 6f
        path.moveTo(cx, y + 22f)
        path.lineTo(cx - dir * (24f + abs(engine.pvx) * 0.03f), y + 44f + wave)
        path.lineTo(cx - dir * 10f, y + 54f)
        path.close()
        canvas.drawPath(path, paint)

        // Body silhouette
        canvas.drawRoundRect(RectF(x + 6f, y + 18f, x + w - 6f, y + h), 8f, 8f, paint)

        // Head
        canvas.drawCircle(cx, y + 14f, 12f, paint)

        // Iconic Gojo Spiky White Hair
        paint.color = 0xFFF8FAFC.toInt()
        path.reset()
        path.moveTo(cx - 12f, y + 10f)
        path.lineTo(cx - 15f, y - 2f)
        path.lineTo(cx - 5f, y + 3f)
        path.lineTo(cx, y - 6f)
        path.lineTo(cx + 6f, y + 3f)
        path.lineTo(cx + 15f, y - 1f)
        path.lineTo(cx + 12f, y + 10f)
        path.close()
        canvas.drawPath(path, paint)

        // Black Blindfold
        paint.color = 0xFF020617.toInt()
        canvas.drawRect(cx - 11f, y + 9f, cx + 11f, y + 15f, paint)

        // Six Eyes Cyan Glow (shines during dash, infinity, or ultimate!)
        if (engine.infinityTimer > 0f || engine.dashTimer > 0f || engine.purpleBeamTimer > 0f) {
            paint.color = 0xFF38BDF8.toInt()
            canvas.drawCircle(cx + dir * 5f, y + 12f, 3.2f, paint)
        }

        // Melee Slash Arc
        if (engine.slashTimer > 0f) {
            paint.color = 0xFF38BDF8.toInt()
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 6f
            val arcRect = if (engine.facingRight) {
                RectF(cx - 10f, y - 4f, cx + 68f, y + h + 4f)
            } else {
                RectF(cx - 68f, y - 4f, cx + 10f, y + h + 4f)
            }
            canvas.drawArc(arcRect, if (engine.facingRight) -65f else 115f, 130f, false, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawEnemies(canvas: Canvas, engine: GameEngine) {
        for (e in engine.level.enemies) {
            if (!e.alive) continue
            val dir = if (e.facingRight) 1f else -1f
            val cx = e.x + e.w / 2f

            // Silhouette body
            paint.color = if (e.staggerTimer > 0f) 0xFF475569.toInt() else 0xFF07090E.toInt()
            canvas.drawRoundRect(RectF(e.x, e.y + 14f, e.x + e.w, e.y + e.h), 8f, 8f, paint)
            canvas.drawCircle(cx, e.y + 12f, if (e.type == EnemyType.BOSS) 20f else 11f, paint)

            // Boss horns / Samurai helmet crest
            if (e.type == EnemyType.BOSS) {
                paint.color = 0xFFC084FC.toInt()
                canvas.drawLine(cx - 12f, e.y + 2f, cx - 26f, e.y - 18f, paint)
                canvas.drawLine(cx + 12f, e.y + 2f, cx + 26f, e.y - 18f, paint)
            }

            // Glowing Enemy Eyes (shows facing direction clearly for Backstabs!)
            paint.color = when (e.type) {
                EnemyType.BOSS -> 0xFFC084FC.toInt()
                EnemyType.SHIELD_SAMURAI -> 0xFFFBBF24.toInt()
                else -> 0xFFEF4444.toInt()
            }
            canvas.drawCircle(cx + dir * (e.w * 0.22f), e.y + 11f, 3.2f, paint)

            // Frontal Shield on Shield Samurai
            if (e.hasShield && e.shieldBrokenTimer <= 0f) {
                paint.color = 0xFFFBBF24.toInt()
                val sx = if (e.facingRight) e.x + e.w + 2f else e.x - 8f
                canvas.drawRect(sx, e.y + 12f, sx + 6f, e.y + e.h - 4f, paint)
            }

            // Enemy HP Bar
            if (e.hp < e.maxHp && e.type != EnemyType.BOSS) {
                val ratio = e.hp.toFloat() / e.maxHp.toFloat()
                paint.color = 0xFF1E293B.toInt()
                canvas.drawRect(e.x, e.y - 10f, e.x + e.w, e.y - 5f, paint)
                paint.color = 0xFFEF4444.toInt()
                canvas.drawRect(e.x, e.y - 10f, e.x + e.w * ratio, e.y - 5f, paint)
            }
        }
    }

    private fun drawProjectiles(canvas: Canvas, engine: GameEngine) {
        for (p in engine.projectiles) {
            when (p.type) {
                ProjectileType.RED_ORB -> {
                    paint.color = 0xFFEF4444.toInt()
                    paint.alpha = 90
                    canvas.drawCircle(p.x, p.y, p.radius * 1.6f, paint)
                    paint.alpha = 255
                    canvas.drawCircle(p.x, p.y, p.radius, paint)
                    paint.color = Color.WHITE
                    canvas.drawCircle(p.x, p.y, p.radius * 0.4f, paint)
                }
                ProjectileType.HOLLOW_PURPLE -> {
                    paint.color = 0xFFA855F7.toInt()
                    paint.alpha = 110
                    canvas.drawCircle(p.x, p.y, p.radius * 1.45f, paint)
                    paint.alpha = 255
                    canvas.drawCircle(p.x, p.y, p.radius, paint)
                    paint.color = 0xFFE9D5FF.toInt()
                    canvas.drawCircle(p.x, p.y, p.radius * 0.45f, paint)
                }
                ProjectileType.ENEMY_ARROW -> {
                    paint.color = 0xFFFCA5A5.toInt()
                    paint.strokeWidth = 3.5f
                    val dir = if (p.vx >= 0f) 1f else -1f
                    canvas.drawLine(p.x - dir * 14f, p.y, p.x + dir * 10f, p.y, paint)
                }
                ProjectileType.BOSS_SLASH -> {
                    paint.color = 0xFFC084FC.toInt()
                    canvas.drawCircle(p.x, p.y, p.radius, paint)
                }
            }
        }
    }

    private fun drawParticles(canvas: Canvas, engine: GameEngine) {
        for (pt in engine.particles) {
            paint.color = pt.color
            paint.alpha = ((pt.life / pt.maxLife) * 255).toInt().coerceIn(0, 255)
            canvas.drawCircle(pt.x, pt.y, pt.size, paint)
        }
        paint.alpha = 255
    }

    private fun drawFloatingTexts(canvas: Canvas, engine: GameEngine) {
        textPaint.textSize = 20f
        textPaint.isFakeBoldText = true
        for (ft in engine.floatingTexts) {
            textPaint.color = ft.color
            textPaint.alpha = (ft.life * 280).toInt().coerceIn(0, 255)
            canvas.drawText(ft.text, ft.x, ft.y, textPaint)
        }
        textPaint.alpha = 255
    }

    private fun drawTopHud(canvas: Canvas, engine: GameEngine, w: Float, scale: Float) {
        val pad = 22f * scale
        // HP Hearts / Bars
        for (i in 0 until engine.maxHp) {
            paint.color = if (i < engine.hp) 0xFFEF4444.toInt() else 0xFF334155.toInt()
            canvas.drawRoundRect(
                RectF(pad + i * 32f * scale, pad, pad + (i * 32f + 24f) * scale, pad + 16f * scale),
                4f * scale, 4f * scale, paint
            )
        }

        // Hollow Purple Charge Bar
        val barW = 160f * scale
        val barY = pad + 24f * scale
        paint.color = 0xFF1E293B.toInt()
        canvas.drawRoundRect(RectF(pad, barY, pad + barW, barY + 10f * scale), 5f, 5f, paint)
        paint.color = if (engine.purpleCharge >= 100f) 0xFFC084FC.toInt() else 0xFF38BDF8.toInt()
        canvas.drawRoundRect(RectF(pad, barY, pad + barW * (engine.purpleCharge / 100f), barY + 10f * scale), 5f, 5f, paint)

        // Level & Shards
        textPaint.color = Color.WHITE
        textPaint.textSize = 16f * scale
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            "${engine.level.act.title} • Level ${engine.level.levelNumber}/100",
            w / 2f, pad + 16f * scale, textPaint
        )

        textPaint.color = 0xFF38BDF8.toInt()
        canvas.drawText("Shards: ${engine.shardsEarned}", w - 130f * scale, pad + 16f * scale, textPaint)

        // Boss HP Bar
        val boss = engine.level.enemies.firstOrNull { it.type == EnemyType.BOSS && it.alive }
        if (boss != null) {
            val bw = w * 0.44f
            val bx = (w - bw) / 2f
            val by = pad + 36f * scale
            paint.color = 0xFF1E293B.toInt()
            canvas.drawRoundRect(RectF(bx, by, bx + bw, by + 14f * scale), 6f, 6f, paint)
            paint.color = 0xFFC084FC.toInt()
            canvas.drawRoundRect(RectF(bx, by, bx + bw * (boss.hp.toFloat() / boss.maxHp), by + 14f * scale), 6f, 6f, paint)
            textPaint.color = Color.WHITE
            textPaint.textSize = 13f * scale
            canvas.drawText(engine.level.act.bossName, w / 2f, by + 30f * scale, textPaint)
        }
    }

    private fun drawTouchControls(canvas: Canvas, engine: GameEngine, buttons: List<TouchButton>, scale: Float) {
        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 13f * scale

        for (b in buttons) {
            val cdRatio = when (b.id) {
                "DASH" -> (engine.dashCooldown / engine.upgrades.dashCooldown).coerceIn(0f, 1f)
                "RED" -> (engine.redCooldown / engine.upgrades.redCooldown).coerceIn(0f, 1f)
                "CTR" -> (engine.counterCooldown / 2.6f).coerceIn(0f, 1f)
                "INF" -> (engine.infinityCooldown / 9.0f).coerceIn(0f, 1f)
                "PURP" -> if (engine.purpleCharge >= 100f) 0f else 1f - (engine.purpleCharge / 100f)
                else -> 0f
            }

            paint.color = when {
                b.id == "PURP" && engine.purpleCharge >= 100f -> 0xFFA855F7.toInt()
                b.pressed -> 0xFF38BDF8.toInt()
                else -> 0xFF0F172A.toInt()
            }
            paint.alpha = if (b.pressed) 210 else 145
            canvas.drawCircle(b.cx, b.cy, b.radius, paint)

            // Border
            paint.alpha = 220
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f * scale
            paint.color = if (cdRatio > 0f) 0xFF475569.toInt() else 0xFF38BDF8.toInt()
            canvas.drawCircle(b.cx, b.cy, b.radius, paint)
            paint.style = Paint.Style.FILL

            // Cooldown sweep
            if (cdRatio > 0f) {
                paint.color = 0xAA000000.toInt()
                canvas.drawArc(
                    RectF(b.cx - b.radius, b.cy - b.radius, b.cx + b.radius, b.cy + b.radius),
                    -90f, 360f * cdRatio, true, paint
                )
            }

            textPaint.color = Color.WHITE
            canvas.drawText(b.label, b.cx, b.cy + 5f * scale, textPaint)
        }
    }
}
