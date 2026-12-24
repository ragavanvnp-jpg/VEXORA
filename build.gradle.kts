// VEXORA - SMART BUSINESS MANAGEMENT
// Plugin versions are centralised in gradle/libs.versions.toml.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    // Applied in :app only when app/google-services.json is present, so the
    // project builds cleanly before Firebase is configured. No Firebase
    // credentials or API keys are ever hardcoded in source.
    alias(libs.plugins.google.services) apply false
}
