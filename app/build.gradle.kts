plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.services)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.navigation.safeargs)
    alias(libs.plugins.secrets)
}

android {
    namespace = "com.example.booking_app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.booking_app"
        // Enable once the target project has V1–V12 and legacy venues have been backfilled.
        buildConfigField("boolean", "SEARCH_INDEXED", (providers.gradleProperty("searchIndexed").orNull == "true").toString())
        // Only after all venue writers and existing truncated arrays use the overflow marker.
        buildConfigField("boolean", "SEARCH_KEYWORD_OVERFLOW", (providers.gradleProperty("searchKeywordOverflow").orNull == "true").toString())
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = providers.gradleProperty("adminTestRunner")
            .orElse("androidx.test.runner.AndroidJUnitRunner").get()
        if (providers.gradleProperty("assistantStorageDeviceTest").orNull == "true") {
            testApplicationId = "com.example.booking_app.assistantstorage.test"
        }
    }

    buildTypes {
        debug {
            if (providers.gradleProperty("adminLocalAppId").orNull == "true") {
                applicationIdSuffix = ".adminlocal"
            }
        }
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    if (providers.gradleProperty("assistantStorageDeviceTest").orNull == "true") {
        sourceSets.getByName("debug").res.srcDir("src/assistantStorageDeviceTest/res")
        sourceSets.getByName("debug").manifest.srcFile("src/assistantStorageDeviceTest/AndroidManifest.xml")
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    // Spec 050: bảng ca test tiền payment-calc-cases.json dùng chung với Edge Function (deno test).
    // Đọc thẳng từ thư mục contracts để chỉ có một bản, không chép vào src/test/resources.
    sourceSets.getByName("test").resources.srcDir("../specs/050-payment-voucher/contracts")
    if (providers.gradleProperty("adminLocalAppId").orNull == "true" &&
        providers.gradleProperty("assistantStorageDeviceTest").orNull != "true") {
        if (providers.gradleProperty("adminFeature120Only").orNull == "true") {
            val stagedSources = layout.buildDirectory.dir("generated/feature120DeviceTests").get().asFile
            val feature120Sources = tasks.register<Sync>("prepareFeature120DeviceTests") {
                from("src/adminLocalAndroidTest/java") { include("**/AdminLocal*.kt") }
                into(stagedSources)
            }
            sourceSets.getByName("androidTest").kotlin.srcDir(stagedSources)
            tasks.configureEach {
                // Lint also reads the staged Android test sources, even without compiling them.
                when (name) {
                    "compileDebugAndroidTestKotlin", "kspDebugAndroidTestKotlin",
                    "generateDebugAndroidTestLintModel", "lintAnalyzeDebugAndroidTest" ->
                        dependsOn(feature120Sources)
                }
            }
        } else {
            sourceSets.getByName("androidTest").kotlin.srcDir("src/adminLocalAndroidTest/java")
        }
    }
}

// Local instrumentation supplies a named demo Firebase app through test DI.
// The isolated package intentionally has no hosted google-services client registration.
if (providers.gradleProperty("adminLocalAppId").orNull == "true") {
    afterEvaluate {
        tasks.named<com.google.gms.googleservices.GoogleServicesTask>("processDebugGoogleServices") {
            googleServicesJsonFiles.set(listOf(rootProject.file("scripts/admin/google-services.admin-local.json")))
        }
    }
}

// Khóa phía app đọc từ local.properties (không commit); máy chưa có khóa dùng giá trị giả
// trong local.defaults.properties. Mọi giá trị sinh ra trong BuildConfig đều là String.
secrets {
    propertiesFileName = "local.properties"
    defaultPropertiesFileName = "local.defaults.properties"
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.material)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.appcheck.playintegrity)
    debugImplementation(libs.firebase.appcheck.debug)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.functions)
    implementation(libs.supabase.storage)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.android.image.cropper)
    implementation(libs.coil)
    implementation(libs.coil.network.okhttp)
    implementation(libs.osmdroid.android)
    implementation(libs.androidx.viewpager2)
    implementation(libs.play.services.code.scanner)
    implementation(libs.zxing.android.embedded)
    implementation("com.google.zxing:core:3.5.3")
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.espresso.intents)
    androidTestImplementation(libs.androidx.junit)
    // Admin interaction tests replace backend DI with Emulator/local clients.
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)
}
