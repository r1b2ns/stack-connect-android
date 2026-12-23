package one.zerosixteen.stackconnect.core.navigation

/** Where the push alerts of one project are chosen. The push feature binds it; without it no screen has a row for them. */
fun interface ProjectPushLink {
    fun route(projectId: String): Route
}
