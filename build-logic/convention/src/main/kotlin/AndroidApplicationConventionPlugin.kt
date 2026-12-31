import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.application")

            extensions.configure<ApplicationExtension> {
                compileSdk {
                    version = release(versionInt("compileSdk")) {
                        minorApiLevel = versionInt("compileSdkMinor")
                    }
                }
                buildToolsVersion = versionString("buildTools")

                defaultConfig {
                    minSdk = versionInt("minSdk")
                    targetSdk = versionInt("targetSdk")
                    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                }

                compileOptions {
                    sourceCompatibility = SOLSTICE_JAVA_VERSION
                    targetCompatibility = SOLSTICE_JAVA_VERSION
                    isCoreLibraryDesugaringEnabled = true
                }

                testOptions {
                    unitTests {
                        isIncludeAndroidResources = true
                    }
                }
            }

            configureKotlinCompilerOptions()
            configureCoreDesugaring()
        }
    }
}
