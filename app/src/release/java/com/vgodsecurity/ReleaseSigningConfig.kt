package com.vgodsecurity

import android.app.Application

object ReleaseSigningConfig {
    val keystorePath: String
        get() = System.getenv("KEYSTORE_PATH") ?: ""

    val keystorePassword: String
        get() = System.getenv("KEYSTORE_PASSWORD") ?: ""

    val keyAlias: String
        get() = System.getenv("KEY_ALIAS") ?: ""

    val keyPassword: String
        get() = System.getenv("KEY_PASSWORD") ?: ""

    fun isConfigured(): Boolean =
        keystorePath.isNotEmpty() && keystorePassword.isNotEmpty()
            && keyAlias.isNotEmpty() && keyPassword.isNotEmpty()
}
