package com.hololivedeck.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hololivedeck.data.models.CharacterDef
import com.hololivedeck.ui.theme.StarlightGold

/**
 * Procedural Canvas portrait renderer backed by CharacterDef.portraitStyle.
 * Designed so PNG/WebP portrait assets can replace or layer over this canvas seamlessly.
 */
@Composable
fun TalentPortraitCanvas(
    character: CharacterDef,
    size: Dp = 52.dp,
    modifier: Modifier = Modifier
) {
    val style = character.portraitStyle
    val primary = Color(style.primaryHex)
    val secondary = Color(style.secondaryHex)
    val accent = Color(style.accentHex)
    val borderColor = if (character.isAlumna) StarlightGold else Color(character.rarity.borderHex)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.95f), secondary),
                    center = center,
                    radius = radius
                ),
                radius = radius - 2.dp.toPx(),
                center = center
            )

            // Idol stage halo ring
            drawCircle(
                color = accent.copy(alpha = 0.5f),
                radius = radius * 0.72f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Rarity / Eternal Legend outer frame
            drawCircle(
                color = borderColor,
                radius = radius - 1.5.dp.toPx(),
                center = center,
                style = Stroke(width = if (character.isAlumna) 2.5.dp.toPx() else 2.dp.toPx())
            )
        }

        Text(
            text = style.emblem,
            color = Color.White,
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold
        )
    }
}
