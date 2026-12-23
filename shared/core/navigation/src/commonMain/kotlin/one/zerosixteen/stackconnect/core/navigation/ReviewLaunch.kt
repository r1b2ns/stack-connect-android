package one.zerosixteen.stackconnect.core.navigation

private const val REVIEW_INTERVAL = 3

/**
 * Whether the app asks for a review in its launch number [count]. Nothing else asks the user for a favour in such a launch,
 * even when the review had to wait.
 */
fun isReviewLaunch(count: Int): Boolean = count >= REVIEW_INTERVAL && count % REVIEW_INTERVAL == 0
