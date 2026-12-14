package com.hushtone.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionComparatorTest {

    @Test
    fun normalizeTag_stripsLeadingVPrefixAndWhitespace() {
        assertEquals("1.0.1", ReleaseVersionComparator.normalizeTag("v1.0.1"))
        assertEquals("1.0.1", ReleaseVersionComparator.normalizeTag(" V1.0.1 "))
        assertEquals("1.0.0", ReleaseVersionComparator.normalizeTag("1.0.0"))
    }

    @Test
    fun isNewerVersion_detectsPatchMinorAndMajorUpdates() {
        assertTrue(ReleaseVersionComparator.isNewerVersion("v1.0.1", "1.0.0"))
        assertTrue(ReleaseVersionComparator.isNewerVersion("v1.0.2", "1.0.1"))
        assertTrue(ReleaseVersionComparator.isNewerVersion("v1.1.0", "1.0.9"))
        assertTrue(ReleaseVersionComparator.isNewerVersion("v2.0.0", "1.9.9"))
    }

    @Test
    fun isNewerVersion_returnsFalseForMatchingOrOlderVersions() {
        assertFalse(ReleaseVersionComparator.isNewerVersion("v1.0.1", "1.0.1"))
        assertFalse(ReleaseVersionComparator.isNewerVersion("1.0.1", "1.0.1"))
        assertFalse(ReleaseVersionComparator.isNewerVersion("v1.0.0", "1.0.1"))
        assertFalse(ReleaseVersionComparator.isNewerVersion("", "1.0.1"))
    }

    @Test
    fun isNewerVersion_handlesPrereleaseVsStableTag() {
        assertTrue(ReleaseVersionComparator.isNewerVersion("v1.0.1", "1.0.1-rc1"))
        assertFalse(ReleaseVersionComparator.isNewerVersion("v1.0.1-beta1", "1.0.1"))
    }
}
