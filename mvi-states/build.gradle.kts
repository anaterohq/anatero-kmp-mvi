plugins {
    id("com.anatero.compose")
    id("com.anatero.library-publish")
}

// Compose, so the cmp group: the artifact stays com.anatero.cmp:mvi-states, in the package com.anatero.cmp.mvi.
group = "com.anatero.cmp"

kotlin {
    wasmJs { binaries.executable() }

    sourceSets {
        commonMain.dependencies {
            api(project(":mvi"))
            api(anatero.compose.runtime)
            api(anatero.compose.ui)
            api(anatero.compose.material3)
            implementation(anatero.compose.components.resources)
            // Every state names its parts, so tests and probe find Retry and Go back (automation ids).
            api("com.anatero.cmp:automation-context:1.0.0")
        }
        jvmTest.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(anatero.compose.ui.test)
        }
    }
}

compose.resources {
    publicResClass = false
}
