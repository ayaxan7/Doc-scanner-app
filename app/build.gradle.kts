import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.google.gms.google.services)
}

// Credentials live in local.properties (gitignored). Never commit them.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use(::load)
}

fun propertyOf(name: String): String =
    (localProperties.getProperty(name) ?: "").replace("\\", "\\\\").replace("\"", "\\\"")

val authBaseUrl = (localProperties.getProperty("AUTH_BASE_URL") ?: "http://10.0.2.2:3000/")
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
val logAuthResponses = localProperties.getProperty("LOG_AUTH_RESPONSES")?.toBoolean() ?: false
val razorpayKeyId = propertyOf("RAZORPAY_KEY_ID")

android {
    namespace = "com.kagzio.doc"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.kagzio.doc"
        minSdk = 26
        targetSdk = 37
        versionCode = 14
        versionName = "1.2.2"

        manifestPlaceholders["razorpayApiKey"] = razorpayKeyId

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Azure OpenAI, read from local.properties at build time.
        buildConfigField(
            "String",
            "AZURE_OPENAI_API_KEY",
            "\"${propertyOf("AZURE_OPENAI_API_KEY")}\""
        )

        buildConfigField(
            "String",
            "AZURE_OPENAI_ENDPOINT",
            "\"${propertyOf("AZURE_OPENAI_ENDPOINT")}\""
        )

        buildConfigField(
            "String",
            "AZURE_OPENAI_DEPLOYMENT",
            "\"${propertyOf("AZURE_OPENAI_DEPLOYMENT")}\""
        )

        buildConfigField(
            "String",
            "AUTH_BASE_URL",
            "\"$authBaseUrl\""
        )

        buildConfigField(
            "boolean",
            "LOG_AUTH_RESPONSES",
            logAuthResponses.toString()
        )

        buildConfigField(
            "String",
            "RAZORPAY_KEY_ID",
            "\"$razorpayKeyId\""
        )
    }
    
    signingConfigs {
        create("release") {

            val storeFilePath =
                localProperties.getProperty("RELEASE_STORE_FILE")

            if (!storeFilePath.isNullOrBlank()) {
                storeFile = rootProject.file(storeFilePath)
            }

            storePassword =
                localProperties.getProperty("RELEASE_STORE_PASSWORD")

            keyAlias =
                localProperties.getProperty("RELEASE_KEY_ALIAS")

            keyPassword =
                localProperties.getProperty("RELEASE_KEY_PASSWORD")
        }
    }

    buildTypes {

        debug {
            buildConfigField(
                "String",
                "AUTH_BASE_URL",
                "\"https://api.kagzio.in/\""
            )
            buildConfigField("String", "RAZORPAY_KEY_ID", "\"${propertyOf("RAZORPAY_KEY_ID")}\"")
            buildConfigField("boolean", "LOG_AUTH_RESPONSES", logAuthResponses.toString())
            buildConfigField("String", "AZURE_OPENAI_API_KEY", "\"${propertyOf("AZURE_OPENAI_API_KEY")}\"")
            buildConfigField("String", "AZURE_OPENAI_ENDPOINT", "\"${propertyOf("AZURE_OPENAI_ENDPOINT")}\"")
            buildConfigField("String", "AZURE_OPENAI_DEPLOYMENT", "\"${propertyOf("AZURE_OPENAI_DEPLOYMENT")}\"")
        }

        release {
            // Sign release APK/AAB using the JKS configured above
            signingConfig = signingConfigs.getByName("release")

            isDebuggable = false

            buildConfigField(
                "String",
                "AUTH_BASE_URL",
                "\"https://api.kagzio.in/\""
            )

            buildConfigField(
                "boolean",
                "LOG_AUTH_RESPONSES",
                "false"
            )

            // Keep release shrinking enabled. Apache POI reflection rules are
            // supplied in app/src/main/keepRules/kagzio.keep.
            optimization {
                enable = true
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
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }
}

configurations.all {
    resolutionStrategy {
        force("org.jetbrains.kotlin:kotlin-stdlib:${libs.versions.kotlin.get()}")
    }
}

tasks.withType<Test>().configureEach {
    // Robolectric reflects into jdk.internal.* which newer JDKs keep sealed.
    jvmArgs(
        "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
        "--add-opens=java.base/java.io=ALL-UNNAMED",
        "--add-opens=java.base/java.lang=ALL-UNNAMED",
        "--add-opens=java.base/java.util=ALL-UNNAMED",
    )
}

dependencies {

    implementation("com.google.android.play:review:2.0.2")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.material3)
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.play.app.update.ktx) {
        exclude("org.jetbrains.compose", "foundation")
        exclude("org.jetbrains.compose", "foundation-android")
        exclude("org.jetbrains.compose", "runtime")
    }
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.security.crypto)
    implementation(libs.play.services.auth)
    implementation(libs.play.services.auth.api.phone)
    implementation(libs.razorpay.checkout)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.okhttp.mockwebserver)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.okhttp)
    implementation(libs.androidx.exifinterface)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.vision.common)
    implementation(libs.play.services.mlkit.text.recognition.common)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.dagger.hilt.android)
    ksp(libs.dagger.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.okhttp.mockwebserver)
    // Compose's ui-test pulls Espresso 3.5.0, which crashes under Robolectric on
    // API 37 (InputManager.getInstance()); 3.7.0 is the fixed release.
    testImplementation(libs.androidx.espresso.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    // Real org.json for the AI response parser; android.jar only stubs it.
    testImplementation("org.json:json:20240303")
    // Apache POI for DOCX/DOC text extraction and rendering fidelity.
    implementation(libs.poi.ooxml)
    implementation(libs.poi.scratchpad)
}
