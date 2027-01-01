package com.nourgad.sahtein.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.AvatarState
import kotlin.math.max
import kotlin.math.min

private fun c(hex: Long) = Color(hex)
private val SkinHi = c(0xFFFBE0C8); private val SkinMid = c(0xFFEDBB94); private val SkinLo = c(0xFFC98A60)
private val HairHi = c(0xFF7A5238); private val HairLo = c(0xFF24150C)

private val shirtsM = listOf(c(0xFFB0B6BD) to c(0xFF7D858E), c(0xFF7FA8F5) to c(0xFF3F6FD6), c(0xFF4CC38A) to c(0xFF1E8A57), c(0xFFFFA24C) to c(0xFFE0701A), c(0xFF2BB3A6) to c(0xFF0B7A70))
private val shirtsF = listOf(c(0xFFC9B8D8) to c(0xFF8E7AA6), c(0xFFF49AC1) to c(0xFFD9588F), c(0xFFA78BFA) to c(0xFF7C4DDB), c(0xFFFF8A80) to c(0xFFE0524A), c(0xFF2BB3A6) to c(0xFF0B7A70))
private val bgs = listOf(c(0xFFE9ECEF), c(0xFFE3ECFF), c(0xFFE0F6EC), c(0xFFFFF0E0), c(0xFFDDF7F3))

/**
 * Soft 3D-style character. [stage] 1 (sleepy, round belly) … 5 (fit champion flexing). [female] adds a ponytail and lashes.
 * With [photo], the user's own face is shown in the head (round, with a light rim).
 */
@Composable
fun AvatarFigure(female: Boolean, stage: Int, modifier: Modifier = Modifier.size(120.dp, 168.dp), photo: ImageBitmap? = null, background: Boolean = true) {
    val s = stage.coerceIn(1, 5)
    Canvas(modifier) { drawAvatar(female, s, photo, background) }
}

