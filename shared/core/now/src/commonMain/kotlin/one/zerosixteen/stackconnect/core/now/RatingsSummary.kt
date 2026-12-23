package one.zerosixteen.stackconnect.core.now

/** The stars of the synced reviews. */
data class RatingsSummary(private val counts: List<Int>) {
    val count: Int get() = counts.sum()

    /** `null` without a review. */
    val average: Double?
        get() = if (count == 0) null else counts.mapIndexed { index, amount -> (index + 1) * amount }.sum().toDouble() / count

    /** The part of the reviews with that many [stars], from 0 to 1. */
    fun share(stars: Int): Double = if (count == 0) 0.0 else counts[stars - 1].toDouble() / count

    companion object {
        const val STARS = 5

        fun of(reviews: List<ReviewEntry>): RatingsSummary {
            val amounts = reviews.groupingBy { it.review.rating }.eachCount()
            return RatingsSummary((1..STARS).map { amounts[it] ?: 0 })
        }
    }
}
