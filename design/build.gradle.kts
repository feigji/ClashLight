plugins {
    kotlin("android")
    id("com.android.library")
}

dependencies {
    implementation(project(":common"))
    implementation(project(":core"))
    implementation(project(":service"))

    implementation(libs.androidx.core)
    implementation(libs.google.material)
}
