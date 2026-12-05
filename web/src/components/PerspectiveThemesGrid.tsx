import { useEffect, useRef } from 'react';

interface PerspectiveThemesGridProps {
  eyebrow: string;
  title: string;
  lede: string;
  mode: 'pc' | 'mobile';
}

const PC_COLUMNS: string[][] = [
  [
    './desktop/ref/theme-spinning-record.webp',
    './desktop/capturas/04_sonda_playing.png',
    './desktop/ref/theme-burn.webp',
    './desktop/ref/theme-clarity.webp',
  ],
  [
    './desktop/capturas/13_sonda_lyrics.png',
    './desktop/ref/theme-glassy-blur.webp',
    './desktop/ref/theme-spotlight.webp',
    './desktop/capturas/10_sonda_sidebar_white_logo.png',
  ],
  [
    './desktop/ref/theme-colorful-vocals.webp',
    './desktop/ref/theme-modern-player.webp',
    './desktop/capturas/12_sonda_eq.png',
    './desktop/ref/theme-lucid.webp',
  ],
  [
    './desktop/ref/theme-lyric-glow.webp',
    './desktop/capturas/01_sonda_jam.png',
    './desktop/ref/theme-darky.webp',
    './desktop/ref/theme-karaoke.webp',
  ],
];

const MOBILE_COLUMNS: string[][] = [
  [
    './media/01-home.png',
    './desktop/ref/theme-spinning-record.webp',
    './media/05-explore.png',
    './desktop/ref/theme-burn.webp',
  ],
  [
    './media/06-library.png',
    './desktop/ref/theme-lyric-glow.webp',
    './media/screenshots-showcase.png',
    './desktop/ref/theme-spotlight.webp',
  ],
  [
    './desktop/ref/theme-colorful-vocals.webp',
    './media/01-home.png',
    './desktop/ref/theme-glassy-blur.webp',
    './media/05-explore.png',
  ],
  [
    './desktop/ref/theme-dynamic-bg.webp',
    './media/06-library.png',
    './desktop/ref/theme-karaoke.webp',
    './desktop/ref/theme-lucid.webp',
  ],
];

export function PerspectiveThemesGrid({ eyebrow, title, lede, mode }: PerspectiveThemesGridProps) {
  const planeRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const onScroll = () => {
      const el = planeRef.current;
      if (!el) return;
      const rect = el.getBoundingClientRect();
      const shift = Math.max(-40, Math.min(40, (window.innerHeight / 2 - rect.top) * 0.04));
      el.style.setProperty('--scroll-shift', `${shift.toFixed(1)}px`);
    };
    window.addEventListener('scroll', onScroll, { passive: true });
    onScroll();
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  const columns = mode === 'pc' ? PC_COLUMNS : MOBILE_COLUMNS;

  return (
    <div className="themes__split">
      <div className="themes__copy">
        <p className="eyebrow">{eyebrow}</p>
        <h2>{title}</h2>
        <p className="lede">{lede}</p>
      </div>

      <div className="marquee3d" aria-hidden="true">
        <div className="marquee3d__plane" ref={planeRef}>
          {columns.map((col, colIdx) => (
            <div className="marquee3d__col" key={colIdx}>
              {[...col, ...col].map((src, i) => (
                <div className="mq-card" key={`${colIdx}-${i}`}>
                  <img src={src} alt="Vista visual de SONDA" loading="lazy" />
                </div>
              ))}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
