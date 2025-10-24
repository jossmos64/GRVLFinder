plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "be.kuleuven.gt.grvlfinder"
    compileSdk = 36

    defaultConfig {
        applicationId = "be.kuleuven.gt.grvlfinder"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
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

    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)

    // osmdroid voor OpenStreetMap
    implementation("org.osmdroid:osmdroid-android:6.1.20")

    implementation("com.google.android.material:material:1.9.0")
    implementation ("androidx.preference:preference:1.2.1")
    implementation ("androidx.viewpager2:viewpager2:1.0.0")
    implementation ("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation ("org.json:json:20210307")
    implementation ("androidx.appcompat:appcompat:1.6.1")
    implementation ("androidx.recyclerview:recyclerview:1.3.2")
    implementation ("com.squareup.okhttp3:okhttp:4.12.0")

    implementation ("org.mapsforge:mapsforge-map-android:0.19.0")
    implementation ("org.mapsforge:mapsforge-themes:0.19.0")
    implementation ("org.mapsforge:mapsforge-map:0.19.0")
    implementation ("net.sf.kxml:kxml2:2.3.0")

    // AndroidX Lifecycle (ViewModel + LiveData)
    implementation ("androidx.lifecycle:lifecycle-viewmodel:2.6.2")
    implementation ("androidx.lifecycle:lifecycle-livedata:2.6.2")
    implementation ("androidx.lifecycle:lifecycle-runtime:2.6.2")

    // Optional: ViewModel SavedState
    implementation ("androidx.lifecycle:lifecycle-viewmodel-savedstate:2.6.2")

    // Protocol Buffers for vector tile parsing
    implementation ("com.google.protobuf:protobuf-javalite:3.21.12")

}