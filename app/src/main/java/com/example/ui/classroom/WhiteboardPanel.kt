package com.example.ui.classroom

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.WhiteboardStroke
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GoldBright
import com.example.ui.theme.InkWhite
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.TextSecondary
import java.util.Locale

private val PaletteHex = listOf("#0B2244", "#C48F17", "#B91C1C", "#15803D", "#1D4ED8")

@Composable
fun WhiteboardPanel(
    strokes: List<WhiteboardStroke>,
    canClearBoard: Boolean,
    onCommitStroke: (colorHex: String, width: Double, encoded: String) -> Unit,
    onUndoMine: () -> Unit,
    onClearBoard: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedColorHex by remember { mutableStateOf(PaletteHex.first()) }
    var selectedWidth by remember { mutableDoubleStateOf(5.0) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val activePoints = remember { mutableStateListOf<Offset>() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Collaborative Whiteboard", style = MaterialTheme.typography.titleLarge, color = NavyDeep)
                Text("${strokes.size} live stroke(s) synced across class", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Row {
                IconButton(onClick = onUndoMine) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo my last stroke", tint = NavyPrimary)
                }
                if (canClearBoard) {
                    IconButton(onClick = onClearBoard) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear whiteboard", tint = ErrorCrimson)
                    }
                }
            }
        }

        // Color & width controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaletteHex.forEach { hex ->
                    val c = parseHexColor(hex)
                    val isSelected = selectedColorHex == hex
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(c)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) GoldBright else SlateBorder,
                                shape = CircleShape
                            )
                            .clickable { selectedColorHex = hex }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(3.0 to "S", 5.0 to "M", 9.0 to "L").forEach { (w, label) ->
                    FilterChip(
                        selected = selectedWidth == w,
                        onClick = { selectedWidth = w },
                        label = { Text(label) }
                    )
                }
            }
        }

        // Drawing canvas with subtle mathematics grid
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = InkWhite),
            border = BorderStroke(1.5.dp, NavyPrimary.copy(alpha = 0.35f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(selectedColorHex, selectedWidth, canvasSize) {
                        detectDragGestures(
                            onDragStart = { start ->
                                activePoints.clear()
                                activePoints.add(start)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                if (activePoints.size < 220) {
                                    activePoints.add(change.position)
                                }
                            },
                            onDragEnd = {
                                if (activePoints.size >= 2 && canvasSize.width > 0 && canvasSize.height > 0) {
                                    val w = canvasSize.width.toFloat()
                                    val h = canvasSize.height.toFloat()
                                    val encoded = activePoints
                                        .take(220)
                                        .joinToString(";") { pt ->
                                            val nx = (pt.x / w).coerceIn(0f, 1f)
                                            val ny = (pt.y / h).coerceIn(0f, 1f)
                                            String.format(Locale.US, "%.3f,%.3f", nx, ny)
                                        }
                                        .take(3900)
                                    if (encoded.isNotBlank()) {
                                        onCommitStroke(selectedColorHex, selectedWidth, encoded)
                                    }
                                }
                                activePoints.clear()
                            },
                            onDragCancel = { activePoints.clear() }
                        )
                    }
            ) {
                // Draw subtle coordinate grid
                val step = 52.dp.toPx()
                val gridColor = SlateBorder.copy(alpha = 0.45f)
                var gx = step
                while (gx < size.width) {
                    drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                    gx += step
                }
                var gy = step
                while (gy < size.height) {
                    drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                    gy += step
                }

                // Render persisted Firestore strokes
                strokes.forEach { s ->
                    val pts = decodeNormalizedPoints(s.pointsEncoded, size.width, size.height)
                    if (pts.size >= 2) {
                        val path = Path().apply {
                            moveTo(pts[0].x, pts[0].y)
                            for (i in 1 until pts.size) {
                                lineTo(pts[i].x, pts[i].y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = parseHexColor(s.colorHex),
                            style = Stroke(
                                width = s.strokeWidth.toFloat().coerceIn(2f, 24f),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                // Render in-progress local stroke
                if (activePoints.size >= 2) {
                    val path = Path().apply {
                        moveTo(activePoints[0].x, activePoints[0].y)
                        for (i in 1 until activePoints.size) {
                            lineTo(activePoints[i].x, activePoints[i].y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = parseHexColor(selectedColorHex),
                        style = Stroke(
                            width = selectedWidth.toFloat(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = InkWhite.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(4.dp))
                Text(
                    "Draw equations, graphs, or proofs with your finger. Strokes sync live to everyone in this classroom.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

private fun decodeNormalizedPoints(encoded: String, width: Float, height: Float): List<Offset> {
    if (encoded.isBlank()) return emptyList()
    return encoded.split(";").mapNotNull { pair ->
        val parts = pair.split(",")
        if (parts.size != 2) return@mapNotNull null
        val x = parts[0].toFloatOrNull() ?: return@mapNotNull null
        val y = parts[1].toFloatOrNull() ?: return@mapNotNull null
        Offset(x * width, y * height)
    }
}

private fun parseHexColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    NavyPrimary
}
