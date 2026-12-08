(() => {
  'use strict';

  // --- Simple Local Account Session (Email / Username) ---
  const STORAGE_USER_KEY = 'blowup_web_user';

  const activeUserLabel = document.getElementById('activeUserLabel');
  const authToggleBtn = document.getElementById('authToggleBtn');
  const authCard = document.getElementById('authCard');
  const loginIdentifier = document.getElementById('loginIdentifier');
  const loginDisplayName = document.getElementById('loginDisplayName');
  const loginSubmitBtn = document.getElementById('loginSubmitBtn');

  const DEFAULT_GITHUB_REPO = 'Ir-soudo/BLOWuP-sTUDIO';
  const DIRECT_APK_URL = `https://github.com/${DEFAULT_GITHUB_REPO}/releases/latest/download/BlowUpStudio.apk`;
  const STORAGE_LANG_KEY = 'blowup_web_lang';

  const I18N = {
    fr: {
      guest: 'Invité',
      localSession: 'Session locale',
      signOut: 'Déconnexion',
      heroBadge: 'Studio Créateur Public • Web & Android',
      heroTitle: 'BlowUp Studio : filme au prompteur, structure tes vidéos et accélère ta croissance',
      heroDesc: 'Utilise les outils Web directement dans ton navigateur (prompteur caméra, planificateur de séquences, simulateur de croissance & SEO) ou installe l’application Android native en 1 clic pour débloquer l’IA Gemini et l’export MP4 H.264/HEVC.',
      downloadApk: 'Télécharger l’APK Android (1 clic)',
      viewReleases: 'Dernière version officielle',
      openTour: 'Découvrir les 3 étapes',
      navStudio: 'Studio Web',
      navPrompter: 'Guide Prompteur 4K',
      navScripts: 'Scripts IA TikTok & Reels',
      navGrowth: 'Audit Croissance',
      navSeo: 'SEO Google & SERP',
      tabPrompter: 'Prompteur & Caméra 8K',
      tabGrowth: 'Audit & Croissance',
      tabScripts: 'Scripts & Timeline 10 min',
      tabSeo: 'SEO & Google SERP',
      startCamera: 'Activer la caméra',
      recordBtn: 'Enregistrer',
      stopBtn: 'Arrêter REC',
      scrollBtn: 'Défiler prompteur',
      pauseScrollBtn: 'Pause prompteur',
      snapshotBtn: 'Capture PNG (Canvas)',
      apkBlockTitle: '1. Application Android officielle (APK 1 clic)',
      apkBlockDesc: 'La version publique BlowUpStudio.apk est disponible gratuitement en téléchargement direct. Touche simplement le bouton ci-dessus depuis ton téléphone Android pour l’installer et profiter de Gemini IA + export MP4 matériel.',
      webBlockTitle: '2. Studio Web mondial instantané',
      webBlockDesc: 'Accessible partout dans le monde sans installation ni compte requis, avec prompteur navigateur, simulateur multi-plateforme, balisage Schema.org et page de confidentialité publique.',
      footerCopy: 'BlowUp Studio — Studio Web & Application Android publique (Prompteur 10 min, Scripts IA, MP4 H.264/HEVC & SEO).',
      footerPrivacy: 'Confidentialité & Conditions',
      closeBtn: 'Fermer',
      nextBtn: 'Suivant',
      finishBtn: 'Terminer',
      runAuditBtn: 'Calculer l’audit & les projections',
      buildTimelineBtn: 'Structurer la timeline',
      sendToPrompterBtn: 'Envoyer dans le Prompteur',
      copyJsonLdBtn: 'Copier JSON-LD VideoObject'
    },
    en: {
      guest: 'Guest',
      localSession: 'Local session',
      signOut: 'Sign out',
      heroBadge: 'Public Creator Studio • Web & Android Worldwide',
      heroTitle: 'BlowUp Studio: film with a teleprompter, structure videos and accelerate growth',
      heroDesc: 'Use the instant Web studio right in your browser (camera teleprompter, 10-min timeline planner, growth & SEO simulator) or install the native Android app in 1 click to unlock Gemini AI and hardware MP4 H.264/HEVC export.',
      downloadApk: 'Download Android APK (1 click)',
      viewReleases: 'Official releases',
      openTour: '3-step tour',
      navStudio: 'Web Studio',
      navPrompter: '4K Prompter Guide',
      navScripts: 'AI Scripts & Timelines',
      navGrowth: 'Growth Audit',
      navSeo: 'Google SEO & SERP',
      tabPrompter: 'Prompter & 8K Camera',
      tabGrowth: 'Growth Audit',
      tabScripts: 'Scripts & 10-min Timeline',
      tabSeo: 'SEO & Google SERP',
      startCamera: 'Enable camera',
      recordBtn: 'Record',
      stopBtn: 'Stop REC',
      scrollBtn: 'Start teleprompter',
      pauseScrollBtn: 'Pause teleprompter',
      snapshotBtn: 'PNG Snapshot (Canvas)',
      apkBlockTitle: '1. Official Android App (1-Click APK)',
      apkBlockDesc: 'The public BlowUpStudio.apk release is available worldwide for free. Tap the download button above on your Android phone to unlock Gemini AI scripting, video coaching, and hardware MP4 export.',
      webBlockTitle: '2. Instant Worldwide Web Studio',
      webBlockDesc: 'Available globally in your browser with zero setup required, featuring live teleprompter controls, multi-platform growth modeling, Schema.org markup, and a public privacy policy.',
      footerCopy: 'BlowUp Studio — Public Web & Android Creator Studio (10-min Teleprompter, AI Scripts, MP4 H.264/HEVC & SEO).',
      footerPrivacy: 'Privacy & Terms',
      closeBtn: 'Close',
      nextBtn: 'Next',
      finishBtn: 'Done',
      runAuditBtn: 'Calculate audit & projections',
      buildTimelineBtn: 'Build timeline',
      sendToPrompterBtn: 'Send to Teleprompter',
      copyJsonLdBtn: 'Copy VideoObject JSON-LD'
    }
  };

  function getInitialLang() {
    const saved = localStorage.getItem(STORAGE_LANG_KEY);
    if (saved === 'fr' || saved === 'en') return saved;
    const browserLang = (navigator.language || 'en').toLowerCase();
    return browserLang.startsWith('fr') ? 'fr' : 'en';
  }
  let currentLang = getInitialLang();
  const langToggleBtn = document.getElementById('langToggleBtn');

  function t(key) {
    return (I18N[currentLang] && I18N[currentLang][key]) || I18N.fr[key] || key;
  }

  function applyTranslations() {
    document.documentElement.lang = currentLang;
    if (langToggleBtn) {
      langToggleBtn.textContent = currentLang === 'fr' ? 'FR • Switch to EN' : 'EN • Passer en FR';
    }
    document.querySelectorAll('[data-i18n]').forEach((el) => {
      const key = el.getAttribute('data-i18n');
      if (key) el.textContent = t(key);
    });
    const runAudit = document.getElementById('runAuditBtn');
    if (runAudit) runAudit.textContent = t('runAuditBtn');
    const buildTimeline = document.getElementById('buildTimelineBtn');
    if (buildTimeline) buildTimeline.textContent = t('buildTimelineBtn');
    const sendPrompter = document.getElementById('sendToPrompterBtn');
    if (sendPrompter) sendPrompter.textContent = t('sendToPrompterBtn');
    const copyJsonLd = document.getElementById('copyJsonLdBtn');
    if (copyJsonLd) copyJsonLd.textContent = t('copyJsonLdBtn');
    refreshUserUi();
  }

  if (langToggleBtn) {
    langToggleBtn.addEventListener('click', () => {
      currentLang = currentLang === 'fr' ? 'en' : 'fr';
      localStorage.setItem(STORAGE_LANG_KEY, currentLang);
      applyTranslations();
    });
  }

  function refreshUserUi() {
    const saved = localStorage.getItem(STORAGE_USER_KEY);
    if (saved) {
      const user = JSON.parse(saved);
      activeUserLabel.textContent = user.displayName || user.identifier;
      authToggleBtn.textContent = t('signOut');
      authCard.classList.add('hidden');
    } else {
      activeUserLabel.textContent = t('guest');
      authToggleBtn.textContent = t('localSession');
    }
  }

  authToggleBtn.addEventListener('click', () => {
    const saved = localStorage.getItem(STORAGE_USER_KEY);
    if (saved) {
      localStorage.removeItem(STORAGE_USER_KEY);
      refreshUserUi();
    } else {
      authCard.classList.toggle('hidden');
    }
  });

  loginSubmitBtn.addEventListener('click', () => {
    const identifier = (loginIdentifier.value || '').trim();
    if (!identifier) return;
    const displayName = (loginDisplayName.value || '').trim() || identifier.split('@')[0];
    localStorage.setItem(STORAGE_USER_KEY, JSON.stringify({ identifier, displayName }));
    refreshUserUi();
  });
  applyTranslations();

  // --- Direct 1-Click GitHub Releases APK Link (apk-link.js upgrades/falls back automatically) ---
  const apkDownloadLink = document.getElementById('apkDownloadLink');
  if (apkDownloadLink && !apkDownloadLink.getAttribute('href')) {
    apkDownloadLink.href = DIRECT_APK_URL;
    apkDownloadLink.setAttribute('download', 'BlowUpStudio.apk');
    apkDownloadLink.target = '_blank';
    apkDownloadLink.rel = 'noopener noreferrer';
  }

  // --- Interactive Tabs & Deep-Link Route Mapping ---
  const tabButtons = Array.from(document.querySelectorAll('.tab-btn'));
  const tabPanels = Array.from(document.querySelectorAll('.tab-panel'));

  function activateTab(tabId) {
    tabButtons.forEach((btn) => {
      btn.classList.toggle('active', btn.dataset.tab === tabId);
    });
    tabPanels.forEach((panel) => {
      panel.classList.toggle('hidden', panel.id !== `tab-${tabId}`);
    });
  }

  tabButtons.forEach((btn) => {
    btn.addEventListener('click', () => activateTab(btn.dataset.tab));
  });

  const params = new URLSearchParams(window.location.search);
  const queryTab = (params.get('tab') || '').toLowerCase();
  const path = window.location.pathname.toLowerCase();
  if (queryTab === 'growth' || path.includes('croissance') || path.includes('growth')) activateTab('growth');
  else if (queryTab === 'scripts' || path.includes('script')) activateTab('scripts');
  else if (queryTab === 'seo' || path.includes('seo')) activateTab('seo');
  else activateTab('prompter');

  // --- 3-Slide Interactive Feature Tour ---
  const tourSlidesByLang = {
    fr: [
      {
        badge: '1 / 3 • Création Vidéo',
        title: 'Timelines jusqu’à 10 minutes',
        body: 'Découpe tes vidéos longues en séquences rythmées de 30 à 50 secondes pour éviter le décrochage et envoyer le script directement dans le prompteur.'
      },
      {
        badge: '2 / 3 • Croissance & SEO',
        title: 'Audit TikTok, YouTube, Instagram & Facebook',
        body: 'Visualise ton plan Avant / Après BlowUp Studio, simule ta croissance à 7, 30 et 90 jours et génère ton aperçu Google SERP.'
      },
      {
        badge: '3 / 3 • Prompteur & Capture HD/4K/8K',
        title: 'Filme en 1 prise sur Web ou Android',
        body: 'Sélectionne ta caméra, active le défilement miroir et enregistre jusqu’à 10 minutes en haute résolution, puis exporte ton fichier vidéo.'
      }
    ],
    en: [
      {
        badge: '1 / 3 • Video Creation',
        title: 'Timelines up to 10 minutes',
        body: 'Split long-form videos into fast-paced 30–50s segments to keep retention high and send scripts straight to your teleprompter.'
      },
      {
        badge: '2 / 3 • Growth & SEO',
        title: 'TikTok, YouTube, Instagram & Facebook Audit',
        body: 'Compare Before / After BlowUp Studio positioning, simulate 7/30/90-day growth, and preview your Google SERP metadata.'
      },
      {
        badge: '3 / 3 • Prompter & HD/4K/8K Capture',
        title: 'Film in 1 take on Web or Android',
        body: 'Choose your camera, turn on mirror mode, and record up to 10 minutes in crisp quality with clean local export.'
      }
    ]
  };
  let tourIndex = 0;
  const tourModal = document.getElementById('tourModal');
  const openTourBtn = document.getElementById('openTourBtn');
  const closeTourBtn = document.getElementById('closeTourBtn');
  const nextTourBtn = document.getElementById('nextTourBtn');
  const tourStepBadge = document.getElementById('tourStepBadge');
  const tourTitle = document.getElementById('tourTitle');
  const tourBody = document.getElementById('tourBody');

  function renderTour() {
    const slides = tourSlidesByLang[currentLang] || tourSlidesByLang.fr;
    const s = slides[tourIndex];
    tourStepBadge.textContent = s.badge;
    tourTitle.textContent = s.title;
    tourBody.textContent = s.body;
    nextTourBtn.textContent = tourIndex === slides.length - 1 ? t('finishBtn') : t('nextBtn');
  }

  openTourBtn.addEventListener('click', () => {
    tourIndex = 0;
    renderTour();
    tourModal.classList.remove('hidden');
  });
  closeTourBtn.addEventListener('click', () => tourModal.classList.add('hidden'));
  nextTourBtn.addEventListener('click', () => {
    const slides = tourSlidesByLang[currentLang] || tourSlidesByLang.fr;
    if (tourIndex < slides.length - 1) {
      tourIndex += 1;
      renderTour();
    } else {
      tourModal.classList.add('hidden');
    }
  });

  // --- Camera MediaDevices + MediaRecorder (8K/4K/1080p & 10-min Capture) ---
  const cameraSelect = document.getElementById('cameraSelect');
  const qualitySelect = document.getElementById('qualitySelect');
  const maxDurationSelect = document.getElementById('maxDurationSelect');
  const cameraPreview = document.getElementById('cameraPreview');
  const captureCanvas = document.getElementById('captureCanvas');
  const cameraStatusBanner = document.getElementById('cameraStatusBanner');
  const streamTelemetryText = document.getElementById('streamTelemetryText');
  const recordTimerText = document.getElementById('recordTimerText');
  const codecBadge = document.getElementById('codecBadge');
  const startCameraBtn = document.getElementById('startCameraBtn');
  const recordBtn = document.getElementById('recordBtn');
  const snapshotBtn = document.getElementById('snapshotBtn');
  const scrollToggleBtn = document.getElementById('scrollToggleBtn');
  const mirrorBtn = document.getElementById('mirrorBtn');
  const scrollSpeedRange = document.getElementById('scrollSpeedRange');
  const scrollSpeedVal = document.getElementById('scrollSpeedVal');
  const fontSizeRange = document.getElementById('fontSizeRange');
  const fontSizeVal = document.getElementById('fontSizeVal');
  const prompterOverlay = document.getElementById('prompterOverlay');
  const prompterTextInput = document.getElementById('prompterTextInput');
  const recordedOutputCard = document.getElementById('recordedOutputCard');
  const recordedSummaryText = document.getElementById('recordedSummaryText');
  const downloadRecordedLink = document.getElementById('downloadRecordedLink');

  prompterTextInput.value = prompterOverlay.textContent;
  prompterTextInput.addEventListener('input', () => {
    prompterOverlay.textContent = prompterTextInput.value;
  });

  let currentStream = null;
  let mediaRecorder = null;
  let recordedChunks = [];
  let recordTimerInterval = null;
  let recordStartedAt = 0;
  let scrollInterval = null;
  let isMirrored = false;

  function showCameraBanner(message, type = 'warn') {
    cameraStatusBanner.textContent = message;
    cameraStatusBanner.classList.remove('hidden', 'error', 'ok');
    if (type === 'error') cameraStatusBanner.classList.add('error');
    else if (type === 'ok') cameraStatusBanner.classList.add('ok');
  }

  function hideCameraBanner() {
    cameraStatusBanner.classList.add('hidden');
  }

  function stopCurrentStream() {
    if (currentStream) {
      currentStream.getTracks().forEach((track) => track.stop());
      currentStream = null;
    }
    if (cameraPreview.srcObject) {
      cameraPreview.srcObject = null;
    }
  }

  function pickBestMimeType() {
    if (typeof MediaRecorder === 'undefined') return '';
    const candidates = [
      'video/webm;codecs=vp9,opus',
      'video/webm;codecs=vp8,opus',
      'video/webm',
      'video/mp4;codecs=avc1,mp4a.40.2',
      'video/mp4'
    ];
    for (const mime of candidates) {
      if (MediaRecorder.isTypeSupported(mime)) return mime;
    }
    return '';
  }

  const bestMime = pickBestMimeType();
  codecBadge.textContent = bestMime ? bestMime.split(';')[0].toUpperCase() : 'MediaRecorder indispo';

  async function refreshCameraList() {
    if (!navigator.mediaDevices || !navigator.mediaDevices.enumerateDevices) return;
    const devices = await navigator.mediaDevices.enumerateDevices();
    const videoInputs = devices.filter((d) => d.kind === 'videoinput');
    const prev = cameraSelect.value;
    cameraSelect.innerHTML = '';
    if (videoInputs.length === 0) {
      const opt = document.createElement('option');
      opt.value = '';
      opt.textContent = 'Caméra par défaut (user/environment)';
      cameraSelect.appendChild(opt);
      return;
    }
    videoInputs.forEach((dev, idx) => {
      const opt = document.createElement('option');
      opt.value = dev.deviceId;
      opt.textContent = dev.label || `Caméra #${idx + 1}`;
      cameraSelect.appendChild(opt);
    });
    if (prev && videoInputs.some((v) => v.deviceId === prev)) {
      cameraSelect.value = prev;
    }
  }

  function buildVideoConstraints() {
    const preset = qualitySelect.value;
    const targetDims = {
      '8k': { width: { ideal: 7680 }, height: { ideal: 4320 } },
      '4k': { width: { ideal: 3840 }, height: { ideal: 2160 } },
      '1080p': { width: { ideal: 1920 }, height: { ideal: 1080 } },
      auto: { width: { ideal: 3840 }, height: { ideal: 2160 } }
    }[preset] || { width: { ideal: 1920 }, height: { ideal: 1080 } };

    const deviceId = cameraSelect.value;
    return {
      ...targetDims,
      frameRate: { ideal: 60 },
      ...(deviceId ? { deviceId: { ideal: deviceId } } : { facingMode: { ideal: 'user' } })
    };
  }

  async function initCameraStream() {
    if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
      showCameraBanner('API MediaDevices indisponible dans ce navigateur (HTTPS requis).', 'error');
      return;
    }
    hideCameraBanner();
    stopCurrentStream();

    const videoTarget = buildVideoConstraints();
    const attempts = [
      { constraints: { video: videoTarget, audio: true }, label: 'requested-av', hasAudio: true },
      { constraints: { video: videoTarget, audio: false }, label: 'requested-video-only', hasAudio: false },
      { constraints: { video: { facingMode: { ideal: 'user' } }, audio: true }, label: 'basic-av', hasAudio: true },
      { constraints: { video: { facingMode: { ideal: 'user' } }, audio: false }, label: 'basic-video-only', hasAudio: false },
      { constraints: { video: true, audio: false }, label: 'minimal-video-only', hasAudio: false }
    ];

    let stream = null;
    let usedAttempt = null;
    let lastError = null;

    for (const attempt of attempts) {
      try {
        stream = await navigator.mediaDevices.getUserMedia(attempt.constraints);
        usedAttempt = attempt;
        break;
      } catch (err) {
        lastError = err;
      }
    }

    if (!stream || !usedAttempt) {
      const errName = lastError ? lastError.name : '';
      if (errName === 'NotAllowedError' || errName === 'PermissionDeniedError') {
        showCameraBanner('Permission caméra refusée. Autorise l’accès caméra dans les réglages de ton navigateur.', 'error');
      } else if (errName === 'NotFoundError' || errName === 'DevicesNotFoundError') {
        showCameraBanner('Aucune caméra détectée sur cet appareil ou ce navigateur.', 'error');
      } else if (errName === 'NotReadableError' || errName === 'TrackStartError') {
        showCameraBanner('Caméra déjà utilisée par une autre application ou onglet.', 'error');
      } else {
        showCameraBanner(`Impossible d’ouvrir la caméra : ${lastError ? lastError.message : 'erreur inconnue'}`, 'error');
      }
      return;
    }

    try {
      currentStream = stream;
      cameraPreview.playsInline = true;
      cameraPreview.muted = true;
      cameraPreview.srcObject = stream;

      await new Promise((resolve) => {
        if (cameraPreview.readyState >= 1) resolve();
        else cameraPreview.addEventListener('loadedmetadata', resolve, { once: true });
      });
      await cameraPreview.play();

      const track = stream.getVideoTracks()[0];
      const settings = track ? track.getSettings() : {};
      const actualW = cameraPreview.videoWidth || settings.width || 1280;
      const actualH = cameraPreview.videoHeight || settings.height || 720;
      const actualFps = settings.frameRate ? Math.round(settings.frameRate) : 30;
      const hasAudioTrack = stream.getAudioTracks().length > 0;

      // Sync offscreen canvas dimensions strictly with actual stream metadata
      captureCanvas.width = actualW;
      captureCanvas.height = actualH;

      streamTelemetryText.textContent = `${actualW}×${actualH} @ ${actualFps} fps${hasAudioTrack ? '' : ' • Sans micro'}`;
      if (!hasAudioTrack) {
        showCameraBanner('Caméra active sans microphone (micro absent ou refusé). La vidéo sera filmée sans son.', 'warn');
      } else if (usedAttempt.label !== 'requested-av') {
        showCameraBanner(`Résolution demandée non supportée : bascule automatique en ${actualW}×${actualH}.`, 'warn');
      } else if ((qualitySelect.value === '8k' || qualitySelect.value === 'auto') && actualW < 7680) {
        showCameraBanner(`Flux actif en ${actualW}×${actualH} (capteur/navigateur plafonné sous la 8K).`, 'warn');
      }
      recordBtn.disabled = false;
      snapshotBtn.disabled = false;
      await refreshCameraList();
    } catch (playErr) {
      showCameraBanner(`Erreur d’affichage caméra : ${playErr.message}`, 'error');
    }
  }

  startCameraBtn.addEventListener('click', initCameraStream);
  cameraSelect.addEventListener('change', () => {
    if (currentStream) initCameraStream();
  });
  qualitySelect.addEventListener('change', () => {
    if (currentStream) initCameraStream();
  });

  function formatSec(sec) {
    const s = Math.max(0, Math.floor(sec));
    const m = Math.floor(s / 60);
    const r = s % 60;
    return `${String(m).padStart(2, '0')}:${String(r).padStart(2, '0')}`;
  }

  recordBtn.addEventListener('click', () => {
    if (!currentStream) return;
    if (mediaRecorder && mediaRecorder.state === 'recording') {
      mediaRecorder.stop();
      return;
    }

    recordedChunks = [];
    const options = bestMime ? { mimeType: bestMime, videoBitsPerSecond: 12_000_000 } : {};
    mediaRecorder = new MediaRecorder(currentStream, options);

    mediaRecorder.ondataavailable = (ev) => {
      if (ev.data && ev.data.size > 0) recordedChunks.push(ev.data);
    };

    mediaRecorder.onstop = () => {
      clearInterval(recordTimerInterval);
      recordBtn.textContent = t('recordBtn');
      const mimeUsed = mediaRecorder.mimeType || bestMime || 'video/webm';
      const ext = mimeUsed.includes('mp4') ? 'mp4' : 'webm';
      const blob = new Blob(recordedChunks, { type: mimeUsed });
      const url = URL.createObjectURL(blob);
      const mb = (blob.size / (1024 * 1024)).toFixed(1);
      downloadRecordedLink.href = url;
      downloadRecordedLink.download = `BlowUp_Capture_${Date.now()}.${ext}`;
      recordedSummaryText.textContent = currentLang === 'en'
        ? `Recording ready (${mb} MB • ${mimeUsed.split(';')[0]})`
        : `Capture terminée (${mb} Mo • ${mimeUsed.split(';')[0]})`;
      recordedOutputCard.classList.remove('hidden');
    };

    const maxSec = Number(maxDurationSelect.value) || 600;
    recordStartedAt = Date.now();
    recordedOutputCard.classList.add('hidden');
    mediaRecorder.start(2000);
    recordBtn.textContent = t('stopBtn');

    recordTimerInterval = setInterval(() => {
      const elapsedSec = (Date.now() - recordStartedAt) / 1000;
      recordTimerText.textContent = `${formatSec(elapsedSec)} / ${formatSec(maxSec)}`;
      if (elapsedSec >= maxSec && mediaRecorder && mediaRecorder.state === 'recording') {
        mediaRecorder.stop();
      }
    }, 500);
  });

  snapshotBtn.addEventListener('click', () => {
    if (!currentStream || !cameraPreview.videoWidth) return;
    captureCanvas.width = cameraPreview.videoWidth;
    captureCanvas.height = cameraPreview.videoHeight;
    const ctx = captureCanvas.getContext('2d');
    ctx.drawImage(cameraPreview, 0, 0, captureCanvas.width, captureCanvas.height);
    const link = document.createElement('a');
    link.download = `BlowUp_Frame_${captureCanvas.width}x${captureCanvas.height}.png`;
    link.href = captureCanvas.toDataURL('image/png');
    link.click();
  });

  scrollSpeedRange.addEventListener('input', () => {
    scrollSpeedVal.textContent = `${Number(scrollSpeedRange.value).toFixed(1)}x`;
  });
  fontSizeRange.addEventListener('input', () => {
    fontSizeVal.textContent = `${fontSizeRange.value}px`;
    prompterOverlay.style.fontSize = `${fontSizeRange.value}px`;
  });
  mirrorBtn.addEventListener('click', () => {
    isMirrored = !isMirrored;
    prompterOverlay.classList.toggle('mirrored', isMirrored);
    mirrorBtn.textContent = isMirrored ? 'Miroir ON' : 'Miroir OFF';
  });
  scrollToggleBtn.addEventListener('click', () => {
    if (scrollInterval) {
      clearInterval(scrollInterval);
      scrollInterval = null;
      scrollToggleBtn.textContent = t('scrollBtn');
    } else {
      scrollInterval = setInterval(() => {
        prompterOverlay.scrollTop += Number(scrollSpeedRange.value) * 1.1;
      }, 30);
      scrollToggleBtn.textContent = t('pauseScrollBtn');
    }
  });
  refreshCameraList();

  // --- Multi-Platform Growth Audit & Projections ---
  const auditPlatform = document.getElementById('auditPlatform');
  const auditHandle = document.getElementById('auditHandle');
  const auditFollowers = document.getElementById('auditFollowers');
  const auditAvgViews = document.getElementById('auditAvgViews');
  const auditCadence = document.getElementById('auditCadence');
  const auditDiscipline = document.getElementById('auditDiscipline');
  const disciplineVal = document.getElementById('disciplineVal');
  const runAuditBtn = document.getElementById('runAuditBtn');
  const loadDemoAuditBtn = document.getElementById('loadDemoAuditBtn');
  const beforeList = document.getElementById('beforeList');
  const afterList = document.getElementById('afterList');
  const projectionTableBody = document.getElementById('projectionTableBody');

  const PLATFORM_FACTORS = {
    TIKTOK: { label: 'TikTok', conv: 0.014, before: ['Accroches de 3s trop lentes', 'Rythme irrégulier (< 3/sem)'], after: ['Hook visuel + texte choc en 1,8s', 'Cadence structurée + boucles de rétention'] },
    YOUTUBE: { label: 'YouTube', conv: 0.011, before: ['Titres peu clairs (faible CTR)', 'Pas de passerelle Shorts → Vidéo longue'], after: ['Titres SERP + miniatures contrastées', 'Séquences 3–10 min orientées Watch Time'] },
    INSTAGRAM: { label: 'Instagram', conv: 0.012, before: ['Faibles sauvegardes et partages DM', 'Manque de carrousels éducatifs'], after: ['Reels d’acquisition + carrousels mémorisables', 'Appels au partage ciblés'] },
    FACEBOOK: { label: 'Facebook', conv: 0.009, before: ['Portée organique limitée', 'Vidéos trop courtes sans débat'], after: ['Vidéos natives 1–4 min orientées partages', 'Questions d’ouverture communautaires'] }
  };

  function formatCompact(num) {
    if (num >= 1_000_000) return `${(num / 1_000_000).toFixed(1)}M`;
    if (num >= 1_000) return `${(num / 1_000).toFixed(1)}k`;
    return String(Math.round(num));
  }

  function renderGrowthAudit() {
    const platKey = auditPlatform.value;
    const plat = PLATFORM_FACTORS[platKey] || PLATFORM_FACTORS.TIKTOK;
    const followers = Math.max(0, Number(auditFollowers.value) || 0);
    const avgViews = Math.max(100, Number(auditAvgViews.value) || 500);
    const cadence = Math.max(1, Number(auditCadence.value) || 5);
    const discipline = Number(auditDiscipline.value) / 100;
    disciplineVal.textContent = `${auditDiscipline.value}%`;

    beforeList.innerHTML = '';
    [
      `Compte ${auditHandle.value || '@createur'} (${plat.label}) — ${formatCompact(followers)} abos / ${formatCompact(avgViews)} vues moy.`,
      ...plat.before,
      'Aucune projection chiffrée de vitesse d’acquisition'
    ].forEach((txt) => {
      const li = document.createElement('li');
      li.textContent = txt;
      beforeList.appendChild(li);
    });

    afterList.innerHTML = '';
    [
      `Cadence optimisée à ${cadence} publications/semaine (exécution ${auditDiscipline.value}%)`,
      ...plat.after,
      'Scripts chronométrés + export MP4 propre & SEO SERP activé'
    ].forEach((txt) => {
      const li = document.createElement('li');
      li.textContent = txt;
      afterList.appendChild(li);
    });

    const scenarios = [
      { name: 'Conservateur', lift: 1.0 + 0.25 * discipline, growthW: 0.03 },
      { name: 'Réaliste', lift: 1.15 + 0.55 * discipline, growthW: 0.065 },
      { name: 'Dynamique', lift: 1.35 + 0.95 * discipline, growthW: 0.11 }
    ];

    projectionTableBody.innerHTML = '';
    scenarios.forEach((sc) => {
      const calcHorizon = (days) => {
        const weeks = days / 7;
        const posts = cadence * weeks;
        const viewsPerPost = avgViews * sc.lift * Math.pow(1 + sc.growthW, Math.min(weeks, 13) * 0.45);
        const totalViews = posts * viewsPerPost;
        const gainedFollowers = totalViews * plat.conv * (0.7 + 0.45 * discipline);
        return { views: totalViews, abos: gainedFollowers };
      };
      const d7 = calcHorizon(7);
      const d30 = calcHorizon(30);
      const d90 = calcHorizon(90);

      const tr = document.createElement('tr');
      tr.innerHTML = `
        <td><strong>${sc.name}</strong></td>
        <td>+${formatCompact(d7.views)} vues • +${formatCompact(d7.abos)} abos</td>
        <td>${formatCompact(d7.views)} / +${formatCompact(d7.abos)}</td>
        <td>${formatCompact(d30.views)} / +${formatCompact(d30.abos)}</td>
        <td>${formatCompact(d90.views)} / +${formatCompact(d90.abos)}</td>
      `;
      projectionTableBody.appendChild(tr);
    });
  }

  loadDemoAuditBtn.addEventListener('click', () => {
    auditPlatform.value = 'TIKTOK';
    auditHandle.value = '@exemple.viral';
    auditFollowers.value = '4200';
    auditAvgViews.value = '1850';
    auditCadence.value = '5';
    auditDiscipline.value = '80';
    renderGrowthAudit();
  });
  runAuditBtn.addEventListener('click', renderGrowthAudit);
  auditDiscipline.addEventListener('input', renderGrowthAudit);
  renderGrowthAudit();

  // --- 10-Min Timeline Script Planner ---
  const scriptTopic = document.getElementById('scriptTopic');
  const scriptPlatform = document.getElementById('scriptPlatform');
  const scriptDuration = document.getElementById('scriptDuration');
  const buildTimelineBtn = document.getElementById('buildTimelineBtn');
  const sendToPrompterBtn = document.getElementById('sendToPrompterBtn');
  const timelineOutput = document.getElementById('timelineOutput');
  let generatedTimelineText = '';

  function buildTimeline() {
    const topic = (scriptTopic.value || 'Ton sujet vidéo').trim();
    const plat = scriptPlatform.value;
    const totalSec = Number(scriptDuration.value) || 60;
    const seqCount = totalSec <= 60 ? 3 : totalSec <= 180 ? 5 : totalSec <= 300 ? 8 : 12;
    const perSeqSec = Math.round(totalSec / seqCount);

    const blocks = [];
    for (let i = 1; i <= seqCount; i++) {
      const role = i === 1
        ? 'Hook d’ouverture (3s)'
        : i === seqCount
          ? 'Synthèse & Appel à l’action'
          : `Séquence clé #${i - 1}`;
      const line = i === 1
        ? `Arrête de scroller : voici la méthode exacte sur "${topic}" pour ${plat}.`
        : i === seqCount
          ? `Enregistre cette vidéo et abonne-toi pour appliquer la suite dès aujourd'hui.`
          : `Point #${i - 1} : montre un exemple concret en changeant d’angle caméra pour relancer la rétention.`;
      blocks.push({ index: i, role, sec: perSeqSec, line });
    }

    timelineOutput.innerHTML = '';
    generatedTimelineText = blocks
      .map((b) => `[Plan ${b.index} • ${b.sec}s — ${b.role}]\n${b.line}`)
      .join('\n\n');

    blocks.forEach((b) => {
      const el = document.createElement('div');
      el.className = 'serp-box';
      const titleEl = document.createElement('strong');
      titleEl.textContent = `Plan ${b.index} (${b.sec}s) — ${b.role}`;
      const bodyEl = document.createElement('p');
      bodyEl.style.margin = '6px 0 0';
      bodyEl.style.color = 'var(--text-muted)';
      bodyEl.textContent = b.line;
      el.appendChild(titleEl);
      el.appendChild(bodyEl);
      timelineOutput.appendChild(el);
    });
  }

  buildTimelineBtn.addEventListener('click', buildTimeline);
  sendToPrompterBtn.addEventListener('click', () => {
    if (!generatedTimelineText) buildTimeline();
    prompterOverlay.textContent = generatedTimelineText;
    prompterTextInput.value = generatedTimelineText;
    activateTab('prompter');
  });
  buildTimeline();

  // --- SEO & Google SERP Simulator ---
  const serpTitleInput = document.getElementById('serpTitleInput');
  const serpDomainInput = document.getElementById('serpDomainInput');
  const serpDescInput = document.getElementById('serpDescInput');
  const serpPreviewUrl = document.getElementById('serpPreviewUrl');
  const serpPreviewTitle = document.getElementById('serpPreviewTitle');
  const serpPreviewDesc = document.getElementById('serpPreviewDesc');
  const copyJsonLdBtn = document.getElementById('copyJsonLdBtn');

  function updateSerpPreview() {
    const dom = (serpDomainInput.value || 'blowup-studio.onrender.com').replace(/^https?:\/\//, '').split('/')[0];
    serpPreviewUrl.textContent = `https://${dom} › studio-createur-ia`;
    serpPreviewTitle.textContent = (serpTitleInput.value || '').slice(0, 60);
    serpPreviewDesc.textContent = (serpDescInput.value || '').slice(0, 160);
  }
  [serpTitleInput, serpDomainInput, serpDescInput].forEach((el) => el.addEventListener('input', updateSerpPreview));

  copyJsonLdBtn.addEventListener('click', async () => {
    const dom = (serpDomainInput.value || 'blowup-studio.onrender.com').replace(/^https?:\/\//, '').split('/')[0];
    const jsonLd = JSON.stringify({
      '@context': 'https://schema.org',
      '@type': 'VideoObject',
      name: serpTitleInput.value,
      description: serpDescInput.value,
      publisher: { '@type': 'Organization', name: 'BlowUp Studio', url: `https://${dom}/` }
    }, null, 2);
    await navigator.clipboard.writeText(`<script type="application/ld+json">\n${jsonLd}\n</script>`);
    copyJsonLdBtn.textContent = 'JSON-LD copié !';
    setTimeout(() => { copyJsonLdBtn.textContent = 'Copier JSON-LD VideoObject'; }, 2000);
  });
})();
