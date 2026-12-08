package com.example.seo

import java.net.URI
import java.util.Locale

enum class DeepLinkTarget {
    SCRIPTS,
    GROWTH,
    COACH,
    PROMPTER,
    PUBLISH,
    SEO_HUB
}

data class SeoAuditCheck(
    val id: String,
    val title: String,
    val detail: String,
    val passed: Boolean,
    val weight: Int
)

data class SerpPreviewData(
    val title: String,
    val breadcrumbUrl: String,
    val metaDescription: String,
    val richSitelines: List<String>,
    val faqHighlight: String
)

data class PlayStoreAsoPack(
    val appTitle: String,
    val shortDescription: String,
    val fullDescription: String,
    val tags: List<String>,
    val titleLengthOk: Boolean
)

data class VideoSeoPack(
    val seoTitle: String,
    val metaDescription: String,
    val primaryKeyword: String,
    val longTailKeywords: List<String>,
    val slug: String,
    val jsonLdVideoObject: String
)

object SeoSerpEngine {

    const val DEFAULT_DOMAIN = "blowup-studio.onrender.com"
    const val DEFAULT_PACKAGE_NAME = "com.aistudio.blowupstudio.k7m2px"
    const val DEFAULT_META_TITLE = "BlowUp Studio — Scripts IA, Prompteur 4K & Audit Viral"
    const val DEFAULT_META_DESCRIPTION =
        "Crée des vidéos virales avec BlowUp Studio : scripts IA, prompteur caméra 10 min, export MP4 H.264/HEVC, audit TikTok/YouTube/Instagram et SEO."

    fun parseDeepLinkTarget(uriString: String?): DeepLinkTarget? {
        if (uriString.isNullOrBlank()) return null
        val parsed = runCatching { URI(uriString.trim()) }.getOrNull() ?: return null
        val scheme = parsed.scheme?.lowercase(Locale.ROOT).orEmpty()
        val host = parsed.host?.lowercase(Locale.ROOT).orEmpty()
        val rawPath = parsed.path?.lowercase(Locale.ROOT).orEmpty()

        val segment = when {
            scheme == "blowupstudio" && host.isNotBlank() && rawPath.isBlank() -> host
            else -> rawPath.trim('/').substringBefore('/').ifBlank { host }
        }

        return when (segment) {
            "scripts", "script" -> DeepLinkTarget.SCRIPTS
            "growth", "croissance", "audit" -> DeepLinkTarget.GROWTH
            "coach", "analyse" -> DeepLinkTarget.COACH
            "prompter", "prompteur", "camera" -> DeepLinkTarget.PROMPTER
            "publish", "publier", "export" -> DeepLinkTarget.PUBLISH
            "seo", "serp" -> DeepLinkTarget.SEO_HUB
            else -> null
        }
    }

    fun normalizeDomain(rawDomain: String): String {
        val trimmed = rawDomain.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .trim()
            .lowercase(Locale.ROOT)
        return trimmed.ifBlank { DEFAULT_DOMAIN }
    }

    fun buildSerpPreview(
        rawDomain: String,
        metaTitle: String = DEFAULT_META_TITLE,
        metaDescription: String = DEFAULT_META_DESCRIPTION
    ): SerpPreviewData {
        val domain = normalizeDomain(rawDomain)
        val clampedTitle = metaTitle.trim().ifBlank { DEFAULT_META_TITLE }.take(60)
        val clampedDesc = metaDescription.trim().ifBlank { DEFAULT_META_DESCRIPTION }.take(160)
        return SerpPreviewData(
            title = clampedTitle,
            breadcrumbUrl = "https://$domain › studio-createur-ia",
            metaDescription = clampedDesc,
            richSitelines = listOf(
                "Scripts Viraux IA",
                "Audit Croissance 4 Réseaux",
                "Prompteur Caméra & MP4",
                "Coach Vidéo IA"
            ),
            faqHighlight = "FAQ : Comment enregistrer et exporter une vidéo jusqu'à 10 min en MP4 ?"
        )
    }

