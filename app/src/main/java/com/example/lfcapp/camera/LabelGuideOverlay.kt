package com.example.lfcapp.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp

/**
 * Dims everything outside [LabelGuide.frame] and outlines it. Must be laid over a preview whose
 * size matches [LabelGuide.PREVIEW_ASPECT_RATIO] so the outline matches the uploaded crop.
 */
@Composable
fun LabelGuideOverlay(modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val guide = LabelGuide.frame
            val topLeft = Offset(guide.left * size.width, guide.top * size.height)
            val guideSize = Size(
                (guide.right - guide.left) * size.width,
                (guide.bottom - guide.top) * size.height,
            )
            val corner = CornerRadius(12.dp.toPx())
            val hole = Path().apply {
                addRoundRect(RoundRect(Rect(topLeft, guideSize), corner))
            }
            clipPath(hole, clipOp = ClipOp.Difference) {
                drawRect(Color.Black.copy(alpha = 0.55f))
            }
            drawRoundRect(
                color = Color.White,
                topLeft = topLeft,
                size = guideSize,
                cornerRadius = corner,
                style = Stroke(width = 3.dp.toPx()),
            )
        }
        Text(
            text = "Fit the label inside the frame",
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp),
        )
    }
}
