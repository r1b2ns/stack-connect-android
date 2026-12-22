import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.version(alias: String): String = findVersion(alias).get().requiredVersion

internal fun VersionCatalog.int(alias: String): Int = version(alias).toInt()

internal fun VersionCatalog.library(alias: String) = findLibrary(alias).get()

/** `:shared:core:model` -> `one.zerosixteen.stackconnect.core.model`. */
internal val Project.moduleNamespace: String
    get() = "one.zerosixteen.stackconnect" + path.removePrefix(":shared").replace(':', '.').replace("-", "")
