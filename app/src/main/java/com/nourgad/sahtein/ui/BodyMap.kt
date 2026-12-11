package com.nourgad.sahtein.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.Muscle
import com.nourgad.sahtein.domain.S
import kotlinx.coroutines.delay

/* Anatomical body map, original artwork. Shapes live in a 200 x 420 box. */

private const val BOX_W = 200f
private const val BOX_H = 420f
private val SILHOUETTE = listOf("M100 56 L90 56 C88 64 80 68 62 72 C46 74 38 86 38 102 C38 118 40 130 39 146 C34 166 31 186 31 206 C28 214 30 226 36 230 C44 230 46 220 45 206 C52 188 58 168 60 150 C64 136 66 124 67 116 C68 140 66 170 69 196 C66 230 70 270 76 296 C74 330 76 370 79 394 C74 402 78 410 88 410 C96 410 96 400 93 394 C96 360 98 330 97 300 C99 280 99 240 100 214 Z", "M 100 56 L 110 56 C 112 64 120 68 138 72 C 154 74 162 86 162 102 C 162 118 160 130 161 146 C 166 166 169 186 169 206 C 172 214 170 226 164 230 C 156 230 154 220 155 206 C 148 188 142 168 140 150 C 136 136 134 124 133 116 C 132 140 134 170 131 196 C 134 230 130 270 124 296 C 126 330 124 370 121 394 C 126 402 122 410 112 410 C 104 410 104 400 107 394 C 104 360 102 330 103 300 C 101 280 101 240 100 214 Z")

private val FRONT_PATHS: Map<Muscle, List<String>> = mapOf(
    Muscle.UPPER_BACK to listOf("M89 60 C84 65 76 69 66 73 L86 76 C88 70 89 65 89 60 Z", "M 111 60 C 116 65 124 69 134 73 L 114 76 C 112 70 111 65 111 60 Z"),
    Muscle.SHOULDERS to listOf("M62 75 C50 75 42 85 41 100 C41 107 43 111 46 113 C51 103 57 95 65 89 C66 84 65 79 62 75 Z", "M 138 75 C 150 75 158 85 159 100 C 159 107 157 111 154 113 C 149 103 143 95 135 89 C 134 84 135 79 138 75 Z"),
    Muscle.CHEST to listOf("M68 79 L97 81 L97 112 C88 118 76 116 69 108 C65 100 65 88 68 79 Z", "M 132 79 L 103 81 L 103 112 C 112 118 124 116 131 108 C 135 100 135 88 132 79 Z"),
    Muscle.BICEPS to listOf("M46 118 C51 108 58 100 64 97 C66 112 62 130 57 145 C51 148 46 146 43 142 C42 134 43 126 46 118 Z", "M 154 118 C 149 108 142 100 136 97 C 134 112 138 130 143 145 C 149 148 154 146 157 142 C 158 134 157 126 154 118 Z"),
    Muscle.FOREARMS to listOf("M42 149 C47 152 52 152 56 150 C56 168 50 188 44 203 L35 203 C35 186 37 166 42 149 Z", "M 158 149 C 153 152 148 152 144 150 C 144 168 150 188 156 203 L 165 203 C 165 186 163 166 158 149 Z"),
    Muscle.ABS to listOf("M86 119 L98 119 L98 134 L86 134 Z", "M 114 119 L 102 119 L 102 134 L 114 134 Z", "M86 137 L98 137 L98 152 L86 152 Z", "M 114 137 L 102 137 L 102 152 L 114 152 Z", "M86 155 L98 155 L98 170 L86 170 Z", "M 114 155 L 102 155 L 102 170 L 114 170 Z", "M87 173 L98 173 L98 198 C93 196 89 186 87 173 Z", "M 113 173 L 102 173 L 102 198 C 107 196 111 186 113 173 Z"),
    Muscle.OBLIQUES to listOf("M70 113 C76 119 81 121 83 123 L83 184 C77 180 72 171 70 160 C68 144 68 128 70 113 Z", "M 130 113 C 124 119 119 121 117 123 L 117 184 C 123 180 128 171 130 160 C 132 144 132 128 130 113 Z"),
    Muscle.QUADS to listOf("M72 200 C80 198 90 202 97 211 L96 279 C92 291 84 295 78 291 C72 269 68 239 72 200 Z", "M 128 200 C 120 198 110 202 103 211 L 104 279 C 108 291 116 295 122 291 C 128 269 132 239 128 200 Z"),
    Muscle.CALVES to listOf("M79 304 C86 300 93 304 94 310 C94 340 92 368 90 390 L82 390 C78 368 76 340 79 304 Z", "M 121 304 C 114 300 107 304 106 310 C 106 340 108 368 110 390 L 118 390 C 122 368 124 340 121 304 Z"),
)

