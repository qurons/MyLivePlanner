pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "my-live-planner-mobile"

include(":androidApp")
include(":composeApp")
include(":core:common")
include(":core:designsystem")
include(":core:database")
include(":core:network")
include(":core:sync")
include(":feature:auth")
include(":feature:today")
include(":feature:goals")
include(":feature:planner")
include(":feature:habits")
include(":feature:finance")
include(":feature:ai-coach")
