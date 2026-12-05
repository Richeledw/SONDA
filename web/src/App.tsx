import { useEffect, useState } from 'react';
import type { AndroidReleaseData, DesktopReleaseData, Lang, PlatformView } from './types';
import { COPY } from './i18n';
import { Navbar } from './components/Navbar';
import { PerspectiveThemesGrid } from './components/PerspectiveThemesGrid';
import { LyricsDemo } from './components/LyricsDemo';
import { JamWebModal } from './components/JamWebModal';

const DEFAULT_DESKTOP: DesktopReleaseData = {
  tagName: 'desktop-v0.4.0',
  versionName: '0.4.0',
  platforms: {
    'windows-x64': {
      asset: 'sonda-setup-0.4.0.exe',
      url: 'https://github.com/Richeledw/SONDA/releases/download/desktop-v0.4.0/sonda-setup-0.4.0.exe',
      size: 14612491,
      sha256: '4a11b1937ef05933130443e5ab116faaa289dcd8ccc446ee8021374f15c259d2',
      portableAsset: 'sonda-portable-0.4.0.zip',
      portableUrl: 'https://github.com/Richeledw/SONDA/releases/download/desktop-v0.4.0/sonda-portable-0.4.0.zip',
      portableSize: 18030559,
    },
  },
};

const DEFAULT_ANDROID: AndroidReleaseData = {
  tagName: 'v1.0.1',
  versionName: '1.0.1',
  apkUrl: 'https://github.com/Richeledw/SONDA/releases/download/v1.0.1/SONDA-1.0.1.apk',
  size: 5767168,
  sha256: '3345c040e4b18bfe7c5a5544e8522a0145b8696aec44c5a697a6e92a206ad900',
};

