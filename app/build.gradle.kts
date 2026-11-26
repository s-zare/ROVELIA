plugins {
  alias(libs.plugins.android.application)
}

android {
  namespace = "com.smarttask"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.mohammad.sam.smarttask"
    minSdk = 26
    targetSdk = 36
    versionCode = 3
    versionName = "1.2.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    javaCompileOptions {
      annotationProcessorOptions {
        arguments["room.schemaLocation"] = "$projectDir/schemas"
        arguments["room.incremental"] = "true"
      }
    }
  }

  // Supply release credentials externally; never commit keys or passwords.
  val releaseKeys = listOf(
    "SMARTTASK_RELEASE_STORE_FILE", "SMARTTASK_RELEASE_STORE_PASSWORD",
    "SMARTTASK_RELEASE_KEY_ALIAS", "SMARTTASK_RELEASE_KEY_PASSWORD"
  ).map { providers.gradleProperty(it).orElse(providers.environmentVariable(it)).orNull }
  val provided = releaseKeys.count { !it.isNullOrBlank() }
  val releaseRequested = gradle.startParameter.taskNames.any { it.contains("release", ignoreCase = true) }
  if (provided in 1..3) {
    throw GradleException("Provide all four SMARTTASK_RELEASE_* signing values, or none for an unsigned release.")
  }
  if (releaseRequested && provided == 0) logger.warn("Release signing credentials not configured: release output will be unsigned.")
  signingConfigs {
    if (provided == 4) {
      create("release") {
        storeFile = rootProject.file(releaseKeys[0]!!)
        storePassword = releaseKeys[1]
        keyAlias = releaseKeys[2]
        keyPassword = releaseKeys[3]
      }
    }
  }
  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      if (provided == 4) signingConfig = signingConfigs.getByName("release")
    }
    // Debug uses the Android Gradle Plugin's standard per-user debug keystore.
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }

  buildFeatures {
    viewBinding = true
    buildConfig = true
  }

  sourceSets {
    getByName("test").assets.srcDirs("$projectDir/schemas")
  }

  testOptions {
    unitTests {
      isIncludeAndroidResources = true
    }
  }

  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

dependencies {
  // UI & Material Design 3
  implementation(libs.androidx.appcompat)
  implementation(libs.google.material)
  implementation(libs.androidx.constraintlayout)
  implementation(libs.androidx.recyclerview)
  implementation(libs.androidx.coordinatorlayout)
  implementation(libs.androidx.core)
  implementation(libs.androidx.activity)
  implementation(libs.androidx.fragment)

  // Lifecycle & Navigation (Java)
  implementation(libs.androidx.lifecycle.viewmodel)
  implementation(libs.androidx.lifecycle.livedata)
  implementation(libs.androidx.lifecycle.runtime)
  implementation(libs.androidx.navigation.fragment)
  implementation(libs.androidx.navigation.ui)

  // Room Persistence (Java annotationProcessor)
  implementation(libs.androidx.room.runtime)
  annotationProcessor(libs.androidx.room.compiler)

  // Background Scheduling
  implementation(libs.androidx.work.runtime)

  // Local JVM & Robolectric Testing
  testImplementation(libs.junit)
  testImplementation(libs.androidx.test.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.androidx.arch.core.testing)
  testImplementation(libs.androidx.room.testing)
  testImplementation(libs.androidx.work.testing)
  testImplementation(libs.robolectric)

  // Android Instrumentation Testing (requires emulator/device)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.runner)
}