    fun evaluateAppSeoReadiness(
        domain: String,
        hasAppLinksManifest: Boolean,
        hasJsonLdSchema: Boolean,
        hasSitemapAndRobots: Boolean,
        sha256Fingerprint: String,
        playTitle: String = "BlowUp Studio",
        metaTitle: String = DEFAULT_META_TITLE,
        metaDesc: String = DEFAULT_META_DESCRIPTION
    ): Pair<Int, List<SeoAuditCheck>> {
        val cleanDomain = normalizeDomain(domain)
        val titleLen = metaTitle.trim().length
        val descLen = metaDesc.trim().length
        val hasRealFingerprint = sha256Fingerprint.trim().length >= 40 &&
            !sha256Fingerprint.contains("REMPLACER", ignoreCase = true)
        val playCompliant = playTitle.length in 3..30 &&
            !playTitle.contains("free", ignoreCase = true) &&
            !playTitle.contains("gratuit", ignoreCase = true) &&
            !playTitle.contains("#1")

        val checks = listOf(
            SeoAuditCheck(
                id = "title_tag",
                title = "Balise <title> optimisée SERP (50–60 car.)",
                detail = "Longueur actuelle : $titleLen caractères ($cleanDomain).",
                passed = titleLen in 35..60,
                weight = 15
            ),
            SeoAuditCheck(
                id = "meta_desc",
                title = "Meta-description orientée clic (120–160 car.)",
                detail = "Longueur actuelle : $descLen caractères avec mots-clés primaires.",
                passed = descLen in 110..160,
                weight = 15
            ),
            SeoAuditCheck(
                id = "schema_jsonld",
                title = "Données structurées Schema.org (SoftwareApplication + FAQ)",
                detail = "Éligible aux Rich Snippets et résultats enrichis sur Google SERP.",
                passed = hasJsonLdSchema,
                weight = 20
            ),
            SeoAuditCheck(
                id = "app_links",
                title = "Android App Links (autoVerify=true) + Deep Links",
                detail = "Intent filters actifs sur /scripts, /croissance, /coach, /prompteur, /publier.",
                passed = hasAppLinksManifest,
                weight = 20
            ),
            SeoAuditCheck(
                id = "sitemap_robots",
                title = "Sitemap XML & Directives Robots.txt",
                detail = "Indexation complète des routes et autorisation des aperçus vidéo/images.",
                passed = hasSitemapAndRobots,
                weight = 15
            ),
            SeoAuditCheck(
                id = "play_aso",
                title = "Conformité ASO Google Play (< 30 car., sans buzzwords)",
                detail = "Titre \"$playTitle\" (${playTitle.length}/30 car.) conforme aux règles Play.",
                passed = playCompliant,
                weight = 10
            ),
            SeoAuditCheck(
                id = "assetlinks",
                title = "Empreinte SHA-256 pour .well-known/assetlinks.json",
                detail = if (hasRealFingerprint) "Empreinte renseignée pour la vérification App Links."
                else "Ajoute l'empreinte SHA-256 de ta clé de signature Play avant mise en ligne.",
                passed = hasRealFingerprint,
                weight = 5
            )
        )

        val score = checks.sumOf { if (it.passed) it.weight else 0 }.coerceIn(0, 100)
        return score to checks
    }

    fun buildPlayStoreAsoPack(): PlayStoreAsoPack {
        val title = "BlowUp Studio"
        val shortDesc =
            "Scripts viraux IA, prompteur caméra, audit social, export MP4 et SEO créateur."
        val fullDesc = """
            BlowUp Studio réunit tout le workflow des créateurs vidéo sur TikTok, YouTube Shorts, Instagram Reels et Facebook dans un seul studio Android.

            • Générateur de Scripts & Timelines IA (15s à 10 min) : crée des hooks percutants et des séquences calibrées pour la rétention.
            • Prompteur Caméra Haute Résolution : filme en 1 prise jusqu'à 10 minutes avec réglage de vitesse, taille du texte, mode miroir et contrôle caméra avancé.
            • Assemblage & Export MP4 universel : assemble plusieurs plans et exporte en MP4 H.264 ou H.265/HEVC + AAC compatible avec tous les appareils Android.
            • Audit Social & Projections de Croissance : analyse tes comptes TikTok, YouTube, Instagram et Facebook avec comparatif Avant / Après et scénarios à 7, 30 et 90 jours.
            • Coach Vidéo IA & Publication Multi-Réseaux : optimise tes accroches, génère tes légendes adaptées et maximise ta visibilité sur les moteurs de recherche (SEO / SERP).
        """.trimIndent()
        return PlayStoreAsoPack(
            appTitle = title,
            shortDescription = shortDesc,
            fullDescription = fullDesc,
            tags = listOf(
                "éditeur vidéo",
                "téléprompteur",
                "scripts IA",
                "audit réseaux sociaux",
                "export MP4",
                "créateur de contenu"
            ),
            titleLengthOk = title.length <= 30
        )
    }

