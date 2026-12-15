// Top-level build file where you can add configuration options common to all sub-projects/modules.
// AGP 9 trae soporte de Kotlin integrado: ya no se aplica el plugin kotlin-android.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.spotless)
}

// Formato del código con ktlint, estilo de Android Studio, con comas finales en las
// listas de varias líneas (como ya está escrito el código).
// ./gradlew spotlessCheck verifica (lo corre la CI) y ./gradlew spotlessApply corrige.
// Spotless trae su propia versión de ktlint: al actualizar el plugin (Dependabot),
// se actualiza también el formateador.
val ktlintRules =
    mapOf(
        "ktlint_code_style" to "android_studio",
        "ij_kotlin_allow_trailing_comma" to "true",
        "ij_kotlin_allow_trailing_comma_on_call_site" to "true",
        // Los @Composable se nombran en PascalCase, como pide la convención de Compose.
        "ktlint_function_naming_ignore_when_annotated_with" to "Composable",
        // El paquete sigue al applicationId (com.carlosalbertoxw.ejemplos_jwt_android):
        // renombrarlo cambiaría la identidad de la app instalada.
        "ktlint_standard_package-name" to "disabled",
    )

spotless {
    kotlin {
        target("app/src/**/*.kt")
        ktlint().editorConfigOverride(ktlintRules)
    }
    kotlinGradle {
        target("*.gradle.kts", "app/*.gradle.kts")
        ktlint().editorConfigOverride(ktlintRules)
    }
}
