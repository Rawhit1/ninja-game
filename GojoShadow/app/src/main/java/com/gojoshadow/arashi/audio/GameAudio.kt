package com.gojoshadow.arashi.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.gojoshadow.arashi.R

class GameAudio(private val context: Context) {

    enum class Sfx {
        JUMP, SLASH, DASH, BACKSTAB, SHIELD_CLANG, COUNTER, RED_ORB, PURPLE, PICKUP, HURT
    }

    private val soundPool: SoundPool
    private val ids = mutableMapOf<Sfx, Int>()
    var enabled: Boolean = true

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(8)
            .setAudioAttributes(attrs)
            .build()

        ids[Sfx.JUMP] = soundPool.load(context, R.raw.sfx_jump, 1)
        ids[Sfx.SLASH] = soundPool.load(context, R.raw.sfx_slash, 1)
        ids[Sfx.DASH] = soundPool.load(context, R.raw.sfx_dash, 1)
        ids[Sfx.BACKSTAB] = soundPool.load(context, R.raw.sfx_backstab, 1)
        ids[Sfx.SHIELD_CLANG] = soundPool.load(context, R.raw.sfx_shield_clang, 1)
        ids[Sfx.COUNTER] = soundPool.load(context, R.raw.sfx_counter, 1)
        ids[Sfx.RED_ORB] = soundPool.load(context, R.raw.sfx_red_orb, 1)
        ids[Sfx.PURPLE] = soundPool.load(context, R.raw.sfx_purple, 1)
        ids[Sfx.PICKUP] = soundPool.load(context, R.raw.sfx_pickup, 1)
        ids[Sfx.HURT] = soundPool.load(context, R.raw.sfx_hurt, 1)
    }

    fun play(sfx: Sfx, volume: Float = 0.85f) {
        if (!enabled) return
        val id = ids[sfx] ?: return
        if (id != 0) {
            soundPool.play(id, volume, volume, 1, 0, 1.0f)
        }
    }

    fun vibrate(ms: Long) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun release() {
        soundPool.release()
    }
}