export function App() {
  const [lang, setLang] = useState<Lang>(() =>
    navigator.language?.toLowerCase().startsWith('es') ? 'es' : 'en'
  );
  const [platform, setPlatform] = useState<PlatformView>('pc');
  const [scrolled, setScrolled] = useState(false);
  const [jamOpen, setJamOpen] = useState(false);
  const [showcaseIdx, setShowcaseIdx] = useState(0);
  const [copiedCmd, setCopiedCmd] = useState(false);
  const [desktopData, setDesktopData] = useState<DesktopReleaseData>(DEFAULT_DESKTOP);
  const [androidData, setAndroidData] = useState<AndroidReleaseData>(DEFAULT_ANDROID);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 24);
    window.addEventListener('scroll', onScroll, { passive: true });
    onScroll();
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  useEffect(() => {
    setShowcaseIdx(0);
  }, [platform]);

  useEffect(() => {
    fetch('./latest-desktop.json')
      .then((r) => (r.ok ? r.json() : null))
      .then((d: DesktopReleaseData | null) => {
        if (d?.versionName) setDesktopData(d);
      })
      .catch(() => undefined);

    fetch('./latest-android.json')
      .then((r) => (r.ok ? r.json() : fetch('./latest.json').then((r2) => (r2.ok ? r2.json() : null))))
      .then((a: AndroidReleaseData | null) => {
        if (a?.tagName) setAndroidData(a);
      })
      .catch(() => undefined);
  }, []);

  const t = COPY[lang];
  const win = desktopData.platforms?.['windows-x64'];
  const winUrl = win?.url || DEFAULT_DESKTOP.platforms!['windows-x64']!.url!;
  const portableUrl = win?.portableUrl || DEFAULT_DESKTOP.platforms!['windows-x64']!.portableUrl!;
  const winSizeMb = win?.size ? (win.size / (1024 * 1024)).toFixed(1) : '13.9';
  const portableSizeMb = win?.portableSize ? (win.portableSize / (1024 * 1024)).toFixed(1) : '17.2';
  const winSha = win?.sha256 || DEFAULT_DESKTOP.platforms!['windows-x64']!.sha256!;

  const apkUrl = androidData.apkUrl || DEFAULT_ANDROID.apkUrl!;
  const apkSizeMb = androidData.size ? (androidData.size / (1024 * 1024)).toFixed(1) : '5.5';
  const apkSha = androidData.sha256 || DEFAULT_ANDROID.sha256!;

  const obtainiumUrl =
    'https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Richeledw/SONDA';

  const buildCommand =
    platform === 'pc'
      ? 'git clone https://github.com/Richeledw/SONDA.git\ncd SONDA/desktop && cargo build --release'
      : 'git clone https://github.com/Richeledw/SONDA.git\ncd SONDA/android && ./gradlew assembleRelease';

  const handleCopyBuild = async () => {
    try {
      await navigator.clipboard.writeText(buildCommand);
      setCopiedCmd(true);
      setTimeout(() => setCopiedCmd(false), 1800);
    } catch {
      setCopiedCmd(false);
    }
  };

  const activeShowcase =
    platform === 'pc'
      ? t.pc.showcaseTabs[showcaseIdx] || t.pc.showcaseTabs[0]
      : t.mobile.showcaseTabs[showcaseIdx] || t.mobile.showcaseTabs[0];

  return (
    <>
      <div className="ambient-bg" aria-hidden="true" />

      <Navbar
        lang={lang}
        onToggleLang={() => setLang((l) => (l === 'es' ? 'en' : 'es'))}
        platform={platform}
        onSelectPlatform={setPlatform}
        onOpenJam={() => setJamOpen(true)}
        scrolled={scrolled}
      />

      <main id="main">
        {platform === 'pc' ? (
          <>
            {/* HERO PC */}
            <section className="hero" id="top">
              <div className="hero__inner">
                <a
                  href={`https://github.com/Richeledw/SONDA/releases/tag/${desktopData.tagName}`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="chip"
                >
                  <span className="chip__dot" aria-hidden="true" />
                  <span>
                    v{desktopData.versionName} {t.pc.chipSuffix}
                  </span>
                  <span className="chip__sep" aria-hidden="true" />
                  <span className="chip__more">{t.pc.chipMore}</span>
                </a>

                <h1 className="hero__title">
                  <span className="kline">
                    {t.pc.heroLine1.map((w) => (
                      <span className="kw" key={w}>
                        {w}
                      </span>
                    ))}
                  </span>
                  <span className="kline">
                    {t.pc.heroLine2.map((w) => (
                      <span className="kw" key={w}>
                        {w}
                      </span>
                    ))}
                  </span>
                </h1>

                <p className="hero__sub">{t.pc.heroSub}</p>

                <div className="hero__cta">
                  <a href={winUrl} className="btn btn--primary btn--lg">
                    {t.pc.heroPrimaryCta}
                  </a>
                  <a
                    href="https://github.com/Richeledw/SONDA"
                    target="_blank"
                    rel="noopener noreferrer"
                    className="btn btn--ghost btn--lg"
                  >
                    {t.pc.heroSecondaryCta}
                  </a>
                </div>

                <p className="hero__meta">{t.pc.heroMeta}</p>
              </div>

              <div className="scrollframe">
                <div className="device">
                  <div className="device__bar">
                    <i />
                    <i />
                    <i />
                    <span>SONDA Desktop · v{desktopData.versionName}</span>
                  </div>
                  <img
                    src="./desktop/capturas/10_sonda_sidebar_white_logo.png"
                    alt="Interfaz principal de SONDA Desktop"
                  />
                </div>
              </div>
            </section>

            {/* STATS PC */}
            <section className="stats" aria-label="Stats">
              <div className="stats__grid">
                {t.pc.stats.map((s) => (
                  <div className="stat" key={s.label}>
                    <div className="stat__num">
                      {s.num}
                      <small>{s.unit}</small>
                    </div>
                    <div className="stat__label">{s.label}</div>
                  </div>
                ))}
              </div>
            </section>

            {/* FEATURES PC */}
            <section className="section" id="features">
              <div className="section__head">
                <p className="eyebrow">{t.pc.featEyebrow}</p>
                <h2>{t.pc.featTitle}</h2>
                <p className="lede">{t.pc.featLede}</p>
              </div>

              <div className="rows">
                {t.pc.rows.map((row, idx) => (
                  <div className={`row${idx % 2 === 1 ? ' row--flip' : ''}`} key={row.title}>
                    <div className="row__copy">
                      <p className="eyebrow">{row.eyebrow}</p>
                      <h3>{row.title}</h3>
                      <p>{row.desc}</p>
                      <ul className="feat__list">
                        {row.bullets.map((b) => (
                          <li key={b}>{b}</li>
                        ))}
                      </ul>
                    </div>
                    <figure className="row__shot">
                      <img src={row.img} alt={row.alt} loading="lazy" />
                    </figure>
                  </div>
                ))}
              </div>

              <div className="bento">
                {t.pc.bento.map((card) => (
                  <article className="card" key={card.title}>
                    <h3>{card.title}</h3>
                    <p>{card.desc}</p>
                  </article>
                ))}
              </div>
            </section>

            <LyricsDemo lang={lang} />

            {/* 3D PERSPECTIVE GALLERY + SCREENSHOTS PC */}
            <section className="section" id="themes">
              <PerspectiveThemesGrid
                eyebrow={t.pc.themesEyebrow}
                title={t.pc.themesTitle}
                lede={t.pc.themesLede}
                mode="pc"
              />

              <div className="showcase">
                <div className="section__head" style={{ marginBottom: 24 }}>
                  <p className="eyebrow">{t.pc.showcaseEyebrow}</p>
                  <h2 style={{ fontSize: 'clamp(24px, 3vw, 34px)' }}>{t.pc.showcaseTitle}</h2>
                </div>

                <div className="showcase__tabs" role="tablist">
                  {t.pc.showcaseTabs.map((tab, i) => (
                    <button
                      type="button"
                      key={tab.label}
                      role="tab"
                      aria-selected={showcaseIdx === i}
                      onClick={() => setShowcaseIdx(i)}
                    >
                      {tab.label}
                    </button>
                  ))}
                </div>

                <div className="showcase__frame">
                  <img src={activeShowcase.img} alt={activeShowcase.alt} />
                </div>
              </div>
            </section>

            {/* ENGINE PC */}
            <section className="section" id="engine">
              <div className="section__head">
                <p className="eyebrow">{t.pc.engEyebrow}</p>
                <h2>{t.pc.engTitle}</h2>
                <p className="lede">{t.pc.engLede}</p>
              </div>

              <div className="beams">
                <div className="beams__col">
                  {t.pc.engNodesLeft.map((n) => (
                    <div className="node" key={n.title}>
                      <span className="node__dot" />
                      <div>
                        <b>{n.title}</b>
                        <small>{n.sub}</small>
                      </div>
                    </div>
                  ))}
                </div>

                <div className="beams__hub">
                  <img src="./assets/sonda-logo.png" alt="Logo SONDA" />
                  <b>SONDA</b>
                  <small>Desktop v{desktopData.versionName}</small>
                </div>

                <div className="beams__col">
                  {t.pc.engNodesRight.map((n) => (
                    <div className="node" key={n.title}>
                      <span className="node__dot" />
                      <div>
                        <b>{n.title}</b>
                        <small>{n.sub}</small>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            </section>

            {/* DOWNLOAD PC */}
            <section className="section" id="download">
              <div className="dl-box">
                <img src="./assets/sonda-logo.png" alt="Logo SONDA" className="dl-box__icon" />
                <h2 style={{ margin: 0, fontFamily: 'var(--display)', fontSize: 'clamp(28px, 4vw, 40px)' }}>
                  {t.pc.dlTitle}
                </h2>
                <p className="lede">{t.pc.dlSub}</p>

                <div className="platforms-grid">
                  <a href={winUrl} className="platform-card is-primary">
                    <b>{t.pc.dlWinBtn}</b>
                    <small>
                      v{desktopData.versionName} · {winSizeMb} MB
                    </small>
                  </a>
                  <a href={portableUrl} className="platform-card">
                    <b>{t.pc.dlPortableBtn}</b>
                    <small>
                      v{desktopData.versionName} · {portableSizeMb} MB
                    </small>
                  </a>
                  <a
                    href="https://github.com/Richeledw/SONDA/releases"
                    target="_blank"
                    rel="noopener noreferrer"
                    className="platform-card"
                  >
                    <b>{t.pc.dlUnixBtn}</b>
                    <small>{t.pc.dlReleasesBtn}</small>
                  </a>
                </div>

                <div className="build">
                  <div className="build__head">
                    <span>{t.pc.dlBuildTitle}</span>
                    <button type="button" className="copy-btn" onClick={handleCopyBuild}>
                      {copiedCmd ? t.common.copied : t.common.copy}
                    </button>
                  </div>
                  <pre>{buildCommand}</pre>
                  <p className="build__sha">
                    <span>{t.pc.dlShaLabel} </span>
                    <code>{winSha}</code>
                  </p>
                </div>
              </div>
            </section>

            {/* FAQ PC */}
            <section className="section" id="faq">
              <div className="section__head">
                <p className="eyebrow">FAQ</p>
                <h2>SONDA Desktop</h2>
              </div>
              <div className="faq__list">
                {t.pc.faq.map((item, idx) => (
                  <details key={item.q} open={idx === 0}>
                    <summary>{item.q}</summary>
                    <p>{item.a}</p>
                  </details>
                ))}
              </div>
            </section>
          </>
        ) : (
          <>
            {/* HERO ANDROID / IOS */}
            <section className="hero" id="top">
              <div className="hero__inner">
                <a
                  href={`https://github.com/Richeledw/SONDA/releases/tag/${androidData.tagName}`}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="chip"
                >
                  <span className="chip__dot" aria-hidden="true" />
                  <span>
                    {androidData.tagName} {t.mobile.chipSuffix}
                  </span>
                  <span className="chip__sep" aria-hidden="true" />
                  <span className="chip__more">{t.mobile.iosBadge}</span>
                </a>

                <h1 className="hero__title">
                  <span className="kline">
                    {t.mobile.heroLine1.map((w) => (
                      <span className="kw" key={w}>
                        {w}
                      </span>
                    ))}
                  </span>
                  <span className="kline">
                    {t.mobile.heroLine2.map((w) => (
                      <span className="kw" key={w}>
                        {w}
                      </span>
                    ))}
                  </span>
                </h1>

                <p className="hero__sub">{t.mobile.heroSub}</p>

                <div className="hero__cta">
                  <a href={apkUrl} className="btn btn--primary btn--lg">
                    {t.mobile.heroPrimaryCta} ({androidData.tagName})
                  </a>
                  <a
                    href={obtainiumUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="btn btn--ghost btn--lg"
                  >
                    {t.mobile.heroObtainiumCta}
                  </a>
                </div>

                <p className="hero__meta">{t.mobile.heroMeta}</p>
              </div>

              <div className="scrollframe">
                <div className="device">
                  <div className="device__bar">
                    <i />
                    <i />
                    <i />
                    <span>SONDA Mobile · Android {androidData.tagName}</span>
                  </div>
                  <img
                    src="./media/screenshots-showcase.png"
                    alt="Vistas de SONDA Mobile en Android"
                  />
                </div>
              </div>
            </section>

            {/* STATS MOBILE */}
            <section className="stats" aria-label="Stats">
              <div className="stats__grid">
                {t.mobile.stats.map((s) => (
                  <div className="stat" key={s.label}>
                    <div className="stat__num">
                      {s.num}
                      <small>{s.unit}</small>
                    </div>
                    <div className="stat__label">{s.label}</div>
                  </div>
                ))}
              </div>
            </section>

            {/* FEATURES MOBILE */}
            <section className="section" id="features">
              <div className="section__head">
                <p className="eyebrow">{t.mobile.featEyebrow}</p>
                <h2>{t.mobile.featTitle}</h2>
                <p className="lede">{t.mobile.featLede}</p>
              </div>

              <div className="rows">
                {t.mobile.rows.map((row, idx) => (
                  <div className={`row${idx % 2 === 1 ? ' row--flip' : ''}`} key={row.title}>
                    <div className="row__copy">
                      <p className="eyebrow">{row.eyebrow}</p>
                      <h3>{row.title}</h3>
                      <p>{row.desc}</p>
                      <ul className="feat__list">
                        {row.bullets.map((b) => (
                          <li key={b}>{b}</li>
                        ))}
                      </ul>
                    </div>
                    <figure className="row__shot">
                      <img src={row.img} alt={row.alt} loading="lazy" />
                    </figure>
                  </div>
                ))}
              </div>
            </section>

            <LyricsDemo lang={lang} />

            {/* 3D PERSPECTIVE GALLERY + MOBILE SHOWCASE */}
            <section className="section" id="themes">
              <PerspectiveThemesGrid
                eyebrow={t.pc.themesEyebrow}
                title={t.pc.themesTitle}
                lede={t.pc.themesLede}
                mode="mobile"
              />

              <div className="showcase">
                <div className="showcase__tabs" role="tablist">
                  {t.mobile.showcaseTabs.map((tab, i) => (
                    <button
                      type="button"
                      key={tab.label}
                      role="tab"
                      aria-selected={showcaseIdx === i}
                      onClick={() => setShowcaseIdx(i)}
                    >
                      {tab.label}
                    </button>
                  ))}
                </div>

                <div className="showcase__frame">
                  <img src={activeShowcase.img} alt={activeShowcase.alt} />
                </div>
              </div>
            </section>

            {/* DOWNLOAD ANDROID / IOS */}
            <section className="section" id="download">
              <div className="dl-box">
                <img src="./assets/sonda-logo.png" alt="Logo SONDA" className="dl-box__icon" />
                <h2 style={{ margin: 0, fontFamily: 'var(--display)', fontSize: 'clamp(28px, 4vw, 40px)' }}>
                  {t.mobile.dlTitle}
                </h2>
                <p className="lede">{t.mobile.dlSub}</p>

                <div className="platforms-grid">
                  <a href={apkUrl} className="platform-card is-primary">
                    <b>{t.mobile.dlApkBtn}</b>
                    <small>
                      {androidData.tagName} · {apkSizeMb} MB
                    </small>
                  </a>
                  <a
                    href={obtainiumUrl}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="platform-card"
                  >
                    <b>{t.mobile.dlObtainiumBtn}</b>
                    <small>{t.mobile.dlReleasesBtn}</small>
                  </a>
                  <div className="platform-card is-soon">
                    <b>iOS</b>
                    <small>{t.mobile.iosDesc}</small>
                    <span className="badge-soon">{t.mobile.iosBadge}</span>
                  </div>
                </div>

                <div className="build">
                  <div className="build__head">
                    <span>{t.mobile.dlBuildTitle}</span>
                    <button type="button" className="copy-btn" onClick={handleCopyBuild}>
                      {copiedCmd ? t.common.copied : t.common.copy}
                    </button>
                  </div>
                  <pre>{buildCommand}</pre>
                  <p className="build__sha">
                    <span>{t.mobile.dlShaLabel} </span>
                    <code>{apkSha}</code>
                  </p>
                </div>
              </div>
            </section>

            {/* FAQ MOBILE */}
            <section className="section" id="faq">
              <div className="section__head">
                <p className="eyebrow">FAQ</p>
                <h2>SONDA Mobile</h2>
              </div>
              <div className="faq__list">
                {t.mobile.faq.map((item, idx) => (
                  <details key={item.q} open={idx === 0}>
                    <summary>{item.q}</summary>
                    <p>{item.a}</p>
                  </details>
                ))}
              </div>
            </section>
          </>
        )}
      </main>

      <footer className="footer">
        <div className="footer__inner">
          <div className="footer__brand">
            <img src="./assets/sonda-logo.png" alt="Logo SONDA" />
            <div>
              <b>SONDA</b>
              <span>{t.common.footerSub}</span>
            </div>
          </div>

          <nav className="footer__links" aria-label="Project links">
            <a href="https://github.com/Richeledw/SONDA" target="_blank" rel="noopener noreferrer">
              GitHub
            </a>
            <a
              href="https://github.com/Richeledw/SONDA/releases"
              target="_blank"
              rel="noopener noreferrer"
            >
              {t.common.allReleases}
            </a>
            <a
              href="https://github.com/Richeledw/SONDA/blob/main/LICENSE"
              target="_blank"
              rel="noopener noreferrer"
            >
              GPL-3.0
            </a>
          </nav>

          <p className="footer__fine">{t.common.footerFine}</p>
        </div>
      </footer>

      <JamWebModal open={jamOpen} lang={lang} onClose={() => setJamOpen(false)} />
    </>
  );
}
