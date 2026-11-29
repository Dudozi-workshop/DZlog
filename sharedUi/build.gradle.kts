import com.android.build.gradle.LibraryExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.targets.native.tasks.KotlinNativeSimulatorTest

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.android.library") apply false
}

val nativeOnly = providers.gradleProperty("dzlogSharedOnly").map(String::toBoolean).getOrElse(false)
val renderParity = providers.gradleProperty("dzlogRenderParity").map(String::toBoolean).getOrElse(false)
if (!nativeOnly) pluginManager.apply("com.android.library")

kotlin {
    if (!nativeOnly) {
        androidTarget { compilerOptions.jvmTarget.set(JvmTarget.JVM_17) }
    }
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "DZlogUi"
            isStatic = false
            binaryOption("bundleId", "com.dudoziworkshop.dzlog.poc.ui")
        }
    }
    jvmToolchain(21)
    sourceSets {
        commonMain.dependencies {
            api(project(":shared"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(libs.reorderable)
        }
        if (!nativeOnly) androidMain.dependencies { implementation(libs.androidx.activity.compose) }
        iosMain.dependencies {
            // 1.7.1 fixes CMP-6938: dialog semantics can remain an empty root in 1.7.0.
            // Keep the plugin/common declarations and Android dependency baseline unchanged.
            implementation("org.jetbrains.compose.ui:ui:1.7.1")
        }
        if (renderParity) iosTest {
            kotlin.srcDir(rootProject.file("qa/render-parity/fixture"))
            kotlin.srcDir(rootProject.file("qa/render-parity/ios"))
            dependencies { implementation(kotlin("test")) }
        }
    }
}

if (renderParity) tasks.withType<KotlinNativeSimulatorTest>().configureEach {
    testLogging.showStandardStreams = true
}

if (!nativeOnly) extensions.configure<LibraryExtension> {
    namespace = "com.dudoziworkshop.dzlog.sharedui"
    compileSdk = 36
    defaultConfig { minSdk = 24 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
