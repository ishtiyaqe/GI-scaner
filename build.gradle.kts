buildscript {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    dependencies {
        id("com.android.application") version "8.3.0" apply false
        id("org.jetbrains.kotlin.android") version "1.9.22" apply false
        id("com.chaquo.python") version "17.0.0" apply false
        id("org.jetbrains.kotlin.plugin.compose") version "1.9.22" apply false
    }
}

allprojects {
    repositories {
        google()
        mavenCentral()
    }
}
