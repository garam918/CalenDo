plugins {
    alias(libs.plugins.android.application)
    // Data Binding in the existing XML screens still needs kapt.
    alias(libs.plugins.android.legacy.kapt)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.googlDevToolsKSP)
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
    alias(libs.plugins.androidx.room)
    id("kotlin-parcelize")


    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.composeMultiplatform)
}


android {
    namespace = "com.garam.todolist"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.garam.todolist"
        minSdk = 30
        targetSdk = 37
        versionCode = 20261215
        versionName = "1.0.2"




        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    buildFeatures{
        viewBinding = true
        dataBinding = true

        buildConfig = true
    }

    configurations.implementation{
        exclude(group = "com.intellij", module = "annotations")
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_1_8
    }
}

room {
    schemaDirectory("$projectDir/schemas")
//    schemaDirectory.set(file("schemas"))
}

dependencies {

    implementation(project(":shared"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.bundles.androidx)

    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)

    implementation(libs.room)
    implementation(libs.room.runtime)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    ksp (libs.room.compiler)

    implementation(libs.androidx.cardview)


    implementation(libs.hilt)
//    kapt(libs.hilt.compiler)
    ksp(libs.hilt.compiler)

    testImplementation(libs.hilt.android.testing)
    testAnnotationProcessor(libs.hilt.android.compiler)
//    kaptTest(libs.hilt.android.compiler)
    kspTest(libs.hilt.android.compiler)

    androidTestImplementation(libs.hilt.android.testing)
//    kaptAndroidTest(libs.hilt.android.compiler)
//    kapt (libs.dagger.hilt.compiler)
    kspAndroidTest(libs.hilt.android.compiler)
    ksp (libs.dagger.hilt.compiler)

    implementation(libs.coroutine.core)
    implementation(libs.coroutine.android)

//    implementation("com.kizitonwose.calendar:view:2.6.2")

    implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)

    implementation(libs.viewpager)

    implementation(libs.code.gson)

    implementation(libs.google.services.auth)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    implementation(compose.runtime)
    implementation(compose.foundation)
    implementation(compose.material3)
    implementation(compose.ui)
    implementation(compose.components.resources)
    implementation(compose.components.uiToolingPreview)
    implementation(libs.androidx.lifecycle.viewmodelCompose)
    implementation(libs.androidx.lifecycle.runtimeCompose)
    implementation(compose.preview)
    implementation(libs.androidx.activity.compose)

    implementation(libs.koin.android)
    implementation(libs.androidx.room.sqlite.wrapper)


//    implementation(libs.compose.resources)

    testImplementation(libs.androidx.runner)

}
