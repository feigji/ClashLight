plugins {
    kotlin("android")
    id("com.android.library")
}

dependencies {
    implementation(project(":common"))
    implementation(project(":core"))
}
