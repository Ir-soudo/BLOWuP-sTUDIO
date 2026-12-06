package com.example.data.growth

import com.example.data.model.AccountAuditResult
import com.example.data.model.GrowthHorizonPoint
import com.example.data.model.GrowthProjectionSummary
import com.example.data.model.GrowthScenario
import com.example.data.model.MetricSource
import com.example.data.model.ParsedAccountIdentity
import com.example.data.model.ScenarioProjection
import com.example.data.model.SocialPlatform
import com.example.data.model.VelocityLever
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToLong

object GrowthProjectionEngine {

    private data class PlatformDynamics(
        val discoveryMultiplier: Double,
        val followerConversionRate: Double,
        val optimalPostsPerWeek: Int,
        val compoundingFactor: Double
    )

    private fun dynamicsFor(platform: SocialPlatform): PlatformDynamics = when (platform) {
        SocialPlatform.TIKTOK -> PlatformDynamics(
            discoveryMultiplier = 1.24,
            followerConversionRate = 0.0115,
            optimalPostsPerWeek = 7,
            compoundingFactor = 1.18
        )
        SocialPlatform.YOUTUBE -> PlatformDynamics(
            discoveryMultiplier = 1.14,
            followerConversionRate = 0.0145,
            optimalPostsPerWeek = 4,
            compoundingFactor = 1.26
        )
        SocialPlatform.INSTAGRAM -> PlatformDynamics(
            discoveryMultiplier = 1.16,
            followerConversionRate = 0.0135,
            optimalPostsPerWeek = 5,
            compoundingFactor = 1.16
        )
        SocialPlatform.FACEBOOK -> PlatformDynamics(
            discoveryMultiplier = 1.10,
            followerConversionRate = 0.0105,
            optimalPostsPerWeek = 5,
            compoundingFactor = 1.14
        )
    }

    fun availableFormatsFor(platform: SocialPlatform): List<String> = when (platform) {
        SocialPlatform.TIKTOK -> listOf("Face cam 30-60s", "Storytelling", "Tuto rapide", "Réaction / Duo", "Format long 2-10 min")
        SocialPlatform.YOUTUBE -> listOf("YouTube Shorts", "Vidéo longue 5-10 min", "Tuto pas à pas", "Décryptage / Analyse", "Vlog")
        SocialPlatform.INSTAGRAM -> listOf("Reels dynamiques", "Carrousel éducatif", "Storytelling", "Coulisses / POV", "Live / FAQ")
        SocialPlatform.FACEBOOK -> listOf("Vidéo native 1-5 min", "Facebook Reels", "Débat / Communauté", "Tuto pratique", "Carrousel / Photo")
    }

