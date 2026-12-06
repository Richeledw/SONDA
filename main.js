(() => {
  "use strict";

  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const clamp = (v, a, b) => Math.min(b, Math.max(a, v));
  const reduced = matchMedia("(prefers-reduced-motion: reduce)").matches;

  /* ---------------- detección automática de idioma por país (GeoIP) + navegador ---------------- */
  const dicts = window.SONDA_I18N || {};
  let activeLang = "es";
  let releaseState = {
    tag: "v1.0.1",
    sizeMb: "5.5",
    fileName: "SONDA-1.0.1.apk",
  };

  const COUNTRY_TO_LANG = {
    ES: "es", MX: "es", CO: "es", AR: "es", CL: "es", PE: "es", VE: "es",
    EC: "es", GT: "es", CU: "es", BO: "es", DO: "es", HN: "es", PY: "es",
    SV: "es", NI: "es", CR: "es", PA: "es", UY: "es", PR: "es", GQ: "es",
    BR: "pt", PT: "pt", AO: "pt", MZ: "pt", CV: "pt", GW: "pt", ST: "pt", TL: "pt",
    FR: "fr", BE: "fr", MC: "fr", LU: "fr", SN: "fr", CI: "fr", CM: "fr",
    MG: "fr", ML: "fr", NE: "fr", BF: "fr", TG: "fr", BJ: "fr", CG: "fr",
    CD: "fr", GA: "fr", GN: "fr",
    DE: "de", AT: "de", CH: "de", LI: "de",
  };

  function detectBrowserLang() {
    const prefs = navigator.languages && navigator.languages.length
      ? navigator.languages
      : [navigator.language || "es"];
    for (const raw of prefs) {
      const code = String(raw).toLowerCase().split("-")[0];
      if (dicts[code]) return code;
    }
    return dicts.en ? "en" : "es";
  }

  function renderReleaseText(dict) {
    const heroVer = $("#hero-ver");
    const dlVerMeta = $("#dl-ver-meta");
    const dlApkBtn = $("#dl-apk-btn");
    const dlApkSize = $("#dl-apk-size");
    if (heroVer && dict.hero_ver_tpl) {
      heroVer.textContent = dict.hero_ver_tpl.replace("{tag}", releaseState.tag);
    }
    if (dlVerMeta && dict.dl_ver_tpl) {
      dlVerMeta.textContent = dict.dl_ver_tpl
        .replace("{tag}", releaseState.tag)
        .replace("{size}", releaseState.sizeMb);
    }
    if (dlApkBtn && dict.dl_btn_tpl) {
      dlApkBtn.textContent = dict.dl_btn_tpl.replace("{file}", releaseState.fileName);
    }
    if (dlApkSize && dict.dl_apk_size_tpl) {
      dlApkSize.textContent = dict.dl_apk_size_tpl.replace("{size}", releaseState.sizeMb);
    }
  }

  function applyLanguage(lang, animateHero = false) {
    const dict = dicts[lang] || dicts.es;
    if (!dict || lang === activeLang && !animateHero) return;
    activeLang = lang;
    document.documentElement.lang = lang;
    if (dict.page_title) document.title = dict.page_title;
    const metaDesc = $('meta[name="description"]');
    if (metaDesc && dict.meta_desc) metaDesc.setAttribute("content", dict.meta_desc);

    $$("[data-i18n]").forEach((el) => {
      const key = el.getAttribute("data-i18n");
      if (dict[key] !== undefined) el.textContent = dict[key];
    });
    $$("[data-i18n-html]").forEach((el) => {
      const key = el.getAttribute("data-i18n-html");
      if (dict[key] !== undefined) el.innerHTML = dict[key];
    });

    renderReleaseText(dict);

    if (!animateHero) {
      $$(".hero__title .kw").forEach((w) => w.style.setProperty("--p", "1.2"));
    }
  }

  async function detectRegionAndApply() {
    applyLanguage(detectBrowserLang(), true);
    try {
      const ctrl = new AbortController();
      const timer = setTimeout(() => ctrl.abort(), 2000);
      const res = await fetch("https://api.country.is/", { signal: ctrl.signal });
      clearTimeout(timer);
      if (res.ok) {
        const data = await res.json();
        const cc = String(data.country || "").toUpperCase();
        if (cc) {
          const regionLang = COUNTRY_TO_LANG[cc] || "en";
          if (dicts[regionLang] && regionLang !== activeLang) {
            applyLanguage(regionLang, false);
          }
        }
      }
    } catch {
      /* si GeoIP falla o está bloqueado, se mantiene el idioma del navegador */
    }
  }

  detectRegionAndApply();

  /* ---------------- smooth scroll (Lenis, igual que ytm-rs) ---------------- */
  let lenis = null;
  if (!reduced && window.Lenis) {
    lenis = new Lenis({ lerp: 0.11, wheelMultiplier: 1 });
    const raf = (t) => {
      lenis.raf(t);
      requestAnimationFrame(raf);
    };
    requestAnimationFrame(raf);
  }

  $$('a[href^="#"]').forEach((a) => {
    a.addEventListener("click", (e) => {
      const id = a.getAttribute("href");
      const el = id && id.length > 1 ? $(id) : null;
      if (!el && id !== "#top") return;
      e.preventDefault();
      if (lenis) {
        lenis.scrollTo(id === "#top" ? 0 : el, { offset: -70, duration: 1.4 });
      } else {
        (el || document.body).scrollIntoView({ behavior: reduced ? "auto" : "smooth" });
      }
      history.replaceState(null, "", id);
    });
  });

  /* ---------------- scroll & nav ---------------- */
  const nav = $("#nav");
  const frame = $("[data-scrollframe]");
  const device = $("[data-device]");

  const onScroll = () => {
    nav?.classList.toggle("is-scrolled", scrollY > 24);
    if (frame && device && !reduced && innerWidth > 700) {
      const r = frame.getBoundingClientRect();
      const p = clamp((innerHeight - r.top) / (innerHeight * 1.15), 0, 1);
      const e = 1 - Math.pow(1 - p, 2);
      device.style.setProperty("--rot", `${(22 * (1 - e)).toFixed(2)}deg`);
      device.style.setProperty("--scale", (1.04 - 0.04 * e).toFixed(4));
    }
  };
  if (lenis) lenis.on("scroll", onScroll);
  else addEventListener("scroll", onScroll, { passive: true });
  addEventListener("resize", onScroll);
  onScroll();

  /* ---------------- hero karaoke headline ---------------- */
  const kws = $$(".hero__title .kw");
  if (reduced) {
    kws.forEach((w) => w.style.setProperty("--p", 1.2));
  } else {
    const per = 320;
    const start = performance.now() + 300;
    const step = (now) => {
      let done = true;
      kws.forEach((w, i) => {
        const p = clamp((now - start - i * per) / (per * 1.15), 0, 1.2);
        if (p < 1.2) done = false;
        w.style.setProperty("--p", p.toFixed(3));
      });
      if (!done) requestAnimationFrame(step);
    };
    requestAnimationFrame(step);
  }

  /* ---------------- fondo con cambio suave de colores ---------------- */
  function startAmbientCanvas(canvas, alpha = 1) {
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    const resize = () => {
      canvas.width = Math.max(320, Math.floor(innerWidth / 4));
      canvas.height = Math.max(240, Math.floor(innerHeight / 4));
    };
    resize();
    addEventListener("resize", resize);

    // Paletas que se interpolan suavemente con el tiempo y el scroll
    const palettes = [
      [[210, 22, 52], [185, 78, 12], [95, 16, 68]],
      [[170, 28, 110], [74, 65, 220], [22, 110, 145]],
      [[20, 145, 130], [55, 70, 210], [150, 32, 95]],
      [[205, 65, 20], [180, 20, 75], [60, 35, 145]],
    ];

    const lerp = (a, b, t) => a + (b - a) * t;
    const draw = (t) => {
      const w = canvas.width;
      const h = canvas.height;
      const sec = t * 0.00014;
      const scrollBoost = (scrollY / Math.max(1, document.body.scrollHeight - innerHeight)) * 1.5;
      const phase = (sec + scrollBoost) % palettes.length;
      const idx = Math.floor(phase);
      const next = (idx + 1) % palettes.length;
      const frac = phase - idx;

      ctx.fillStyle = "#0b0707";
      ctx.fillRect(0, 0, w, h);

      const blobs = [
        { x: 0.25 + Math.sin(t * 0.0003) * 0.08, y: 0.28 + Math.cos(t * 0.00025) * 0.08, r: 0.58 },
        { x: 0.78 + Math.cos(t * 0.00027) * 0.08, y: 0.30 + Math.sin(t * 0.00022) * 0.07, r: 0.52 },
        { x: 0.52 + Math.sin(t * 0.0002) * 0.1, y: 0.80 + Math.cos(t * 0.00024) * 0.06, r: 0.55 },
      ];

      blobs.forEach((b, i) => {
        const c1 = palettes[idx][i];
        const c2 = palettes[next][i];
        const r = Math.round(lerp(c1[0], c2[0], frac));
        const g = Math.round(lerp(c1[1], c2[1], frac));
        const bl = Math.round(lerp(c1[2], c2[2], frac));
        const grad = ctx.createRadialGradient(b.x * w, b.y * h, 0, b.x * w, b.y * h, b.r * Math.max(w, h));
        grad.addColorStop(0, `rgba(${r},${g},${bl},${0.72 * alpha})`);
        grad.addColorStop(1, "rgba(0,0,0,0)");
        ctx.fillStyle = grad;
        ctx.fillRect(0, 0, w, h);
      });

      if (dotGrid && canvas.id === "ambient-canvas") {
        const c1 = palettes[idx][0], c2 = palettes[next][0];
        const a1 = palettes[idx][1], a2 = palettes[next][1];
        const br = lerp(c1[0], c2[0], frac) / 255;
        const bg = lerp(c1[1], c2[1], frac) / 255;
        const bb = lerp(c1[2], c2[2], frac) / 255;
        const ar = Math.min(1, lerp(a1[0], a2[0], frac) / 255 + 0.35);
        const ag = Math.min(1, lerp(a1[1], a2[1], frac) / 255 + 0.35);
        const ab = Math.min(1, lerp(a1[2], a2[2], frac) / 255 + 0.35);
        dotGrid.setColors([br, bg, bb], [ar, ag, ab]);
      }

      if (!reduced) requestAnimationFrame(draw);
    };
    requestAnimationFrame(draw);
  }

  const dotGrid = window.initSondaDotGrid?.($("#dot-grid-canvas"), {
    opacity: 0.11,
    dotSize: 2.6,
    gap: 26,
    proximity: 165,
    swell: 0.9,
    glow: 0.45,
    fade: 0.22,
  });
  const heroBg = $("#hero-bg");
  startAmbientCanvas(heroBg, 1);
  heroBg?.classList.add("is-ready");
  startAmbientCanvas($("#ambient-canvas"), 0.8);

  /* ---------------- entrance rise ---------------- */
  const riseEls = $$(".section__head, .card, .note, .row, .dl, .faq__list, .player, .themepick, .beams, .showcase");
  if (!reduced && "IntersectionObserver" in window) {
    riseEls.forEach((el) => el.classList.add("rise"));
    const io = new IntersectionObserver((es) => es.forEach((e) => {
      if (e.isIntersecting) { e.target.classList.add("in"); io.unobserve(e.target); }
    }), { rootMargin: "0px 0px -8% 0px" });
    riseEls.forEach((el) => io.observe(el));
  }

  /* ---------------- bento glowing border ---------------- */
  $$(".card").forEach((card) => {
    card.addEventListener("pointermove", (e) => {
      const r = card.getBoundingClientRect();
      const ang = Math.atan2(e.clientY - (r.top + r.height / 2), e.clientX - (r.left + r.width / 2)) * (180 / Math.PI) + 90;
      card.style.setProperty("--start", String(ang));
      card.style.setProperty("--active", "1");
    });
    card.addEventListener("pointerleave", () => card.style.setProperty("--active", "0"));
  });

  /* ---------------- demo player & karaoke ---------------- */
  const demoCover = $("#demo-cover");
  if (demoCover) {
    const g = demoCover.getContext("2d");
    const grad = g.createLinearGradient(0, 0, 320, 320);
    grad.addColorStop(0, "#3b1730");
    grad.addColorStop(0.5, "#8c2345");
    grad.addColorStop(1, "#d97724");
    g.fillStyle = grad;
    g.fillRect(0, 0, 320, 320);
    g.fillStyle = "rgba(255,255,255,0.12)";
    g.beginPath(); g.arc(160, 145, 72, 0, Math.PI * 2); g.fill();
    g.fillStyle = "#fff";
    g.font = "800 32px Inter, sans-serif";
    g.textAlign = "center";
    g.fillText("SONDA", 160, 156);
    g.font = "500 14px Inter, sans-serif";
    g.fillStyle = "rgba(255,255,255,0.75)";
    g.fillText("LIVE LYRICS", 160, 182);
  }

  const linesData = [
    { t: 0, text: "Eran las diez de la noche, piloteaba mi nave", tr: "Ten o'clock at night, cruising in my ride" },
    { t: 4.5, text: "Era mi taxi un VolksWagen del año 68", tr: "My taxi was a '68 Volkswagen" },
    { t: 9, text: "Era un día de esos malos donde no hubo pasaje", tr: "One of those rough days with no fares" },
    { t: 14, text: "Las lentejuelas de un traje me hicieron la parada", tr: "The sequins on a dress flagged me down" },
    { t: 19, text: "Llegaba justo a la gloria en cada canción", tr: "Reaching pure glory in every single song" },
  ];

  const lyrTrack = $("#lyr-track");
  if (lyrTrack) {
    lyrTrack.innerHTML = linesData.map((l, idx) => `
      <button type="button" class="lyr${idx === 0 ? " is-active" : ""}" data-idx="${idx}">
        <span class="lyr__jp lyr__fill">${l.text}</span>
        <span class="lyr__tr">${l.tr}</span>
      </button>
    `).join("");
  }

  const playerEl = $("#demo-player");
  const playBtn = $("#play-toggle");
  const curEl = $("#player-cur");
  const fillEl = $("#player-fill");
  const progEl = $("#player-progress");
  const transBtn = $("#toggle-trans");
  playerEl?.classList.add("show-trans");

  let playing = true;
  let curTime = 1.2;
  const dur = 24;
  let lastTick = performance.now();

  const updateLyricsUI = () => {
    const buttons = $$(".lyr", lyrTrack);
    let activeIdx = 0;
    for (let i = 0; i < linesData.length; i++) {
      if (curTime >= linesData[i].t) activeIdx = i;
    }
    const startT = linesData[activeIdx].t;
    const endT = linesData[activeIdx + 1]?.t ?? dur;
    const p = clamp((curTime - startT) / Math.max(0.5, endT - startT), 0, 1);

    buttons.forEach((btn, i) => {
      btn.classList.toggle("is-active", i === activeIdx);
      btn.classList.toggle("is-past", i < activeIdx);
      btn.style.setProperty("--p", i === activeIdx ? p.toFixed(3) : i < activeIdx ? "1" : "0");
    });

    const activeBtn = buttons[activeIdx];
    if (activeBtn && lyrTrack) {
      const offset = Math.max(0, activeBtn.offsetTop - 90);
      lyrTrack.style.transform = `translateY(-${offset}px)`;
    }
    if (curEl) curEl.textContent = `0:${String(Math.floor(curTime)).padStart(2, "0")}`;
    if (fillEl) fillEl.style.width = `${(curTime / dur) * 100}%`;
  };

  const loopLyrics = (now) => {
    const dt = (now - lastTick) / 1000;
    lastTick = now;
    if (playing) {
      curTime = (curTime + dt) % dur;
      updateLyricsUI();
    }
    requestAnimationFrame(loopLyrics);
  };
  requestAnimationFrame(loopLyrics);

  playBtn?.addEventListener("click", () => {
    playing = !playing;
    playBtn.classList.toggle("is-paused", !playing);
  });

  progEl?.addEventListener("click", (e) => {
    const r = progEl.getBoundingClientRect();
    curTime = clamp((e.clientX - r.left) / r.width, 0, 1) * dur;
    updateLyricsUI();
  });

  transBtn?.addEventListener("click", () => {
    const next = transBtn.getAttribute("aria-pressed") !== "true";
    transBtn.setAttribute("aria-pressed", String(next));
    playerEl?.classList.toggle("show-trans", next);
  });

  $$(".themepick button").forEach((btn) => {
    btn.addEventListener("click", () => {
      $$(".themepick button").forEach((b) => b.setAttribute("aria-checked", "false"));
      btn.setAttribute("aria-checked", "true");
      playerEl?.setAttribute("data-theme", btn.dataset.style || "apple");
      playerEl?.style.setProperty("--accent", btn.dataset.accent || "#ff2433");
    });
  });

  /* ---------------- showcase tabs ---------------- */
  const tabBtns = $$(".showcase__tabs button");
  const panels = $$(".showcase__frame img");
  tabBtns.forEach((btn) => {
    btn.addEventListener("click", () => {
      const idx = btn.dataset.tab;
      tabBtns.forEach((b) => b.setAttribute("aria-selected", String(b === btn)));
      panels.forEach((p) => p.classList.toggle("is-on", p.dataset.panel === idx));
    });
  });

  /* ---------------- animated beams SVG ---------------- */
  function drawBeams() {
    const box = $("#beams");
    const svg = $("#beams-svg");
    const hub = $("#beams-hub");
    if (!box || !svg || !hub) return;
    const br = box.getBoundingClientRect();
    const hr = hub.getBoundingClientRect();
    const hx = hr.left - br.left + hr.width / 2;
    const hy = hr.top - br.top + hr.height / 2;
    svg.setAttribute("viewBox", `0 0 ${br.width} ${br.height}`);

    const paths = [];
    $$("[data-node]", box).forEach((node, i) => {
      const nr = node.getBoundingClientRect();
      const isLeft = node.dataset.node === "left";
      const nx = (isLeft ? nr.right : nr.left) - br.left;
      const ny = nr.top - br.top + nr.height / 2;
      const cx = (nx + hx) / 2;
      const d = `M ${nx} ${ny} C ${cx} ${ny}, ${cx} ${hy}, ${hx} ${hy}`;
      const col = isLeft ? "#ffb347" : "#ff2433";
      paths.push(`<path class="track" d="${d}" />`);
      paths.push(`<path class="pulse" d="${d}" style="--pc:${col};--delay:${(i * 0.45).toFixed(2)}s" />`);
    });
    svg.innerHTML = paths.join("");
  }
  addEventListener("load", drawBeams);
  addEventListener("resize", drawBeams);
  setTimeout(drawBeams, 200);

  /* ---------------- copy build cmd ---------------- */
  const copyBuild = $("#copy-build");
  copyBuild?.addEventListener("click", async () => {
    const dict = dicts[activeLang] || dicts.es || {};
    try {
      await navigator.clipboard.writeText("git clone https://github.com/Richeledw/SONDA.git\ncd SONDA && ./gradlew assembleRelease");
      copyBuild.textContent = dict.dl_copied || "¡Copiado!";
      setTimeout(() => { copyBuild.textContent = dict.dl_copy || "Copiar"; }, 2000);
    } catch {
      copyBuild.textContent = "Error";
    }
  });

  /* ---------------- auto-actualización desde GitHub Releases + latest.json ---------------- */
  async function syncLatestRelease() {
    let tag = null;
    let apkUrl = null;
    let apkName = null;
    let releaseUrl = null;
    let sizeBytes = null;
    let sha256 = null;

    try {
      const res = await fetch("https://api.github.com/repos/Richeledw/SONDA/releases/latest", {
        headers: { Accept: "application/vnd.github+json" },
      });
      if (res.ok) {
        const rel = await res.json();
        tag = rel.tag_name;
        releaseUrl = rel.html_url;
        const apk = (rel.assets || []).find((a) => /\.apk$/i.test(a.name));
        if (apk) {
          apkUrl = apk.browser_download_url;
          apkName = apk.name;
          sizeBytes = apk.size;
          if (apk.digest && apk.digest.startsWith("sha256:")) {
            sha256 = apk.digest.slice(7);
          }
        }
      }
    } catch {
      /* fallback abajo */
    }

    try {
      const resJson = await fetch("https://raw.githubusercontent.com/Richeledw/SONDA/main/latest.json");
      if (resJson.ok) {
        const lj = await resJson.json();
        if (!tag && lj.tagName) tag = lj.tagName;
        if (!apkUrl && lj.apkUrl) apkUrl = lj.apkUrl;
        if (!sizeBytes && lj.size) sizeBytes = lj.size;
        if (!sha256 && lj.sha256) sha256 = lj.sha256;
      }
    } catch {
      /* mantener valores estáticos de respaldo */
    }

    if (!tag) return;
    const sizeMb = sizeBytes ? (sizeBytes / (1024 * 1024)).toFixed(1) : "5.3";
    const fileName = apkName || `SONDA-${tag.replace(/^v/, "")}.apk`;
    releaseState = { tag, sizeMb, fileName };

    const navVer = $("#nav-ver");
    const heroChip = $("#hero-release-chip");
    const heroBtn = $("#hero-dl-btn");
    const dlApkBtn = $("#dl-apk-btn");
    const dlNotesBtn = $("#dl-notes-btn");
    const dlPlatformApk = $("#dl-platform-apk");
    const dlSha = $("#dl-sha");

    if (navVer) navVer.textContent = tag;
    if (heroChip && releaseUrl) heroChip.href = releaseUrl;
    if (heroBtn && apkUrl) heroBtn.href = apkUrl;
    if (dlApkBtn && apkUrl) dlApkBtn.href = apkUrl;
    if (dlNotesBtn && releaseUrl) dlNotesBtn.href = releaseUrl;
    if (dlPlatformApk && apkUrl) dlPlatformApk.href = apkUrl;
    if (dlSha && sha256) dlSha.textContent = sha256;

    renderReleaseText(dicts[activeLang] || dicts.es || {});
  }
  syncLatestRelease();
})();
