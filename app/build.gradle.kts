plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.meteo"
    compileSdk = 34

    defaultConfig {
        // dépôt qui publie les données des stations (fourni par GitHub Actions)
        buildConfigField("String", "DEPOT", "\"${System.getenv("GITHUB_REPOSITORY") ?: ""}\"")
        applicationId = "com.example.meteo"
        minSdk = 26          // Android 8.0
        targetSdk = 34
        versionCode = 34
        versionName = "3.27"
        // Ne garde que les ressources (textes) des bibliothèques en français et anglais
        resourceConfigurations += listOf("fr", "en", "es")
    }

    // Clé fixe (recréée par GitHub à partir d'un secret) : les mises à jour s'installent par-dessus
    signingConfigs {
        getByName("debug") {
            val cle = rootProject.file("geomia.keystore")
            if (cle.exists()) {
                storeFile = cle
                storePassword = "android"
                keyAlias = "geomia"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            // R8 : supprime le code et les ressources inutilisés -> moins de classes à charger en mémoire
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Signé avec la clé de debug : installable directement sur le téléphone
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    // BOM 2024.09.00 : Material3 1.3.0 (nécessaire pour PullToRefreshBox)
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    testImplementation("junit:junit:4.13.2")
}
