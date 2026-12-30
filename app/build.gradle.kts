plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android { namespace = "com.justlive.app"; compileSdk = 35
 defaultConfig { applicationId = "com.justlive.app"; minSdk = 26; targetSdk = 35; versionCode = 6; versionName = "0.6.0" }
 signingConfigs {
  getByName("debug") {
   enableV1Signing = true
   enableV2Signing = true
   enableV3Signing = true
  }
 }
 buildTypes {
  getByName("debug") {
   signingConfig = signingConfigs.getByName("debug")
  }
 }
 buildFeatures { compose = true }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" }
}
dependencies {
 implementation(platform("androidx.compose:compose-bom:2024.12.01"))
 implementation("androidx.activity:activity-compose:1.10.0")
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("com.google.android.gms:play-services-auth:21.3.0")
 implementation("com.github.pedroSG94.RootEncoder:library:2.8.2")
 implementation("androidx.camera:camera-camera2:1.4.2")
 implementation("androidx.camera:camera-lifecycle:1.4.2")
 implementation("androidx.camera:camera-view:1.4.2")
 implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
 debugImplementation("androidx.compose.ui:ui-tooling")
}
