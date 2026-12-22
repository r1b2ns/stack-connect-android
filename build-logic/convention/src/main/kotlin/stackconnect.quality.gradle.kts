// detekt and ktlint run once over the whole repository through their command
// lines, so neither depends on a Gradle plugin that has to follow Kotlin or AGP.
val ktlint = configurations.create("ktlint")
val detekt = configurations.create("detekt")

dependencies {
    addProvider<_, ExternalModuleDependency>(ktlint.name, libs.library("ktlint-cli")) {
        attributes { attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL)) }
    }
    add(detekt.name, libs.library("detekt-cli"))
}

val ktlintPatterns = listOf("**/src/**/*.kt", "**/*.gradle.kts", "!**/build/**", "!**/generated/**")

val kotlinSources = fileTree(rootDir) {
    include("**/*.kt", "**/*.kts")
    exclude("**/build/**", "**/.gradle/**")
}

tasks.register<JavaExec>("ktlintCheck") {
    group = "verification"
    description = "Checks the Kotlin code style."
    classpath = ktlint
    mainClass = "com.pinterest.ktlint.Main"
    args(ktlintPatterns)
    inputs.files(kotlinSources, file(".editorconfig"))
    val stamp = layout.buildDirectory.file("ktlint/check.txt")
    outputs.file(stamp)
    doLast { stamp.get().asFile.writeText("ok") }
}

tasks.register<JavaExec>("ktlintFormat") {
    group = "formatting"
    description = "Fixes the Kotlin code style."
    classpath = ktlint
    mainClass = "com.pinterest.ktlint.Main"
    args("-F")
    args(ktlintPatterns)
    // ktlint opens java.base when it formats.
    jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED")
}

tasks.register<JavaExec>("detekt") {
    group = "verification"
    description = "Static analysis of the Kotlin code."
    classpath = detekt
    mainClass = "io.gitlab.arturbosch.detekt.cli.Main"
    val report = layout.buildDirectory.file("reports/detekt.html")
    args(
        "--input",
        rootDir.path,
        "--includes",
        "**/src/**/*.kt",
        "--excludes",
        "**/build/**,**/generated/**",
        "--config",
        file("config/detekt/detekt.yml").path,
        "--build-upon-default-config",
        "--report",
        "html:${report.get().asFile.path}",
    )
    inputs.files(kotlinSources, file("config/detekt/detekt.yml"))
    outputs.file(report)
}
