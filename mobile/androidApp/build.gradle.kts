plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

android {
    namespace = "uz.mylive.planner.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "uz.mylive.planner"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        // OAuth "Web application" client id from Google Cloud; Google sign-in asks for an ID token for it.
        // Set mlp.googleWebClientId in ~/.gradle/gradle.properties or MLP_GOOGLE_WEB_CLIENT_ID in the env.
        val googleWebClientId = (project.findProperty("mlp.googleWebClientId") as String?)
            ?: System.getenv("MLP_GOOGLE_WEB_CLIENT_ID") ?: ""
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
    }

    buildTypes {
        debug {
            // Emulator -> backend on the host machine.
            buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:8080/api/v1\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"https://planner.mosin.uz/api/v1\"")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":composeApp"))
    implementation(project(":core:database"))
    implementation(project(":core:network"))
    implementation(project(":feature:auth"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
}
