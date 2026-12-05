package com.tombad8900.mediaflow.ui.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebsiteUrlNormalizerTest {
    @Test fun `adds https when scheme is missing`() {
        assertEquals("https://example.test/path", WebsiteUrlNormalizer.normalize(" example.test/path "))
    }

    @Test fun `preserves explicit http and https schemes`() {
        assertEquals("http://example.test", WebsiteUrlNormalizer.normalize("http://example.test"))
        assertEquals("https://example.test", WebsiteUrlNormalizer.normalize("https://example.test"))
    }

    @Test fun `rejects unsupported schemes and malformed hosts`() {
        assertNull(WebsiteUrlNormalizer.normalize("ftp://example.test"))
        assertNull(WebsiteUrlNormalizer.normalize("https://"))
        assertNull(WebsiteUrlNormalizer.normalize(""))
    }

    @Test fun `rejects embedded user info`() {
        assertNull(WebsiteUrlNormalizer.normalize("https://user:password@example.test"))
    }
}
