plugins { id("com.android.application") version "9.2.1" }
val releaseCode=providers.gradleProperty("budsVersionCode").orElse("1").get().toInt()
require(releaseCode in 1..2_000_000_000)
android {
    namespace = "io.github.tbols2721.budslocal"
    compileSdk = 37
    defaultConfig {
        applicationId = "io.github.tbols2721.budslocal"
        minSdk = 33
        targetSdk = 37
        versionCode = releaseCode
        versionName = "1.0.$releaseCode"
    }
    buildTypes { release { isMinifyEnabled=false; isShrinkResources=false } }
    compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
}
