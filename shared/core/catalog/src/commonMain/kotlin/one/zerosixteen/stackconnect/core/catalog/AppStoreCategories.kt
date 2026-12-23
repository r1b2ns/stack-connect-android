package one.zerosixteen.stackconnect.core.catalog

import one.zerosixteen.stackconnect.core.model.AppCategoryModel
import one.zerosixteen.stackconnect.core.resources.Res
import one.zerosixteen.stackconnect.core.resources.UiText
import one.zerosixteen.stackconnect.core.resources.action
import one.zerosixteen.stackconnect.core.resources.adventure
import one.zerosixteen.stackconnect.core.resources.animals
import one.zerosixteen.stackconnect.core.resources.art
import one.zerosixteen.stackconnect.core.resources.birthdays
import one.zerosixteen.stackconnect.core.resources.board
import one.zerosixteen.stackconnect.core.resources.books
import one.zerosixteen.stackconnect.core.resources.business
import one.zerosixteen.stackconnect.core.resources.card
import one.zerosixteen.stackconnect.core.resources.casino
import one.zerosixteen.stackconnect.core.resources.casual
import one.zerosixteen.stackconnect.core.resources.celebrities
import one.zerosixteen.stackconnect.core.resources.characters
import one.zerosixteen.stackconnect.core.resources.developer_tools
import one.zerosixteen.stackconnect.core.resources.eating_drinking
import one.zerosixteen.stackconnect.core.resources.education
import one.zerosixteen.stackconnect.core.resources.emoji_expressions
import one.zerosixteen.stackconnect.core.resources.entertainment
import one.zerosixteen.stackconnect.core.resources.family
import one.zerosixteen.stackconnect.core.resources.fashion
import one.zerosixteen.stackconnect.core.resources.finance
import one.zerosixteen.stackconnect.core.resources.food_drink
import one.zerosixteen.stackconnect.core.resources.games
import one.zerosixteen.stackconnect.core.resources.gaming
import one.zerosixteen.stackconnect.core.resources.graphics_design
import one.zerosixteen.stackconnect.core.resources.health_fitness
import one.zerosixteen.stackconnect.core.resources.kids_family
import one.zerosixteen.stackconnect.core.resources.lifestyle
import one.zerosixteen.stackconnect.core.resources.magazines_newspapers
import one.zerosixteen.stackconnect.core.resources.medical
import one.zerosixteen.stackconnect.core.resources.movies_tv
import one.zerosixteen.stackconnect.core.resources.music
import one.zerosixteen.stackconnect.core.resources.navigation
import one.zerosixteen.stackconnect.core.resources.news
import one.zerosixteen.stackconnect.core.resources.people
import one.zerosixteen.stackconnect.core.resources.photo_video
import one.zerosixteen.stackconnect.core.resources.places_objects
import one.zerosixteen.stackconnect.core.resources.productivity
import one.zerosixteen.stackconnect.core.resources.puzzle
import one.zerosixteen.stackconnect.core.resources.racing
import one.zerosixteen.stackconnect.core.resources.reference
import one.zerosixteen.stackconnect.core.resources.role_playing
import one.zerosixteen.stackconnect.core.resources.shopping
import one.zerosixteen.stackconnect.core.resources.simulation
import one.zerosixteen.stackconnect.core.resources.social_networking
import one.zerosixteen.stackconnect.core.resources.sports
import one.zerosixteen.stackconnect.core.resources.sports_activities
import one.zerosixteen.stackconnect.core.resources.stickers
import one.zerosixteen.stackconnect.core.resources.strategy
import one.zerosixteen.stackconnect.core.resources.travel
import one.zerosixteen.stackconnect.core.resources.trivia
import one.zerosixteen.stackconnect.core.resources.utilities
import one.zerosixteen.stackconnect.core.resources.weather
import one.zerosixteen.stackconnect.core.resources.word

/** The categories of the App Store. Apple can answer others; [ensuring] keeps the ones an app already has. */
object AppStoreCategories {
    val all: List<AppCategoryModel> by lazy {
        names.keys.filter { parentOf(it) == null }.map { id ->
            AppCategoryModel(id, names.keys.filter { parentOf(it) == id })
        }
    }

    fun name(id: String): UiText = names[id] ?: UiText.Plain(readable(parentOf(id)?.let { id.removePrefix("${it}_") } ?: id))

    /** The list with the categories the app uses, even when Apple did not answer them. */
    fun ensuring(required: List<String?>, categories: List<AppCategoryModel>): List<AppCategoryModel> =
        required.filterNotNull().filter(String::isNotEmpty).fold(categories) { result, id ->
            val parent = result.firstOrNull { id.startsWith("${it.id}_") }
            when {
                result.any { it.id == id } -> result
                parent != null -> result.map { if (it == parent) it.with(id) else it }
                else -> result + (parentOf(id)?.let { known(it).with(id) } ?: known(id))
            }
        }

