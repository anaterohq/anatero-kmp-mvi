plugins {
    id("com.anatero.library")
    id("com.anatero.library-publish")
}

kotlin {
    // Kotlin/JS too, for the React web app's Kotlin/JS bridge. Set here rather than with anatero.js=true, which
    // would give it to mvi-states as well, whose Compose UI React never draws.
    js { browser() }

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
