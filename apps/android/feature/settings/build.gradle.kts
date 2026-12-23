import tv.lumo.buildlogic.lumoEnv

plugins {
    alias(libs.plugins.lumo.android.feature)
}

android {
    namespace = "tv.lumo.android.feature.settings"

    buildFeatures {
        // For one field: the page a television's QR code points at (US-05). It
        // comes from `.env` at build time because it differs between a local
        // stack and production — and its origin is also where the web guides
        // live (US-025), so one variable names the website for both.
        buildConfig = true
    }

    defaultConfig {
        // Where the focus lands between the sections and their content is a property
        // of the focus system on a device: pinned by an instrumented test (S21-03).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField(
            "String",
            "ACTIVATION_URL",
            "\"${lumoEnv("LUMO_ACTIVATION_URL", default = "https://lumo-tv.com/activate")}\"",
        )
    }
}

dependencies {
    androidTestImplementation(libs.androidx.test.ext.junit)

    // Stated here, not inherited: the feature convention plugin wires only
    // core:common and core:designsystem, so a build file names every core
    // module its feature actually touches.
    //
    // core:auth is gone from this list on purpose. The session is read through
    // AccountRepository now, which is also what ends it — a screen that reached
    // for SessionManager directly would be a second place that knows how a
    // session is opened and closed.
    implementation(projects.core.data)

    // BackHandler: on the phone, BACK closes the open section before leaving
    // Settings (S13-04). Already in the catalogue, used by four features.
    implementation(libs.androidx.activity.compose)
}