    private fun AppCategoryModel.with(subcategory: String) =
        if (subcategory in subcategoryIds) this else copy(subcategoryIds = subcategoryIds + subcategory)

    private fun known(id: String) = all.firstOrNull { it.id == id } ?: AppCategoryModel(id)

    private fun parentOf(id: String): String? = parents.firstOrNull { id.startsWith("${it}_") }

    private val parents = listOf("GAMES", "STICKERS")

    private fun readable(id: String) = readableRaw(id).replace(" And ", " & ")

    private val names: Map<String, UiText> = linkedMapOf(
        "BOOKS" to UiText.of(Res.string.books),
        "BUSINESS" to UiText.of(Res.string.business),
        "DEVELOPER_TOOLS" to UiText.of(Res.string.developer_tools),
        "EDUCATION" to UiText.of(Res.string.education),
        "ENTERTAINMENT" to UiText.of(Res.string.entertainment),
        "FINANCE" to UiText.of(Res.string.finance),
        "FOOD_AND_DRINK" to UiText.of(Res.string.food_drink),
        "GAMES" to UiText.of(Res.string.games),
        "GRAPHICS_AND_DESIGN" to UiText.of(Res.string.graphics_design),
        "HEALTH_AND_FITNESS" to UiText.of(Res.string.health_fitness),
        "LIFESTYLE" to UiText.of(Res.string.lifestyle),
        "MAGAZINES_AND_NEWSPAPERS" to UiText.of(Res.string.magazines_newspapers),
        "MEDICAL" to UiText.of(Res.string.medical),
        "MUSIC" to UiText.of(Res.string.music),
        "NAVIGATION" to UiText.of(Res.string.navigation),
        "NEWS" to UiText.of(Res.string.news),
        "PHOTO_AND_VIDEO" to UiText.of(Res.string.photo_video),
        "PRODUCTIVITY" to UiText.of(Res.string.productivity),
        "REFERENCE" to UiText.of(Res.string.reference),
        "SHOPPING" to UiText.of(Res.string.shopping),
        "SOCIAL_NETWORKING" to UiText.of(Res.string.social_networking),
        "SPORTS" to UiText.of(Res.string.sports),
        "STICKERS" to UiText.of(Res.string.stickers),
        "TRAVEL" to UiText.of(Res.string.travel),
        "UTILITIES" to UiText.of(Res.string.utilities),
        "WEATHER" to UiText.of(Res.string.weather),
        "GAMES_ACTION" to UiText.of(Res.string.action),
        "GAMES_ADVENTURE" to UiText.of(Res.string.adventure),
        "GAMES_BOARD" to UiText.of(Res.string.board),
        "GAMES_CARD" to UiText.of(Res.string.card),
        "GAMES_CASINO" to UiText.of(Res.string.casino),
        "GAMES_CASUAL" to UiText.of(Res.string.casual),
        "GAMES_FAMILY" to UiText.of(Res.string.family),
        "GAMES_MUSIC" to UiText.of(Res.string.music),
        "GAMES_PUZZLE" to UiText.of(Res.string.puzzle),
        "GAMES_RACING" to UiText.of(Res.string.racing),
        "GAMES_ROLE_PLAYING" to UiText.of(Res.string.role_playing),
        "GAMES_SIMULATION" to UiText.of(Res.string.simulation),
        "GAMES_SPORTS" to UiText.of(Res.string.sports),
        "GAMES_STRATEGY" to UiText.of(Res.string.strategy),
        "GAMES_TRIVIA" to UiText.of(Res.string.trivia),
        "GAMES_WORD" to UiText.of(Res.string.word),
        "STICKERS_ANIMALS" to UiText.of(Res.string.animals),
        "STICKERS_ART" to UiText.of(Res.string.art),
        "STICKERS_BIRTHDAYS" to UiText.of(Res.string.birthdays),
        "STICKERS_CELEBRITIES" to UiText.of(Res.string.celebrities),
        "STICKERS_CHARACTERS" to UiText.of(Res.string.characters),
        "STICKERS_EATING_AND_DRINKING" to UiText.of(Res.string.eating_drinking),
        "STICKERS_EMOJI_AND_EXPRESSIONS" to UiText.of(Res.string.emoji_expressions),
        "STICKERS_FASHION" to UiText.of(Res.string.fashion),
        "STICKERS_GAMING" to UiText.of(Res.string.gaming),
        "STICKERS_KIDS_AND_FAMILY" to UiText.of(Res.string.kids_family),
        "STICKERS_MOVIES_AND_TV" to UiText.of(Res.string.movies_tv),
        "STICKERS_MUSIC" to UiText.of(Res.string.music),
        "STICKERS_PEOPLE" to UiText.of(Res.string.people),
        "STICKERS_PLACES_AND_OBJECTS" to UiText.of(Res.string.places_objects),
        "STICKERS_SPORTS_AND_ACTIVITIES" to UiText.of(Res.string.sports_activities),
    )
}
