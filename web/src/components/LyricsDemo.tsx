import { useEffect, useState } from 'react';
import type { Lang } from '../types';
import { COPY } from '../i18n';

const LINES = [
  { t: 0, text: 'Eran las diez de la noche, piloteaba mi nave', tr: "Ten o'clock at night, cruising in my ride" },
  { t: 4.5, text: 'Era mi taxi un VolksWagen del año 68', tr: "My taxi was a '68 Volkswagen" },
  { t: 9, text: 'Era un día de esos malos donde no hubo pasaje', tr: 'One of those rough days with no fares' },
  { t: 14, text: 'Las lentejuelas de un traje me hicieron la parada', tr: 'The sequins on a dress flagged me down' },
  { t: 19, text: 'Llegaba justo a la gloria en cada canción', tr: 'Reaching pure glory in every single song' },
];

const DUR = 24;

export function LyricsDemo({ lang }: { lang: Lang }) {
  const t = COPY[lang].lyrics;
  const [playing, setPlaying] = useState(true);
  const [time, setTime] = useState(1.2);
  const [showTrans, setShowTrans] = useState(true);
  const [themeIdx, setThemeIdx] = useState(0);

  useEffect(() => {
    if (!playing) return;
    let last = performance.now();
    let raf = 0;
    const tick = (now: number) => {
      const dt = (now - last) / 1000;
      last = now;
      setTime((prev) => (prev + dt) % DUR);
      raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [playing]);

  let activeIdx = 0;
  for (let i = 0; i < LINES.length; i++) {
    if (time >= LINES[i].t) activeIdx = i;
  }

  const activeTheme = t.themes[themeIdx];
  const accent = activeTheme?.accent || '#ff2433';

  return (
    <section className="section" id="lyrics" aria-labelledby="lyrics-title">
      <div className="section__head">
        <p className="eyebrow">{t.eyebrow}</p>
        <h2 id="lyrics-title">{t.title}</h2>
        <p className="lede">{t.lede}</p>
      </div>

      <div className="player" style={{ ['--accent' as string]: accent }}>
        <div className="player__left">
          <div className="player__cover">
            <div>
              <b>SONDA</b>
              <small>LIVE LYRICS</small>
            </div>
          </div>
          <div className="player__meta">
            <b>Historia de Taxi (Live)</b>
            <span>SONDA · SondaAurora Engine</span>
          </div>
          <div className="player__ctrl">
            <button
              type="button"
              className="playbtn"
              onClick={() => setPlaying((p) => !p)}
              aria-label={playing ? 'Pause' : 'Play'}
            >
              {playing ? '❚❚' : '▶'}
            </button>
            <div
              className="progress"
              onClick={(e) => {
                const r = e.currentTarget.getBoundingClientRect();
                const ratio = Math.max(0, Math.min(1, (e.clientX - r.left) / r.width));
                setTime(ratio * DUR);
              }}
            >
              <i style={{ width: `${(time / DUR) * 100}%` }} />
            </div>
            <span style={{ fontFamily: 'var(--mono)', fontSize: 12, color: 'var(--muted)' }}>
              0:{String(Math.floor(time)).padStart(2, '0')}
            </span>
          </div>
        </div>

        <div className="player__right">
          <div className="player__bar">
            <span>{t.badge}</span>
            <button
              type="button"
              className="pill-btn"
              aria-pressed={showTrans}
              onClick={() => setShowTrans((v) => !v)}
            >
              {t.transBtn}
            </button>
          </div>
          <div className="lyr-list">
            {LINES.map((line, i) => (
              <button
                type="button"
                key={line.t}
                className={`lyr-line${i === activeIdx ? ' is-active' : ''}`}
                onClick={() => setTime(line.t + 0.1)}
              >
                <b>{line.text}</b>
                {showTrans && <small>{line.tr}</small>}
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="themepick" role="radiogroup" aria-label="Estilo visual">
        {t.themes.map((th, idx) => (
          <button
            type="button"
            key={th.name}
            role="radio"
            aria-checked={themeIdx === idx}
            onClick={() => setThemeIdx(idx)}
          >
            <b>{th.name}</b>
            <span>{th.desc}</span>
          </button>
        ))}
      </div>
    </section>
  );
}
