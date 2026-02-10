package com.docnest.app.utils

import java.text.DecimalFormat

object FormatUtils {
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
            .coerceIn(0, units.lastIndex)
        val value = bytes / Math.pow(1024.0, digitGroups.toDouble())
        return "${DecimalFormat("#,##0.#").format(value)} ${units[digitGroups]}"
    }

    fun shortDate(iso: String?): String {
        if (iso.isNullOrBlank()) return "Just now"
        return iso.take(10)
    }
}
