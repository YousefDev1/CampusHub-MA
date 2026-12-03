plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  alias(libs.plugins.hilt.android)
  alias(libs.plugins.ksp)
  id("com.google.gms.google-services")
  id("com.google.firebase.crashlytics")
}

android {
  namespace = "com.sgu.app"
  compileSdk = 37
  defaultConfig {
    applicationId = "com.sgu.app"
    minSdk = 24
    targetSdk = 36
    versionCode = 57
    versionName = "1.0.0-beta.57"
    buildConfigField("boolean", "IS_BETA", "true")
    buildConfigField("String", "APP_CHANNEL", "\"beta\"")
    buildConfigField("String", "API_BASE_URL", "\"https://ro2ya-tech.com/api/v1\"")
    buildConfigField("String", "APP_DISPLAY_NAME", "\"SGU\"")
  }

  val releaseKeystorePath = providers.environmentVariable("RELEASE_KEYSTORE_PATH").orNull?.takeIf { it.isNotBlank() }
  val releaseKeystoreFile = releaseKeystorePath?.let { file(it) }?.takeIf { it.exists() }
  val releaseStorePassword = providers.environmentVariable("RELEASE_KEYSTORE_PASSWORD").orNull
    ?: providers.environmentVariable("RELEASE_STORE_PASSWORD").orNull
  val releaseKeyAlias = providers.environmentVariable("RELEASE_KEY_ALIAS").orNull
  val releaseKeyPassword = providers.environmentVariable("RELEASE_KEY_PASSWORD").orNull ?: releaseStorePassword
  val hasReleaseSigning = releaseKeystoreFile != null &&
    !releaseStorePassword.isNullOrBlank() &&
    !releaseKeyAlias.isNullOrBlank() &&
    !releaseKeyPassword.isNullOrBlank()

  signingConfigs {
    if (hasReleaseSigning) {
      create("release") {
        storeFile = releaseKeystoreFile
        storePassword = releaseStorePassword
        keyAlias = releaseKeyAlias
        keyPassword = releaseKeyPassword
      }
    }
  }

  buildTypes {
    debug {
      enableUnitTestCoverage = true
    }
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      signingConfig = if (hasReleaseSigning) {
        signingConfigs.getByName("release")
      } else {
        null
      }
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }

  if (!hasReleaseSigning) {
    tasks.matching {
      it.name.contains("Release") &&
        (it.name.startsWith("assemble") || it.name.startsWith("bundle") || it.name.startsWith("package"))
    }.configureEach {
      doFirst {
        throw GradleException(
          "Release signing credentials are missing. Set RELEASE_KEYSTORE_PATH, " +
            "RELEASE_KEYSTORE_PASSWORD, RELEASE_KEY_ALIAS, and RELEASE_KEY_PASSWORD."
        )
      }
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  lint {
    checkReleaseBuilds = true
    abortOnError = true
    warningsAsErrors = false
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
  compilerOptions {
    jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
  }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation("androidx.fragment:fragment-ktx:1.8.6")
  implementation(libs.kotlinx.coroutines.android)

  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  implementation(libs.androidx.compose.foundation)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.haze)
  implementation(libs.haze.blur)
  implementation(libs.haze.glass)
  debugImplementation(libs.androidx.compose.ui.tooling)
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.okhttp.mockwebserver)

  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)

  implementation(libs.okhttp)
  implementation(libs.okhttp.logging)
  implementation(libs.kotlinx.serialization.json)
  implementation(libs.androidx.security.crypto)
  implementation("com.google.dagger:hilt-android:2.59.2")
  ksp("com.google.dagger:hilt-android-compiler:2.59.2")
  ksp("org.jetbrains.kotlin:kotlin-metadata-jvm:2.3.20")
  implementation(libs.zxing.core)

  implementation(platform("com.google.firebase:firebase-bom:33.12.0"))
  implementation("com.google.firebase:firebase-messaging")
  implementation("com.google.firebase:firebase-analytics")
  implementation("com.google.firebase:firebase-crashlytics")
}
