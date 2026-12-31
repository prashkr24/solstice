import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")

            extensions.configure<LibraryExtension> {
                compileSdk {
                    version = release(versionInt("compileSdk")) {
                        minorApiLevel = versionInt("compileSdkMinor")
                    }
                }
                buildToolsVersion = versionString("buildTools")

                defaultConfig {
                    minSdk = versionInt("minSdk")
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                    consumerProguardFiles("consumer-rules.pro")
                }

                compileOptions {
                    sourceCompatibility = SOLSTICE_JAVA_VERSION
                    targetCompatibility = SOLSTICE_JAVA_VERSION
                    isCoreLibraryDesugaringEnabled = true
                }

                testOptions {
                    targetSdk = versionInt("targetSdk")
                    unitTests {
                        isIncludeAndroidResources = true
                    }
                }

                lint {
                    targetSdk = versionInt("targetSdk")
                }
            }

            configureKotlinCompilerOptions()
            configureCoreDesugaring()
        }
    }
}
