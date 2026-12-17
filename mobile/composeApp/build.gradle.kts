plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidKmpLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    androidLibrary {
        namespace = "uz.mylive.planner.composeapp"
        compileSdk = 37
        minSdk = 26
    }
    jvm()
    listOf(iosArm64(), iosSimulatorArm64()).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "ComposeApp"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core:common"))
            implementation(project(":core:designsystem"))
            implementation(project(":core:database"))
            implementation(project(":core:network"))
            implementation(project(":core:sync"))
            implementation(project(":feature:auth"))
            implementation(project(":feature:today"))
            implementation(project(":feature:planner"))
            implementation(project(":feature:goals"))
            implementation(project(":feature:habits"))
            implementation(project(":feature:finance"))
            implementation(project(":feature:ai-coach"))

            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            api(libs.koin.core)
            implementation(libs.koin.compose)
        }
    }
}
