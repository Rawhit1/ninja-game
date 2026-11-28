package com.gojoshadow.arashi.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gojoshadow.arashi.model.ActTheme
import com.gojoshadow.arashi.model.SaveData

private val BgDark = Color(0xFF070B14)
private val CardDark = Color(0xFF111827)
private val CyanGlow = Color(0xFF38BDF8)
private val PurpleGlow = Color(0xFFC084FC)

@Composable
fun MainMenuScreen(
    save: SaveData,
    onPlayContinue: () -> Unit,
    onSelectLevelScreen: () -> Unit,
    onOpenUpgrades: () -> Unit,
    onToggleSound: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF14061F), BgDark)))
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "GOJO SHADOW",
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                letterSpacing = 3.sp
            )
            Text(
                text = "CURSED ARASHI • 4 ACTS • 100 LEVELS",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = CyanGlow,
                letterSpacing = 1.5.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Button(
                    onClick = onPlayContinue,
                    colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Text("Play Level ${save.highestUnlockedLevel}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }

                OutlinedButton(
                    onClick = onSelectLevelScreen,
                    border = BorderStroke(1.dp, CyanGlow),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Text("Select Act / Level", color = Color.White, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = onOpenUpgrades,
                    border = BorderStroke(1.dp, PurpleGlow),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(50.dp)
                ) {
                    Text("Upgrades (${save.shards} Shards)", color = PurpleGlow, fontWeight = FontWeight.SemiBold)
                }
            }

            OutlinedButton(
                onClick = onToggleSound,
                border = BorderStroke(1.dp, Color(0xFF334155))
            ) {
                Text(
                    text = if (save.soundEnabled) "Sound: ON" else "Sound: OFF",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun LevelSelectScreen(
    save: SaveData,
    onSelectLevel: (Int) -> Unit,
    onBack: () -> Unit
) {
    var selectedAct by remember { mutableIntStateOf(((save.highestUnlockedLevel - 1) / 25) + 1) }
    val actTheme = ActTheme.entries.first { it.actNumber == selectedAct }
    val startLvl = (selectedAct - 1) * 25 + 1
    val levels = (startLvl until startLvl + 25).toList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack) { Text("Back", color = Color.White) }
            Text(actTheme.title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("Unlocked: ${save.highestUnlockedLevel}/100", color = CyanGlow, fontSize = 13.sp)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActTheme.entries.forEach { act ->
                val active = act.actNumber == selectedAct
                Button(
                    onClick = { selectedAct = act.actNumber },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active) CyanGlow else CardDark,
                        contentColor = if (active) Color.Black else Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Act ${act.actNumber}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            contentPadding = PaddingValues(4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(levels) { lvl ->
                val unlocked = lvl <= save.highestUnlockedLevel
                val isBoss = lvl % 25 == 0
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        !unlocked -> Color(0xFF0F172A)
                        isBoss -> Color(0xFF3B0764)
                        else -> CardDark
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            !unlocked -> Color(0xFF1E293B)
                            isBoss -> PurpleGlow
                            else -> CyanGlow.copy(alpha = 0.6f)
                        }
                    ),
                    modifier = Modifier
                        .height(54.dp)
                        .clickable(enabled = unlocked) { onSelectLevel(lvl) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (isBoss) "BOSS $lvl" else "$lvl",
                            color = if (unlocked) Color.White else Color(0xFF475569),
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isBoss) 12.sp else 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UpgradeShopScreen(
    save: SaveData,
    onUpgrade: (SaveData) -> Unit,
    onBack: () -> Unit
) {
    val u = save.upgrades
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack) { Text("Back", color = Color.White) }
            Text("Six Eyes Skill Tree", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("Shards: ${save.shards}", color = CyanGlow, fontWeight = FontWeight.Bold)
        }

        UpgradeRow("Max Vitality (HP)", u.hpLevel, save.shards, "Current: ${u.maxHp} HP") { cost ->
            onUpgrade(save.copy(shards = save.shards - cost, upgrades = u.copy(hpLevel = u.hpLevel + 1)))
        }
        UpgradeRow("Blue Warp Dash", u.dashLevel, save.shards, "Cooldown: ${String.format("%.2fs", u.dashCooldown)}") { cost ->
            onUpgrade(save.copy(shards = save.shards - cost, upgrades = u.copy(dashLevel = u.dashLevel + 1)))
        }
        UpgradeRow("Red Reversal Orb", u.redLevel, save.shards, "Damage: ${u.redDamage}") { cost ->
            onUpgrade(save.copy(shards = save.shards - cost, upgrades = u.copy(redLevel = u.redLevel + 1)))
        }
        UpgradeRow("Infinity Barrier", u.infinityLevel, save.shards, "Duration: ${String.format("%.1fs", u.infinityDuration)}") { cost ->
            onUpgrade(save.copy(shards = save.shards - cost, upgrades = u.copy(infinityLevel = u.infinityLevel + 1)))
        }
        UpgradeRow("Melee Counter Shockwave", u.counterLevel, save.shards, "Stun: ${String.format("%.1fs", u.counterStun)}") { cost ->
            onUpgrade(save.copy(shards = save.shards - cost, upgrades = u.copy(counterLevel = u.counterLevel + 1)))
        }
    }
}

@Composable
private fun UpgradeRow(
    title: String,
    level: Int,
    shards: Int,
    statText: String,
    onBuy: (Int) -> Unit
) {
    val cost = level * 20
    val maxed = level >= 5
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CardDark,
        border = BorderStroke(1.dp, Color(0xFF334155))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("$title (Lv $level/5)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(statText, color = Color(0xFF94A3B8), fontSize = 12.sp)
            }
            Button(
                onClick = { onBuy(cost) },
                enabled = !maxed && shards >= cost,
                colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = Color.Black)
            ) {
                Text(if (maxed) "MAXED" else "Upgrade ($cost)", fontWeight = FontWeight.Bold)
            }
        }
    }
}
