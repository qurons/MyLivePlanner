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
        // The default lives in mobile/gradle.properties (a client id is public, not a secret);
        // override with -Pmlp.googleWebClientId or MLP_GOOGLE_WEB_CLIENT_ID.
        val googleWebClientId = (project.findProperty("mlp.googleWebClientId") as String?)
            ?: System.getenv("MLP_GOOGLE_WEB_CLIENT_ID") ?: ""
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"$googleWebClientId\"")
    }

    // Release signing comes only from the developer's ~/.gradle/gradle.properties; the keystore and its
    // passwords never enter the repository. Without them the release build is left unsigned.
    val releaseStoreFile = project.findProperty("mlp.release.storeFile") as String?
    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = project.findProperty("mlp.release.storePassword") as String?
                keyAlias = project.findProperty("mlp.release.keyAlias") as String?
                keyPassword = project.findProperty("mlp.release.keyPassword") as String?
            }
        }
    }

    buildTypes {
        debug {
            // Emulator -> backend on the host machine.
            buildConfigField("String", "API_BASE_URL", "\"http://10.0.2.2:8080/api/v1\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"https://planner.mosin.uz/api/v1\"")
            if (releaseStoreFile != null) signingConfig = signingConfigs.getByName("release")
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
    implementation(project(":core:common"))
    implementation(project(":core:database"))
    implementation(project(":core:network"))
    implementation(project(":feature:auth"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
}
