package com.gojoshadow.arashi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.gojoshadow.arashi.audio.GameAudio
import com.gojoshadow.arashi.data.SaveRepository
import com.gojoshadow.arashi.engine.GameEngine
import com.gojoshadow.arashi.engine.GameSurfaceView
import com.gojoshadow.arashi.level.LevelGenerator
import com.gojoshadow.arashi.model.SaveData
import com.gojoshadow.arashi.ui.LevelSelectScreen
import com.gojoshadow.arashi.ui.MainMenuScreen
import com.gojoshadow.arashi.ui.UpgradeShopScreen
import kotlinx.coroutines.launch

private enum class Screen { MENU, LEVELS, SHOP, PLAY }

class MainActivity : ComponentActivity() {

    private lateinit var saveRepo: SaveRepository
    private lateinit var audio: GameAudio

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        saveRepo = SaveRepository(this)
        audio = GameAudio(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                val scope = rememberCoroutineScope()
                var saveData by remember { mutableStateOf(SaveData()) }
                var screen by remember { mutableStateOf(Screen.MENU) }
                var activeLevelNum by remember { mutableIntStateOf(1) }
                var levelClearShards by remember { mutableStateOf<Int?>(null) }
                var isPaused by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    saveRepo.saveFlow.collect { loaded ->
                        saveData = loaded
                        audio.enabled = loaded.soundEnabled
                    }
                }

                when (screen) {
                    Screen.MENU -> MainMenuScreen(
                        save = saveData,
                        onPlayContinue = {
                            activeLevelNum = saveData.highestUnlockedLevel
                            levelClearShards = null
                            isPaused = false
                            screen = Screen.PLAY
                        },
                        onSelectLevelScreen = { screen = Screen.LEVELS },
                        onOpenUpgrades = { screen = Screen.SHOP },
                        onToggleSound = {
                            val updated = saveData.copy(soundEnabled = !saveData.soundEnabled)
                            saveData = updated
                            audio.enabled = updated.soundEnabled
                            scope.launch { saveRepo.save(updated) }
                        }
                    )

                    Screen.LEVELS -> LevelSelectScreen(
                        save = saveData,
                        onSelectLevel = { lvl ->
                            activeLevelNum = lvl
                            levelClearShards = null
                            isPaused = false
                            screen = Screen.PLAY
                        },
                        onBack = { screen = Screen.MENU }
                    )

                    Screen.SHOP -> UpgradeShopScreen(
                        save = saveData,
                        onUpgrade = { updated ->
                            saveData = updated
                            scope.launch { saveRepo.save(updated) }
                        },
                        onBack = { screen = Screen.MENU }
                    )

                    Screen.PLAY -> {
                        key(activeLevelNum) {
                            val engine = remember(activeLevelNum) {
                                GameEngine(
                                    level = LevelGenerator.generate(activeLevelNum),
                                    upgrades = saveData.upgrades,
                                    audio = audio,
                                    onLevelComplete = { earned, _ ->
                                        runOnUiThread {
                                        val nextUnlocked = maxOf(saveData.highestUnlockedLevel, (activeLevelNum + 1).coerceAtMost(100))
                                        val updated = saveData.copy(
                                            highestUnlockedLevel = nextUnlocked,
                                            shards = saveData.shards + earned
                                        )
                                        saveData = updated
                                        scope.launch { saveRepo.save(updated) }
                                        levelClearShards = earned
                                        }
                                    }
                                )
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                AndroidView(
                                    factory = { ctx -> GameSurfaceView(ctx, engine) },
                                    update = { view -> view.paused = isPaused || levelClearShards != null },
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Top-right Pause button
                                OutlinedButton(
                                    onClick = { isPaused = !isPaused },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(if (isPaused) "Resume" else "Pause", color = Color.White, fontSize = 12.sp)
                                }

                                // Pause Overlay
                                if (isPaused && levelClearShards == null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xAA000000)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF111827)) {
                                            Column(
                                                modifier = Modifier.padding(24.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Text("PAUSED", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                    Button(onClick = { isPaused = false }) { Text("Resume") }
                                                    OutlinedButton(onClick = { screen = Screen.MENU }) { Text("Menu", color = Color.White) }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Level Clear Overlay
                                levelClearShards?.let { earned ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xBB000000)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFF111827)) {
                                            Column(
                                                modifier = Modifier.padding(28.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Text(
                                                    text = if (activeLevelNum == 100) "ALL 100 LEVELS CONQUERED!" else "STAGE $activeLevelNum CLEARED!",
                                                    fontSize = 22.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color(0xFF38BDF8)
                                                )
                                                Text("+$earned Cursed Shards", color = Color.White, fontSize = 15.sp)
                                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                    if (activeLevelNum < 100) {
                                                        Button(
                                                            onClick = {
                                                                activeLevelNum++
                                                                levelClearShards = null
                                                            },
                                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color.Black)
                                                        ) {
                                                            Text("Next Level", fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                    OutlinedButton(onClick = { screen = Screen.SHOP }) {
                                                        Text("Upgrades", color = Color(0xFFC084FC))
                                                    }
                                                    OutlinedButton(onClick = { screen = Screen.MENU }) {
                                                        Text("Menu", color = Color.White)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        audio.release()
        super.onDestroy()
    }
}
