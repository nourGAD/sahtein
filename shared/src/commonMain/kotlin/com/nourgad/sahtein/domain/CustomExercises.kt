package com.nourgad.sahtein.domain

import kotlinx.serialization.json.*

/** An exercise the user added: their own name, sets × reps, a note, and optionally a photo of the machine. */
data class CustomExercise(
    val id: String, val name: String, val muscle: Muscle, val place: Place,
    val sets: Int, val reps: String, val note: String,
) {
    fun toExercise() = Exercise(
        id, Tx(name, name), muscle, place, Tx("My exercise", "تمرين خاص بيك"), 1,
        if (note.isBlank()) emptyList() else listOf(Tx(note, note)), emptyList(), sets = sets, reps = reps,
    )
}

/** Stores the user's exercises; [get]/[put] are the platform's key-value storage. Photos are kept as base64 JPEG. */
class CustomExerciseStore(private val get: (String) -> String?, private val put: (String, String?) -> Unit) {
    companion object { const val MAX = 40; fun isCustom(id: String) = id.startsWith("my_") }

    fun load(): List<CustomExercise> = runCatching {
        Json.parseToJsonElement(get("custom_ex") ?: "[]").jsonArray.mapNotNull { it as? JsonObject }.mapNotNull { o ->
            fun s(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull.orEmpty()
            CustomExercise(s("id").ifBlank { return@mapNotNull null }, s("name"),
                runCatching { Muscle.valueOf(s("muscle")) }.getOrDefault(Muscle.CHEST), runCatching { Place.valueOf(s("place")) }.getOrDefault(Place.GYM),
                s("sets").toIntOrNull() ?: 3, s("reps").ifBlank { "10–12" }, s("note"))
        }
    }.getOrDefault(emptyList())

    private fun write(list: List<CustomExercise>) {
        put("custom_ex", buildJsonArray {
            list.forEach { x -> add(buildJsonObject {
                put("id", x.id); put("name", x.name); put("muscle", x.muscle.name); put("place", x.place.name)
                put("sets", x.sets.toString()); put("reps", x.reps); put("note", x.note)
            }) }
        }.toString())
        ExerciseDb.custom = list.map { it.toExercise() }
    }

    /** Call once at start so custom exercises show up everywhere (lists, plans, logging). */
    fun apply() { ExerciseDb.custom = load().map { it.toExercise() } }

    fun save(x: CustomExercise) = write((load().filter { it.id != x.id } + x).takeLast(MAX))
    fun delete(id: String) { write(load().filter { it.id != id }); put("custom_ex_photo_$id", null) }
    fun photo(id: String): String? = get("custom_ex_photo_$id")
    fun setPhoto(id: String, base64: String?) = put("custom_ex_photo_$id", base64)
}
