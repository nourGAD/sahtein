package com.nourgad.sahtein.domain

import java.net.URI
import java.net.URLDecoder
import org.junit.Assert.*
import org.junit.Test

class WorkoutMediaTest {
    @Test fun allExercisesHaveMatchingVideoIdsAndUsableSearchFallbacks() {
        assertEquals(ExerciseDb.all.map { it.id }.toSet(), ExerciseVideos.ids.keys)
        ExerciseDb.all.forEach { exercise ->
            val direct = URI(exercise.youtubeUrl())
            assertEquals("https", direct.scheme)
            assertEquals("www.youtube.com", direct.host)
            assertEquals("/watch", direct.path)
            assertTrue(direct.query.matches(Regex("v=[a-zA-Z0-9_-]{11}")))
            listOf(exercise.englishSearchUrl() to exercise.name.en, exercise.arabicSearchUrl() to exercise.name.arM).forEach { (url, name) ->
                val search = URI(url)
                assertEquals("https", search.scheme)
                assertEquals("www.youtube.com", search.host)
                assertEquals("/results", search.path)
                assertTrue(URLDecoder.decode(search.rawQuery, "UTF-8").contains(name))
            }
        }
        assertEquals("9yVGh3XbJ34", ExerciseVideos.ids["pull_up"])
    }

    @Test fun everyMuscleHasAnAnatomicalRegionAndExerciseCoverage() {
        val shapes = MuscleAnatomy.front + MuscleAnatomy.back
        assertEquals(Muscle.entries.toSet(), shapes.map { it.muscle }.toSet())
        assertEquals(MuscleAnatomy.front.size, MuscleAnatomy.front.map { it.muscle }.distinct().size)
        assertEquals(MuscleAnatomy.back.size, MuscleAnatomy.back.map { it.muscle }.distinct().size)
        assertTrue(shapes.all { it.path.startsWith("M") && it.path.endsWith("Z") })
        assertTrue(MuscleAnatomy.appearsInFront(Muscle.CHEST))
        assertFalse(MuscleAnatomy.appearsInBack(Muscle.CHEST))
        assertTrue(MuscleAnatomy.appearsInBack(Muscle.LATS))
        assertTrue(MuscleAnatomy.appearsInFront(Muscle.CALVES) && MuscleAnatomy.appearsInBack(Muscle.CALVES))
        Muscle.entries.forEach { muscle -> Place.entries.forEach { place -> assertTrue(ExerciseDb.forMuscle(muscle, place).isNotEmpty()) } }
    }
}
