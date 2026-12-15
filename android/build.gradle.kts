plugins {
    id("com.android.application") version "9.5.3" apply false
    // Newer Kotlin than the one bundled with AGP; the on-device LLM runtime needs 2.4.
    id("org.jetbrains.kotlin.android") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
