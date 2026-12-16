import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.ksp)
}

val localProperties = Properties().apply {
  val file = rootProject.file("local.properties")
  if (file.exists()) {
    file.inputStream().use { load(it) }
  }
}

val defaultSupabaseUrl = "https://wjcankdbbbmjggttctsa.supabase.co"
val defaultSupabasePublishableKey = "sb_publishable_6Uw6NUIAGDqewtsFrvIp0g_p3knL2XR"

val supabaseUrl = localProperties
  .getProperty("SUPABASE_URL", "")
  .trim()
  .ifEmpty { defaultSupabaseUrl }
  .trimEnd('/')
  .replace(Regex("(?i)/(rest|auth|storage|realtime|functions)/v1$"), "")
  .replace("\\", "\\\\")
  .replace("\"", "\\\"")

val supabaseAnonKey = (
  localProperties.getProperty("SUPABASE_ANON_KEY", "").trim()
    .ifEmpty { localProperties.getProperty("SUPABASE_PUBLISHABLE_KEY", "").trim() }
    .ifEmpty { defaultSupabasePublishableKey }
  )
  .replace("\\", "\\\\")
  .replace("\"", "\\\"")

val githubOwner = localProperties
  .getProperty("GITHUB_REPO_OWNER", "")
  .trim()
  .ifEmpty { "tiagoseiboth" }
  .replace("\\", "\\\\")
  .replace("\"", "\\\"")

val githubRepo = localProperties
  .getProperty("GITHUB_REPO_NAME", "")
  .trim()
  .ifEmpty { "abacatudo-fit" }
  .replace("\\", "\\\\")
  .replace("\"", "\\\"")

val releaseStoreFilePath = localProperties.getProperty("RELEASE_STORE_FILE", "").trim()
val releaseStorePassword = localProperties.getProperty("RELEASE_STORE_PASSWORD", "")
val releaseKeyAlias = localProperties.getProperty("RELEASE_KEY_ALIAS", "")
val releaseKeyPassword = localProperties.getProperty("RELEASE_KEY_PASSWORD", "")
val releaseKeystoreFile = if (releaseStoreFilePath.isNotEmpty()) rootProject.file(releaseStoreFilePath) else null

android {
  namespace = "com.abacatudo.fit"
  compileSdk {
    version = release(37) {
      minorApiLevel = 2
    }
  }
  buildToolsVersion = "37.0.0"

  defaultConfig {
    applicationId = "com.abacatudo.fit"
    minSdk = 26
    targetSdk = 37
    versionCode = 10
    versionName = "1.6.0"
    buildConfigField("String", "GITHUB_REPO_OWNER", "\"$githubOwner\"")
    buildConfigField("String", "GITHUB_REPO_NAME", "\"$githubRepo\"")
    buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
    buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseAnonKey\"")
  }

  signingConfigs {
    if (releaseKeystoreFile != null && releaseKeystoreFile.exists()) {
      create("release") {
        storeFile = releaseKeystoreFile
        storePassword = releaseStorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = false
      signingConfig = if (releaseKeystoreFile != null && releaseKeystoreFile.exists()) {
        signingConfigs.getByName("release")
      } else {
        signingConfigs.getByName("debug")
      }
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
  }

  buildFeatures {
    compose = true
    aidl = false
    buildConfig = true
    shaders = false
  }

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

kotlin {
  jvmToolchain(21)
}

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  debugImplementation(libs.androidx.compose.ui.tooling)
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.room.ktx)
  ksp(libs.androidx.room.compiler)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.work.runtime.ktx)

  implementation(libs.okhttp)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.androidx.exifinterface)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.webkit)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.okhttp.mockwebserver)
  testImplementation(libs.sqlite.jdbc)

  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)
}
