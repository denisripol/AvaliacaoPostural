import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Módulo de domínio: Kotlin puro, SEM dependência do Android.
// Modelos, casos de uso, interfaces de repositório e (etapas seguintes) geometria e motor de regras.
plugins {
    alias(libs.plugins.kotlin.jvm)
    `java-test-fixtures` // fakes compartilhados com os testes do :app
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    implementation(libs.javax.inject)

    testFixturesImplementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
