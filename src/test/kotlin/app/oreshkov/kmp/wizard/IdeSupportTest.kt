package app.oreshkov.kmp.wizard

import com.intellij.openapi.util.BuildNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class IdeSupportTest {

    private fun canSync(build: String) =
        IdeSupport.canSyncGeneratedProject(requireNotNull(BuildNumber.fromString(build)))

    @Test fun `IntelliJ IDEA qualifies from 2026_3_2 on`() {
        val expected = mapOf(
            "IU-262.8665.258" to false,  // 2026.2
            "IU-262.13339.17" to false,  // 2026.2.7
            "IC-262.13339.17" to false,
            "IU-263.7307.200" to false,  // 2026.3
            "IU-263.8311.190" to false,  // 2026.3.1
            "IU-263.9005.84" to true,    // 2026.3.2
            "IU-271.100.1" to true,
        )
        assertEquals(expected, expected.mapValues { (build, _) -> canSync(build) })
    }

    @Test fun `Android Studio qualifies on the same branches`() {
        val builds = listOf(
            "AI-262.9437.185.2621.16467767",  // Rabbit 1
            "AI-262.10968.63.2623.17261753",  // Rabbit 3 Patch 1
            "AI-263.7307.200.2631.17234412",  // Stingray 1 RC 1
        )
        assertEquals(emptyList<String>(), builds.filterNot(::canSync))
    }

    /** A ledger bump to another AGP line can need a newer IDE, which nothing else would flag. */
    @Test fun `the templates still use the AGP line the minimum was checked against`() {
        val catalog = javaClass.getResource("/templates/gradle/libs.versions.toml")
        assertNotNull("version catalog template not found", catalog)
        val agp = Regex("""(?m)^android-gradle-plugin\s*=\s*"(\d+\.\d+)[^"]*"""")
            .find(catalog!!.readText())?.groupValues?.get(1)
        assertEquals(
            "The templates moved to another AGP line. Look up the oldest IntelliJ IDEA that supports it, " +
                "then update IdeSupport (and run-ide-* in libs.versions.toml, README, the Marketplace description).",
            IdeSupport.TEMPLATE_AGP_LINE,
            agp,
        )
    }
}