    fun parseSocialAccountInput(
        rawInput: String,
        fallbackPlatform: SocialPlatform
    ): ParsedAccountIdentity {
        val cleaned = rawInput.trim()
        if (cleaned.isBlank()) {
            return ParsedAccountIdentity(
                platform = fallbackPlatform,
                handle = "@createur",
                canonicalUrl = null,
                platformAutoDetected = false,
                handleSource = MetricSource.AI_ESTIMATED
            )
        }

        val lower = cleaned.lowercase()
        val detectedPlatform = when {
            "tiktok.com" in lower -> SocialPlatform.TIKTOK
            "youtube.com" in lower || "youtu.be" in lower -> SocialPlatform.YOUTUBE
            "instagram.com" in lower || "instagr.am" in lower -> SocialPlatform.INSTAGRAM
            "facebook.com" in lower || "fb.watch" in lower || "fb.com" in lower -> SocialPlatform.FACEBOOK
            else -> fallbackPlatform
        }
        val autoDetected = detectedPlatform != fallbackPlatform ||
            listOf("tiktok.com", "youtube.com", "youtu.be", "instagram.com", "facebook.com", "fb.com")
                .any { it in lower }

        val isUrl = lower.startsWith("http://") || lower.startsWith("https://") || "." in lower && "/" in lower
        val extractedSlug = if (isUrl) {
            val withoutQuery = cleaned.substringBefore("?").substringBefore("#").trimEnd('/')
            val segments = withoutQuery.split('/').filter { it.isNotBlank() }
            val candidate = segments.lastOrNull { seg ->
                seg.lowercase() !in setOf("www.tiktok.com", "tiktok.com", "youtube.com", "www.youtube.com", "instagram.com", "www.instagram.com", "facebook.com", "www.facebook.com", "reels", "videos", "shorts", "c", "user", "channel")
            } ?: segments.lastOrNull().orEmpty()
            candidate.ifBlank { "createur" }
        } else {
            cleaned
        }

        val normalizedHandle = if (extractedSlug.startsWith("@")) {
            extractedSlug.replace(" ", "")
        } else {
            "@${extractedSlug.replace(" ", "")}"
        }

        val canonicalUrl = if (isUrl) {
            if (lower.startsWith("http")) cleaned else "https://$cleaned"
        } else {
            val slug = normalizedHandle.removePrefix("@")
            when (detectedPlatform) {
                SocialPlatform.TIKTOK -> "https://www.tiktok.com/@$slug"
                SocialPlatform.YOUTUBE -> "https://www.youtube.com/@$slug"
                SocialPlatform.INSTAGRAM -> "https://www.instagram.com/$slug/"
                SocialPlatform.FACEBOOK -> "https://www.facebook.com/$slug"
            }
        }

        return ParsedAccountIdentity(
            platform = detectedPlatform,
            handle = normalizedHandle,
            canonicalUrl = canonicalUrl,
            platformAutoDetected = autoDetected,
            handleSource = if (isUrl) MetricSource.URL_PARSED else MetricSource.USER_MEASURED
        )
    }