    fun buildRobotsTxt(rawDomain: String): String {
        val domain = normalizeDomain(rawDomain)
        return """
            User-agent: *
            Allow: /
            Disallow: /private/

            Sitemap: https://$domain/sitemap.xml
        """.trimIndent()
    }

    fun buildSitemapXml(rawDomain: String): String {
        val domain = normalizeDomain(rawDomain)
        val urls = listOf(
            "/" to "1.0",
            "/prompteur" to "0.9",
            "/scripts" to "0.9",
            "/croissance" to "0.9",
            "/seo" to "0.8",
            "/confidentialite" to "0.6"
        )
        val entries = urls.joinToString("\n") { (path, priority) ->
            val loc = if (path == "/") "https://$domain/" else "https://$domain$path"
            """
              <url>
                <loc>$loc</loc>
                <changefreq>weekly</changefreq>
                <priority>$priority</priority>
              </url>
            """.trimIndent()
        }
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
            $entries
            </urlset>
        """.trimIndent()
    }

    fun buildAssetLinksJson(
        packageName: String = DEFAULT_PACKAGE_NAME,
        sha256Fingerprint: String
    ): String {
        val fp = sha256Fingerprint.trim()
            .ifBlank { "REMPLACER_PAR_EMPREINTE_SHA256_DE_VOTRE_KEYSTORE" }
        return """
            [
              {
                "relation": ["delegate_permission/common.handle_all_urls"],
                "target": {
                  "namespace": "android_app",
                  "package_name": "$packageName",
                  "sha256_cert_fingerprints": [
                    "$fp"
                  ]
                }
              }
            ]
        """.trimIndent()
    }

    fun buildLandingHtml(
        rawDomain: String,
        metaTitle: String = DEFAULT_META_TITLE,
        metaDescription: String = DEFAULT_META_DESCRIPTION
    ): String {
        val domain = normalizeDomain(rawDomain)
        val canonical = "https://$domain/"
        val safeTitle = escapeHtml(metaTitle.ifBlank { DEFAULT_META_TITLE })
        val safeDesc = escapeHtml(metaDescription.ifBlank { DEFAULT_META_DESCRIPTION })

        return """
<!DOCTYPE html>
<html lang="fr">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$safeTitle</title>
  <meta name="description" content="$safeDesc" />
  <meta name="robots" content="index, follow, max-snippet:-1, max-image-preview:large, max-video-preview:-1" />
  <link rel="canonical" href="$canonical" />
  <link rel="alternate" hreflang="fr" href="$canonical" />
  <link rel="alternate" hreflang="x-default" href="$canonical" />

  <!-- Open Graph & Social SERP -->
  <meta property="og:type" content="website" />
  <meta property="og:site_name" content="BlowUp Studio" />
  <meta property="og:title" content="$safeTitle" />
  <meta property="og:description" content="$safeDesc" />
  <meta property="og:url" content="$canonical" />
  <meta property="og:locale" content="fr_FR" />

  <!-- Twitter Card -->
  <meta name="twitter:card" content="summary_large_image" />
  <meta name="twitter:title" content="$safeTitle" />
  <meta name="twitter:description" content="$safeDesc" />

  <!-- Schema.org Structured Data for Rich SERP Results -->
  <script type="application/ld+json">
  {
    "@context": "https://schema.org",
    "@graph": [
      {
        "@type": "SoftwareApplication",
        "name": "BlowUp Studio",
        "operatingSystem": "Android",
        "applicationCategory": "MultimediaApplication",
        "url": "$canonical",
        "description": "$safeDesc",
        "inLanguage": "fr",
        "featureList": [
          "Générateur de scripts vidéo IA et timelines jusqu'à 10 minutes",
          "Prompteur caméra haute résolution jusqu'à 4K/8K",
          "Export MP4 H.264 et H.265/HEVC compatible Android",
          "Audit de croissance TikTok, YouTube, Instagram et Facebook"
        ]
      },
      {
        "@type": "FAQPage",
        "mainEntity": [
          {
            "@type": "Question",
            "name": "Que permet de faire BlowUp Studio sur Android ?",
            "acceptedAnswer": {
              "@type": "Answer",
              "text": "BlowUp Studio génère des scripts vidéo structurés par l'IA, intègre un prompteur caméra haute résolution jusqu'à 10 minutes, exporte vos vidéos en MP4 H.264/HEVC et analyse la croissance de vos comptes TikTok, YouTube, Instagram et Facebook."
            }
          },
          {
            "@type": "Question",
            "name": "Comment exporter un projet vidéo en MP4 compatible ?",
            "acceptedAnswer": {
              "@type": "Answer",
              "text": "Dans l'onglet Publier, sélectionnez votre prise ou assemblage timeline, choisissez H.264 Universel ou H.265/HEVC, puis enregistrez le fichier MP4 directement dans votre galerie Android."
            }
          }
        ]
      }
    ]
  }
  </script>
</head>
<body>
  <header>
    <nav aria-label="Navigation principale">
      <a href="$canonical">BlowUp Studio</a>
      <a href="${canonical}scripts">Scripts IA</a>
      <a href="${canonical}croissance">Audit Croissance</a>
      <a href="${canonical}coach">Coach IA</a>
      <a href="${canonical}prompteur">Prompteur 4K</a>
      <a href="${canonical}publier">Export MP4</a>
    </nav>
    <h1>BlowUp Studio : le studio créateur IA pour scripts viraux, prompteur caméra et export MP4</h1>
    <p>$safeDesc</p>
  </header>
  <main>
    <section id="scripts">
      <h2>Générateur de scripts et timelines vidéo jusqu'à 10 minutes</h2>
      <p>Obtenez 3 accroches optimisées, des séquences chronométrées et des appels à l'action adaptés à TikTok, YouTube Shorts, Instagram Reels et Facebook.</p>
    </section>
    <section id="prompteur">
      <h2>Prompteur caméra haute résolution et export MP4 universel</h2>
      <p>Filmez en une prise avec texte défilant miroir, assemblez plusieurs séquences et exportez un MP4 H.264 ou H.265/HEVC prêt à publier sur Android.</p>
    </section>
    <section id="croissance">
      <h2>Audit social multi-plateforme et projections à 7, 30 et 90 jours</h2>
      <p>Comparez votre situation Avant / Après BlowUp Studio et identifiez les leviers exacts pour accélérer vues et abonnés.</p>
    </section>
  </main>
  <footer>
    <p>© BlowUp Studio — Application Android et Web de création vidéo et croissance sociale. <a href="${canonical}confidentialite">Confidentialité &amp; Conditions</a></p>
  </footer>
</body>
</html>
        """.trimIndent()
    }

    fun buildVideoObjectJsonLd(
        title: String,
        description: String,
        keywords: List<String>,
        domain: String = DEFAULT_DOMAIN
    ): String {
        val cleanDomain = normalizeDomain(domain)
        val safeTitle = escapeJson(title.take(100))
        val safeDesc = escapeJson(description.take(260))
        val kw = escapeJson(keywords.joinToString(", "))
        return """
            <script type="application/ld+json">
            {
              "@context": "https://schema.org",
              "@type": "VideoObject",
              "name": "$safeTitle",
              "description": "$safeDesc",
              "keywords": "$kw",
              "publisher": {
                "@type": "Organization",
                "name": "BlowUp Studio",
                "url": "https://$cleanDomain/"
              }
            }
            </script>
        """.trimIndent()
    }

    fun slugify(input: String): String {
        val normalized = input.lowercase(Locale.ROOT)
            .replace(Regex("[àáâãäå]"), "a")
            .replace(Regex("[éèêë]"), "e")
            .replace(Regex("[îïìí]"), "i")
            .replace(Regex("[ôöòó]"), "o")
            .replace(Regex("[ûüùú]"), "u")
            .replace("ç", "c")
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return normalized.ifBlank { "blowup-studio-video" }.take(64)
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun escapeJson(text: String): String = text
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", " ")
}
