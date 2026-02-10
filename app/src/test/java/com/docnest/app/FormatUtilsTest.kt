package com.docnest.app

import com.docnest.app.utils.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUtilsTest {
    @Test
    fun formatBytes_handlesZeroAndKilobytes() {
        assertEquals("0 B", FormatUtils.formatBytes(0))
        assertEquals("1 KB", FormatUtils.formatBytes(1024))
        assertEquals("1.5 MB", FormatUtils.formatBytes(1572864))
    }

    @Test
    fun shortDate_extractsIsoDatePrefix() {
        assertEquals("Just now", FormatUtils.shortDate(null))
        assertEquals("2026-12-10", FormatUtils.shortDate("2026-12-10T17:30:00Z"))
    }
}
