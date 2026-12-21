plugins {
    id("com.anatero.library")
    id("com.anatero.library-publish")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(anatero.androidx.lifecycle.viewmodel)
            api(anatero.kotlinx.coroutines.core)
            api("com.anatero.kmp:connectivity:1.0.0")
        }
        commonTest.dependencies {
            implementation(anatero.kotlinx.coroutines.test)
        }
    }
}
