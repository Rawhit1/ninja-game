package com.gojoshadow.arashi.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gojoshadow.arashi.model.SaveData
import com.gojoshadow.arashi.model.UpgradeState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gameDataStore: DataStore<Preferences> by preferencesDataStore(name = "gojo_shadow_save")

class SaveRepository(private val context: Context) {

    private object Keys {
        val HIGHEST_LEVEL = intPreferencesKey("highest_level")
        val SHARDS = intPreferencesKey("shards")
        val HP_LVL = intPreferencesKey("hp_lvl")
        val DASH_LVL = intPreferencesKey("dash_lvl")
        val RED_LVL = intPreferencesKey("red_lvl")
        val INF_LVL = intPreferencesKey("inf_lvl")
        val CTR_LVL = intPreferencesKey("ctr_lvl")
        val SOUND = booleanPreferencesKey("sound_enabled")
    }

    val saveFlow: Flow<SaveData> = context.gameDataStore.data.map { p ->
        SaveData(
            highestUnlockedLevel = (p[Keys.HIGHEST_LEVEL] ?: 1).coerceIn(1, 100),
            shards = (p[Keys.SHARDS] ?: 0).coerceAtLeast(0),
            upgrades = UpgradeState(
                hpLevel = (p[Keys.HP_LVL] ?: 1).coerceIn(1, 5),
                dashLevel = (p[Keys.DASH_LVL] ?: 1).coerceIn(1, 5),
                redLevel = (p[Keys.RED_LVL] ?: 1).coerceIn(1, 5),
                infinityLevel = (p[Keys.INF_LVL] ?: 1).coerceIn(1, 5),
                counterLevel = (p[Keys.CTR_LVL] ?: 1).coerceIn(1, 5)
            ),
            soundEnabled = p[Keys.SOUND] ?: true
        )
    }

    suspend fun save(data: SaveData) {
        context.gameDataStore.edit { p ->
            p[Keys.HIGHEST_LEVEL] = data.highestUnlockedLevel.coerceIn(1, 100)
            p[Keys.SHARDS] = data.shards.coerceAtLeast(0)
            p[Keys.HP_LVL] = data.upgrades.hpLevel
            p[Keys.DASH_LVL] = data.upgrades.dashLevel
            p[Keys.RED_LVL] = data.upgrades.redLevel
            p[Keys.INF_LVL] = data.upgrades.infinityLevel
            p[Keys.CTR_LVL] = data.upgrades.counterLevel
            p[Keys.SOUND] = data.soundEnabled
        }
    }
}
