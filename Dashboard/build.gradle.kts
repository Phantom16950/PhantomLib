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

// --- АВТОМАТИЗАЦИЯ СБОРКИ GO ---

// Регистрируем таску компиляции Go через gomobile
val compileGo by tasks.registering(Exec::class) {
    // Gradle будет следить за изменениями в этой папке
    inputs.dir(file("src/main/golang"))
    // Выходной файл автоматизации
    outputs.file(file("libs/goserver.aar"))

    workingDir(file("src/main/golang"))

    // Создаем папку libs перед началом сборки, если её нет
    doFirst {
        file("$projectDir/libs").mkdirs()
    }
    environment(System.getenv())
    // Команда для вызова gomobile (в Kotlin DSL аргументы передаются списком строк)
    commandLine("gomobile", "bind", "-target=android", "-androidapi", "24", "-o", "$projectDir/libs/goserver.aar", ".")
}

// Привязываем выполнение таски к этапам компиляции Android
afterEvaluate {
    tasks.findByName("compileDebugSources")?.dependsOn(compileGo)
    tasks.findByName("compileReleaseSources")?.dependsOn(compileGo)
}

// --------------------------------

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