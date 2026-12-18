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

        // Push: read mobile/androidApp/google-services.json (git-ignored) when it is there. Without it
        // the fields stay empty and the app runs without push. No Google Services plugin is needed.
        val firebase = firebaseConfig(file("google-services.json"), "uz.mylive.planner")
        listOf("FCM_PROJECT_ID", "FCM_APP_ID", "FCM_API_KEY", "FCM_SENDER_ID").forEach { key ->
            buildConfigField("String", key, "\"${firebase[key] ?: ""}\"")
        }
    }

    // Release signing: Gradle properties (~/.gradle/gradle.properties: mlp.release.*) or environment
    // variables (MLP_RELEASE_STORE_FILE, MLP_RELEASE_STORE_PASSWORD, MLP_RELEASE_KEY_ALIAS,
    // MLP_RELEASE_KEY_PASSWORD) for CI. The keystore (e.g. ~/.mylive/mlp-release.jks) and its passwords
    // never enter the repository. Without them the release build is left unsigned.
    fun releaseSecret(property: String, env: String): String? =
        (project.findProperty(property) as String?)?.takeIf { it.isNotBlank() }
            ?: System.getenv(env)?.takeIf { it.isNotBlank() }
    val releaseStoreFile = releaseSecret("mlp.release.storeFile", "MLP_RELEASE_STORE_FILE")
    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = file(releaseStoreFile.replaceFirst(Regex("^~"), System.getProperty("user.home")))
                storePassword = releaseSecret("mlp.release.storePassword", "MLP_RELEASE_STORE_PASSWORD")
                keyAlias = releaseSecret("mlp.release.keyAlias", "MLP_RELEASE_KEY_ALIAS")
                keyPassword = releaseSecret("mlp.release.keyPassword", "MLP_RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Emulator -> backend on the host machine; -Pmlp.debugApiBaseUrl=https://... points it elsewhere.
            val debugApi = (project.findProperty("mlp.debugApiBaseUrl") as String?) ?: "http://10.0.2.2:8080/api/v1"
            buildConfigField("String", "API_BASE_URL", "\"$debugApi\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"https://planner.mosin.uz/api/v1\"")
            // R8: shrink, obfuscate and optimize code, and drop unused resources.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (releaseStoreFile != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        // False positive: Gradle resolves androidx.fragment to 1.8.9 (play-services pulls older versions
        // transitively), and MainActivity is a ComponentActivity, not a FragmentActivity.
        disable += "InvalidFragmentVersionForActivityResult"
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
    implementation(project(":core:sync"))
    implementation(project(":feature:auth"))
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
}

/** The few values FirebaseOptions needs, taken from google-services.json for this package. */
fun firebaseConfig(json: File, packageName: String): Map<String, String> {
    if (!json.exists()) return emptyMap()
    @Suppress("UNCHECKED_CAST")
    val root = groovy.json.JsonSlurper().parse(json) as Map<String, Any?>
    val project = root["project_info"] as Map<String, Any?>
    @Suppress("UNCHECKED_CAST")
    val client = (root["client"] as List<Map<String, Any?>>).firstOrNull {
        ((it["client_info"] as Map<String, Any?>)["android_client_info"] as Map<String, Any?>)["package_name"] == packageName
    } ?: return emptyMap()
    @Suppress("UNCHECKED_CAST")
    val apiKey = (client["api_key"] as List<Map<String, Any?>>).first()["current_key"] as String
    return mapOf(
        "FCM_PROJECT_ID" to project["project_id"] as String,
        "FCM_SENDER_ID" to project["project_number"] as String,
        "FCM_APP_ID" to (client["client_info"] as Map<String, Any?>)["mobilesdk_app_id"] as String,
        "FCM_API_KEY" to apiKey,
    )
}
