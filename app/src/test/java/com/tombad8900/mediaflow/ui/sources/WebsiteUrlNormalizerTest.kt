package com.tombad8900.mediaflow.ui.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebsiteUrlNormalizerTest {
    @Test fun `adds https when scheme is missing`() {
        assertEquals("https://example.test/path", WebsiteUrlNormalizer.normalize(" example.test/path "))
    }

    @Test fun `accepts host and port without mistaking port for a scheme`() {
        assertEquals("https://example.com:8080", WebsiteUrlNormalizer.normalize("example.com:8080"))
        assertEquals("https://localhost:3000", WebsiteUrlNormalizer.normalize("localhost:3000"))
        assertEquals("https://example.com:8080/path", WebsiteUrlNormalizer.normalize("example.com:8080/path"))
    }

    @Test fun `preserves explicit http and https schemes`() {
        assertEquals("http://example.test", WebsiteUrlNormalizer.normalize("http://example.test"))
        assertEquals("https://example.test", WebsiteUrlNormalizer.normalize("https://example.test"))
    }

    @Test fun `rejects executable local and unsupported schemes`() {
        assertNull(WebsiteUrlNormalizer.normalize("javascript:alert(1)"))
        assertNull(WebsiteUrlNormalizer.normalize("javascript:123"))
        assertNull(WebsiteUrlNormalizer.normalize("file:///etc/passwd"))
        assertNull(WebsiteUrlNormalizer.normalize("intent://example.test"))
        assertNull(WebsiteUrlNormalizer.normalize("ftp://example.test"))
        assertNull(WebsiteUrlNormalizer.normalize("data:text/html,test"))
    }

    @Test fun `rejects malformed hosts`() {
        assertNull(WebsiteUrlNormalizer.normalize("https://"))
        assertNull(WebsiteUrlNormalizer.normalize(""))
        assertNull(WebsiteUrlNormalizer.normalize("example.com:"))
        assertNull(WebsiteUrlNormalizer.normalize("example.com:abc"))
    }

    @Test fun `rejects embedded user info`() {
        assertNull(WebsiteUrlNormalizer.normalize("https://user:password@example.test"))
    }
}
