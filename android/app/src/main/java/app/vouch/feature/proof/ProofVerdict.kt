package app.vouch.feature.proof

import app.vouch.data.Category

/** What the phone concluded about a proof photo. */
sealed interface Verdict {
    /** The photo shows what the promise is about. [seen] is the best matching thing. */
    data class Matches(val seen: String, val confidence: Float) : Verdict
    /** Nothing clearly related was found. Still shareable, but marked as unchecked. */
    data class Unsure(val seen: String?) : Verdict
    /** Looks like a photo of a screen, not the real thing. */
    data class Screen(val seen: String) : Verdict
}

data class Label(val name: String, val score: Float)

/**
 * Turns image classifier labels into a verdict for a goal. Kept free of
 * Android types so it can be unit tested.
 */
object ProofRules {

    /** Things that mean "this is a picture of a screen". */
    val screenLabels = setOf(
        "screen", "monitor", "television", "desktop computer", "laptop", "notebook",
        "web site", "cellular telephone", "iPod", "hand-held computer",
    )

    private val outdoors = setOf(
        "park bench", "street sign", "traffic light", "lakeside", "seashore", "valley", "alp",
        "cliff", "promontory", "sandbar", "bannister", "swing",
    )
    private val feet = setOf("running shoe", "sandal", "sock", "jean")

    private val food = setOf(
        "plate", "guacamole", "consomme", "hot pot", "trifle", "ice cream", "French loaf", "bagel",
        "pretzel", "cheeseburger", "hotdog", "mashed potato", "head cabbage", "broccoli", "cauliflower",
        "zucchini", "spaghetti squash", "acorn squash", "butternut squash", "cucumber", "artichoke",
        "bell pepper", "cardoon", "mushroom", "Granny Smith", "strawberry", "orange", "lemon", "fig",
        "pineapple", "banana", "jackfruit", "custard apple", "pomegranate", "carbonara", "dough",
        "meat loaf", "pizza", "potpie", "burrito", "mixing bowl", "soup bowl", "wok", "frying pan",
        "spatula", "tray", "dining table", "corn", "espresso", "cup",
    )

    val expected: Map<Category, Set<String>> = mapOf(
        Category.Gym to setOf(
            "dumbbell", "barbell", "horizontal bar", "parallel bars", "balance beam", "punching bag",
            "sweatshirt", "jersey", "maillot", "running shoe", "stretcher",
        ),
        Category.Run to feet + outdoors + setOf("jersey", "sweatshirt", "maillot"),
        Category.Walk to feet + outdoors + setOf("mountain bike", "bicycle-built-for-two"),
        Category.Read to setOf(
            "book jacket", "comic book", "library", "bookshop", "bookcase", "binder", "envelope",
            "menu", "crossword puzzle", "packet", "notebook",
        ),
        Category.Meal to food,
        Category.Mind to setOf("prayer rug", "candle", "quilt", "studio couch", "pot", "daisy") + outdoors,
    )

    /** E-readers and phones are fine as proof of reading. */
    private fun screensFor(category: Category) =
        if (category == Category.Read) screenLabels - setOf("hand-held computer", "iPod", "notebook") else screenLabels

    fun judge(category: Category, labels: List<Label>): Verdict {
        val top = labels.sortedByDescending { it.score }.take(10)
        val screens = screensFor(category)
        val screenHits = top.filter { it.name in screens }
        val screenScore = screenHits.sumOf { it.score.toDouble() }.toFloat()
        if (screenScore >= 0.35f) return Verdict.Screen(screenHits.first().name)

        val wanted = expected[category] ?: emptySet()
        val hits = top.filter { it.name in wanted }
        val matchScore = hits.sumOf { it.score.toDouble() }.toFloat()
        return when {
            hits.isNotEmpty() && matchScore >= 0.12f -> Verdict.Matches(hits.first().name, matchScore.coerceAtMost(1f))
            else -> Verdict.Unsure(top.firstOrNull()?.name)
        }
    }
}
