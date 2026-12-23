plugins {
    alias(libs.plugins.lumo.android.feature)
}

android {
    namespace = "tv.lumo.android.feature.history"

    defaultConfig {
        // Where the focus lands on a return is a property of the focus system on a
        // device: pinned by an instrumented Compose test, like "My list"'s.
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
}

dependencies {
    androidTestImplementation(libs.androidx.test.ext.junit)

    // Stated here, not inherited: the history of the active source (S21-02).
    implementation(projects.core.data)

    implementation(libs.androidx.tv.material)
}