    fun calculateProjection(
        platform: SocialPlatform,
        startingFollowers: Long,
        startingAvgViews: Long,
        postsPerWeek: Int,
        executionQualityPercent: Int,
        engagementRatePercent: Double = 3.5
    ): GrowthProjectionSummary {
        val safeFollowers = startingFollowers.coerceAtLeast(0L)
        val safeBaseViews = startingAvgViews.coerceAtLeast(150L)
        val safeCadence = postsPerWeek.coerceIn(1, 14)
        val safeQuality = executionQualityPercent.coerceIn(35, 100)
        val safeEngagement = engagementRatePercent.coerceIn(0.5, 25.0)

        val dynamics = dynamicsFor(platform)
        val qualityFactor = 0.55 + (safeQuality / 100.0) * 0.85 // 0.85x à 1.40x
        val cadenceEfficiency = (safeCadence.toDouble() / dynamics.optimalPostsPerWeek.toDouble()).coerceIn(0.3, 1.45)
        val engagementLift = (1.0 + (safeEngagement - 2.5) * 0.045).coerceIn(0.85, 1.45)

        val scenarioConfigs = listOf(
            GrowthScenario.CONSERVATIVE to Triple(0.88, 0.72, 0.14),
            GrowthScenario.REALISTIC to Triple(1.18, 1.00, 0.34),
            GrowthScenario.DYNAMIC to Triple(1.56, 1.38, 0.62)
        )

        val nextMilestone = computeNextMilestone(safeFollowers)

        val scenarios = scenarioConfigs.map { (scenario, weights) ->
            val (viewLiftFactor, convMultiplier, viralGrowthRate) = weights

            // Calcule l'évolution semaine par semaine jusqu'à 90 jours (13 semaines)
            var currentFollowers = safeFollowers.toDouble()
            var cumulativeViews = 0.0
            var currentAvgViews = safeBaseViews.toDouble()

            var f7 = safeFollowers
            var f30 = safeFollowers
            var f90 = safeFollowers
            var v7 = 0L
            var v30 = 0L
            var v90 = 0L
            var avg90 = safeBaseViews
            var firstWeekViews = 0.0
            var firstWeekFollowers = 0.0

            val totalDays = 90
            for (day in 1..totalDays) {
                val progressMonths = day / 30.0
                // Croissance progressive des vues moyennes par vidéo grâce à l'optimisation BlowUp
                val learningCurve = 1.0 + viralGrowthRate * (progressMonths.pow(0.92)) *
                    qualityFactor * dynamics.compoundingFactor * engagementLift
                val audienceBoost = 1.0 + ln(1.0 + (currentFollowers - safeFollowers).coerceAtLeast(0.0) / (safeFollowers.coerceAtLeast(500L) * 0.8)) * 0.35

                val dayAvgViews = safeBaseViews * viewLiftFactor * learningCurve * audienceBoost
                val dailyPosts = safeCadence / 7.0
                val dailyViews = dayAvgViews * dailyPosts * dynamics.discoveryMultiplier * (0.78 + cadenceEfficiency * 0.22)

                // Conversion vues -> abonnés (décroît légèrement sur les comptes très larges)
                val sizeDampening = when {
                    currentFollowers > 500_000 -> 0.62
                    currentFollowers > 100_000 -> 0.78
                    currentFollowers > 20_000 -> 0.90
                    else -> 1.0
                }
                val dailyNewFollowers = dailyViews * dynamics.followerConversionRate *
                    convMultiplier * qualityFactor * engagementLift * sizeDampening

                cumulativeViews += dailyViews
                currentFollowers += dailyNewFollowers
                currentAvgViews = dayAvgViews

                if (day <= 7) {
                    firstWeekViews += dailyViews
                    firstWeekFollowers += dailyNewFollowers
                }
                if (day == 7) {
                    f7 = currentFollowers.roundToLong()
                    v7 = cumulativeViews.roundToLong()
                }
                if (day == 30) {
                    f30 = currentFollowers.roundToLong()
                    v30 = cumulativeViews.roundToLong()
                }
                if (day == 90) {
                    f90 = currentFollowers.roundToLong()
                    v90 = cumulativeViews.roundToLong()
                    avg90 = currentAvgViews.roundToLong()
                }
            }

            // Vitesse moyenne sur les 30 premiers jours (plus représentative de la vitesse de croisière)
            val weeklyFollowerVel = ((f30 - safeFollowers).coerceAtLeast(0L) / 4.28).roundToLong()
                .coerceAtLeast(firstWeekFollowers.roundToLong())
            val monthlyFollowerVel = (f30 - safeFollowers).coerceAtLeast(0L)
            val weeklyViewsVel = (v30 / 4.28).roundToLong().coerceAtLeast(firstWeekViews.roundToLong())
            val viewsGainPerPost = (avg90 - safeBaseViews).coerceAtLeast(0L)

            val remainingToMilestone = (nextMilestone - safeFollowers).coerceAtLeast(0L)
            val dailyVelocity30d = monthlyFollowerVel / 30.0
            val daysToMilestone = if (remainingToMilestone == 0L || dailyVelocity30d <= 0.1) {
                null
            } else {
                ceil(remainingToMilestone / dailyVelocity30d).toInt().coerceIn(3, 720)
            }

            ScenarioProjection(
                scenario = scenario,
                points = listOf(
                    GrowthHorizonPoint(0, safeFollowers, 0L, safeBaseViews),
                    GrowthHorizonPoint(7, f7, v7, ((safeBaseViews + avg90) * 0.38).roundToLong().coerceAtLeast(safeBaseViews)),
                    GrowthHorizonPoint(30, f30, v30, ((safeBaseViews * 0.45) + (avg90 * 0.55)).roundToLong()),
                    GrowthHorizonPoint(90, f90, v90, avg90)
                ),
                followersAt7d = f7,
                followersAt30d = f30,
                followersAt90d = f90,
                cumulativeViewsAt7d = v7,
                cumulativeViewsAt30d = v30,
                cumulativeViewsAt90d = v90,
                avgViewsPerPostAt90d = avg90,
                weeklyFollowerGain = weeklyFollowerVel,
                monthlyFollowerGain = monthlyFollowerVel,
                weeklyViewsGain = weeklyViewsVel,
                viewsGainPerPost = viewsGainPerPost,
                nextMilestoneFollowers = nextMilestone,
                estimatedDaysToMilestone = daysToMilestone
            )
        }

        val levers = buildVelocityLevers(platform, safeCadence, safeQuality)

        return GrowthProjectionSummary(
            platform = platform,
            startingFollowers = safeFollowers,
            startingAvgViews = safeBaseViews,
            postsPerWeek = safeCadence,
            executionQualityPercent = safeQuality,
            scenarios = scenarios,
            topLevers = levers,
            disclaimer = "Estimation indicative basée sur tes paramètres saisis et des modèles de conversion par plateforme. " +
                "Les résultats réels dépendent de l'algorithme, de la régularité et de la réactivité de ton audience."
        )
    }

