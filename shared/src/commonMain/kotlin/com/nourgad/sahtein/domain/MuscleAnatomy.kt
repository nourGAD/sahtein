package com.nourgad.sahtein.domain

/**
 * Original schematic anatomy artwork, in a 200 × 400 coordinate space.
 * Each left-side region is mirrored across the body's midline. The same closed
 * paths are used to paint and hit-test, so a tap always selects the visible muscle.
 * This is a teaching/selection illustration, not diagnostic medical imaging.
 */
data class MuscleShape(val muscle: Muscle, val path: String)

object MuscleAnatomy {
    val silhouette = "M100 8 C82 8 77 23 79 39 Q80 50 87 55 L85 63 Q69 67 53 72 Q37 76 34 94 L31 135 Q24 156 22 178 L17 208 Q14 219 20 227 Q26 230 30 224 L37 210 L45 175 Q54 158 57 140 L64 113 Q65 142 72 165 L69 188 Q62 208 64 232 L72 292 Q69 311 73 339 L78 376 L70 387 Q67 393 81 394 L96 393 L96 375 L98 337 Q101 313 97 291 L100 234 L103 291 Q99 313 102 337 L104 375 L104 393 L119 394 Q133 393 130 387 L122 376 L127 339 Q131 311 128 292 L136 232 Q138 208 131 188 L128 165 Q135 142 136 113 L143 140 Q146 158 155 175 L163 210 L170 224 Q174 230 180 227 Q186 219 183 208 L178 178 Q176 156 169 135 L166 94 Q163 76 147 72 Q131 67 115 63 L113 55 Q120 50 121 39 C123 23 118 8 100 8 Z"
    private fun s(m: Muscle, p: String) = MuscleShape(m, p)
    private val shoulders = s(Muscle.SHOULDERS, "M59 75 Q43 73 38 91 L36 108 Q43 114 54 107 L65 91 Q66 82 59 75 Z")
    private val forearms = s(Muscle.FOREARMS, "M34 151 Q43 151 50 157 Q47 173 40 185 L31 210 Q26 216 22 209 L28 178 Q28 165 34 151 Z")
    private val calves = s(Muscle.CALVES, "M77 307 Q88 301 93 311 Q97 330 90 350 L85 375 Q81 377 80 370 L75 342 Q71 321 77 307 Z")

    val front = listOf(
        shoulders,
        s(Muscle.CHEST, "M65 78 Q78 70 97 77 L98 107 Q91 119 70 111 Q64 106 62 97 Z"),
        s(Muscle.BICEPS, "M42 113 Q50 115 57 108 Q59 119 55 133 L49 150 Q39 154 35 146 L37 127 Q38 119 42 113 Z"),
        forearms,
        s(Muscle.ABS, "M79 119 Q90 117 97 113 L98 178 Q93 189 84 181 Q77 169 78 143 Z"),
        s(Muscle.OBLIQUES, "M65 113 L77 120 Q73 146 80 169 L78 184 Q69 176 70 160 L65 141 Z"),
        s(Muscle.QUADS, "M72 191 Q79 184 92 198 Q98 215 96 244 L91 289 Q86 299 80 290 L71 253 Q65 224 72 191 Z"),
        calves,
    )
    val back = listOf(
        shoulders,
        s(Muscle.UPPER_BACK, "M86 62 Q92 59 98 60 L98 125 Q88 115 83 96 L67 83 Q73 73 86 62 Z"),
        s(Muscle.LATS, "M65 91 Q78 91 83 106 L97 128 L92 149 Q79 158 73 148 L66 122 Z"),
        s(Muscle.TRICEPS, "M43 112 Q51 114 56 108 Q61 123 53 141 L48 151 Q40 153 35 146 L37 126 Z"),
        forearms,
        s(Muscle.LOWER_BACK, "M95 135 L98 179 Q94 184 86 181 L77 173 L74 154 Q88 155 95 135 Z"),
        s(Muscle.GLUTES, "M72 181 Q83 181 95 187 L98 215 Q94 232 84 228 Q68 223 68 208 Q68 194 72 181 Z"),
        s(Muscle.HAMSTRINGS, "M70 226 Q82 236 95 229 L95 252 Q93 281 89 293 Q83 300 78 288 L72 259 Q66 239 70 226 Z"),
        calves,
    )

    // Fine muscle separation lines, mirrored alongside the region contours.
    val frontDetails = listOf(
        "M67 96 Q82 102 96 99",
        "M80 136 Q89 139 97 136", "M80 153 Q90 156 97 153", "M83 169 L97 168",
        "M44 117 Q49 128 43 146", "M39 157 L27 203",
        "M77 194 Q85 223 82 257 L86 288", "M88 200 Q95 226 92 255",
        "M84 313 Q87 336 83 361",
    )
    val backDetails = listOf(
        "M87 66 Q89 89 96 112", "M70 101 Q82 129 92 138",
        "M44 116 Q45 132 42 146", "M39 157 L27 203",
        "M74 209 Q84 216 96 214", "M81 235 Q88 259 84 288",
        "M86 312 Q91 332 85 357",
    )

    fun appearsInFront(muscle: Muscle) = front.any { it.muscle == muscle }
    fun appearsInBack(muscle: Muscle) = back.any { it.muscle == muscle }
}
