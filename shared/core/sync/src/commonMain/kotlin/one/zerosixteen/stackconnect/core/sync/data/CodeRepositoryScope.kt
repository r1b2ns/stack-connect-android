package one.zerosixteen.stackconnect.core.sync.data

import one.zerosixteen.stackconnect.core.model.CodeRepository

/**
 * The repositories an account shows, as their full paths. `null` is every repository the token reaches, also those it
 * reaches later, so a scope that comes to hold them all goes back to `null`.
 */
object CodeRepositoryScope {
    /** What "Not imported repositories" lists. */
    fun notImported(reachable: List<CodeRepository>, scope: List<String>?): List<CodeRepository> =
        if (scope.isNullOrEmpty()) emptyList() else reachable.filterNot { it.fullPath in scope }

    fun importing(fullPath: String, scope: List<String>?, reachable: List<CodeRepository>): List<String>? {
        if (scope.isNullOrEmpty()) return null
        val paths = scope.toSet() + fullPath
        return if (reachable.isNotEmpty() && reachable.all { it.fullPath in paths }) null else paths.sorted()
    }

    /** `null` when nothing would be left: an empty scope means everything, so the last one cannot go. */
    fun removing(fullPath: String, scope: List<String>?, reachable: List<CodeRepository>): List<String>? {
        val current = if (scope.isNullOrEmpty()) reachable.map { it.fullPath } else scope
        return (current.toSet() - fullPath).sorted().ifEmpty { null }
    }
}
