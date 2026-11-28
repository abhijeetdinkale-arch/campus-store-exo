package com.campus.exo.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.campus.exo.core.designsystem.theme.CampusColors

/**
 * Reusable frosted glassmorphism container with translucent tint,
 * diagonal specular highlight border, and top light sheen.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    tintColor: Color = CampusColors.glassSurface,
    borderStartAlpha: Float = 0.82f,
    borderEndAlpha: Float = 0.22f,
    sheenAlpha: Float = 0.20f,
    shadowElevation: Dp = 2.dp,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = tintColor,
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = borderStartAlpha),
                    Color.White.copy(alpha = borderEndAlpha),
                ),
            ),
        ),
        shadowElevation = shadowElevation,
    ) {
        Box(
            modifier = Modifier.background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = sheenAlpha),
                        Color.Transparent,
                    ),
                ),
            ),
        ) {
            content()
        }
    }
}
