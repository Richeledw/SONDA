import type { Lang, PlatformView } from '../types';
import { COPY } from '../i18n';

interface NavbarProps {
  lang: Lang;
  onToggleLang: () => void;
  platform: PlatformView;
  onSelectPlatform: (p: PlatformView) => void;
  onOpenJam: () => void;
  scrolled: boolean;
}

export function Navbar({
  lang,
  onToggleLang,
  platform,
  onSelectPlatform,
  onOpenJam,
  scrolled,
}: NavbarProps) {
  const t = COPY[lang].nav;

  return (
    <header className={`nav${scrolled ? ' is-scrolled' : ''}`}>
      <a
        href="#top"
        className="nav__brand"
        onClick={() => onSelectPlatform('pc')}
      >
        <img src="./assets/sonda-logo.png" alt="Logo SONDA" />
        <span>SONDA</span>
      </a>

      <div className="nav__center">
        <div className="nav__switcher" role="tablist" aria-label="Plataforma">
          <button
            type="button"
            role="tab"
            aria-selected={platform === 'pc'}
            className={`nav__sw-btn${platform === 'pc' ? ' is-active' : ''}`}
            onClick={() => {
              onSelectPlatform('pc');
              window.scrollTo({ top: 0, behavior: 'smooth' });
            }}
          >
            {t.pc}
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={platform === 'mobile'}
            className={`nav__sw-btn${platform === 'mobile' ? ' is-active' : ''}`}
            onClick={() => {
              onSelectPlatform('mobile');
              window.scrollTo({ top: 0, behavior: 'smooth' });
            }}
          >
            {t.mobile}
          </button>
        </div>

        <nav className="nav__links" aria-label="Secciones">
          <a href="#features">{t.features}</a>
          <a href="#lyrics">{t.lyrics}</a>
          <a href="#themes">{t.gallery}</a>
          {platform === 'pc' && <a href="#engine">{t.engine}</a>}
          <a href="#faq">{t.faq}</a>
        </nav>
      </div>

      <div className="nav__actions">
        <button type="button" className="pill-btn pill-btn--jam" onClick={onOpenJam}>
          {t.jamWeb}
        </button>
        <button type="button" className="pill-btn" onClick={onToggleLang}>
          {lang === 'es' ? 'EN' : 'ES'}
        </button>
        <a
          href="https://github.com/Richeledw/SONDA"
          target="_blank"
          rel="noopener noreferrer"
          className="pill-btn pill-btn--gh-text"
        >
          GitHub
        </a>
        <a href="#download" className="btn btn--primary btn--sm">
          {t.download}
        </a>
      </div>
    </header>
  );
}
