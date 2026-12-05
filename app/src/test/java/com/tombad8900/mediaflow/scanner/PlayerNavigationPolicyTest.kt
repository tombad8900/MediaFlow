package com.tombad8900.mediaflow.scanner

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerNavigationPolicyTest {
    @Test fun `observed external player page is allowed`() {
        val url = "https://embed-provider.test/player/42"
        assertTrue(PlayerNavigationPolicy.isAllowedHop(url, setOf("https://site.test"), 0, 3))
        assertTrue(PlayerNavigationPolicy.isAllowedMainFrameNavigation(url, "site.test", setOf(url)))
    }

    @Test fun `unobserved external navigation is blocked`() {
        assertFalse(PlayerNavigationPolicy.isAllowedMainFrameNavigation(
            "https://unrelated.test/redirect", "site.test", emptySet()
        ))
    }

    @Test fun `blocked navigation diagnostics retain host and reason but strip path and query`() {
        val label = PlayerNavigationPolicy.describeBlockedNavigation(
            "https://embed.example.test/redirect?token=secret-value&session=private#fragment",
            "unobserved_external_main_frame"
        )
        assertTrue(label.contains("host=embed.example.test"))
        assertTrue(label.contains("reason=unobserved_external_main_frame"))
        assertFalse(label.contains("redirect"))
        assertFalse(label.contains("secret-value"))
        assertFalse(label.contains("private"))
        assertFalse(label.contains("?"))
    }

    @Test fun `blocked non http navigation diagnostics retain scheme only`() {
        val label = PlayerNavigationPolicy.describeBlockedNavigation(
            "intent://open#Intent;S.browser_fallback_url=https%3A%2F%2Fsecret.test;end",
            "unsupported_scheme"
        )
        assertTrue(label.contains("scheme=intent"))
        assertTrue(label.contains("reason=unsupported_scheme"))
        assertFalse(label.contains("secret.test"))
    }

    @Test fun `same site and its subdomains remain allowed`() {
        assertTrue(PlayerNavigationPolicy.isAllowedMainFrameNavigation(
            "https://www.site.test/watch", "site.test", emptySet()
        ))
        assertTrue(PlayerNavigationPolicy.isAllowedMainFrameNavigation(
            "https://cdn.site.test/player", "site.test", emptySet()
        ))
        assertTrue(PlayerNavigationPolicy.isAllowedMainFrameNavigation(
            "https://site.test/watch", "www.site.test", emptySet()
        ))
    }

    @Test fun `host suffix lookalike is not treated as same site`() {
        assertFalse(PlayerNavigationPolicy.isAllowedMainFrameNavigation(
            "https://site.test.attacker.test/player", "site.test", emptySet()
        ))
    }

    @Test fun `only http and https player hops are eligible`() {
        assertFalse(PlayerNavigationPolicy.isAllowedHop("javascript:alert(1)", emptySet(), 0, 3))
        assertFalse(PlayerNavigationPolicy.isAllowedHop("file:///sdcard/player.html", emptySet(), 0, 3))
    }

    @Test fun `visited player pages are not revisited`() {
        val url = "https://embed.test/player"
        assertFalse(PlayerNavigationPolicy.isAllowedHop(url, setOf(url), 0, 3))
    }

    @Test fun `hop limit is enforced`() {
        assertFalse(PlayerNavigationPolicy.isAllowedHop("https://embed.test/player", emptySet(), 3, 3))
    }

    @Test fun `known advertising hosts are blocked without blocking lookalikes`() {
        assertFalse(PlayerNavigationPolicy.isAllowedHop("https://sub.doubleclick.net/player", emptySet(), 0, 3))
        assertTrue(PlayerNavigationPolicy.isAllowedHop("https://notdoubleclick.net/player", emptySet(), 0, 3))
    }
    @Test fun `activation script targets visible non-ad play controls only`() {
        val script = HiddenWebViewExtractor.ACTIVATE_PLAY_SCRIPT
        assertTrue(script.contains("document.querySelectorAll"))
        assertTrue(script.contains("el.getBoundingClientRect()"))
        assertTrue(script.contains("rect.width < 24 || rect.height < 24"))
        assertTrue(script.contains("ad-container|advert"))
        assertTrue(script.contains("el.tagName.toLowerCase() === 'video'"))
        assertTrue(script.contains("el.click()"))
    }

}
