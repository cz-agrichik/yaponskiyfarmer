// The rules of the game, the words, the cards and the pictures drawn by code (plain Kotlin). Tested with JUnit.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
// The balancer plays the game by itself and writes docs/balance-report.md
tasks.register<JavaExec>("balance") {
    group = "verification"
    description = "Plays the game by the real rules and writes docs/balance-report.md"
    mainClass.set("angr.yaponskiyfarmer.core.Balancer")
    classpath = sourceSets["test"].runtimeClasspath
    args(rootProject.file("docs/balance-report.md").path)
    jvmArgs("-Dstdout.encoding=UTF-8")
}
dependencies {
    api(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}
