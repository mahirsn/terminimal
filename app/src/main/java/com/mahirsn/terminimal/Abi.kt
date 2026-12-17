package com.mahirsn.terminimal

import android.os.Build
import android.os.Process

internal object Abi {
    val current: String =
        (if (Process.is64Bit()) Build.SUPPORTED_64_BIT_ABIS else Build.SUPPORTED_32_BIT_ABIS).firstOrNull()
            ?: Build.SUPPORTED_ABIS.first()

    val linker get() = if (Process.is64Bit()) "/system/bin/linker64" else "/system/bin/linker"

    fun oci(abi: String = current): Pair<String, String?> = when (abi) {
        "x86_64" -> "amd64" to null
        "x86" -> "386" to null
        "armeabi-v7a" -> "arm" to "v7"
        else -> "arm64" to null
    }
}
