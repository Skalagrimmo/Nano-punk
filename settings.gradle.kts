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

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    // Retry only the very large Robolectric native-runtime artifact via the
    // alternate Maven Central hostname when the primary endpoint is rate limited.
    if (System.getenv("NANOPUNK_NATIVE_MIRROR") == "1") {
      maven {
        name = "MavenCentralNativeRuntime"
        url = uri("https://repo1.maven.org/maven2")
        content { includeModule("org.robolectric", "nativeruntime-dist-compat") }
      }
    }
    mavenCentral()
  }
}

rootProject.name = "Nano-punk"

include(":app")
