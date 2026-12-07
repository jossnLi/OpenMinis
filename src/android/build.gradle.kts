plugins {
    id("com.android.application") version "8.7.3" apply false
    // [T-glass-selectbar] Kotlin 2.1.0 -> 2.2.21 to consume io.github.kyant0:backdrop.
    //
    // Backdrop's published AARs are compiled by Kotlin 2.2.21 or newer, and their
    // class metadata is tagged 2.2 / 2.3. A 2.1.0 consumer rejects it outright
    // ("compiled with a newer version of Kotlin"), so the dependency cannot be
    // added without moving the compiler. Kept on 2.2.21 — the exact version the
    // library itself was built with — rather than 2.3.x, because 2.3 is what
    // backdrop 2.0.x (compileSdk 37) needs and that is a different, larger change.
    // KSP moves in lockstep: its version string is the Kotlin version it targets.
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.21" apply false
    id("com.google.devtools.ksp") version "2.2.21-2.0.4" apply false
}

