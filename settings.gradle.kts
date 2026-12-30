pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven {
            url = uri("https://jitpack.io")
            content {
                includeGroup("com.github.tiann")
            }
        }
    }
}

rootProject.name = "LiteCloner"

include(":app")
include(":core")
include(":engine-workprofile")
include(":engine-repackage")
include(":engine-virtual")

include(":black-reflection")
project(":black-reflection").projectDir = file("engine-virtual/blackbox/black-reflection")
include(":compiler")
project(":compiler").projectDir = file("engine-virtual/blackbox/compiler")
include(":Bcore")
project(":Bcore").projectDir = file("engine-virtual/blackbox/Bcore")
