@file:OptIn(ExperimentalKotlinGradlePluginApi::class)

import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.NativeBuildType
import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework
import org.jetbrains.kotlin.gradle.targets.native.tasks.PodBuildTask

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)

    alias(libs.plugins.googlDevToolsKSP)
    alias(libs.plugins.androidx.room)

    alias(libs.plugins.serializationPlugins)

    alias(libs.plugins.kotlinCocoapods)

//    id("com.google.gms.google-services")

}

val iosDeploymentTarget = "15.0"

kotlin {


//    jvm("desktop")

//    iosX64()
    iosArm64()
    iosSimulatorArm64()

//    val xcframeworkName = "Shared"
//    val xcf = XCFramework(xcframeworkName)
//
//    listOf(
//        iosX64(),
//        iosArm64(),
//        iosSimulatorArm64(),
//    ).forEach { iosTarget ->
//        iosTarget.binaries.framework {
//            baseName = "Shared"
//            isStatic = true
//
//        }
//
//        iosTarget.compilations.getByName("main") {
//            cinterops.create("FirebaseFirestoreInterop") {
//                defFile("src/nativeInterop/cinterop/FirebaseFirestore.def")
//                packageName = "cocoapods.FirebaseFirestoreInterop"
//
//            }
//        }
//    }

//    targets.withType<KotlinNativeTarget> {
//        compilations["main"].cinterops {
//            create("AnalyticsBridge") {
//                definitionFile = project.file("src/nativeInterop/cinterop/AnalyticsBridge.def")
//                includeDirs.allHeaders(project.rootDir.resolve("iosApp/iosApp/AnalyticsBridge"))
//            }
//        }
//    }

    cocoapods {
        version = "1.0"
        summary = "Some description for a Kotlin/Native module"
        homepage = "Link to a Kotlin/Native module homepage"
        podfile = project.file("../iosApp/Podfile")


        name = "Shared"

        ios.deploymentTarget = iosDeploymentTarget


        pod("FirebaseCore") {
            extraOpts += listOf("-compiler-option", "-fmodules")
        }

        pod("FirebaseAuth") {
            extraOpts += listOf("-compiler-option", "-fmodules")
        }

        pod("FirebaseFirestore") {
            extraOpts += listOf("-compiler-option", "-fmodules")
        }

//        pod("FirebaseAnalytics") {
//            linkOnly = true
////            extraOpts += listOf("-compiler-option", "-fmodules")
//        }

        pod("GoogleSignIn") {
            extraOpts += listOf("-compiler-option", "-fmodules")
        }

        framework {
            baseName = "Shared"
            isStatic = false
            transitiveExport = false // This is default.

            binaryOption("bundleId", "org.example.Shared")
            linkerOpts.add("-lsqlite3")
            linkerOpts.add("-ObjC")
            linkerOpts(
                "-L/usr/lib/swift",
                "-L/Applications/Xcode.app/Contents/Developer/Toolchains/XcodeDefault.xctoolchain/usr/lib/swift/iphoneos",
                "-L/Applications/Xcode.app/Contents/Developer/Toolchains/XcodeDefault.xctoolchain/usr/lib/swift/iphonesimulator"
            )
//            linkerOpts("-framework", "Network")


//            export(project(":shared"))
        }
    }


    android {
        namespace = "com.garam.shared"
        compileSdk = 37
        minSdk = 30


        androidResources.enable = true



        withHostTestBuilder {
        }

        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }

    sourceSets {
        commonMain {
            dependencies {
                implementation(libs.kotlin.stdlib)
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.ui)
                implementation(compose.components.resources)
                implementation(compose.components.uiToolingPreview)
                implementation(libs.androidx.lifecycle.viewmodelCompose)
                implementation(libs.androidx.lifecycle.runtimeCompose)

                implementation(libs.navigation.compose)

                implementation(libs.kizitonwose.compose.multiplatform)
                implementation(libs.room.runtime)
                implementation(libs.androidx.sqlite.bundled)

                implementation(libs.kotlinx.serialization.json)

                api(libs.koin.core)
                api(libs.androidx.lifecycle.viewmodel)

                implementation(libs.koin.compose.viewmodel)

                // date, time picker
                implementation(libs.compose.date.time.picker)

                implementation(libs.kotlinx.datetime)

                implementation(libs.alarmee)


//                implementation(libs.gitlive.firebase.auth)
                implementation(libs.gitlive.firebase.firestore)
//                implementation(libs.gitlive.firebase.analytics)

                implementation(libs.firebase.common)

//                implementation(libs.compose.resources)
            }
        }

        commonTest {
            dependencies {
                implementation(libs.kotlin.test)

                @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
                implementation(compose.uiTest)
            }
        }

        androidMain {
            dependencies {
                implementation(compose.preview)
                implementation(libs.androidx.activity.compose)
                implementation(compose.uiTooling)

                implementation(libs.androidx.room.sqlite.wrapper)

                implementation(libs.koin.android)
                implementation(libs.googleid)

                val bom = project.dependencies.platform("com.google.firebase:firebase-bom:33.1.0")
                implementation(bom)
                implementation(libs.google.firebase.auth)
                implementation(libs.google.services.auth)
                implementation(libs.firebase.firestore)

                implementation(libs.firebase.analytics)
                implementation(libs.firebase.crashlytics)
            }
        }


        getByName("androidDeviceTest") {
            dependencies {
                implementation(libs.androidx.runner)
                implementation(libs.androidx.core)
                implementation(libs.androidx.junit)
            }
        }

        iosMain {
            dependencies {

//                implementation(libs.gitlive.firebase.auth)
            }
        }
//        val desktopMain by getting {
//            dependencies {
//                implementation(compose.desktop.currentOs)
//
//            }
//
//        }
    }


}

// Gradle Sync builds a separate synthetic Pods project; the app Podfile's
// post_install settings do not apply to its transitive dependencies.
tasks.withType<PodBuildTask>().configureEach {
    xcodeBuildSettings.put("IPHONEOS_DEPLOYMENT_TARGET", iosDeploymentTarget)
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspIosSimulatorArm64", libs.room.compiler)
//    add("kspIosX64", libs.room.compiler)
    add("kspIosArm64", libs.room.compiler)
}

//compose.desktop {
//
//    application {
//        mainClass = "MainKt"
//    }
//
//}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.garam.todolist"
    generateResClass = auto
}

tasks.register("generateXcodeProject") {
    dependsOn(tasks.getByName("podInstall")) // Cocoapods를 사용하는 경우
}
