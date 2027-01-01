package com.nourgad.sahtein.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.AvatarState

private val skin = Color(0xFFE0AC83)
private val skinShade = Color(0xFFC98E63)
private val hairColor = Color(0xFF2B1D14)

/** Cartoon character: [stage] 1 (sleepy, round, slouched) … 5 (fit champion). [female] changes hair, lashes and build. */
@Composable
fun AvatarFigure(female: Boolean, stage: Int, modifier: Modifier = Modifier.size(120.dp, 160.dp)) {
    val s = stage.coerceIn(1, 5)
    Canvas(modifier) { drawAvatar(female, s) }
}

private fun DrawScope.drawAvatar(female: Boolean, s: Int) {
    val w = size.width; val h = size.height
    val u = minOf(w / 100f, h / 140f) // design units: 100 × 140
    val cx = w / 2
    fun p(x: Float, y: Float) = Offset(cx + x * u, y * u + (h - 140 * u) / 2)

    // build per stage
    val belly = floatArrayOf(0f, 1.38f, 1.2f, 1.04f, 0.94f, 0.9f)[s]
    val shoulders = floatArrayOf(0f, 0.86f, 0.93f, 1f, 1.1f, 1.2f)[s] * if (female) 0.92f else 1f
    val arm = floatArrayOf(0f, 7f, 7.5f, 8f, 9.5f, 11f)[s]
    val slouch = floatArrayOf(0f, 6f, 3f, 0f, 0f, 0f)[s]
    val shirt = listOf(Color.Unspecified, Color(0xFF9AA0A6), Color(0xFF5B8DEF), Color(0xFF2E9E6A), Color(0xFFF08A24), Color(0xFF0F766E))[s]
    val shorts = if (s == 1) Color(0xFF7C8289) else Color(0xFF263238)

    // shadow
    drawOval(Color.Black.copy(alpha = 0.08f), p(-28f, 132f), Size(56 * u, 7 * u))
    // legs
    val legW = (if (s >= 4) 10f else 8.5f) * u
    drawLine(skin, p(-9f, 100f), p(-10f, 130f), legW, StrokeCap.Round)
    drawLine(skin, p(9f, 100f), p(10f, 130f), legW, StrokeCap.Round)
    drawLine(Color.White, p(-11f, 131f), p(-3f, 131f), 5 * u, StrokeCap.Round)
    drawLine(Color.White, p(11f, 131f), p(3f, 131f), 5 * u, StrokeCap.Round)
    // shorts
    drawRoundRect(shorts, p(-19f * belly.coerceAtLeast(1f), 92f), Size(38 * u * belly.coerceAtLeast(1f), 16 * u), CornerRadius(5 * u))

    // torso
    val topW = 40f * shoulders; val waistW = 30f * belly
    val torso = Path().apply {
        moveTo(p(-topW / 2, 50f + slouch).x, p(0f, 50f + slouch).y)
        lineTo(p(topW / 2, 50f + slouch).x, p(0f, 50f + slouch).y)
        quadraticBezierTo(p(waistW / 2 + 6 * (belly - 0.9f) * 10, 78f).x, p(0f, 78f).y, p(waistW / 2, 98f).x, p(0f, 98f).y)
        lineTo(p(-waistW / 2, 98f).x, p(0f, 98f).y)
        quadraticBezierTo(p(-waistW / 2 - 6 * (belly - 0.9f) * 10, 78f).x, p(0f, 78f).y, p(-topW / 2, 50f + slouch).x, p(0f, 50f + slouch).y)
        close()
    }
    drawPath(torso, shirt)
    if (s >= 4) { // chest / abs lines
        drawLine(Color.Black.copy(alpha = 0.12f), p(0f, 58f + slouch), p(0f, 70f), 1.5f * u)
        drawArc(Color.Black.copy(alpha = 0.12f), 200f, 140f, false, p(-14f, 56f), Size(12 * u, 10 * u), style = Stroke(1.5f * u))
        drawArc(Color.Black.copy(alpha = 0.12f), 200f, 140f, false, p(2f, 56f), Size(12 * u, 10 * u), style = Stroke(1.5f * u))
    }
    if (s == 1) drawCircle(Color.Black.copy(alpha = 0.06f), 16 * u, p(0f, 84f)) // belly

    // arms
    val shL = p(-topW / 2 + 3, 54f + slouch); val shR = p(topW / 2 - 3, 54f + slouch)
    val hands = when (s) {
        5 -> p(-34f, 30f) to p(34f, 30f)       // flexing up
        4 -> p(-30f, 64f) to p(30f, 64f)
        1 -> p(-22f, 92f) to p(24f, 88f)       // hanging, holding soda
        else -> p(-27f, 88f) to p(27f, 88f)
    }
    val elbowL = if (s == 5) p(-34f, 56f) else Offset((shL.x + hands.first.x) / 2 - 3 * u, (shL.y + hands.first.y) / 2)
    val elbowR = if (s == 5) p(34f, 56f) else Offset((shR.x + hands.second.x) / 2 + 3 * u, (shR.y + hands.second.y) / 2)
    listOf(Triple(shL, elbowL, hands.first), Triple(shR, elbowR, hands.second)).forEach { (a, e, hnd) ->
        drawLine(shirt, a, Offset((a.x + e.x) / 2, (a.y + e.y) / 2), arm * u * 1.15f, StrokeCap.Round) // sleeve
        drawLine(skin, Offset((a.x + e.x) / 2, (a.y + e.y) / 2), e, arm * u, StrokeCap.Round)
        drawLine(skin, e, hnd, arm * u * 0.9f, StrokeCap.Round)
        if (s >= 4) drawCircle(skinShade, arm * u * 0.62f, Offset((a.x + e.x * 2) / 3, (a.y + e.y * 2) / 3 - 2 * u)) // biceps
        drawCircle(skin, arm * u * 0.62f, hnd)
    }
    if (s == 1) { // soda cup
        val c = hands.second
        drawRoundRect(Color(0xFFD32F2F), Offset(c.x - 4 * u, c.y - 12 * u), Size(9 * u, 14 * u), CornerRadius(2 * u))
        drawLine(Color.White, Offset(c.x + 2 * u, c.y - 12 * u), Offset(c.x + 4 * u, c.y - 18 * u), 1.5f * u)
    }
    if (s == 5) { // medal
        drawLine(Color(0xFFD32F2F), p(-7f, 50f), p(0f, 66f), 2.5f * u); drawLine(Color(0xFFD32F2F), p(7f, 50f), p(0f, 66f), 2.5f * u)
        drawCircle(Color(0xFFFFC107), 5 * u, p(0f, 69f))
    }

    // neck + head
    val headY = 34f + slouch * 1.4f
    drawLine(skin, p(0f, headY + 10f), p(0f, 52f + slouch), 9 * u, StrokeCap.Round)
    if (female) { // hair behind (long)
        drawRoundRect(hairColor, p(-17f, headY - 14f), Size(34 * u, 36 * u), CornerRadius(14 * u))
        drawCircle(hairColor, 7 * u, p(15f, headY - 12f)) // bun / ponytail
    }
    drawCircle(skin, 15 * u, p(0f, headY))
    // hair top
    if (female) {
        drawArc(hairColor, 180f, 180f, true, p(-16f, headY - 16f), Size(32 * u, 22 * u))
    } else {
        drawArc(hairColor, 190f, 160f, true, p(-15.5f, headY - 16f), Size(31 * u, 18 * u))
    }
    if (s == 5) drawLine(Color(0xFFE53935), p(-15f, headY - 6f), p(15f, headY - 6f), 3.5f * u, StrokeCap.Round) // headband
    // eyes
    val eyeY = headY - 1f
    when (s) {
        1 -> { // sleepy
            drawLine(Color.Black, p(-8f, eyeY), p(-3f, eyeY), 1.8f * u, StrokeCap.Round)
            drawLine(Color.Black, p(3f, eyeY), p(8f, eyeY), 1.8f * u, StrokeCap.Round)
        }
        2 -> {
            drawArc(Color.Black, 0f, 180f, false, p(-8f, eyeY - 2f), Size(5 * u, 4 * u), style = Stroke(1.8f * u))
            drawArc(Color.Black, 0f, 180f, false, p(3f, eyeY - 2f), Size(5 * u, 4 * u), style = Stroke(1.8f * u))
        }
        else -> {
            drawCircle(Color.Black, 2.1f * u, p(-5.5f, eyeY)); drawCircle(Color.Black, 2.1f * u, p(5.5f, eyeY))
            drawCircle(Color.White, 0.7f * u, p(-4.8f, eyeY - 0.7f)); drawCircle(Color.White, 0.7f * u, p(6.2f, eyeY - 0.7f))
            if (s == 5) { // determined brows
                drawLine(hairColor, p(-9f, eyeY - 5f), p(-3f, eyeY - 4f), 1.8f * u, StrokeCap.Round)
                drawLine(hairColor, p(3f, eyeY - 4f), p(9f, eyeY - 5f), 1.8f * u, StrokeCap.Round)
            }
        }
    }
    if (female && s >= 3) {
        drawLine(Color.Black, p(-8.5f, eyeY - 2f), p(-9.5f, eyeY - 3.5f), 1f * u); drawLine(Color.Black, p(8.5f, eyeY - 2f), p(9.5f, eyeY - 3.5f), 1f * u)
    }
    // cheeks + mouth
    drawCircle(Color(0x33FF5252), 2.6f * u, p(-9f, headY + 4f)); drawCircle(Color(0x33FF5252), 2.6f * u, p(9f, headY + 4f))
    val mouthY = headY + 6f
    when (s) {
        1 -> drawArc(Color.Black, 200f, 140f, false, p(-4f, mouthY), Size(8 * u, 5 * u), style = Stroke(1.6f * u)) // frown
        2 -> drawLine(Color.Black, p(-3.5f, mouthY + 1f), p(3.5f, mouthY + 1f), 1.6f * u, StrokeCap.Round)
        3 -> drawArc(Color.Black, 20f, 140f, false, p(-4f, mouthY - 3f), Size(8 * u, 6 * u), style = Stroke(1.6f * u))
        else -> drawArc(Color(0xFF8D2B2B), 0f, 180f, true, p(-5f, mouthY - 3f), Size(10 * u, 8 * u)) // big smile
    }
    if (s == 1) { // zZ
        drawLine(Color(0xFF5B8DEF), p(18f, headY - 20f), p(24f, headY - 20f), 1.6f * u)
        drawLine(Color(0xFF5B8DEF), p(24f, headY - 20f), p(18f, headY - 14f), 1.6f * u)
        drawLine(Color(0xFF5B8DEF), p(18f, headY - 14f), p(24f, headY - 14f), 1.6f * u)
    }
}

/** Home card: the character, its level and what it takes to grow. [onGender] switches boy/girl. */
@Composable
fun AvatarCard(female: Boolean, state: AvatarState, onGender: (Boolean) -> Unit) {
    val l = LocalLang.current
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarFigure(female, state.stage, Modifier.size(96.dp, 128.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(l.pick("Your character", "شخصيتك"), style = MaterialTheme.typography.labelMedium)
                Text("${l.t(state.title)} · ${l.pick("Level", "مستوى")} ${state.stage}/5", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                LinearProgressIndicator(progress = { state.score / 100f }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                Text(state.nextHint?.let { l.t(it) } ?: l.pick("Top level! Keep it up to stay a champion.", "أعلى مستوى! كمّل عشان تفضل بطل."), style = MaterialTheme.typography.bodySmall)
                Text(l.pick("Based on your last 14 days.", "على حسب آخر ١٤ يوم."), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(!female, onClick = { onGender(false) }, label = { Text(l.pick("Boy", "ولد")) })
                    FilterChip(female, onClick = { onGender(true) }, label = { Text(l.pick("Girl", "بنت")) })
                }
            }
        }
    }
}
