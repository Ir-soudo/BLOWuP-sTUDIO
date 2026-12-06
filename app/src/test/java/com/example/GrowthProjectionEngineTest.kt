package com.example

import com.example.data.growth.GrowthProjectionEngine
import com.example.data.model.GrowthScenario
import com.example.data.model.MetricSource
import com.example.data.model.SocialPlatform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GrowthProjectionEngineTest {

    @Test
    fun parseSocialAccountInput_detectsUrlsAndHandlesAcrossAllPlatforms() {
        val tiktok = GrowthProjectionEngine.parseSocialAccountInput(
            "https://www.tiktok.com/@studio.creator?lang=fr",
            SocialPlatform.YOUTUBE
        )
        assertEquals(SocialPlatform.TIKTOK, tiktok.platform)
        assertEquals("@studio.creator", tiktok.handle)
        assertEquals(MetricSource.URL_PARSED, tiktok.handleSource)
        assertTrue(tiktok.platformAutoDetected)

        val youtube = GrowthProjectionEngine.parseSocialAccountInput(
            "https://youtube.com/@TechFrance",
            SocialPlatform.TIKTOK
        )
        assertEquals(SocialPlatform.YOUTUBE, youtube.platform)
        assertEquals("@TechFrance", youtube.handle)

        val instagram = GrowthProjectionEngine.parseSocialAccountInput(
            "https://instagram.com/maya.fit/",
            SocialPlatform.TIKTOK
        )
        assertEquals(SocialPlatform.INSTAGRAM, instagram.platform)
        assertEquals("@maya.fit", instagram.handle)

        val facebook = GrowthProjectionEngine.parseSocialAccountInput(
            "https://www.facebook.com/atelier.deco",
            SocialPlatform.TIKTOK
        )
        assertEquals(SocialPlatform.FACEBOOK, facebook.platform)
        assertEquals("@atelier.deco", facebook.handle)

        val manual = GrowthProjectionEngine.parseSocialAccountInput(
            "monpseudo",
            SocialPlatform.INSTAGRAM
        )
        assertEquals(SocialPlatform.INSTAGRAM, manual.platform)
        assertEquals("@monpseudo", manual.handle)
        assertEquals(MetricSource.USER_MEASURED, manual.handleSource)
    }

    @Test
    fun calculateProjection_ordersScenariosAndHorizonsProperly() {
        val summary = GrowthProjectionEngine.calculateProjection(
            platform = SocialPlatform.TIKTOK,
            startingFollowers = 2_000L,
            startingAvgViews = 1_500L,
            postsPerWeek = 5,
            executionQualityPercent = 80,
            engagementRatePercent = 4.0
        )

        val conservative = summary.scenarios.first { it.scenario == GrowthScenario.CONSERVATIVE }
        val realistic = summary.scenarios.first { it.scenario == GrowthScenario.REALISTIC }
        val dynamic = summary.scenarios.first { it.scenario == GrowthScenario.DYNAMIC }

        assertTrue(conservative.followersAt7d in 2_000L..conservative.followersAt30d)
        assertTrue(conservative.followersAt30d <= conservative.followersAt90d)
        assertTrue(realistic.followersAt90d >= conservative.followersAt90d)
        assertTrue(dynamic.followersAt90d >= realistic.followersAt90d)
        assertTrue(dynamic.cumulativeViewsAt90d > realistic.cumulativeViewsAt90d)
        assertTrue(realistic.weeklyFollowerGain > 0L)
        assertTrue(realistic.weeklyViewsGain > 0L)
    }

    @Test
    fun calculateProjection_respondsToCadenceAndExecutionQuality() {
        val lowInput = GrowthProjectionEngine.calculateProjection(
            platform = SocialPlatform.YOUTUBE,
            startingFollowers = 5_000L,
            startingAvgViews = 2_000L,
            postsPerWeek = 2,
            executionQualityPercent = 50
        )
        val highInput = GrowthProjectionEngine.calculateProjection(
            platform = SocialPlatform.YOUTUBE,
            startingFollowers = 5_000L,
            startingAvgViews = 2_000L,
            postsPerWeek = 7,
            executionQualityPercent = 95
        )

        val lowRealistic = lowInput.scenarios.first { it.scenario == GrowthScenario.REALISTIC }
        val highRealistic = highInput.scenarios.first { it.scenario == GrowthScenario.REALISTIC }

        assertTrue(highRealistic.weeklyFollowerGain > lowRealistic.weeklyFollowerGain)
        assertTrue(highRealistic.weeklyViewsGain > lowRealistic.weeklyViewsGain)
        assertTrue(highRealistic.followersAt90d > lowRealistic.followersAt90d)
    }

    @Test
    fun buildDemoAccountAudit_coversAllFourPlatforms() {
        SocialPlatform.entries.forEach { platform ->
            val demo = GrowthProjectionEngine.buildDemoAccountAudit(platform)
            assertTrue(demo.isDemoExample)
            assertTrue(demo.strengths.isNotEmpty())
            assertTrue(demo.growthBlockers.isNotEmpty())
            assertTrue(demo.platformOpportunities.isNotEmpty())
            assertTrue(demo.projectedPostAuditScore > demo.overallScore)
        }
    }
}
