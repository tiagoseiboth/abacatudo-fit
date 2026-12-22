import { Share, X } from 'lucide-react';
import { useEffect, useState } from 'react';

const DISMISS_KEY = 'abacatudo_ios_install_dismissed_v1';

function shouldShowIosInstallBanner(): boolean {
  if (typeof window === 'undefined' || typeof navigator === 'undefined') return false;
  const ua = navigator.userAgent;
  const isIos = /iPad|iPhone|iPod/.test(ua) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
  const isSafari = /Safari/i.test(ua) && !/CriOS|FxiOS|EdgiOS|OPiOS/i.test(ua);
  const isStandalone =
    (navigator as Navigator & { standalone?: boolean }).standalone === true ||
    window.matchMedia('(display-mode: standalone)').matches;

  if (!isIos || !isSafari || isStandalone) return false;
  try {
    return localStorage.getItem(DISMISS_KEY) !== '1';
  } catch {
    return true;
  }
}

export function IosInstallBanner() {
  const [visible, setVisible] = useState(false);

  useEffect(() => {
    setVisible(shouldShowIosInstallBanner());
  }, []);

  if (!visible) return null;

  const dismiss = () => {
    setVisible(false);
    try {
      localStorage.setItem(DISMISS_KEY, '1');
    } catch {
      // ignore
    }
  };

  return (
    <div className="ios-install-banner" role="region" aria-label="Instalar no iPhone">
      <div className="row" style={{ alignItems: 'flex-start' }}>
        <Share size={18} style={{ flexShrink: 0, marginTop: 2 }} />
        <div>
          <strong>Instale na Tela de Início:</strong> toque em <em>Compartilhar</em> e depois em{' '}
          <em>Adicionar à Tela de Início</em> para usar em tela cheia e offline.
        </div>
      </div>
      <button type="button" className="icon-btn" onClick={dismiss} aria-label="Dispensar aviso de instalação">
        <X size={18} />
      </button>
    </div>
  );
}
