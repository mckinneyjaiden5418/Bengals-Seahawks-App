plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services") version "4.4.4" apply false
}

val pushEnabled = file("google-services.json").isFile
if (pushEnabled) apply(plugin = "com.google.gms.google-services")

android {
    sourceSets.getByName("main") {
        java.srcDir(if (pushEnabled) "src/push/java" else "src/poll/java")
    }
    if (pushEnabled) sourceSets.getByName("debug").manifest.srcFile("src/push/AndroidManifest.xml")
    if (pushEnabled) sourceSets.getByName("release").manifest.srcFile("src/push/AndroidManifest.xml")
    namespace = "com.mckinneyjaiden.bengalsseahawksapp"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.mckinneyjaiden.bengalsseahawksapp"
        minSdk = 24
        targetSdk = 36
        versionCode = 18
        versionName = "1.15"
        val source = providers.gradleProperty("releaseSource").orElse("local").get()
        resValue("string", "release_source", "git:$source")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
        resValues = true
    }

    buildTypes {
        release {
            // Personal installation originally signed by Android Studio on this PC.
            if (providers.gradleProperty("personalUpdate").isPresent) {
                val existing = signingConfigs.getByName("debug")
                require(pushEnabled && existing.storeFile?.isFile == true) {
                    "Personal updates require the existing local key and Firebase configuration"
                }
                signingConfig = existing
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    if (pushEnabled) {
        implementation(platform("com.google.firebase:firebase-bom:34.7.0"))
        implementation("com.google.firebase:firebase-messaging")
    }
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.browser)
    implementation(libs.constraintlayout)
    implementation(libs.recyclerview)
    implementation(libs.lifecycle.livedata)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
    implementation(libs.material)
    implementation("androidx.work:work-runtime:2.10.5")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation("org.jsoup:jsoup:1.18.3")
    testImplementation("org.json:json:20240303")
    testImplementation(libs.junit)
    testImplementation("net.sf.kxml:kxml2:2.3.0")
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
