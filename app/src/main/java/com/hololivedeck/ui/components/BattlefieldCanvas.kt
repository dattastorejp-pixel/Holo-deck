package com.hololivedeck.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.hololivedeck.data.models.CursorPowerType
import com.hololivedeck.data.models.EnemyArchetype
import com.hololivedeck.data.models.GraphicsQuality
import com.hololivedeck.data.models.TileType
import com.hololivedeck.game.GameState
import com.hololivedeck.ui.theme.CrimsonBreach
import com.hololivedeck.ui.theme.EmeraldHeal
import com.hololivedeck.ui.theme.HoloCyan
import com.hololivedeck.ui.theme.IdolMagenta
import com.hololivedeck.ui.theme.OutlineSubtle
import com.hololivedeck.ui.theme.StageDeepNavy
import com.hololivedeck.ui.theme.StageSurface
import com.hololivedeck.ui.theme.StarlightGold
import com.hololivedeck.ui.theme.TextPrimary
import com.hololivedeck.ui.theme.VioletSkill
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun BattlefieldCanvas(
    state: GameState,
    graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    onCellTap: (col: Int, row: Int) -> Unit,
    onCellLongPress: (col: Int, row: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val infiniteTransition = rememberInfiniteTransition(label = "stage_pulse")
    val animatedPulse by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val pulse = if (graphicsQuality == GraphicsQuality.LOW) 0.85f else animatedPulse

    val totalWorldCols = state.gridCols + 2.15f
    val inspireStatus = state.cursorPowers.firstOrNull { it.type == CursorPowerType.IDOLS_INSPIRATION }
    val timeSlowActive = state.cursorPowers
        .firstOrNull { it.type == CursorPowerType.TIMEKEEPERS_CONTROL }
        ?.let { it.activeRemainingTicks > 0 } == true
    val festivalActive = state.cursorPowers
        .firstOrNull { it.type == CursorPowerType.HOLOLIVE_FESTIVAL }
        ?.let { it.activeRemainingTicks > 0 } == true

    Canvas(
        modifier = modifier.pointerInput(state.gridCols, state.gridRows) {
            fun resolveCell(tapOffset: Offset): Pair<Int, Int>? {
                val padding = 14f
                val usableW = size.width - padding * 2f
                val usableH = size.height - padding * 2f
                val cellSize = min(usableW / totalWorldCols, usableH / state.gridRows)
                val originX = (size.width - cellSize * totalWorldCols) / 2f
                val originY = (size.height - cellSize * state.gridRows) / 2f

                val col = ((tapOffset.x - originX) / cellSize).toInt()
                val row = ((tapOffset.y - originY) / cellSize).toInt()
                return if (col in 0 until state.gridCols && row in 0 until state.gridRows) {
                    col to row
                } else {
                    null
                }
            }

            detectTapGestures(
                onTap = { offset ->
                    resolveCell(offset)?.let { (c, r) -> onCellTap(c, r) }
                },
                onLongPress = { offset ->
                    resolveCell(offset)?.let { (c, r) -> onCellLongPress(c, r) }
                }
            )
        }
    ) {
        val padding = 14f
        val usableW = size.width - padding * 2f
        val usableH = size.height - padding * 2f
        val cellSize = min(usableW / totalWorldCols, usableH / state.gridRows)
        val originX = (size.width - cellSize * totalWorldCols) / 2f
        val originY = (size.height - cellSize * state.gridRows) / 2f

        val gridWidth = cellSize * state.gridCols
        val gridHeight = cellSize * state.gridRows
        val laneZoneWidth = cellSize * 2.15f

        // Hololive Festival stage spotlight backdrop
        if (festivalActive && graphicsQuality != GraphicsQuality.LOW) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        HoloCyan.copy(alpha = 0.14f * pulse),
                        IdolMagenta.copy(alpha = 0.14f * pulse),
                        StarlightGold.copy(alpha = 0.14f * pulse)
                    )
                ),
                topLeft = Offset(originX, originY),
                size = Size(gridWidth + laneZoneWidth, gridHeight)
            )
        }

        // 1. Enemy Approach Lane Zone
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    StageDeepNavy,
                    if (timeSlowActive) Color(0xFF0F2942) else Color(0xFF1F122B)
                ),
                startX = originX + gridWidth,
                endX = originX + gridWidth + laneZoneWidth
            ),
            topLeft = Offset(originX + gridWidth, originY),
            size = Size(laneZoneWidth, gridHeight),
            cornerRadius = CornerRadius(10f, 10f)
        )

        if (timeSlowActive) {
            drawRoundRect(
                color = HoloCyan.copy(alpha = 0.45f * pulse),
                topLeft = Offset(originX + gridWidth, originY),
                size = Size(laneZoneWidth, gridHeight),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = 3f)
            )
        }

        for (r in 0..state.gridRows) {
            val y = originY + r * cellSize
            drawLine(
                color = OutlineSubtle.copy(alpha = 0.45f),
                start = Offset(originX, y),
                end = Offset(originX + gridWidth + laneZoneWidth, y),
                strokeWidth = 1.5f
            )
        }

        val spawnBadge = textMeasurer.measure(
            text = if (timeSlowActive) "SLOW 50%" else "SPAWN",
            style = TextStyle(
                color = if (timeSlowActive) HoloCyan else IdolMagenta.copy(alpha = 0.55f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        )
        drawText(
            textLayoutResult = spawnBadge,
            topLeft = Offset(
                originX + gridWidth + laneZoneWidth - spawnBadge.size.width - 8f,
                originY + 6f
            )
        )

        // 2. Dynamic 4x4 or 5x4 Stage Grid Cells
        state.cells.forEach { cell ->
            val left = originX + cell.col * cellSize + 3f
            val top = originY + cell.row * cellSize + 3f
            val boxSize = cellSize - 6f
            val isSelected = state.selectedCell?.col == cell.col && state.selectedCell.row == cell.row

            val isInspired = inspireStatus != null &&
                inspireStatus.activeRemainingTicks > 0 &&
                inspireStatus.targetCoord != null &&
                if (state.use8WayAdjacency) {
                    abs(cell.col - inspireStatus.targetCoord.col) <= 1 &&
                        abs(cell.row - inspireStatus.targetCoord.row) <= 1
                } else {
                    abs(cell.col - inspireStatus.targetCoord.col) +
                        abs(cell.row - inspireStatus.targetCoord.row) <= 1
                }

            val fillColor = when (cell.tileType) {
                TileType.BUFF_ATK -> Color(0xFF2B2318)
                TileType.BUFF_ASPD -> Color(0xFF132A38)
                TileType.HAZARD -> Color(0xFF331526)
                TileType.LOCKED -> Color(0xFF0E1320)
                TileType.STANDARD -> StageSurface
            }

            val borderColor = when {
                state.armedCursorPower == CursorPowerType.IDOLS_INSPIRATION -> StarlightGold.copy(alpha = 0.7f * pulse)
                isSelected -> HoloCyan
                isInspired -> StarlightGold
                cell.tileType == TileType.BUFF_ATK -> StarlightGold.copy(alpha = 0.75f)
                cell.tileType == TileType.BUFF_ASPD -> HoloCyan.copy(alpha = 0.75f)
                cell.tileType == TileType.HAZARD -> CrimsonBreach.copy(alpha = 0.8f)
                else -> OutlineSubtle
            }

            drawRoundRect(
                color = fillColor,
                topLeft = Offset(left, top),
                size = Size(boxSize, boxSize),
                cornerRadius = CornerRadius(10f, 10f)
            )
            if (isInspired) {
                drawRoundRect(
                    color = StarlightGold.copy(alpha = 0.16f * pulse),
                    topLeft = Offset(left, top),
                    size = Size(boxSize, boxSize),
                    cornerRadius = CornerRadius(10f, 10f)
                )
            }
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(left, top),
                size = Size(boxSize, boxSize),
                cornerRadius = CornerRadius(10f, 10f),
                style = Stroke(width = if (isSelected || isInspired) 3.2f else 1.5f)
            )

            val tileTag = when (cell.tileType) {
                TileType.BUFF_ATK -> "ATK+"
                TileType.BUFF_ASPD -> "SPD+"
                TileType.HAZARD -> "HAZ"
                else -> null
            }
            if (tileTag != null) {
                val tagLayout = textMeasurer.measure(
                    text = tileTag,
                    style = TextStyle(
                        color = borderColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                drawText(
                    textLayoutResult = tagLayout,
                    topLeft = Offset(left + 5f, top + 3f)
                )
            }

            if (cell.isPositionLocked) {
                val lockLayout = textMeasurer.measure(
                    text = "LOCK",
                    style = TextStyle(
                        color = StarlightGold,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                drawText(
                    textLayoutResult = lockLayout,
                    topLeft = Offset(left + boxSize - lockLayout.size.width - 5f, top + 3f)
                )
            }
        }

        // 3. Left Breach Line
        val breachDanger = state.enemies.any { it.xPosition < 1.35f }
        drawLine(
            color = if (breachDanger) CrimsonBreach.copy(alpha = pulse) else CrimsonBreach.copy(alpha = 0.55f),
            start = Offset(originX, originY),
            end = Offset(originX, originY + gridHeight),
            strokeWidth = if (breachDanger) 6f else 3.5f
        )

        // 4. Range Ring for Selected Unit
        val selectedUnit = state.selectedCell?.let { coord ->
            state.units.firstOrNull { it.col == coord.col && it.row == coord.row }
        }
        if (selectedUnit != null) {
            val center = Offset(
                originX + (selectedUnit.col + 0.5f) * cellSize,
                originY + (selectedUnit.row + 0.5f) * cellSize
            )
            drawCircle(
                color = HoloCyan.copy(alpha = 0.24f),
                radius = selectedUnit.range * cellSize,
                center = center,
                style = Stroke(width = 2.5f)
            )
        }

        // 5. Player Units
        state.units.forEach { unit ->
            val cx = originX + (unit.col + 0.5f) * cellSize
            val cy = originY + (unit.row + 0.5f) * cellSize
            val isAttacking = (state.tick - unit.lastAttackTick) in 0..3
            val isHit = (state.tick - unit.lastHitTick) in 0..3

            val recoilOffsetX = if (isAttacking) cellSize * 0.06f else 0f
            val tokenCenter = Offset(cx + recoilOffsetX, cy - cellSize * 0.04f)
            val tokenRadius = if (unit.isToken) cellSize * 0.22f else cellSize * 0.29f

            val primary = Color(unit.portraitStyle.primaryHex)
            val secondary = Color(unit.portraitStyle.secondaryHex)
            val accent = Color(unit.portraitStyle.accentHex)

            if (graphicsQuality != GraphicsQuality.LOW && (unit.isAlumna || unit.isEvolved || festivalActive)) {
                val auraColor = when {
                    festivalActive -> HoloCyan
                    unit.isEvolved -> IdolMagenta
                    else -> StarlightGold
                }
                drawCircle(
                    color = auraColor.copy(alpha = 0.28f * pulse),
                    radius = tokenRadius * 1.32f,
                    center = tokenCenter
                )
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(if (isHit) Color.White else primary, secondary),
                    center = tokenCenter,
                    radius = tokenRadius
                ),
                radius = tokenRadius,
                center = tokenCenter
            )

            drawCircle(
                color = when {
                    unit.debuffTicks > 0 -> VioletSkill
                    unit.isEvolved -> IdolMagenta
                    unit.isAlumna -> StarlightGold
                    else -> accent
                },
                radius = tokenRadius,
                center = tokenCenter,
                style = Stroke(width = if (unit.isAlumna || unit.isEvolved) 3f else 2f)
            )

            val emblemLayout = textMeasurer.measure(
                text = unit.portraitStyle.emblem,
                style = TextStyle(
                    color = TextPrimary,
                    fontSize = (cellSize * (if (unit.isToken) 0.18f else 0.22f)).coerceIn(11f, 24f).sp,
                    fontWeight = FontWeight.Bold
                )
            )
            drawText(
                textLayoutResult = emblemLayout,
                topLeft = Offset(
                    tokenCenter.x - emblemLayout.size.width / 2f,
                    tokenCenter.y - emblemLayout.size.height / 2f
                )
            )

            if (unit.level > 1 || unit.isEvolved) {
                val badgeText = buildString {
                    if (unit.isEvolved) append("EVO ")
                    if (unit.level > 1) append("Lv${unit.level}")
                }.trim()
                val lvLayout = textMeasurer.measure(
                    text = badgeText,
                    style = TextStyle(
                        color = if (unit.isEvolved) IdolMagenta else StarlightGold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                drawText(
                    textLayoutResult = lvLayout,
                    topLeft = Offset(cx - lvLayout.size.width / 2f, tokenCenter.y - tokenRadius - 12f)
                )
            }

            val barW = cellSize * 0.66f
            val barH = 5f
            val barLeft = cx - barW / 2f
            val barTop = cy + tokenRadius + 4f
            val hpFrac = (unit.hp.toFloat() / unit.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)

            drawRect(color = Color(0xFF0A0E18), topLeft = Offset(barLeft, barTop), size = Size(barW, barH))
            drawRect(
                color = if (hpFrac > 0.35f) EmeraldHeal else CrimsonBreach,
                topLeft = Offset(barLeft, barTop),
                size = Size(barW * hpFrac, barH)
            )
        }

        // 6. Enemies (including Shadow Avatar, Digital Phantom Shield, and Corrupted Boss)
        state.enemies.forEach { enemy ->
            val ex = originX + enemy.xPosition * cellSize
            val ey = originY + (enemy.laneRow + 0.5f) * cellSize
            val radius = when (enemy.archetype) {
                EnemyArchetype.CORRUPTED_BOSS -> cellSize * 0.36f
                EnemyArchetype.CORRUPTED_MASCOT -> cellSize * 0.27f
                else -> cellSize * 0.21f
            }
            val isHit = (state.tick - enemy.lastHitTick) in 0..2
            val phaseAlpha = if (enemy.phaseShimmerTicks > 0) 0.55f else 1f
            val bodyColor = (if (isHit) Color.White else Color(enemy.primaryHex)).copy(alpha = phaseAlpha)
            val border = (if (enemy.bossPhase == 2) CrimsonBreach else Color(enemy.accentHex)).copy(alpha = phaseAlpha)

            if (enemy.isBoss) {
                drawCircle(
                    color = (if (enemy.bossPhase == 2) CrimsonBreach else StarlightGold).copy(alpha = 0.24f * pulse),
                    radius = radius * 1.45f,
                    center = Offset(ex, ey)
                )
            }

            val shapePath = Path().apply {
                when (enemy.archetype) {
                    EnemyArchetype.CORRUPTED_MASCOT, EnemyArchetype.CORRUPTED_BOSS -> {
                        val sides = if (enemy.isBoss) 8 else 6
                        val step = 360.0 / sides
                        for (i in 0 until sides) {
                            val angle = Math.toRadians(step * i - 22.5)
                            val px = ex + (radius * cos(angle)).toFloat()
                            val py = ey + (radius * sin(angle)).toFloat()
                            if (i == 0) moveTo(px, py) else lineTo(px, py)
                        }
                        close()
                    }
                    EnemyArchetype.SHADOW_AVATAR -> {
                        // Inverted triangle orb
                        moveTo(ex - radius, ey - radius * 0.7f)
                        lineTo(ex + radius, ey - radius * 0.7f)
                        lineTo(ex, ey + radius)
                        close()
                    }
                    else -> {
                        // Glitch Diamond / Phantom
                        moveTo(ex, ey - radius)
                        lineTo(ex + radius, ey)
                        lineTo(ex, ey + radius)
                        lineTo(ex - radius, ey)
                        close()
                    }
                }
            }

            drawPath(path = shapePath, color = bodyColor)
            drawPath(path = shapePath, color = border, style = Stroke(width = if (enemy.isBoss) 3.2f else 2.2f))

            // Enemy HP & Shield bar
            val eBarW = radius * 2.1f
            val eBarH = if (enemy.isBoss) 6f else 4.5f
            val eBarLeft = ex - eBarW / 2f
            val eBarTop = ey - radius - 9f
            val hpFrac = (enemy.hp.toFloat() / enemy.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)

            drawRect(color = Color(0xFF090D1A), topLeft = Offset(eBarLeft, eBarTop), size = Size(eBarW, eBarH))
            drawRect(
                color = if (enemy.isBoss) CrimsonBreach else IdolMagenta,
                topLeft = Offset(eBarLeft, eBarTop),
                size = Size(eBarW * hpFrac, eBarH)
            )
            if (enemy.shield > 0 && enemy.maxShield > 0) {
                val shieldFrac = (enemy.shield.toFloat() / enemy.maxShield).coerceIn(0f, 1f)
                drawRect(
                    color = HoloCyan,
                    topLeft = Offset(eBarLeft, eBarTop - 4f),
                    size = Size(eBarW * shieldFrac, 3f)
                )
            }
        }

        // 7. Projectiles
        state.projectiles.forEach { proj ->
            val currX = proj.startX + (proj.targetX - proj.startX) * proj.progress
            val currY = proj.startY + (proj.targetY - proj.startY) * proj.progress
            val px = originX + currX * cellSize
            val py = originY + currY * cellSize
            val color = Color(proj.colorHex)

            drawCircle(
                color = color.copy(alpha = 0.35f),
                radius = if (proj.isCrit || proj.isEnemy) 10f else 7f,
                center = Offset(px, py)
            )
            drawCircle(
                color = if (proj.isEnemy) VioletSkill else Color.White,
                radius = if (proj.isCrit) 5.5f else 3.5f,
                center = Offset(px, py)
            )
        }

        // 8. Slash Effects
        state.slashEffects.forEach { slash ->
            val sx = originX + slash.x * cellSize
            val sy = originY + slash.y * cellSize
            val progress = slash.ageTicks.toFloat() / slash.maxAgeTicks.coerceAtLeast(1)
            val alpha = (1f - progress).coerceIn(0f, 1f)
            drawCircle(
                color = Color(slash.colorHex).copy(alpha = alpha * 0.65f),
                radius = slash.radius * cellSize * (0.5f + progress * 0.6f),
                center = Offset(sx, sy),
                style = Stroke(width = 4f * alpha + 1f)
            )
        }

        // 9. Floating Damage / Heal Numbers (High quality or Crits/Heals on Medium)
        if (graphicsQuality != GraphicsQuality.LOW) {
            state.damageNumbers.forEach { dmg ->
                if (graphicsQuality == GraphicsQuality.MEDIUM && !dmg.isCrit && !dmg.isHeal) return@forEach
                val dx = originX + dmg.x * cellSize
                val dy = originY + dmg.y * cellSize
                val alpha = (1f - dmg.ageTicks / 14f).coerceIn(0f, 1f)
                val textColor = when {
                    dmg.isHeal -> EmeraldHeal.copy(alpha = alpha)
                    dmg.isCrit -> StarlightGold.copy(alpha = alpha)
                    else -> TextPrimary.copy(alpha = alpha)
                }
                val label = if (dmg.isHeal) "+${dmg.amount}" else "${dmg.amount}"
                val layout = textMeasurer.measure(
                    text = label,
                    style = TextStyle(
                        color = textColor,
                        fontSize = if (dmg.isCrit) 13.sp else 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(dx - layout.size.width / 2f, dy - layout.size.height / 2f)
                )
            }
        }
    }
}
