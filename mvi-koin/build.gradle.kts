plugins {
    id("com.anatero.compose")
    id("com.anatero.library-publish")
}

kotlin {
    js {
        browser()
        binaries.executable()
    }
    wasmJs { binaries.executable() }

    sourceSets {
        commonMain.dependencies {
            api(project(":mvi"))
            api(anatero.koin.compose.viewmodel)
        }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(anatero.compose.ui.test)
        }
    }
}
