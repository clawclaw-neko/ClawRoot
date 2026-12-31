plugins {
    id("com.android.application")
}

// Release signing is read from the environment or from an untracked
// `app/keystore.properties`, so no secret ever lands in the repository:
//
//   CLAWROOT_STORE_FILE      path to the .jks (default: clawroot.jks next to this file)
//   CLAWROOT_STORE_PASSWORD  keystore password
//   CLAWROOT_KEY_ALIAS       key alias
//   CLAWROOT_KEY_PASSWORD    key password
//
// When no keystore is configured the release build falls back to the debug key,
// so a plain `./gradlew assembleRelease` still produces an installable APK.
val keystorePropsFile = rootProject.file("keystore.properties")
// `java.util.Properties` cannot be resolved from .kts on every Gradle/JDK
// combination, so the file is parsed as plain key=value lines instead.
val keystoreProps: Map<String, String> =
    if (keystorePropsFile.isFile) {
        keystorePropsFile.readLines()
            .filter { it.contains("=") && !it.trim().startsWith("#") }
            .associate { line ->
                val i = line.indexOf('=')
                line.substring(0, i).trim() to line.substring(i + 1).trim()
            }
    } else emptyMap()

fun signingValue(env: String, prop: String, fallback: String = ""): String =
    (System.getenv(env)?.takeIf { it.isNotBlank() } ?: keystoreProps[prop] ?: fallback).trim()

val storeFileResolved = file(signingValue("CLAWROOT_STORE_FILE", "storeFile", "clawroot.jks"))
val hasReleaseKeystore = storeFileResolved.isFile &&
        signingValue("CLAWROOT_STORE_PASSWORD", "storePassword").isNotEmpty()

android {
    namespace = "io.clawroot.app"
    compileSdk = 34
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "io.clawroot.app"
        minSdk = 24
        targetSdk = 28
        versionCode = 3
        versionName = "1.0.2"
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = storeFileResolved
                storePassword = signingValue("CLAWROOT_STORE_PASSWORD", "storePassword")
                keyAlias = signingValue("CLAWROOT_KEY_ALIAS", "keyAlias")
                keyPassword = signingValue("CLAWROOT_KEY_PASSWORD", "keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs { useLegacyPackaging = true }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    androidResources {
        // The engine, proot and its loaders are exec'd straight out of the asset
        // directory, so they must stay uncompressed.
        noCompress += listOf(
            "bin/clawroot",
            "bin/proot",
            "bin/xz",
            "bin/loader",
            "bin/loader32",
            "lib/libtalloc.so.2",
            "lib/libandroid-shmem.so",
            "lib/liblzma.so.5",
        )
    }
}

tasks.register("signingInfo") {
    group = "help"
    description = "Reports whether a release keystore was found."
    doLast {
        if (hasReleaseKeystore) {
            println("release signing: ${storeFileResolved.name}")
        } else {
            println("release signing: not configured, release APK is signed with the debug key")
            println("set CLAWROOT_STORE_FILE / CLAWROOT_STORE_PASSWORD / CLAWROOT_KEY_ALIAS / CLAWROOT_KEY_PASSWORD")
        }
    }
}
