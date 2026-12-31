package com.nourgad.sahtein.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nourgad.sahtein.domain.CustomExercise
import com.nourgad.sahtein.domain.CustomExerciseStore
import com.nourgad.sahtein.domain.Muscle
import com.nourgad.sahtein.domain.Place
import com.nourgad.sahtein.shared.decodeBase64Image
import com.nourgad.sahtein.shared.rememberPhotoPicker
import kotlin.random.Random

/** The photo the user took of the machine for one of their exercises (nothing if none). */
@Composable
fun ExercisePhoto(store: CustomExerciseStore, id: String, height: Dp = 180.dp, version: Int = 0) {
    val b64 = remember(id, version) { store.photo(id) } ?: return
    val img = remember(b64) { decodeBase64Image(b64) } ?: return
    Image(img, null, Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
}

/** "My exercises": the user's own exercises with photos, plus an Add button. */
@Composable
fun MyExercisesCard(store: CustomExerciseStore, place: Place, onOpen: (String) -> Unit) {
    val l = LocalLang.current
    var tick by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<CustomExercise?>(null) }
    var adding by remember { mutableStateOf(false) }
    val list = remember(tick, place) { store.load().filter { it.place == place } }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("📸 " + l.pick("My exercises", "تماريني"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Button(onClick = { adding = true }) { Text("＋ " + l.pick("Add", "ضيف")) }
        }
        Text(l.pick("Add any exercise or machine with a photo, so you remember it and log its sets next time.",
            "ضيف أي تمرين أو جهاز بصورته، عشان تفتكره وتسجّل جولاته المرة الجاية."), style = MaterialTheme.typography.bodySmall)
        list.forEach { x ->
            Row(Modifier.fillMaxWidth().clickable { onOpen(x.id) }.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp)) { ExercisePhoto(store, x.id, 56.dp, tick) }
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Text(x.name, fontWeight = FontWeight.SemiBold)
                    Text("${l.t(x.muscle.label)} · ${x.sets} × ${x.reps}", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = { editing = x }) { Text(l.pick("Edit", "عدّل")) }
            }
        }
    }
    if (adding || editing != null) CustomExerciseDialog(store, place, editing, onDone = { adding = false; editing = null; tick++ })
}

@Composable
fun CustomExerciseDialog(store: CustomExerciseStore, place: Place, existing: CustomExercise?, onDone: () -> Unit) {
    val l = LocalLang.current
    val id = remember { existing?.id ?: "my_" + Random.nextLong().toULong().toString(36) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var muscle by remember { mutableStateOf(existing?.muscle ?: Muscle.CHEST) }
    var sets by remember { mutableStateOf((existing?.sets ?: 3).toString()) }
    var reps by remember { mutableStateOf(existing?.reps ?: "10–12") }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    var photo by remember { mutableStateOf(existing?.let { store.photo(it.id) }) }
    var photoChanged by remember { mutableStateOf(false) }
    val picker = rememberPhotoPicker { b64 -> if (b64 != null) { photo = b64; photoChanged = true } }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(if (existing == null) l.pick("New exercise", "تمرين جديد") else l.pick("Edit exercise", "عدّل التمرين")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(l.pick("Name (e.g. Chest press machine)", "الاسم (مثلاً جهاز صدر)")) })
                Text(l.pick("Muscle", "العضلة"), style = MaterialTheme.typography.labelMedium)
                Muscle.entries.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        row.forEach { m -> FilterChip(muscle == m, onClick = { muscle = m }, label = { Text(l.t(m.label), style = MaterialTheme.typography.labelSmall, maxLines = 1) }) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(sets, { sets = it.filter { c -> c.isDigit() }.take(2) }, Modifier.weight(1f), singleLine = true, label = { Text(l.pick("Sets", "جولات")) })
                    OutlinedTextField(reps, { reps = it.take(10) }, Modifier.weight(1f), singleLine = true, label = { Text(l.pick("Reps", "عدّات")) })
                }
                OutlinedTextField(note, { note = it.take(200) }, Modifier.fillMaxWidth(), label = { Text(l.pick("Note (seat height, weight…)", "ملاحظة (ارتفاع الكرسي، الوزن…)")) })
                photo?.let { b -> decodeBase64Image(b)?.let { img ->
                    Image(img, null, Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                } }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (picker.cameraAvailable) OutlinedButton(onClick = { picker.pick(true) }) { Text("📷 " + l.pick("Photo", "صوّر")) }
                    OutlinedButton(onClick = { picker.pick(false) }) { Text("🖼️ " + l.pick("Gallery", "من الصور")) }
                    if (photo != null) TextButton(onClick = { photo = null; photoChanged = true }) { Text("✕") }
                }
                if (existing != null) TextButton(onClick = { store.delete(existing.id); onDone() }) {
                    Text(l.pick("Delete exercise", "امسح التمرين"), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = {
                store.save(CustomExercise(id, name.trim(), muscle, existing?.place ?: place, sets.toIntOrNull()?.coerceIn(1, 10) ?: 3, reps.ifBlank { "10–12" }, note.trim()))
                if (photoChanged) store.setPhoto(id, photo)
                onDone()
            }) { Text(l.pick("Save", "احفظ")) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(l.pick("Cancel", "إلغاء")) } },
    )
}
