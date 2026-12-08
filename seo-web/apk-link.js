(() => {
  'use strict';

  const REPO = 'Ir-soudo/BLOWuP-sTUDIO';
  const CACHE_KEY = 'blowup_resolved_apk_v1';
  const RELEASE_APK = `https://github.com/${REPO}/releases/latest/download/BlowUpStudio.apk`;
  const FALLBACK_APK = `https://github.com/${REPO}/releases/latest/download/BlowUpStudio-debug.apk`;

  function applyUrl(url, filename) {
    document.querySelectorAll('a.apk-download-btn, #apkDownloadLink').forEach((link) => {
      link.href = url;
      link.setAttribute('download', filename);
      link.target = '_blank';
      link.rel = 'noopener noreferrer';
    });
  }

  async function resolveApk() {
    try {
      const cached = sessionStorage.getItem(CACHE_KEY);
      if (cached) {
        const parsed = JSON.parse(cached);
        if (parsed && parsed.url && parsed.name) {
          applyUrl(parsed.url, parsed.name);
          return;
        }
      }
      const res = await fetch(`https://api.github.com/repos/${REPO}/releases/latest`, {
        headers: { Accept: 'application/vnd.github+json' }
      });
      if (!res.ok) return;
      const data = await res.json();
      const assets = Array.isArray(data.assets) ? data.assets : [];
      const signed = assets.find((a) => a && a.name === 'BlowUpStudio.apk');
      const debug = assets.find((a) => a && a.name === 'BlowUpStudio-debug.apk');
      const chosen = signed || debug;
      if (chosen && chosen.browser_download_url) {
        sessionStorage.setItem(CACHE_KEY, JSON.stringify({ url: chosen.browser_download_url, name: chosen.name }));
        applyUrl(chosen.browser_download_url, chosen.name);
      } else {
        applyUrl(RELEASE_APK, 'BlowUpStudio.apk');
      }
    } catch (_) {
      // Keep default href without breaking download action
      if (!document.querySelector('a.apk-download-btn[href], #apkDownloadLink[href]')) {
        applyUrl(FALLBACK_APK, 'BlowUpStudio-debug.apk');
      }
    }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', resolveApk);
  } else {
    resolveApk();
  }
})();
