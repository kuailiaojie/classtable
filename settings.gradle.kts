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
    }
}

rootProject.name = "classtable"
include(":app")

// Yohaku Compose UI library. The submodule is pinned to a release tag and the
// composite build substitutes its :yohaku project for the Maven coordinates;
// checkout requires `git submodule update --init` (CI: submodules: recursive).
includeBuild("yohaku")
