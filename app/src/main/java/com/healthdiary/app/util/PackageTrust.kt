package com.healthdiary.app.util

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.healthdiary.app.BuildConfig
import java.security.MessageDigest

internal object SigningPolicy {
    fun expected(api: Int, legacy: String, release: String): String = if (api >= 28) release else legacy

    fun accepts(current: Set<String>, expected: String): Boolean =
        expected.matches(Regex("[0-9a-fA-F]{64}")) && current.size == 1 && current.single().equals(expected, ignoreCase = true)
}

/** Local tamper deterrent, not a substitute for server authorization or a secure execution environment. */
object PackageTrust {
    fun verify(context: Context): Boolean {
        if (!BuildConfig.PACKAGE_TRUST_REQUIRED) return true
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) return false
        return runCatching {
            val signatures = if (Build.VERSION.SDK_INT >= 28) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                    .signingInfo?.apkContentsSigners.orEmpty()
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures.orEmpty()
            }
            val current = signatures.map { signature ->
                MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) }
            }.toSet()
            SigningPolicy.accepts(current, SigningPolicy.expected(Build.VERSION.SDK_INT, BuildConfig.LEGACY_CERT_SHA256, BuildConfig.RELEASE_CERT_SHA256))
        }.getOrDefault(false)
    }
}
