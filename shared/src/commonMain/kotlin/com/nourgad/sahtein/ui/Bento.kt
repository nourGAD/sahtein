package com.nourgad.sahtein.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** One shared visual language for Light and Dark, including nested screens. */
@Composable
fun BentoHeader(title: String, subtitle: String, icon: ImageVector = Icons.Default.AutoAwesome, modifier: Modifier = Modifier) {
    val dark = bentoDark()
    val foreground = if (dark) MaterialTheme.colorScheme.onSurface else Color.White
    val accent = if (dark) MaterialTheme.colorScheme.primary else Color(0xFFBDF8CF)
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(if (dark) listOf(Color(0xFF293C25), Color(0xFF1B2923)) else listOf(Color(0xFF095D47), Color(0xFF178060))))
            .padding(20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = foreground, style = MaterialTheme.typography.headlineSmall)
            if (subtitle.isNotBlank()) Text(subtitle, color = foreground.copy(alpha = .88f), style = MaterialTheme.typography.bodyMedium)
        }
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(accent.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(31.dp), tint = accent)
        }
    }
}

@Composable
fun BentoTile(title: String, subtitle: String, icon: ImageVector, modifier: Modifier = Modifier, alternate: Boolean = false, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val bg = if (alternate) c.tertiaryContainer else c.primaryContainer
    val ink = if (alternate) c.onTertiaryContainer else c.onPrimaryContainer
    Card(modifier = modifier, onClick = onClick, shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = bg, contentColor = ink)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp), tint = ink)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = .9f))
        }
    }
}

@Composable
fun BentoCoach(onClick: () -> Unit) {
    val l = LocalLang.current
    val c = MaterialTheme.colorScheme
    AppCard(modifier = Modifier.clickable(onClick = onClick), color = c.primaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(c.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.AutoAwesome, null, tint = c.onPrimary, modifier = Modifier.size(29.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(l.pick("SAHTEIN · AI", "صحتين · AI"), style = MaterialTheme.typography.labelMedium, color = c.onPrimaryContainer)
                Text(l.pick("Your wellness coach", "مدربك الذكي"), style = MaterialTheme.typography.titleLarge, color = c.onPrimaryContainer)
                Text(l.pick("Meals, movement & recovery", "أكل وتمارين وتعافي"), style = MaterialTheme.typography.bodySmall, color = c.onPrimaryContainer)
            }
            Icon(Icons.Default.ArrowForward, null, tint = c.onPrimaryContainer)
        }
    }
}