    private fun computeNextMilestone(followers: Long): Long {
        val tiers = listOf(500L, 1_000L, 2_500L, 5_000L, 10_000L, 25_000L, 50_000L, 100_000L, 250_000L, 500_000L, 1_000_000L)
        return tiers.firstOrNull { it > followers } ?: ((followers / 500_000L) + 1L) * 500_000L
    }

    private fun buildVelocityLevers(
        platform: SocialPlatform,
        postsPerWeek: Int,
        executionQuality: Int
    ): List<VelocityLever> {
        val platformLever = when (platform) {
            SocialPlatform.TIKTOK -> VelocityLever(
                title = "Accroche 3s + Boucle de rétention",
                impactLabel = "Impact très fort",
                speedMultiplierLabel = "+38 % vitesse vues",
                description = "Une ouverture visuelle directe et un texte à l'écran dès 0.5s doublent la rétention moyenne sur TikTok."
            )
            SocialPlatform.YOUTUBE -> VelocityLever(
                title = "Synergie Shorts + Vidéo longue (3-10 min)",
                impactLabel = "Impact très fort",
                speedMultiplierLabel = "+45 % abonnés",
                description = "Utilise les Shorts pour capter du trafic froid puis redirige vers tes formats longs pour exploser le Watch Time."
            )
            SocialPlatform.INSTAGRAM -> VelocityLever(
                title = "Reels partageables + Carrousels sauvegardés",
                impactLabel = "Impact fort",
                speedMultiplierLabel = "+34 % portée",
                description = "L'algorithme Reels privilégie les partages en DM et les sauvegardes : ajoute un récapitulatif visuel actionnable."
            )
            SocialPlatform.FACEBOOK -> VelocityLever(
                title = "Vidéos natives + Déclencheurs de commentaires",
                impactLabel = "Impact fort",
                speedMultiplierLabel = "+30 % portée organique",
                description = "Les vidéos natives (1-4 min) avec une question polarisante dans les 15 premières secondes activent le partage communautaire."
            )
        }

        val cadenceLever = if (postsPerWeek < 5) {
            VelocityLever(
                title = "Passer à 5 publications / semaine",
                impactLabel = "Accélérateur majeur",
                speedMultiplierLabel = "+50 % chances virales",
                description = "Publier 5x/semaine multiplie les tests d'accroches et donne plus de signaux frais à l'algorithme."
            )
        } else {
            VelocityLever(
                title = "Maintenir la cadence de $postsPerWeek/sem avec batch filming",
                impactLabel = "Régularité optimale",
                speedMultiplierLabel = "Stabilité x1.3",
                description = "Tourne 3 à 5 scripts d'un coup avec le Prompteur BlowUp pour éviter toute coupure de rythme."
            )
        }

        val qualityLever = VelocityLever(
            title = if (executionQuality < 80) "Appliquer >80 % des scripts & hooks audités" else "Maintenir ton niveau d'exécution ($executionQuality %)",
            impactLabel = "Multiplicateur conversion",
            speedMultiplierLabel = "+28 % abonnés/vue",
            description = "Couper les temps morts au montage et intégrer un CTA clair transforme les spectateurs passifs en abonnés."
        )

        return listOf(platformLever, cadenceLever, qualityLever)
    }

