plugins {
    // Pinned to what Android Studio 2024.2 (Ladybug) supports — that release
    // caps out at AGP 8.8.x. Bump these together if/when Studio is updated.
    id("com.android.application") version "8.8.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false
}
