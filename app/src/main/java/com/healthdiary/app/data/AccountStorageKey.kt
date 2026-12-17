package com.healthdiary.app.data

import java.security.MessageDigest
import java.util.Locale

internal fun accountStorageKey(email: String): String =
    MessageDigest.getInstance("SHA-256").digest(email.trim().lowercase(Locale.ROOT).toByteArray())
        .joinToString("") { "%02x".format(it) }