    fun buildDemoAccountAudit(platform: SocialPlatform): AccountAuditResult {
        return when (platform) {
            SocialPlatform.TIKTOK -> AccountAuditResult(
                id = "demo_tiktok",
                platform = SocialPlatform.TIKTOK.name,
                accountIdentifier = "@lucas.productivite",
                displayHandle = "@lucas.productivite",
                accountUrl = "https://www.tiktok.com/@lucas.productivite",
                nicheOrTheme = "Productivité & Outils IA",
                isDemoExample = true,
                handleSource = MetricSource.DEMO_SIMULATED.name,
                followers = 4_200L,
                avgViewsPerPost = 1_450L,
                postsPerWeek = 2,
                engagementRatePercent = 3.1,
                dominantFormats = listOf("Face cam 30-60s"),
                followersSource = MetricSource.DEMO_SIMULATED.name,
                viewsSource = MetricSource.DEMO_SIMULATED.name,
                frequencySource = MetricSource.DEMO_SIMULATED.name,
                engagementSource = MetricSource.DEMO_SIMULATED.name,
                overallScore = 54,
                hookRetentionScore = 46,
                formatFitScore = 58,
                consistencyScore = 40,
                conversionScore = 52,
                projectedPostAuditScore = 87,
                strengths = listOf(
                    "Bonne aisance face caméra et sujet porteur sur les outils du quotidien.",
                    "Taux de commentaires correct sur les rares vidéos pratiques."
                ),
                growthBlockers = listOf(
                    "Introduction trop lente ('Salut les gars...') causant 62 % de perte dès 2 secondes.",
                    "Cadence irrégulière (2 vidéos/semaine) empêchant l'algorithme de tester de nouvelles audiences.",
                    "Absence de texte d'accroche contrasté et d'appel au réenregistrement."
                ),
                platformOpportunities = listOf(
                    "Passer à un hook visuel + promesse chiffrée en <2s pour doubler la rétention à 3s.",
                    "Tester le format '3 outils cachés' en 45s avec coupe dynamique toutes les 2.5s.",
                    "Publier 5x/semaine en filmant 3 scripts en 1 session sur le Prompteur BlowUp."
                ),
                recommendedFormats = listOf("Tuto rapide 45s", "Comparatif Avant/Après", "Liste 3 astuces"),
                recommendedCadencePerWeek = 5,
                editorialAngles = listOf(
                    "Les 3 erreurs qui te font perdre 2h par jour",
                    "Comment j'automatise mes tâches en 30 secondes",
                    "Teste cette astuce avant ta prochaine journée de travail"
                ),
                priorityActionPlan = listOf(
                    "Semaine 1 : Réécrire les 5 prochains hooks avec le Coach IA.",
                    "Semaine 2 : Tourner 5 vidéos au Prompteur HD en une seule session.",
                    "Semaine 3 : Ajouter un CTA 'Enregistre pour plus tard' + réponse en vidéo aux commentaires."
                ),
                beforeSummary = "Vues bloquées autour de 1 450, intros lentes et publication aléatoire 2x/semaine.",
                afterSummary = "Hooks optimisés dès 0.5s, cadence à 5/semaine et plan éditorial ciblé vers +10k abonnés."
            )

            SocialPlatform.YOUTUBE -> AccountAuditResult(
                id = "demo_youtube",
                platform = SocialPlatform.YOUTUBE.name,
                accountIdentifier = "@claire.techlab",
                displayHandle = "@claire.techlab",
                accountUrl = "https://www.youtube.com/@claire.techlab",
                nicheOrTheme = "Tech, Caméra & Création vidéo",
                isDemoExample = true,
                handleSource = MetricSource.DEMO_SIMULATED.name,
                followers = 8_600L,
                avgViewsPerPost = 2_900L,
                postsPerWeek = 2,
                engagementRatePercent = 4.2,
                dominantFormats = listOf("Vidéo longue 5-10 min"),
                followersSource = MetricSource.DEMO_SIMULATED.name,
                viewsSource = MetricSource.DEMO_SIMULATED.name,
                frequencySource = MetricSource.DEMO_SIMULATED.name,
                engagementSource = MetricSource.DEMO_SIMULATED.name,
                overallScore = 61,
                hookRetentionScore = 54,
                formatFitScore = 63,
                consistencyScore = 48,
                conversionScore = 60,
                projectedPostAuditScore = 89,
                strengths = listOf(
                    "Forte crédibilité technique et commentaires qualifiés.",
                    "Audience fidèle qui regarde plus de 55 % des tutoriels."
                ),
                growthBlockers = listOf(
                    "Sous-utilisation des YouTube Shorts pour capter de nouveaux abonnés chaque jour.",
                    "Titres descriptifs manquant de tension/curiosité (CTR plafonné à ~3.4 %).",
                    "Aucune passerelle structurée entre Shorts et vidéos longues de 8-10 minutes."
                ),
                platformOpportunities = listOf(
                    "Combiner 3 Shorts hebdomadaires (extraits à fort hook) + 1 vidéo longue structurée en séquences.",
                    "Valider les promesses des 30 premières secondes pour éviter la chute de Watch Time.",
                    "Utiliser la timeline 10 minutes BlowUp pour chapitrer clairement les vidéos longues."
                ),
                recommendedFormats = listOf("YouTube Shorts 45s", "Tutoriel chapitré 8 min", "Comparatif matériel"),
                recommendedCadencePerWeek = 4,
                editorialAngles = listOf(
                    "Pourquoi tes vidéos paraissent floues (et comment corriger en 2 min)",
                    "Mon setup complet à petit budget testé sur 30 jours",
                    "Shorts : 1 réglage caméra caché qui change tout"
                ),
                priorityActionPlan = listOf(
                    "Structurer chaque vidéo longue en 8 à 12 séquences avec relance d'attention.",
                    "Extraire 3 Shorts par vidéo longue pour nourrir le haut de l'entonnoir.",
                    "Tester 2 titres orientés curiosité avant publication."
                ),
                beforeSummary = "Croissance lente basée uniquement sur le bouche-à-oreille, CTR bas et aucun Short.",
                afterSummary = "Entonnoir Shorts + Formats longs 8-10 min, CTR renforcé et acquisition hebdomadaire x3."
            )

            SocialPlatform.INSTAGRAM -> AccountAuditResult(
                id = "demo_instagram",
                platform = SocialPlatform.INSTAGRAM.name,
                accountIdentifier = "@maya.studiofit",
                displayHandle = "@maya.studiofit",
                accountUrl = "https://www.instagram.com/maya.studiofit/",
                nicheOrTheme = "Bien-être, Nutrition & Routine",
                isDemoExample = true,
                handleSource = MetricSource.DEMO_SIMULATED.name,
                followers = 6_800L,
                avgViewsPerPost = 2_100L,
                postsPerWeek = 3,
                engagementRatePercent = 3.8,
                dominantFormats = listOf("Reels dynamiques", "Carrousel éducatif"),
                followersSource = MetricSource.DEMO_SIMULATED.name,
                viewsSource = MetricSource.DEMO_SIMULATED.name,
                frequencySource = MetricSource.DEMO_SIMULATED.name,
                engagementSource = MetricSource.DEMO_SIMULATED.name,
                overallScore = 59,
                hookRetentionScore = 52,
                formatFitScore = 64,
                consistencyScore = 56,
                conversionScore = 55,
                projectedPostAuditScore = 88,
                strengths = listOf(
                    "Esthétique soignée et bonne cohérence visuelle de grille.",
                    "Bon taux de likes sur les contenus lifestyle."
                ),
                growthBlockers = listOf(
                    "Peu de partages en DM et de sauvegardes (signaux n°1 de portée Reels hors abonnés).",
                    "Légendes trop courtes sans mini-guide déclenchant la lecture et l'enregistrement.",
                    "Manque de séries récurrentes reconnaissables."
                ),
                platformOpportunities = listOf(
                    "Alterner 3 Reels 'à partager' + 2 Carrousels 'check-list à sauvegarder' par semaine.",
                    "Créer une série hebdomadaire ('Épisode 1, 2, 3') pour fidéliser l'audience froide.",
                    "Réutiliser les légendes multi-plateformes BlowUp optimisées pour les sauvegardes."
                ),
                recommendedFormats = listOf("Reels 35s avec texte", "Carrousel Check-list", "Série épisodique"),
                recommendedCadencePerWeek = 5,
                editorialAngles = listOf(
                    "Enregistre cette routine de 5 minutes pour tes matins pressés",
                    "Envoie ce Reel à quelqu'un qui veut démarrer sans se compliquer la vie",
                    "Ce que j'aurais aimé savoir avant de changer mes habitudes"
                ),
                priorityActionPlan = listOf(
                    "Intégrer un déclencheur de sauvegarde dès la 2e séquence.",
                    "Publier 5 contenus/semaine (3 Reels + 2 Carrousels).",
                    "Transformer les questions en DM en nouveaux scripts prompteur."
                ),
                beforeSummary = "Likes corrects des abonnés actuels mais portée découverte plafonnée hors communauté.",
                afterSummary = "Reels calibrés pour les partages DM + carrousels à fort taux de sauvegarde."
            )

            SocialPlatform.FACEBOOK -> AccountAuditResult(
                id = "demo_facebook",
                platform = SocialPlatform.FACEBOOK.name,
                accountIdentifier = "@atelier.bricodeco",
                displayHandle = "@atelier.bricodeco",
                accountUrl = "https://www.facebook.com/atelier.bricodeco",
                nicheOrTheme = "DIY, Astuces Maison & Rénovation",
                isDemoExample = true,
                handleSource = MetricSource.DEMO_SIMULATED.name,
                followers = 11_400L,
                avgViewsPerPost = 3_400L,
                postsPerWeek = 2,
                engagementRatePercent = 2.9,
                dominantFormats = listOf("Vidéo native 1-5 min"),
                followersSource = MetricSource.DEMO_SIMULATED.name,
                viewsSource = MetricSource.DEMO_SIMULATED.name,
                frequencySource = MetricSource.DEMO_SIMULATED.name,
                engagementSource = MetricSource.DEMO_SIMULATED.name,
                overallScore = 57,
                hookRetentionScore = 50,
                formatFitScore = 62,
                consistencyScore = 44,
                conversionScore = 54,
                projectedPostAuditScore = 86,
                strengths = listOf(
                    "Base communautaire active sensible aux transformations concrètes.",
                    "Bon potentiel de partages familiaux/locaux."
                ),
                growthBlockers = listOf(
                    "Partage occasionnel de liens externes qui pénalisent la portée native Facebook.",
                    "Vidéos natives parfois trop courtes sans conclusion ni question ouverte.",
                    "Rythme de publication trop espacé (2/semaine)."
                ),
                platformOpportunities = listOf(
                    "Publier des vidéos natives (2 à 5 min) + Facebook Reels courts (30-45s) pour doubler les points d'entrée.",
                    "Poser une question d'avis concrète dès la fin pour stimuler les commentaires longs.",
                    "Assembler plusieurs clips avant/après directement via le studio BlowUp."
                ),
                recommendedFormats = listOf("Vidéo native Avant/Après 3 min", "Facebook Reels 40s", "Post débat communauté"),
                recommendedCadencePerWeek = 5,
                editorialAngles = listOf(
                    "Transformation complète avec moins de 50 € : le résultat vaut-il le coup ?",
                    "3 astuces simples que tout le monde devrait connaître à la maison",
                    "Vous préférez l'option A ou l'option B ? Dites-le en commentaire"
                ),
                priorityActionPlan = listOf(
                    "Supprimer les liens externes en légende principale et privilégier l'upload natif.",
                    "Monter 2 vidéos natives de 3 minutes par semaine + 3 Reels teaser.",
                    "Répondre aux 10 premiers commentaires dans l'heure suivant la publication."
                ),
                beforeSummary = "Portée freinée par les liens externes, cadence faible et peu de discussions.",
                afterSummary = "Vidéos natives structurées + Reels d'acquisition et relance communautaire régulière."
            )
        }
    }

    fun formatCompactNumber(value: Long): String = when {
        value >= 1_000_000L -> String.format(java.util.Locale.FRANCE, "%.1fM", value / 1_000_000.0)
            .replace(",0M", "M")
            .replace(".0M", "M")
        value >= 1_000L -> String.format(java.util.Locale.FRANCE, "%.1fk", value / 1_000.0)
            .replace(",0k", "k")
            .replace(".0k", "k")
        else -> value.toString()
    }
}
