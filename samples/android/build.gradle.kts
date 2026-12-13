plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}
android {
    namespace = "com.sadr.posscale.sample"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.sadr.posscale.sample"
        minSdk = 26
        targetSdk = 36
        versionCode = providers.gradleProperty("sadr.versionCode").get().toInt()
        versionName = providers.gradleProperty("sadr.versionName").get()
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
dependencies {
    testImplementation(libs.junit)
    implementation(project(":sdk"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.activity.compose)
}
