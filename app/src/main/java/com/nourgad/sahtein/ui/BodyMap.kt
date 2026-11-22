package com.nourgad.sahtein.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.Muscle
import com.nourgad.sahtein.domain.S

/** A simple tappable body figure (front and back). Coordinates are in a 200 × 400 box. */
private data class Region(val muscle: Muscle, val rect: Rect)

private fun r(l: Float, t: Float, rr: Float, b: Float) = Rect(l, t, rr, b)

private val FRONT = listOf(
    Region(Muscle.SHOULDERS, r(38f, 62f, 68f, 92f)), Region(Muscle.SHOULDERS, r(132f, 62f, 162f, 92f)),
    Region(Muscle.CHEST, r(70f, 62f, 130f, 108f)),
    Region(Muscle.BICEPS, r(34f, 94f, 60f, 150f)), Region(Muscle.BICEPS, r(140f, 94f, 166f, 150f)),
    Region(Muscle.FOREARMS, r(28f, 152f, 56f, 212f)), Region(Muscle.FOREARMS, r(144f, 152f, 172f, 212f)),
    Region(Muscle.OBLIQUES, r(66f, 110f, 78f, 182f)), Region(Muscle.OBLIQUES, r(122f, 110f, 134f, 182f)),
    Region(Muscle.ABS, r(80f, 110f, 120f, 182f)),
    Region(Muscle.QUADS, r(68f, 192f, 98f, 292f)), Region(Muscle.QUADS, r(102f, 192f, 132f, 292f)),
    Region(Muscle.CALVES, r(72f, 300f, 96f, 384f)), Region(Muscle.CALVES, r(104f, 300f, 128f, 384f)),
)

private val BACK = listOf(
    Region(Muscle.UPPER_BACK, r(72f, 56f, 128f, 82f)),
    Region(Muscle.SHOULDERS, r(38f, 62f, 68f, 92f)), Region(Muscle.SHOULDERS, r(132f, 62f, 162f, 92f)),
    Region(Muscle.LATS, r(68f, 84f, 132f, 140f)),
    Region(Muscle.TRICEPS, r(34f, 94f, 60f, 150f)), Region(Muscle.TRICEPS, r(140f, 94f, 166f, 150f)),
    Region(Muscle.FOREARMS, r(28f, 152f, 56f, 212f)), Region(Muscle.FOREARMS, r(144f, 152f, 172f, 212f)),
    Region(Muscle.LOWER_BACK, r(78f, 142f, 122f, 182f)),
    Region(Muscle.GLUTES, r(68f, 184f, 132f, 222f)),
    Region(Muscle.HAMSTRINGS, r(68f, 224f, 98f, 292f)), Region(Muscle.HAMSTRINGS, r(102f, 224f, 132f, 292f)),
    Region(Muscle.CALVES, r(72f, 300f, 96f, 384f)), Region(Muscle.CALVES, r(104f, 300f, 128f, 384f)),
)

@Composable
fun BodyMap(onMuscle: (Muscle) -> Unit, modifier: Modifier = Modifier) {
    AppCard(modifier) {
        Text("🧍 ${tr(S.bodyMap)}", fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Figure(tr(S.front), FRONT, onMuscle, Modifier.weight(1f))
            Figure(tr(S.backSide), BACK, onMuscle, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Figure(label: String, regions: List<Region>, onMuscle: (Muscle) -> Unit, modifier: Modifier) {
    val muscleColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val skin = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.width(130.dp).aspectRatio(0.5f).pointerInput(regions) {
                detectTapGestures { pos ->
                    val sx = 200f / size.width
                    val sy = 400f / size.height
                    val p = Offset(pos.x * sx, pos.y * sy)
                    regions.firstOrNull { it.rect.contains(p) }?.let { onMuscle(it.muscle) }
                }
            }
        ) {
            val k = size.width / 200f
            fun box(rect: Rect, c: Color, radius: Float = 10f) = drawRoundRect(
                c, Offset(rect.left * k, rect.top * k), Size(rect.width * k, rect.height * k), CornerRadius(radius * k),
            )
            // silhouette
            drawCircle(skin, 22f * k, Offset(100f * k, 32f * k))
            box(r(62f, 56f, 138f, 186f), skin, 18f)                  // torso
            box(r(30f, 60f, 64f, 216f), skin, 14f)                   // left arm
            box(r(136f, 60f, 170f, 216f), skin, 14f)                 // right arm
            box(r(66f, 184f, 134f, 300f), skin, 14f)                 // thighs
            box(r(70f, 296f, 130f, 392f), skin, 12f)                 // lower legs
            drawCircle(outline, 22f * k, Offset(100f * k, 32f * k), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
            // muscles
            regions.forEach { box(it.rect, muscleColor, 8f) }
        }
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}
