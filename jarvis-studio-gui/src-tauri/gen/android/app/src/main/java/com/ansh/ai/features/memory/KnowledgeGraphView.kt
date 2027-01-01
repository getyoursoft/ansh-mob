package com.ansh.ai.features.memory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshLavender
import com.ansh.ai.data.models.MemoryEntry
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private data class GraphNode(
    val id: String,
    val label: String,
    val count: Int,
    val isHub: Boolean,
    val x: Float,
    val y: Float,
)

/**
 * Interactive AI Knowledge Graph linking ANSH memories by category & shared topics.
 * Tap any category node to inspect all connected memories directly underneath.
 */
@Composable
fun KnowledgeGraphView(
    memories: List<MemoryEntry>,
    modifier: Modifier = Modifier,
) {
    val grouped = remember(memories) {
        memories.groupBy { it.category.ifBlank { "General" } }
            .entries
            .sortedByDescending { it.value.size }
            .take(10)
    }
    var selectedCategory by remember(grouped) {
        mutableStateOf(grouped.firstOrNull()?.key)
    }

    val crossLinks = remember(grouped) {
        val keywords = grouped.associate { (cat, list) ->
            cat to list.flatMap { it.content.lowercase().split(Regex("[^a-z0-9]+")) }
                .filter { it.length >= 4 }
                .toSet()
        }
        val edges = mutableListOf<Pair<String, String>>()
        val keys = grouped.map { it.key }
        for (i in keys.indices) {
            for (j in i + 1 until keys.size) {
                if (keywords[keys[i]].orEmpty().intersect(keywords[keys[j]].orEmpty()).isNotEmpty()) {
                    edges.add(keys[i] to keys[j])
                }
            }
        }
        edges
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 92.dp),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            if (grouped.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp)) {
                    Text(
                        "Add notes in Memory to build your live Knowledge Graph.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(grouped) {
                            detectTapGestures { tap ->
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val orbit = minOf(size.width, size.height) * 0.34f
                                val hit = grouped.mapIndexed { idx, (cat, _) ->
                                    val angle = (2.0 * PI * idx / grouped.size.coerceAtLeast(1)) - PI / 2.0
                                    cat to Offset(
                                        cx + (cos(angle) * orbit).toFloat(),
                                        cy + (sin(angle) * orbit).toFloat(),
                                    )
                                }.minByOrNull { (_, pos) -> hypot(tap.x - pos.x, tap.y - pos.y) }
                                val hitRadiusPx = 42.dp.toPx()
                                if (hit != null && hypot(tap.x - hit.second.x, tap.y - hit.second.y) <= hitRadiusPx) {
                                    selectedCategory = hit.first
                                }
                            }
                        },
                ) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val orbit = size.minDimension * 0.34f
                    val nodes = grouped.mapIndexed { idx, (cat, items) ->
                        val angle = (2.0 * PI * idx / grouped.size.coerceAtLeast(1)) - PI / 2.0
                        GraphNode(
                            id = cat,
                            label = cat,
                            count = items.size,
                            isHub = false,
                            x = cx + (cos(angle) * orbit).toFloat(),
                            y = cy + (sin(angle) * orbit).toFloat(),
                        )
                    }
                    val posMap = nodes.associate { it.id to Offset(it.x, it.y) }

                    // Cross-topic edges (lavender)
                    crossLinks.forEach { (a, b) ->
                        val pa = posMap[a] ?: return@forEach
                        val pb = posMap[b] ?: return@forEach
                        drawLine(
                            color = AnshLavender.copy(alpha = 0.28f),
                            start = pa,
                            end = pb,
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                    // Hub-to-category edges
                    nodes.forEach { n ->
                        val isSel = n.id == selectedCategory
                        drawLine(
                            color = if (isSel) AnshAmber.copy(alpha = 0.75f) else Color(0xFF353841),
                            start = Offset(cx, cy),
                            end = Offset(n.x, n.y),
                            strokeWidth = if (isSel) 2.2.dp.toPx() else 1.2.dp.toPx(),
                        )
                    }
                    // Center hub
                    drawCircle(color = Color(0xFF3A2B11), radius = 26.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = AnshAmber, radius = 9.dp.toPx(), center = Offset(cx, cy))

                    // Category nodes
                    nodes.forEach { n ->
                        val isSel = n.id == selectedCategory
                        val r = (12f + n.count.coerceAtMost(8) * 1.8f).dp.toPx()
                        drawCircle(
                            color = if (isSel) AnshAmber else Color(0xFF2A2540),
                            radius = r,
                            center = Offset(n.x, n.y),
                        )
                        drawCircle(
                            color = if (isSel) Color(0xFFFFD58A) else AnshLavender,
                            radius = r * 0.42f,
                            center = Offset(n.x, n.y),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (grouped.isNotEmpty()) {
            val activeCat = selectedCategory ?: grouped.first().key
            val items = grouped.firstOrNull { it.key == activeCat }?.value.orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "NODE · ${activeCat.uppercase()} (${items.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp,
                    ),
                    color = AnshAmber,
                )
                items.take(6).forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = entry.content,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
        }
    }
}
