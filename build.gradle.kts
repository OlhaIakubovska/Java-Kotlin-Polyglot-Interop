import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    java
    application
    // Еквівалент kotlin("jvm") version "2.3.20": версія береться з libs.versions.toml.
    alias(libs.plugins.kotlin.jvm)
}

group = "ua.kpi.comsys"
version = "1.0.0"

repositories {
    mavenCentral()
}

val javaVersion = libs.versions.java.get().toInt()

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(javaVersion)
    }
}

kotlin {
    // Один toolchain для Java і Kotlin: обидва компілятори працюють на JDK 25.
    jvmToolchain(javaVersion)
    compilerOptions {
        // Байткод Java 25 (class file major version 69).
        jvmTarget = JvmTarget.JVM_25
        // Анотації JSpecify у Java-коді перетворюються на помилки компіляції Kotlin.
        freeCompilerArgs.add("-Xjspecify-annotations=strict")
    }
}

dependencies {
    implementation(libs.jspecify)
    implementation(libs.bundles.coroutines)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

application {
    mainClass = "ua.kpi.comsys.java.HybridApp"
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-Xlint:all")
}

tasks.test {
    useJUnitPlatform()
}