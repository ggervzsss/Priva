import com.android.build.api.artifact.SingleArtifact

buildscript { dependencies { classpath(libs.kgp) } }

plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.compose)
}
android {
    namespace = "app.priva.vault"
    // Compose requires the 37.1 compilation stubs. Keep Android 16 runtime behavior.
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "app.priva.vault"
        minSdk = 33
        targetSdk = 36
        versionCode = 17
        versionName = "1.4.4"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        create("acceptance") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".acceptance"
            matchingFallbacks += "debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
    if (providers.gradleProperty("privaAcceptance").isPresent) {
        testBuildType = "acceptance"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    packaging.resources.excludes += setOf("META-INF/versions/*/module-info.class")
}

// Consume AGP's actual packaged artifacts. Keep the keyring and secrets out of Gradle.
androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    val sdk = androidComponents.sdkComponents.sdkDirectory
    val version = variant.outputs.single()
    val signer = rootProject.file("verification/stable/sign.py")
    val offline = gradle.startParameter.isOffline
    fun signingTask(name: String, type: String, artifact: Provider<out FileSystemLocation>) =
        tasks.register<Exec>(name) {
            dependsOn(artifact)
            executable = "/usr/bin/python3"
            doFirst {
                environment("ANDROID_SDK_ROOT", sdk.get().asFile.absolutePath)
                args(signer, type, artifact.get().asFile, version.versionCode.get(), version.versionName.get())
                if (offline) args("--offline")
            }
        }
    val apk = signingTask("signPrivaApk", "apk", variant.artifacts.get(SingleArtifact.APK))
    val bundle = signingTask("signPrivaBundle", "aab", variant.artifacts.get(SingleArtifact.BUNDLE))
    tasks.matching { it.name == "assembleRelease" }.configureEach { dependsOn(apk) }
    tasks.matching { it.name == "bundleRelease" }.configureEach { dependsOn(bundle) }
}

dependencies {
    implementation(platform(libs.bom))
    implementation(libs.material)
    implementation(libs.icons)
    implementation(libs.activity)
    implementation(libs.credentials)
    constraints {
        implementation("androidx.fragment:fragment") {
            version { require("1.5.4") }
            because("Match AppCompat’s runtime minimum on the compile classpath for Activity Result support")
        }
    }
    // Manifest merge rules reference these classes directly. Keep them visible to release lint.
    implementation(libs.startup)
    implementation(libs.profileinstaller)
    implementation(libs.navigation)
    implementation(libs.lifecycle)
    implementation(libs.viewmodel)
    implementation(libs.argon)
    implementation(libs.jackson)
    testImplementation(libs.junit)
    testImplementation(libs.bc)
    androidTestImplementation(platform(libs.bom))
    androidTestImplementation(libs.runner)
    androidTestImplementation(libs.androidjunit)
    androidTestImplementation(libs.uitest)
    androidTestImplementation(libs.espresso)
}
