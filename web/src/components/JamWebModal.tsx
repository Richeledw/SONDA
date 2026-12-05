import { useState } from 'react';
import type { Lang } from '../types';
import { COPY } from '../i18n';

interface JamWebModalProps {
  open: boolean;
  lang: Lang;
  onClose: () => void;
}

export function JamWebModal({ open, lang, onClose }: JamWebModalProps) {
  const t = COPY[lang].jamModal;
  const [roomCode, setRoomCode] = useState('SONDA-402');
  const [copied, setCopied] = useState(false);

  if (!open) return null;

  const cleanCode = (roomCode.trim() || 'SONDA-402').toUpperCase();
  const jamUrl = `https://richeledw.github.io/SONDA/?jam=${encodeURIComponent(cleanCode)}`;

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(jamUrl);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      setCopied(false);
    }
  };

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" onClick={onClose}>
      <div className="modal-card" onClick={(e) => e.stopPropagation()}>
        <h3>{t.title}</h3>
        <p>{t.desc}</p>

        <input
          className="modal-input"
          value={roomCode}
          onChange={(e) => setRoomCode(e.target.value)}
          placeholder={t.placeholder}
          aria-label={t.placeholder}
        />

        <div className="modal-link">{jamUrl}</div>

        <div className="modal-actions">
          <button type="button" className="btn btn--primary btn--sm" onClick={handleCopy}>
            {copied ? t.copied : t.copyBtn}
          </button>
          <button
            type="button"
            className="btn btn--ghost btn--sm"
            onClick={() => setRoomCode(`SONDA-${Math.floor(100 + Math.random() * 900)}`)}
          >
            {t.createBtn}
          </button>
          <button type="button" className="btn btn--ghost btn--sm" onClick={onClose}>
            {t.close}
          </button>
        </div>

        <p style={{ marginTop: 14, marginBottom: 0, fontSize: 12, color: 'var(--muted)' }}>
          {t.hint}
        </p>
      </div>
    </div>
  );
}
