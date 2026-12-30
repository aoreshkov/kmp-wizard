package app.oreshkov.kmp.wizard.template

import app.oreshkov.kmp.wizard.KMPProjectSettings
import app.oreshkov.kmp.wizard.template.TemplateRenderer.applySubstitutions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateRendererTest {

    private val defaultSettings = KMPProjectSettings(
        appName = "Ledger",
        packageName = "com.example.ledger",
        featureName = "posting",
        includeAndroid = true,
        includeDesktop = true,
    )

    private val subs by lazy { TemplateRenderer.buildSubstitutions(defaultSettings) }

    // ── buildSubstitutions ───────────────────────────────────────────────────

    @Test fun `package name is mapped correctly`() =
        assertEquals("com.example.ledger", subs["{{PACKAGE_NAME}}"])

    @Test fun `package path uses forward slashes`() =
        assertEquals("com/example/ledger", subs["{{PACKAGE_PATH}}"])

    @Test fun `app name is mapped correctly and forced to PascalCase`() =
        assertEquals("Ledger", subs["{{APP_NAME}}"])

    @Test fun `app name lower is lowercase`() =
        assertEquals("ledger", subs["{{APP_NAME_LOWER}}"])

    @Test fun `single-word feature name is PascalCase`() =
        assertEquals("Posting", subs["{{FEATURE_NAME}}"])

    @Test fun `feature name lower is lowercase`() =
        assertEquals("posting", subs["{{FEATURE_NAME_LOWER}}"])

    @Test fun `feature name camel is camelCase`() =
        assertEquals("posting", subs["{{FEATURE_NAME_CAMEL}}"])

    @Test fun `multi-word feature name yields four distinguishable case forms`() {
        // A one-word feature makes camel == lower, so swapping the two placeholders would
        // go unnoticed by every assertion above.
        val s = TemplateRenderer.buildSubstitutions(defaultSettings.copy(featureName = "my_feature"))
        assertEquals("MyFeature", s["{{FEATURE_NAME}}"])
        assertEquals("myFeature", s["{{FEATURE_NAME_CAMEL}}"])
        assertEquals("my_feature", s["{{FEATURE_NAME_LOWER}}"])
        assertEquals("MY_FEATURE", s["{{FEATURE_NAME_UPPER}}"])
    }

    // Case converters are covered row-by-row in the parameterized CaseConverterTest.

    // ── buildSubstitutions wiring for field / app / test value ────────────────

    @Test fun `field name is converted to camelCase, PascalCase and UpperCase`() {
        val s = TemplateRenderer.buildSubstitutions(
            defaultSettings.copy(fieldName = "User Name")
        )
        assertEquals("userName", s["{{FIELD_NAME}}"])
        assertEquals("UserName", s["{{FIELD_NAME_PASCAL}}"])
        assertEquals("USER_NAME", s["{{FIELD_NAME_UPPER}}"])
    }

    @Test fun `app name is forced to PascalCase for consistent class names`() {
        val s = TemplateRenderer.buildSubstitutions(
            defaultSettings.copy(appName = "my awesome app")
        )
        assertEquals("MyAwesomeApp", s["{{APP_NAME}}"])
    }

    @Test fun `app name lower uses snake_case`() {
        val s = TemplateRenderer.buildSubstitutions(
            defaultSettings.copy(appName = "My Awesome App")
        )
        assertEquals("my_awesome_app", s["{{APP_NAME_LOWER}}"])
    }

    @Test fun `app scheme is flat lowercase, a legal URI scheme for any app name`() {
        // RFC 3986: scheme = ALPHA *( ALPHA / DIGIT / "+" / "-" / "." ). No "_", so the
        // snake_case form cannot serve as the deep-link scheme.
        fun scheme(appName: String) =
            TemplateRenderer.buildSubstitutions(defaultSettings.copy(appName = appName)).getValue("{{APP_SCHEME}}")

        assertEquals("ledger", scheme("Ledger"))
        assertEquals("myawesomeapp", scheme("My Awesome App"))
        assertEquals("app2048", scheme("2048"))
        assertEquals("myapp", scheme("Проект"))
        for (name in listOf("My Awesome App", "1st app", "Object", "my-app_v2")) {
            assertTrue("scheme for \"$name\"", scheme(name).matches(Regex("[a-z][a-z0-9+.-]*")))
            val upper = TemplateRenderer.buildSubstitutions(defaultSettings.copy(appName = name)).getValue("{{APP_SCHEME_UPPER}}")
            assertEquals("upper-case scheme for \"$name\"", scheme(name).uppercase(), upper)
        }
    }

    @Test fun `app names that are not identifiers are repaired consistently in both forms`() {
        fun forms(appName: String) = TemplateRenderer.buildSubstitutions(defaultSettings.copy(appName = appName))
            .let { it.getValue("{{APP_NAME}}") to it.getValue("{{APP_NAME_LOWER}}") }

        assertEquals("App2048" to "app2048", forms("2048"))
        assertEquals("App1stApp" to "app1st_app", forms("1st app"))
        assertEquals("MyApp" to "my_app", forms("Проект"))
        assertEquals("ObjectApp" to "object_app", forms("Object"))
        assertEquals("MyApp" to "my_app", forms("My App"))
    }

    @Test fun `a field name that clashes with a generated member fails fast`() {
        val featureId = "${defaultSettings.featureName}_id"
        for (bad in listOf("id", "updated_at", "save", "ui_state", featureId)) {
            assertTrue("field \"$bad\" must be rejected", runCatching {
                TemplateRenderer.buildSubstitutions(defaultSettings.copy(fieldName = bad))
            }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test fun `test value name is mapped correctly`() {
        val s = TemplateRenderer.buildSubstitutions(
            defaultSettings.copy(testValueName = "Rent")
        )
        assertEquals("Rent", s["{{TEST_VALUE_NAME}}"])
    }

    @Test fun `test value is escaped for a Kotlin string literal`() {
        fun rendered(value: String) =
            TemplateRenderer.buildSubstitutions(defaultSettings.copy(testValueName = value))["{{TEST_VALUE_NAME}}"]

        assertEquals("""Say \"hi\"""", rendered("""Say "hi""""))
        assertEquals("""cost \$5""", rendered("cost \$5"))
        assertEquals("""C:\\temp""", rendered("""C:\temp"""))
        assertEquals("""a\nb\tc""", rendered("a\nb\tc"))
        assertEquals("""bell\u0007""", rendered("bell\u0007"))
        assertEquals("unicode stays as-is: café ☕", rendered("unicode stays as-is: café ☕"))
    }

    @Test fun `feature or field names without a leading Latin letter fail fast`() {
        for (bad in listOf("!!!", "---", "_", "заметка", "1note", "2fa", "")) {
            assertTrue("feature \"$bad\" must be rejected", runCatching {
                TemplateRenderer.buildSubstitutions(defaultSettings.copy(featureName = bad))
            }.exceptionOrNull() is IllegalArgumentException)
            assertTrue("field \"$bad\" must be rejected", runCatching {
                TemplateRenderer.buildSubstitutions(defaultSettings.copy(fieldName = bad))
            }.exceptionOrNull() is IllegalArgumentException)
        }
    }

    // ── restoreFileName ──────────────────────────────────────────────────────

    @Test fun `a renamed dotfile at the root is restored`() =
        assertEquals(".gitignore", TemplateRenderer.restoreFileName("gitignore.txt"))

    @Test fun `a renamed dotfile in a nested directory is restored in place`() =
        assertEquals("iosApp/sub/.gitattributes", TemplateRenderer.restoreFileName("iosApp/sub/gitattributes.txt"))

    @Test fun `paths that are not renamed pass through unchanged`() {
        assertEquals("notes/gitignore.txt.bak", TemplateRenderer.restoreFileName("notes/gitignore.txt.bak"))
        assertEquals("my-gitignore.txt", TemplateRenderer.restoreFileName("my-gitignore.txt"))
        assertEquals("settings.gradle.kts", TemplateRenderer.restoreFileName("settings.gradle.kts"))
        // Only the file name is matched — a directory that happens to share it is not.
        assertEquals("gitignore.txt/README.md", TemplateRenderer.restoreFileName("gitignore.txt/README.md"))
    }

    // ── applySubstitutions ───────────────────────────────────────────────────

    @Test fun `placeholder in file content is replaced`() {
        val template = "package {{PACKAGE_NAME}}.core\n\nclass {{APP_NAME}}Database"
        val result   = template.applySubstitutions(subs)
        assertEquals("package com.example.ledger.core\n\nclass LedgerDatabase", result)
    }

    @Test fun `placeholder in file path is replaced`() {
        val path   = "src/{{PACKAGE_PATH}}/{{APP_NAME_LOWER}}/Database.kt"
        val result = path.applySubstitutions(subs)
        assertEquals("src/com/example/ledger/ledger/Database.kt", result)
    }

    @Test fun `feature placeholders in path are replaced`() {
        val path   = "feature/{{FEATURE_NAME_LOWER}}/impl/{{FEATURE_NAME}}Screen.kt"
        val result = path.applySubstitutions(subs)
        assertEquals("feature/posting/impl/PostingScreen.kt", result)
    }

    @Test fun `string with no placeholders is returned unchanged`() {
        val content = "plugins { kotlin(\"jvm\") }"
        assertEquals(content, content.applySubstitutions(subs))
    }

    @Test fun `empty substitution map is a no-op`() {
        val content = "class {{APP_NAME}}Database"
        assertEquals(content, content.applySubstitutions(emptyMap()))
    }

    @Test fun `multibyte UTF-8 content survives substitution intact`() {
        val template = "// Grüße → 世界 🚀\nclass {{APP_NAME}}Database"
        assertEquals("// Grüße → 世界 🚀\nclass LedgerDatabase", template.applySubstitutions(subs))
    }

    // ── isBinaryContent (the text-vs-binary decision behind rendering) ────────

    @Test fun `allowlisted extension is binary regardless of content`() {
        assertTrue(TemplateRenderer.isBinaryContent("icons/app.png", "not really binary".toByteArray()))
    }

    @Test fun `NUL byte marks a file binary even with no or unknown extension`() {
        val withNul = byteArrayOf(0x4B, 0x4D, 0x00, 0x50)
        assertTrue(TemplateRenderer.isBinaryContent("gradlew", withNul))
        assertTrue(TemplateRenderer.isBinaryContent("data.bin", withNul))
    }

    @Test fun `plain text with unknown extension is not binary`() {
        assertFalse(TemplateRenderer.isBinaryContent("settings.gradle.kts", "include(\":app\")\n".toByteArray()))
        assertFalse(TemplateRenderer.isBinaryContent("gradlew", "#!/bin/sh\n".toByteArray()))
    }

    @Test fun `all placeholders in a realistic Kotlin file are replaced`() {
        val template = """
            package {{PACKAGE_NAME}}.feature.{{FEATURE_NAME_LOWER}}.impl

            import {{PACKAGE_NAME}}.core.domain.Get{{FEATURE_NAME}}UseCase

            class {{FEATURE_NAME}}ViewModel(
                private val get{{FEATURE_NAME}}UseCase: Get{{FEATURE_NAME}}UseCase,
            )
        """.trimIndent()

        val expected = """
            package com.example.ledger.feature.posting.impl

            import com.example.ledger.core.domain.GetPostingUseCase

            class PostingViewModel(
                private val getPostingUseCase: GetPostingUseCase,
            )
        """.trimIndent()

        assertEquals(expected, template.applySubstitutions(subs))
    }
}