private fun DrawScope.drawAvatar(female: Boolean, s: Int, photo: ImageBitmap?, background: Boolean) {
    val u = min(size.width / 100f, size.height / 140f)
    val ox = (size.width - 100 * u) / 2; val oy = (size.height - 140 * u) / 2
    fun p(x: Float, y: Float) = Offset(ox + x * u, oy + y * u)
    fun sz(w: Float, h: Float) = Size(w * u, h * u)
    /** Radial "lit from top-left" brush for a box (like SVG cx=35% cy=28% r=80%). */
    fun lit(x: Float, y: Float, w: Float, h: Float, hi: Color, lo: Color, mid: Color? = null) = Brush.radialGradient(
        if (mid != null) listOf(hi, mid, lo) else listOf(hi, lo), center = p(x + w * 0.36f, y + h * 0.3f), radius = max(w, h) * u * 0.85f)
    fun limb(a: Offset, b: Offset) = Brush.linearGradient(listOf(c(0xFFF6D1B0), c(0xFFE2A982), c(0xFFBE8058)),
        start = Offset(min(a.x, b.x) - 6 * u, 0f), end = Offset(max(a.x, b.x) + 6 * u, 0f))
    fun ball(cx: Float, cy: Float, r: Float, hi: Color = SkinHi, mid: Color = SkinMid, lo: Color = SkinLo) =
        drawCircle(lit(cx - r, cy - r, 2 * r, 2 * r, hi, lo, mid), r * u, p(cx, cy))

    val belly = floatArrayOf(0f, 1.38f, 1.18f, 1.03f, 0.93f, 0.88f)[s]
    val sh = floatArrayOf(0f, 0.86f, 0.94f, 1f, 1.12f, 1.22f)[s] * if (female) 0.9f else 1f
    val arm = floatArrayOf(0f, 7.5f, 8f, 8.5f, 10f, 11.5f)[s]
    val slouch = floatArrayOf(0f, 5f, 2.5f, 0f, 0f, 0f)[s]
    val (shirtHi, shirtLo) = (if (female) shirtsF else shirtsM)[s - 1]

    if (background) drawCircle(Brush.radialGradient(listOf(Color.White, bgs[s - 1]), center = p(50f, 56f), radius = 50 * u), 48 * u, p(50f, 66f))
    drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent), center = p(50f, 132f), radius = 30 * u), p(20f, 127f), sz(60f, 10f))

    // legs + shoes
    val lw = if (s < 4) 10.5f else 12f
    for (x in listOf(-9f, 9f)) {
        val a = p(50 + x, 100f); val b = p(50 + x * 1.08f, 127f)
        drawLine(limb(a, b), a, b, lw * u, StrokeCap.Round)
        val sx = 50 + x * 1.1f + if (x > 0) 2 else -2
        drawOval(lit(sx - 7.5f, 125.5f, 15f, 8f, Color.White, c(0xFFC9CED3)), p(sx - 7.5f, 125.5f), sz(15f, 8f))
    }
    // shorts
    val bw = max(1f, belly)
    drawRoundRect(Brush.linearGradient(listOf(c(0xFF46535C), c(0xFF1F282E)), start = p(50 - 19 * bw, 0f), end = p(50 + 19 * bw, 0f)),
        p(50 - 19 * bw, 92f), sz(38 * bw, 19f), CornerRadius(7 * u))

    // torso
    val tw = 40 * sh; val ww = 30 * belly; val y0 = 50 + slouch; val bulge = 7 * (belly - 0.88f) * 2
    val torso = Path().apply {
        moveTo(p(50 - tw / 2, y0).x, p(0f, y0).y)
        quadraticBezierTo(p(50f, y0 - 4).x, p(0f, y0 - 4).y, p(50 + tw / 2, y0).x, p(0f, y0).y)
        quadraticBezierTo(p(50 + ww / 2 + bulge, 78f).x, p(0f, 78f).y, p(50 + ww / 2, 98f).x, p(0f, 98f).y)
        quadraticBezierTo(p(50f, 101 + belly * 2).x, p(0f, 101 + belly * 2).y, p(50 - ww / 2, 98f).x, p(0f, 98f).y)
        quadraticBezierTo(p(50 - ww / 2 - bulge, 78f).x, p(0f, 78f).y, p(50 - tw / 2, y0).x, p(0f, y0).y)
        close()
    }
    val tLeft = 50 - max(tw, ww + bulge * 2) / 2; val tWidth = max(tw, ww + bulge * 2)
    drawPath(torso, lit(tLeft, y0, tWidth, 50f, shirtHi, shirtLo))
    drawPath(torso, Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), center = p(tLeft + tWidth * 0.3f, y0 + 10), radius = 22 * u))
    if (s >= 4) {
        drawLine(Color.Black.copy(alpha = 0.14f), p(50f, y0 + 6), p(50f, y0 + 18), 1.2f * u)
        if (!female) {
            val pec = Path().apply {
                moveTo(p(38f, y0 + 10).x, p(0f, y0 + 10).y)
                quadraticBezierTo(p(44f, y0 + 14).x, p(0f, y0 + 14).y, p(50f, y0 + 10).x, p(0f, y0 + 10).y)
                quadraticBezierTo(p(56f, y0 + 14).x, p(0f, y0 + 14).y, p(62f, y0 + 10).x, p(0f, y0 + 10).y)
            }
            drawPath(pec, Color.Black.copy(alpha = 0.13f), style = Stroke(1.2f * u))
        }
    }

    // arms (poses per stage)
    val shL = Offset(50 - tw / 2 + 3, 54 + slouch); val shR = Offset(50 + tw / 2 - 3, 54 + slouch)
    val hands: Pair<Offset, Offset>; val elbows: Pair<Offset, Offset>?
    when (s) {
        5 -> { hands = Offset(15f, 33f) to Offset(85f, 33f); elbows = Offset(11f, 52f) to Offset(89f, 52f) }
        4 -> { hands = Offset(50 - ww / 2 - 1, 86f) to Offset(50 + ww / 2 + 1, 86f); elbows = Offset(15f, 72f) to Offset(85f, 72f) }
        1 -> { hands = Offset(28f, 93f) to Offset(74f, 88f); elbows = null }
        else -> { hands = Offset(23f, 88f) to Offset(77f, 88f); elbows = null }
    }
    listOf(Triple(shL, elbows?.first, hands.first), Triple(shR, elbows?.second, hands.second)).forEachIndexed { i, (a, e0, h) ->
        val e = e0 ?: Offset((a.x + h.x) / 2 + if (i == 0) -3 else 3, (a.y + h.y) / 2)
        val A = p(a.x, a.y); val E = p(e.x, e.y); val H = p(h.x, h.y)
        drawLine(limb(A, E), A, E, arm * u, StrokeCap.Round)
        drawLine(limb(E, H), E, H, arm * 0.9f * u, StrokeCap.Round)
        val m = Offset(a.x * 0.6f + e.x * 0.4f, a.y * 0.6f + e.y * 0.4f)
        drawLine(Brush.linearGradient(listOf(shirtHi, shirtLo), start = p(min(a.x, m.x) - 6, 0f), end = p(max(a.x, m.x) + 6, 0f)), A, p(m.x, m.y), arm * 1.25f * u, StrokeCap.Round)
        if (s >= 4) {
            val bx = (a.x + e.x) / 2; val by = (a.y + e.y) / 2 - 2
            drawOval(lit(bx - arm * 0.7f, by - arm * 0.6f, arm * 1.4f, arm * 1.2f, SkinHi, SkinLo, SkinMid), p(bx - arm * 0.7f, by - arm * 0.6f), sz(arm * 1.4f, arm * 1.2f))
        }
        ball(h.x, h.y, arm * 0.62f)
    }
    if (s == 1) { // soda
        val h = hands.second
        drawRoundRect(lit(h.x - 4.5f, h.y - 13, 9f, 14f, c(0xFFFF6B6B), c(0xFFC62828)), p(h.x - 4.5f, h.y - 13), sz(9f, 14f), CornerRadius(2 * u))
        drawLine(Color.White, p(h.x + 2, h.y - 13), p(h.x + 4, h.y - 19), 1.5f * u, StrokeCap.Round)
    }
    if (s == 5) { // medal
        drawLine(c(0xFFE53935), p(43f, y0), p(50f, y0 + 16), 2.5f * u); drawLine(c(0xFFE53935), p(57f, y0), p(50f, y0 + 16), 2.5f * u)
        ball(50f, y0 + 20, 5.5f, c(0xFFFFF3B0), c(0xFFFFC83D), c(0xFFC98A0B))
    }

    // neck + head
    val hy = 32 + slouch * 1.4f
    drawLine(limb(p(46f, 0f), p(54f, 0f)), p(50f, hy + 10), p(50f, 52 + slouch), 9 * u, StrokeCap.Round)
    if (photo != null) {
        val r = 18.5f
        drawCircle(Color.White, (r + 1.8f) * u, p(50f, hy))
        val circle = Path().apply { addOval(Rect(p(50 - r, hy - r), sz(2 * r, 2 * r))) }
        clipPath(circle) {
            val side = min(photo.width, photo.height)
            drawImage(photo, IntOffset((photo.width - side) / 2, (photo.height - side) / 2), IntSize(side, side),
                IntOffset(p(50 - r, hy - r).x.toInt(), p(50 - r, hy - r).y.toInt()), IntSize((2 * r * u).toInt(), (2 * r * u).toInt()))
        }
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), center = p(44f, hy - 8), radius = 12 * u), r * u, p(50f, hy))
        if (s == 5) drawArc(c(0xFFE53935), 200f, 140f, false, p(50 - r, hy - r - 1), sz(2 * r, 2 * r), style = Stroke(3.2f * u, cap = StrokeCap.Round))
        if (s == 1) drawZz(::p, u, 50 + r, hy - r)
        return
    }
    val R = 17f
    if (female) { // ponytail behind
        val tail = Path().apply {
            moveTo(p(50 + R - 6, hy - R + 2).x, p(0f, hy - R + 2).y)
            quadraticBezierTo(p(50 + R + 14, hy - R + 4).x, p(0f, hy - R + 4).y, p(50 + R + 6, hy + 14).x, p(0f, hy + 14).y)
            quadraticBezierTo(p(50 + R + 2, hy + 4).x, p(0f, hy + 4).y, p(50 + R - 4, hy - 2).x, p(0f, hy - 2).y)
            close()
        }
        drawPath(tail, lit(50 + R - 6, hy - R, 20f, 30f, HairHi, HairLo))
    }
    ball(50 - R + 0.5f, hy + 1, 3f); ball(50 + R - 0.5f, hy + 1, 3f) // ears
    ball(50f, hy, R)
    val hair = Path().apply {
        if (female) {
            moveTo(p(50 - R - 1, hy + 6).x, p(0f, hy + 6).y)
            quadraticBezierTo(p(50 - R - 1, hy - R - 3).x, p(0f, hy - R - 3).y, p(50f, hy - R - 1.5f).x, p(0f, hy - R - 1.5f).y)
            quadraticBezierTo(p(50 + R + 1, hy - R - 3).x, p(0f, hy - R - 3).y, p(50 + R + 1, hy + 6).x, p(0f, hy + 6).y)
            quadraticBezierTo(p(50 + R - 1, hy - 6).x, p(0f, hy - 6).y, p(50 + R - 5, hy - 8).x, p(0f, hy - 8).y)
            quadraticBezierTo(p(50f, hy - 4).x, p(0f, hy - 4).y, p(42f, hy - 11).x, p(0f, hy - 11).y)
            quadraticBezierTo(p(50 - R + 2, hy - 6).x, p(0f, hy - 6).y, p(50 - R + 2, hy + 6).x, p(0f, hy + 6).y)
        } else {
            moveTo(p(50 - R, hy - 1).x, p(0f, hy - 1).y)
            quadraticBezierTo(p(50 - R, hy - R - 3).x, p(0f, hy - R - 3).y, p(50f, hy - R - 1.5f).x, p(0f, hy - R - 1.5f).y)
            quadraticBezierTo(p(50 + R, hy - R - 3).x, p(0f, hy - R - 3).y, p(50 + R, hy - 1).x, p(0f, hy - 1).y)
            quadraticBezierTo(p(50 + R - 2, hy - 9).x, p(0f, hy - 9).y, p(55f, hy - 10).x, p(0f, hy - 10).y)
            quadraticBezierTo(p(46f, hy - 7).x, p(0f, hy - 7).y, p(50 - R + 2, hy - 4).x, p(0f, hy - 4).y)
        }
        close()
    }
    drawPath(hair, lit(50 - R, hy - R - 3, 2 * R, R, HairHi, HairLo))
    if (female) ball(50 + R - 3, hy - R + 3, 3f, c(0xFFFF8A80), c(0xFFE53935), c(0xFFB71C1C)) // hair tie

    // face
    val ey = hy + 2
    val brown = c(0xFF3A2416)
    if (s == 1) {
        for (x in listOf(-6f, 6f)) drawArc(brown, 20f, 140f, false, p(50 + x - 3, ey - 2), sz(6f, 3.5f), style = Stroke(1.3f * u, cap = StrokeCap.Round))
    } else {
        for (x in listOf(-5.8f, 5.8f)) {
            val ry = if (s > 2) 3.8f else 2.8f
            drawOval(Color.White, p(50 + x - 3.3f, ey - ry), sz(6.6f, ry * 2))
            drawCircle(c(0xFF3B2314), 2f * u, p(50 + x + 0.3f, ey + 0.3f))
            drawCircle(Color.White, 0.7f * u, p(50 + x + 0.9f, ey - 0.6f))
            if (s == 2) drawLine(SkinMid, p(50 + x - 3.4f, ey - 1.6f), p(50 + x + 3.4f, ey - 1.6f), 2.4f * u) // heavy lids
            if (female) drawLine(c(0xFF2A1A10), p(50 + x + if (x > 0) 2.6f else -2.6f, ey - 2.4f), p(50 + x + if (x > 0) 4.2f else -4.2f, ey - 3.6f), 0.9f * u, StrokeCap.Round)
        }
    }
    if (s >= 4) {
        drawLine(brown, p(41f, ey - 5), p(47f, ey - 4.3f), 1.4f * u, StrokeCap.Round); drawLine(brown, p(53f, ey - 4.3f), p(59f, ey - 5), 1.4f * u, StrokeCap.Round)
    } else {
        drawArc(brown, 200f, 140f, false, p(41.5f, ey - 6.5f), sz(5.5f, 2.5f), style = Stroke(1.1f * u)); drawArc(brown, 200f, 140f, false, p(53f, ey - 6.5f), sz(5.5f, 2.5f), style = Stroke(1.1f * u))
    }
    drawOval(SkinLo.copy(alpha = 0.6f), p(48.6f, ey + 3f), sz(2.8f, 2f))
    drawOval(c(0xFFFF7A7A).copy(alpha = 0.28f), p(37.7f, ey + 3.2f), sz(5.6f, 3.6f)); drawOval(c(0xFFFF7A7A).copy(alpha = 0.28f), p(56.7f, ey + 3.2f), sz(5.6f, 3.6f))
    val my = ey + 8; val lip = c(0xFF7A3B2E)
    when (s) {
        1 -> drawArc(lip, 200f, 140f, false, p(46.5f, my - 1f), sz(7f, 4f), style = Stroke(1.3f * u, cap = StrokeCap.Round))
        2 -> drawLine(lip, p(47f, my), p(53f, my), 1.3f * u, StrokeCap.Round)
        3 -> drawArc(lip, 20f, 140f, false, p(46.2f, my - 3f), sz(7.6f, 5f), style = Stroke(1.3f * u, cap = StrokeCap.Round))
        else -> {
            drawArc(c(0xFF8D2B2B), 0f, 180f, true, p(45.5f, my - 4f), sz(9f, 8f))
            drawRect(Color.White, p(46.6f, my - 0.2f), sz(6.8f, 1.2f))
        }
    }
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.4f), Color.Transparent), center = p(44f, hy - 8), radius = 11 * u), R * u, p(50f, hy))
    if (s == 5) drawArc(c(0xFFE53935), 200f, 140f, false, p(50 - R, hy - R + 2), sz(2 * R, 2 * R), style = Stroke(3.2f * u, cap = StrokeCap.Round))
    if (s == 1) drawZz(::p, u, 50 + R, hy - R)
}

