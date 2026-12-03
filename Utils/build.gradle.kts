// Ошибка. Зависимость от Actions объявлена как implementation, хотя публичный метод PhantomOpMode.setGroup принимает Group из этого модуля. Потребитель Utils без отдельной зависимости от Actions не сможет вызвать этот метод.

import org.gradle.kotlin.dsl.invoke

plugins {
    alias(libs.plugins.android.library)
    id("maven-publish")
    alias(libs.plugins.kotlin.android)
}

android {
    publishing {
        singleVariant("release"){
            withJavadocJar()
            withSourcesJar()
        }
    }
    namespace = "io.github.ftcphantom16950.phantomlib"
    compileSdk = 30

    defaultConfig {
        minSdk = 24
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        sourceCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
}
repositories {
}
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")

    implementation(libs.inspection)
    implementation(libs.blocks)
    //noinspection Aligned16KB
    implementation(libs.robotcore)
    implementation(libs.robotserver)
    implementation(libs.onbotjava)
    implementation(libs.hardware)
    implementation(libs.ftccommon)
    implementation(libs.vision)
    implementation("androidx.core:core-ktx:1.6.0")
    implementation(kotlin("reflect"))
    implementation(project(":Actions"))
    testImplementation(kotlin("test"))
    testImplementation("org.mockito:mockito-core:5.14.2")
    testImplementation(libs.org.junit.jupiter.junit.jupiter.api)
    testImplementation(libs.org.junit.jupiter.junit.jupiter.params)
    testRuntimeOnly(libs.org.junit.jupiter.junit.jupiter.engine)
    testRuntimeOnly(libs.org.junit.platform.junit.platform.launcher)


}
tasks.withType<Test>(){
    useJUnitPlatform()
}
afterEvaluate {
    publishing{
        publications{
            create<MavenPublication>("mavenRelease"){
                groupId = "io.github.ftcphantom16950"
                artifactId = "Utils"
                version = "1.0"

                from(components["release"])
            }
        }
    }
}
