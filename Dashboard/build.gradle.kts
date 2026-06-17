plugins {
    alias(libs.plugins.android.library)
    id("maven-publish")
    alias(libs.plugins.kotlin.android)
}

android {
    publishing {
        singleVariant("release") {
            withJavadocJar()
            withSourcesJar()
        }
    }
    namespace = "io.github.ftcphantom16950.phantomlib"
    compileSdk = 30

    defaultConfig {
        minSdk = 24

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
}


dependencies {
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


    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.aar"))))
}



afterEvaluate {
    publishing {
        publications {
            create<MavenPublication>("mavenRelease") {
                groupId = "io.github.ftcphantom16950"
                artifactId = "Dashboard"
                version = "1.0"

                from(components["release"])
            }
        }
    }
}