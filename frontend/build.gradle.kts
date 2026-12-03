import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.intellij.platform.gradle.tasks.ComposedJarTask

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.intellij.platform.module")
}

repositories {
    mavenCentral()
    intellijPlatform { defaultRepositories() }
}

kotlin {
    jvmToolchain(25)
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    intellijPlatform {
        bundledModule("intellij.platform.frontend")
        testFramework(TestFrameworkType.Platform)
    }
}

tasks.test {
    useJUnit()
}

tasks.named<ComposedJarTask>("composedJar") {
    archiveBaseName.set("co.vigilans.godofemacs.frontend")
}