private fun DrawScope.drawZz(p: (Float, Float) -> Offset, u: Float, x: Float, y: Float) {
    val blue = Color(0xFF6C8EDB)
    fun z(x0: Float, y0: Float, w: Float) {
        drawLine(blue, p(x0, y0), p(x0 + w, y0), 1.5f * u, StrokeCap.Round)
        drawLine(blue, p(x0 + w, y0), p(x0, y0 + w), 1.5f * u, StrokeCap.Round)
        drawLine(blue, p(x0, y0 + w), p(x0 + w, y0 + w), 1.5f * u, StrokeCap.Round)
    }
    z(x + 2, y - 2, 4f); z(x + 7, y - 10, 6f)
}

/** Home card: the character, its level and what it takes to grow. [onGender] switches boy/girl, [onPhoto] adds or removes the user's face. */
@Composable
fun AvatarCard(female: Boolean, state: AvatarState, onGender: (Boolean) -> Unit, photo: ImageBitmap? = null, onPhoto: (() -> Unit)? = null, onRemovePhoto: (() -> Unit)? = null) {
    val l = LocalLang.current
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarFigure(female, state.stage, Modifier.size(104.dp, 146.dp), photo)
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
                if (onPhoto != null) Row {
                    TextButton(onClick = onPhoto, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("📷 " + if (photo == null) l.pick("Add my photo", "حط صورتي") else l.pick("Change photo", "غيّر الصورة")) }
                    if (photo != null && onRemovePhoto != null) TextButton(onClick = onRemovePhoto, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("✕") }
                }
            }
        }
    }
}
