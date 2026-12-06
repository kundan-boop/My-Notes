package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.util.ImageUtils

private data class SketchStroke(
    val points: List<Offset>,
    val color: Color,
    val strokeWidth: Float,
    val alpha: Float
)

@Composable
fun SketchPadDialog(
    onSaveSketch: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val strokes = remember { mutableStateListOf<SketchStroke>() }
    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize(1080, 1080)) }

    var toolMode by remember { mutableIntStateOf(0) } // 0 = Pen, 1 = Highlighter, 2 = Eraser
    var selectedColor by remember { mutableStateOf(Color(0xFF0F172A)) }
    var baseWidth by remember { mutableFloatStateOf(8f) }

    val palette = listOf(
        Color(0xFF0F172A),
        Color(0xFF2563EB),
        Color(0xFFDC2626),
        Color(0xFF16A34A),
        Color(0xFFD97706),
        Color(0xFF9333EA),
        Color(0xFF0891B2)
    )

    val activeColor = if (toolMode == 2) Color.White else selectedColor
    val activeAlpha = if (toolMode == 1) 0.35f else 1f
    val activeWidth = when (toolMode) {
        1 -> baseWidth * 3f
        2 -> baseWidth * 2.5f
        else -> baseWidth
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel sketch")
                        }
                        Text(
                            "Drawing & Sketch",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                            enabled = strokes.isNotEmpty()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo stroke")
                        }
                        IconButton(
                            onClick = { strokes.clear() },
                            enabled = strokes.isNotEmpty()
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear sketch")
                        }
                        Spacer(Modifier.width(4.dp))
                        Button(
                            onClick = {
                                val w = canvasSize.width.coerceAtLeast(600)
                                val h = canvasSize.height.coerceAtLeast(600)
                                val maxDim = 1200f
                                val scale = minOf(maxDim / w, maxDim / h, 1f)
                                val outW = (w * scale).toInt().coerceAtLeast(1)
                                val outH = (h * scale).toInt().coerceAtLeast(1)
                                val bitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                                val c = AndroidCanvas(bitmap)
                                c.drawColor(android.graphics.Color.WHITE)

                                strokes.forEach { st ->
                                    if (st.points.isNotEmpty()) {
                                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                            style = Paint.Style.STROKE
                                            strokeCap = Paint.Cap.ROUND
                                            strokeJoin = Paint.Join.ROUND
                                            color = st.color.copy(alpha = st.alpha).toArgb()
                                            strokeWidth = st.strokeWidth * scale
                                        }
                                        val p = AndroidPath()
                                        p.moveTo(st.points.first().x * scale, st.points.first().y * scale)
                                        st.points.drop(1).forEach { pt ->
                                            p.lineTo(pt.x * scale, pt.y * scale)
                                        }
                                        if (st.points.size == 1) {
                                            paint.style = Paint.Style.FILL
                                            c.drawCircle(
                                                st.points.first().x * scale,
                                                st.points.first().y * scale,
                                                (st.strokeWidth * scale) / 2f,
                                                paint
                                            )
                                        } else {
                                            c.drawPath(p, paint)
                                        }
                                    }
                                }

                                val path = ImageUtils.saveBitmapAsPng(context, bitmap, "sketch")
                                bitmap.recycle()
                                if (path != null) {
                                    onSaveSketch(path)
                                }
                                onDismiss()
                            },
                            enabled = strokes.isNotEmpty(),
                            modifier = Modifier.testTag("sketch_save_button")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save")
                        }
                    }
                }

                // Drawing Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                        .onSizeChanged { canvasSize = it }
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(toolMode, activeColor, activeWidth, activeAlpha) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        currentPoints = listOf(offset)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        currentPoints = currentPoints + change.position
                                    },
                                    onDragEnd = {
                                        if (currentPoints.isNotEmpty()) {
                                            strokes.add(
                                                SketchStroke(
                                                    points = currentPoints,
                                                    color = activeColor,
                                                    strokeWidth = activeWidth,
                                                    alpha = activeAlpha
                                                )
                                            )
                                            currentPoints = emptyList()
                                        }
                                    },
                                    onDragCancel = {
                                        currentPoints = emptyList()
                                    }
                                )
                            }
                    ) {
                        fun drawStroke(st: SketchStroke) {
                            if (st.points.isEmpty()) return
                            val c = st.color.copy(alpha = st.alpha)
                            if (st.points.size == 1) {
                                drawCircle(color = c, radius = st.strokeWidth / 2f, center = st.points.first())
                            } else {
                                val path = Path().apply {
                                    moveTo(st.points.first().x, st.points.first().y)
                                    st.points.drop(1).forEach { lineTo(it.x, it.y) }
                                }
                                drawPath(
                                    path = path,
                                    color = c,
                                    style = Stroke(width = st.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }

                        strokes.forEach { drawStroke(it) }
                        if (currentPoints.isNotEmpty()) {
                            drawStroke(SketchStroke(currentPoints, activeColor, activeWidth, activeAlpha))
                        }
                    }
                }

                // Tool Controls
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = toolMode == 0,
                            onClick = { toolMode = 0 },
                            label = { Text("Pen") },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        FilterChip(
                            selected = toolMode == 1,
                            onClick = { toolMode = 1 },
                            label = { Text("Highlighter") },
                            leadingIcon = { Icon(Icons.Default.Brush, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                        FilterChip(
                            selected = toolMode == 2,
                            onClick = { toolMode = 2 },
                            label = { Text("Eraser") },
                            leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )

                        Spacer(Modifier.width(8.dp))

                        palette.forEach { c ->
                            val selected = selectedColor == c && toolMode != 2
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        selectedColor = c
                                        if (toolMode == 2) toolMode = 0
                                    }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Size", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(12.dp))
                        Slider(
                            value = baseWidth,
                            onValueChange = { baseWidth = it },
                            valueRange = 3f..28f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
