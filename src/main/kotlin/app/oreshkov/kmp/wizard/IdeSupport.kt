package app.oreshkov.kmp.wizard

import com.intellij.openapi.util.BuildNumber

/**
 * Which IDEs can sync a generated project. The templates' Android Gradle Plugin version
 * decides that, and it needs a newer IntelliJ IDEA than the plugin itself does: `sinceBuild`
 * is one number for every IDE, and it has to stay low enough for stable Android Studio.
 */
internal object IdeSupport {

    /** The AGP line (major.minor) of the templates that [MIN_IDEA_VERSION] was checked against. */
    const val TEMPLATE_AGP_LINE = "9.4"

    /** The oldest IntelliJ IDEA that syncs a project on [TEMPLATE_AGP_LINE]. */
    const val MIN_IDEA_VERSION = "2026.3.2"

    /** The build branch of [MIN_IDEA_VERSION]. */
    private val MIN_IDEA_BUILD = BuildNumber("", 263, 9005)

    private val IDEA_PRODUCT_CODES = setOf("IU", "IC")

    /**
     * False for an IntelliJ IDEA older than [MIN_IDEA_VERSION]. Every supported Android
     * Studio qualifies: it supports newer AGP versions than IntelliJ IDEA on the same branch.
     */
    fun canSyncGeneratedProject(build: BuildNumber): Boolean =
        build.productCode !in IDEA_PRODUCT_CODES || build >= MIN_IDEA_BUILD
}
