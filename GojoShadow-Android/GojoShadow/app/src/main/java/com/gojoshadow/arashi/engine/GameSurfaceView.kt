package com.gojoshadow.arashi.engine

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import kotlin.math.sqrt

class GameSurfaceView(
    context: Context,
    private val engine: GameEngine
) : SurfaceView(context), SurfaceHolder.Callback {

    private val renderer = GameRenderer()
    private val input = InputState()
    private var renderThread: Thread? = null
    @Volatile private var running = false
    @Volatile var paused = false

    private val buttons = mutableListOf<TouchButton>()
    private val activePointers = mutableMapOf<Int, String>()

    init {
        holder.addCallback(this)
        isFocusable = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutTouchButtons(w.toFloat(), h.toFloat())
    }

    private fun layoutTouchButtons(w: Float, h: Float) {
        buttons.clear()
        val s = h / 720f
        val rMain = 48f * s
        val rSmall = 38f * s
        val bottomY = h - 76f * s

        // Left side movement
        buttons.add(TouchButton("LEFT", "◀", 86f * s, bottomY, rMain))
        buttons.add(TouchButton("RIGHT", "▶", 206f * s, bottomY, rMain))

        // Right side action cluster (Ninja Arashi 2 + Gojo Kit)
        buttons.add(TouchButton("JUMP", "JUMP", w - 84f * s, bottomY - 108f * s, rMain))
        buttons.add(TouchButton("SLASH", "SLASH", w - 188f * s, bottomY - 12f * s, rMain))
        buttons.add(TouchButton("DASH", "BLUE", w - 84f * s, bottomY + 4f * s, rSmall))
        buttons.add(TouchButton("CTR", "COUNTER", w - 284f * s, bottomY + 4f * s, rSmall))
        buttons.add(TouchButton("RED", "RED", w - 284f * s, bottomY - 96f * s, rSmall))
        buttons.add(TouchButton("INF", "INF", w - 188f * s, bottomY - 118f * s, rSmall))
        buttons.add(TouchButton("PURP", "PURPLE", w - 376f * s, bottomY - 46f * s, rSmall))
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        running = true
        renderThread = Thread {
            var lastNs = System.nanoTime()
            while (running) {
                val now = System.nanoTime()
                val dt = (now - lastNs) / 1_000_000_000f
                lastNs = now

                val canvas = holder.lockCanvas()
                if (canvas != null) {
                    try {
                        val viewW = canvas.width / (canvas.height / 720f)
                        if (!paused) {
                            engine.update(dt, input, viewW, 720f)
                        }
                        renderer.render(canvas, engine, buttons)
                    } finally {
                        holder.unlockCanvasAndPost(canvas)
                    }
                }
            }
        }.apply { start() }
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        layoutTouchButtons(width.toFloat(), height.toFloat())
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        running = false
        try {
            renderThread?.join(500)
        } catch (_: InterruptedException) {
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val index = event.actionIndex
        val pointerId = event.getPointerId(index)

        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val hit = findButton(event.getX(index), event.getY(index))
                if (hit != null) {
                    activePointers[pointerId] = hit.id
                    triggerJustPressed(hit.id)
                }
                syncHeldStates()
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    val pid = event.getPointerId(i)
                    val prevId = activePointers[pid]
                    val hit = findButton(event.getX(i), event.getY(i))
                    if (hit != null && (prevId == "LEFT" || prevId == "RIGHT")) {
                        activePointers[pid] = hit.id
                    }
                }
                syncHeldStates()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (action == MotionEvent.ACTION_CANCEL) {
                    activePointers.clear()
                } else {
                    activePointers.remove(pointerId)
                }
                syncHeldStates()
            }
        }
        return true
    }

    private fun findButton(x: Float, y: Float): TouchButton? {
        return buttons.firstOrNull { b ->
            val dx = x - b.cx
            val dy = y - b.cy
            sqrt(dx * dx + dy * dy) <= b.radius * 1.28f
        }
    }

    private fun triggerJustPressed(id: String) {
        when (id) {
            "JUMP" -> input.jumpJustPressed = true
            "SLASH" -> input.slashJustPressed = true
            "DASH" -> input.dashJustPressed = true
            "RED" -> input.redJustPressed = true
            "CTR" -> input.counterJustPressed = true
            "INF" -> input.infinityJustPressed = true
            "PURP" -> input.purpleJustPressed = true
        }
    }

    private fun syncHeldStates() {
        val heldIds = activePointers.values.toSet()
        for (b in buttons) {
            b.pressed = b.id in heldIds
        }
        input.left = "LEFT" in heldIds
        input.right = "RIGHT" in heldIds
        input.jumpHeld = "JUMP" in heldIds
    }
}
