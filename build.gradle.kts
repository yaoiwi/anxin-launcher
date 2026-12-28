// 根构建文件：只声明插件版本，具体配置在 app 模块
buildscript {
    repositories { google() }
    dependencies {
        // Kotlin 2.4.20 的 metadata 需要较新的 R8 解析，避免 Release 混淆时告警
        classpath("com.android.tools:r8:9.6.3")
    }
}

plugins {
    // 与 Miuix 0.9.4 对齐：它用 Kotlin 2.4.x 编译，低版本编译器读不了它的 metadata
    id("com.android.application") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
}
