package com.example

import com.example.seo.DeepLinkTarget
import com.example.seo.SeoSerpEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeoSerpEngineTest {

    @Test
    fun `parseDeepLinkTarget routes HTTPS App Links and custom scheme cleanly`() {
        assertEquals(DeepLinkTarget.SCRIPTS, SeoSerpEngine.parseDeepLinkTarget("https://blowupstudio.app/scripts"))
        assertEquals(DeepLinkTarget.GROWTH, SeoSerpEngine.parseDeepLinkTarget("https://www.blowupstudio.app/croissance"))
        assertEquals(DeepLinkTarget.COACH, SeoSerpEngine.parseDeepLinkTarget("blowupstudio://coach"))
        assertEquals(DeepLinkTarget.PROMPTER, SeoSerpEngine.parseDeepLinkTarget("https://blowupstudio.app/prompteur"))
        assertEquals(DeepLinkTarget.PUBLISH, SeoSerpEngine.parseDeepLinkTarget("https://blowupstudio.app/publier"))
        assertEquals(DeepLinkTarget.SEO_HUB, SeoSerpEngine.parseDeepLinkTarget("https://blowupstudio.app/seo"))
        assertNull(SeoSerpEngine.parseDeepLinkTarget("https://blowupstudio.app/"))
        assertNull(SeoSerpEngine.parseDeepLinkTarget(null))
    }

    @Test
    fun `normalizeDomain strips protocol and path`() {
        assertEquals("monstudio.fr", SeoSerpEngine.normalizeDomain("https://monstudio.fr/accueil"))
        assertEquals(SeoSerpEngine.DEFAULT_DOMAIN, SeoSerpEngine.normalizeDomain("   "))
    }

    @Test
    fun `buildSerpPreview respects Google SERP title and description limits`() {
        val longTitle = "A".repeat(90)
        val longDesc = "B".repeat(220)
        val preview = SeoSerpEngine.buildSerpPreview("https://blowupstudio.app", longTitle, longDesc)
        assertEquals(60, preview.title.length)
        assertEquals(160, preview.metaDescription.length)
        assertTrue(preview.breadcrumbUrl.startsWith("https://blowupstudio.app"))
    }

    @Test
    fun `evaluateAppSeoReadiness scores high and flags missing SHA256`() {
        val (scoreWithoutSha, checksWithoutSha) = SeoSerpEngine.evaluateAppSeoReadiness(
            domain = "blowupstudio.app",
            hasAppLinksManifest = true,
            hasJsonLdSchema = true,
            hasSitemapAndRobots = true,
            sha256Fingerprint = ""
        )
        assertEquals(95, scoreWithoutSha)
        assertFalse(checksWithoutSha.first { it.id == "assetlinks" }.passed)

        val (scoreWithSha, checksWithSha) = SeoSerpEngine.evaluateAppSeoReadiness(
            domain = "blowupstudio.app",
            hasAppLinksManifest = true,
            hasJsonLdSchema = true,
            hasSitemapAndRobots = true,
            sha256Fingerprint = "14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"
        )
        assertEquals(100, scoreWithSha)
        assertTrue(checksWithSha.all { it.passed })
    }

    @Test
    fun `generated web SEO files include canonical, JSON-LD, sitemap URLs, and Play-compliant ASO`() {
        val html = SeoSerpEngine.buildLandingHtml("blowupstudio.app")
        assertTrue(html.contains("<link rel=\"canonical\" href=\"https://blowupstudio.app/\" />"))
        assertTrue(html.contains("\"@type\": \"SoftwareApplication\""))
        assertTrue(html.contains("\"@type\": \"FAQPage\""))

        val sitemap = SeoSerpEngine.buildSitemapXml("blowupstudio.app")
        assertTrue(sitemap.contains("<loc>https://blowupstudio.app/scripts</loc>"))
        assertTrue(sitemap.contains("<loc>https://blowupstudio.app/croissance</loc>"))
        assertTrue(sitemap.contains("<loc>https://blowupstudio.app/growth</loc>"))
        assertTrue(sitemap.contains("<loc>https://blowupstudio.app/seo</loc>"))

        val robots = SeoSerpEngine.buildRobotsTxt("blowupstudio.app")
        assertTrue(robots.contains("Sitemap: https://blowupstudio.app/sitemap.xml"))

        val aso = SeoSerpEngine.buildPlayStoreAsoPack()
        assertTrue(aso.titleLengthOk)
        assertTrue(aso.appTitle.length <= 30)
    }

    @Test
    fun `slugify generates clean lowercase URL slugs`() {
        assertEquals("exploser-sur-tiktok-en-2026", SeoSerpEngine.slugify("Exploser sur TikTok en 2026 !"))
    }
}