private val BACK_PATHS: Map<Muscle, List<String>> = mapOf(
    Muscle.UPPER_BACK to listOf("M100 58 C92 62 80 68 66 74 C78 80 88 94 100 121 Z", "M 100 58 C 108 62 120 68 134 74 C 122 80 112 94 100 121 Z"),
    Muscle.SHOULDERS to listOf("M62 75 C50 75 42 85 41 100 C41 107 43 111 46 113 C51 103 57 95 65 89 C66 84 65 79 62 75 Z", "M 138 75 C 150 75 158 85 159 100 C 159 107 157 111 154 113 C 149 103 143 95 135 89 C 134 84 135 79 138 75 Z"),
    Muscle.LATS to listOf("M68 90 C78 95 88 108 97 127 L97 150 C90 160 80 167 73 170 C69 148 65 118 68 90 Z", "M 132 90 C 122 95 112 108 103 127 L 103 150 C 110 160 120 167 127 170 C 131 148 135 118 132 90 Z"),
    Muscle.TRICEPS to listOf("M46 118 C51 108 58 100 64 97 C66 112 62 130 57 145 C51 148 46 146 43 142 C42 134 43 126 46 118 Z", "M 154 118 C 149 108 142 100 136 97 C 134 112 138 130 143 145 C 149 148 154 146 157 142 C 158 134 157 126 154 118 Z"),
    Muscle.FOREARMS to listOf("M42 149 C47 152 52 152 56 150 C56 168 50 188 44 203 L35 203 C35 186 37 166 42 149 Z", "M 158 149 C 153 152 148 152 144 150 C 144 168 150 188 156 203 L 165 203 C 165 186 163 166 158 149 Z"),
    Muscle.LOWER_BACK to listOf("M97 155 C90 164 82 171 76 175 L78 190 C86 192 93 193 97 193 Z", "M 103 155 C 110 164 118 171 124 175 L 122 190 C 114 192 107 193 103 193 Z"),
    Muscle.GLUTES to listOf("M98 198 C88 196 77 198 71 206 C67 222 70 238 80 242 C90 244 97 238 98 230 Z", "M 102 198 C 112 196 123 198 129 206 C 133 222 130 238 120 242 C 110 244 103 238 102 230 Z"),
    Muscle.HAMSTRINGS to listOf("M72 246 C80 248 90 248 97 245 L96 289 C92 295 84 297 78 293 C72 279 70 261 72 246 Z", "M 128 246 C 120 248 110 248 103 245 L 104 289 C 108 295 116 297 122 293 C 128 279 130 261 128 246 Z"),
    Muscle.CALVES to listOf("M79 302 C86 298 95 304 95 318 C95 340 92 360 90 386 L82 386 C76 360 75 330 79 302 Z", "M 121 302 C 114 298 105 304 105 318 C 105 340 108 360 110 386 L 118 386 C 124 360 125 330 121 302 Z"),
)

private class Shape(val muscle: Muscle, val path: Path, val region: android.graphics.Region)

private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

private fun shapes(src: Map<Muscle, List<String>>): List<Shape> {
    val clip = android.graphics.Region(0, 0, BOX_W.toInt(), BOX_H.toInt())
    return src.flatMap { (m, ds) -> ds.map { d ->
        val p = parse(d)
        Shape(m, p, android.graphics.Region().apply { setPath(p.asAndroidPath(), clip) })
    } }
}

private val silhouette by lazy { SILHOUETTE.map(::parse) }
private val frontShapes by lazy { shapes(FRONT_PATHS) }
private val backShapes by lazy { shapes(BACK_PATHS) }

/** Tappable front/back muscle map. [trained] muscles glow in the accent colour. */
@Composable
fun BodyMap(onMuscle: (Muscle) -> Unit, modifier: Modifier = Modifier, trained: Set<Muscle> = emptySet()) {
    val l = LocalLang.current
    var pressed by remember { mutableStateOf<Muscle?>(null) }
    LaunchedEffect(pressed) { pressed?.let { delay(160); onMuscle(it); pressed = null } }
    AppCard(modifier) {
        Text(tr(S.bodyMap), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Figure(tr(S.front), frontShapes, trained, pressed, { if (pressed == null) pressed = it }, Modifier.weight(1f))
            Figure(tr(S.backSide), backShapes, trained, pressed, { if (pressed == null) pressed = it }, Modifier.weight(1f))
        }
        if (trained.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 10.dp)) {
            Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(l.pick("Trained in the last 7 days", "اتمرنت عليها آخر ٧ أيام"), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Figure(label: String, shapes: List<Shape>, trained: Set<Muscle>, pressed: Muscle?, onTap: (Muscle) -> Unit, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val muscle = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f)
    val glow by animateFloatAsState(if (pressed != null) 1f else 0f, label = "press")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.fillMaxWidth(0.92f).aspectRatio(BOX_W / BOX_H).pointerInput(shapes) {
                detectTapGestures { pos ->
                    val k = size.width / BOX_W
                    val x = (pos.x / k).toInt(); val y = (pos.y / k).toInt()
                    // nearest hit within a small radius makes thin muscles easier to tap
                    val hit = shapes.firstOrNull { it.region.contains(x, y) }
                        ?: listOf(-4 to 0, 4 to 0, 0 to -4, 0 to 4).firstNotNullOfOrNull { (dx, dy) -> shapes.firstOrNull { s -> s.region.contains(x + dx, y + dy) } }
                    hit?.let { onTap(it.muscle) }
                }
            }
        ) {
            val k = size.width / BOX_W
            scale(k, k, pivot = Offset.Zero) {
                silhouette.forEach { drawPath(it, base) }
                drawOval(base, topLeft = Offset(83f, 13f), size = androidx.compose.ui.geometry.Size(34f, 42f))
                shapes.forEach { s ->
                    val c = when {
                        s.muscle == pressed -> accent.copy(alpha = 0.6f + 0.4f * glow)
                        s.muscle in trained -> accent.copy(alpha = 0.85f)
                        else -> muscle
                    }
                    drawPath(s.path, c)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
