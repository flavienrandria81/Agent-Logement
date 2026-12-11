plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
}

android {
  namespace = "com.example"
  compileSdk = 36

  defaultConfig {
    val configuredApplicationId = (project.findProperty("MADAIMMO_APPLICATION_ID") as? String)
      ?.trim()
      ?.ifBlank { null }
      ?: System.getenv("MADAIMMO_APPLICATION_ID")?.trim()?.ifBlank { null }
      ?: "com.aistudio.logement.rhvpmk"
    applicationId = configuredApplicationId
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
    val relKeystorePath = System.getenv("MADAIMMO_RELEASE_KEYSTORE_PATH")
    val relStorePwd = System.getenv("MADAIMMO_RELEASE_KEYSTORE_PASSWORD")
    val relAlias = System.getenv("MADAIMMO_RELEASE_KEY_ALIAS")
    val relKeyPwd = System.getenv("MADAIMMO_RELEASE_KEY_PASSWORD")
    if (!relKeystorePath.isNullOrBlank() && !relStorePwd.isNullOrBlank() &&
        !relAlias.isNullOrBlank() && !relKeyPwd.isNullOrBlank() &&
        file(relKeystorePath).exists()
    ) {
      create("releaseConfig") {
        storeFile = file(relKeystorePath)
        storePassword = relStorePwd
        keyAlias = relAlias
        keyPassword = relKeyPwd
      }
    }
  }

  buildTypes {
    debug {
      signingConfig = signingConfigs.getByName("debugConfig")
    }
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfigs.findByName("releaseConfig")?.let {
        signingConfig = it
      }
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions {
    unitTests.isReturnDefaultValues = true
    unitTests.isIncludeAndroidResources = true
  }
}

tasks.matching { it.name.startsWith("ksp") && it.name.contains("UnitTest") }.configureEach {
  enabled = false
}

secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.addAll(
    listOf(
      "MADAIMMO_.*",
      "KTOR_.*",
      "POSTGRES_.*",
      "DB_URL",
      "JWT_.*",
      "UPLOAD_DIR",
      "CORS_.*",
      "SMTP_.*",
      "FCM_.*",
      "SMS_.*"
    )
  )
}

dependencies {
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.activity.compose)
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.ui)
  implementation(libs.androidx.ui.graphics)
  implementation(libs.androidx.ui.tooling.preview)
  implementation(libs.androidx.material3)
  implementation(libs.androidx.material.icons.extended)

  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  ksp(libs.androidx.room.compiler)
  implementation(libs.coil.compose)
  implementation(libs.osmdroid.android)

  implementation(libs.ktor.client.core)
  implementation(libs.ktor.client.okhttp)
  implementation(libs.ktor.client.content.negotiation)
  implementation(libs.ktor.client.json)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.firebase.messaging)

  testImplementation(libs.junit)
  testImplementation(libs.androidx.room.testing)
  testImplementation(libs.robolectric)
  testImplementation(libs.androidx.test.core)
  testImplementation(libs.ktor.client.mock)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.ui.test.junit4)
  debugImplementation(libs.androidx.ui.tooling)
  debugImplementation(libs.androidx.ui.test.manifest)
}

if (file("google-services.json").exists()) {
  apply(plugin = "com.google.gms.google-services")
}
