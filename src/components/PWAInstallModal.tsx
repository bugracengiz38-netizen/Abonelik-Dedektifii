import React, { useEffect, useState } from 'react';
import { Download, Share, PlusSquare, WifiOff, X } from 'lucide-react';

interface BeforeInstallPromptEvent extends Event {
  prompt: () => Promise<void>;
  userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>;
}

export function usePWAInstall() {
  const [deferredPrompt, setDeferredPrompt] = useState<BeforeInstallPromptEvent | null>(null);
  const [isInstalled, setIsInstalled] = useState(false);
  const [isIOS, setIsIOS] = useState(false);

  useEffect(() => {
    const standalone =
      window.matchMedia('(display-mode: standalone)').matches ||
      (window.navigator as unknown as { standalone?: boolean }).standalone === true;
    setIsInstalled(standalone);

    const ua = window.navigator.userAgent.toLowerCase();
    const iosDevice = /iphone|ipad|ipod/.test(ua) || (ua.includes('macintosh') && navigator.maxTouchPoints > 1);
    setIsIOS(iosDevice);

    const onBeforeInstall = (e: Event) => {
      e.preventDefault();
      setDeferredPrompt(e as BeforeInstallPromptEvent);
    };
    const onInstalled = () => {
      setIsInstalled(true);
      setDeferredPrompt(null);
    };

    window.addEventListener('beforeinstallprompt', onBeforeInstall);
    window.addEventListener('appinstalled', onInstalled);
    return () => {
      window.removeEventListener('beforeinstallprompt', onBeforeInstall);
      window.removeEventListener('appinstalled', onInstalled);
    };
  }, []);

  const install = async () => {
    if (!deferredPrompt) return false;
    await deferredPrompt.prompt();
    const { outcome } = await deferredPrompt.userChoice;
    if (outcome === 'accepted') {
      setIsInstalled(true);
      setDeferredPrompt(null);
      return true;
    }
    return false;
  };

  return { isInstallable: Boolean(deferredPrompt), isInstalled, isIOS, install };
}

export function useOnlineStatus() {
  const [isOnline, setIsOnline] = useState(
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );

  useEffect(() => {
    const handleOnline = () => setIsOnline(true);
    const handleOffline = () => setIsOnline(false);
    window.addEventListener('online', handleOnline);
    window.addEventListener('offline', handleOffline);
    return () => {
      window.removeEventListener('online', handleOnline);
      window.removeEventListener('offline', handleOffline);
    };
  }, []);

  return isOnline;
}

export function OfflineNotice() {
  const isOnline = useOnlineStatus();
  if (isOnline) return null;

  return (
    <div
      role="status"
      className="fixed bottom-[calc(4.75rem+env(safe-area-inset-bottom))] md:bottom-5 left-4 right-4 md:left-auto md:right-5 md:w-auto z-50 bg-[#2a1e09] border border-[#f59e0b]/40 text-[#f59e0b] rounded-xl px-3.5 py-2.5 flex items-center gap-2 text-xs font-medium shadow-lg"
    >
      <WifiOff className="w-4 h-4 shrink-0" />
      <span>Çevrimdışı mod — verilerin cihazında güvende.</span>
    </div>
  );
}

export function PWAInstallButton({
  variant = 'button',
}: {
  variant?: 'button' | 'card';
}) {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showIOSGuide, setShowIOSGuide] = useState(false);

  if (isInstalled) return null;

  const handleClick = () => {
    if (isInstallable) {
      void install();
    } else {
      setShowIOSGuide(true);
    }
  };

  return (
    <>
      {variant === 'card' ? (
        <button
          type="button"
          onClick={handleClick}
          className="w-full min-h-[52px] rounded-2xl bg-[#0f0f12] hover:bg-[#17171c] border border-[#26262e] px-4 py-3.5 flex items-center justify-between gap-3 text-left transition-colors cursor-pointer"
        >
          <div className="flex items-center gap-3 min-w-0">
            <div className="w-10 h-10 rounded-xl bg-[#17171c] text-[#22c55e] flex items-center justify-center shrink-0">
              {isIOS ? <Share className="w-5 h-5" /> : <Download className="w-5 h-5" />}
            </div>
            <div className="min-w-0">
              <div className="text-sm font-semibold text-[#f4f4f6]">
                {isIOS ? 'iPhone Ana Ekranına Ekle' : 'Uygulama Olarak Yükle'}
              </div>
              <div className="text-xs text-[#a1a1af] truncate">
                Tam ekran deneyim ve çevrimdışı erişim için
              </div>
            </div>
          </div>
          <span className="text-xs font-semibold text-[#22c55e] shrink-0">Kur</span>
        </button>
      ) : (
        <button
          type="button"
          onClick={handleClick}
          className="min-h-[44px] px-3.5 py-2 rounded-xl bg-[#17171c] hover:bg-[#202027] border border-[#26262e] text-xs font-medium text-[#f4f4f6] flex items-center gap-2 whitespace-nowrap shrink-0 transition-colors cursor-pointer"
        >
          {isIOS ? <Share className="w-3.5 h-3.5 text-[#22c55e]" /> : <Download className="w-3.5 h-3.5 text-[#22c55e]" />}
          <span>{isIOS ? 'Ana Ekrana Ekle' : 'Yükle'}</span>
        </button>
      )}

      {showIOSGuide && (
        <div
          className="fixed inset-0 z-50 bg-black/75 backdrop-blur-sm flex items-end md:items-center justify-center p-4 pb-[calc(1rem+env(safe-area-inset-bottom))]"
          onClick={() => setShowIOSGuide(false)}
        >
          <div
            className="w-full max-w-sm bg-[#0f0f12] border border-[#26262e] rounded-3xl p-6 text-[#f4f4f6]"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-start justify-between gap-3">
              <div>
                <h3 className="font-display text-lg font-semibold">iPhone Ana Ekranına Ekle</h3>
                <p className="text-xs text-[#a1a1af] mt-0.5">Safari üzerinden uygulama gibi kurulum</p>
              </div>
              <button
                type="button"
                onClick={() => setShowIOSGuide(false)}
                aria-label="Kapat"
                className="w-10 h-10 -mr-2 -mt-2 rounded-xl flex items-center justify-center text-[#a1a1af] hover:text-[#f4f4f6] hover:bg-[#17171c] cursor-pointer"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="mt-5 space-y-4">
              <div className="flex items-start gap-3">
                <div className="w-9 h-9 rounded-xl bg-[#17171c] text-[#22c55e] flex items-center justify-center shrink-0">
                  <Share className="w-4 h-4" />
                </div>
                <div className="text-sm text-[#d4d4dc] leading-relaxed">
                  1. Safari alt çubuğundaki <strong className="text-[#f4f4f6]">Paylaş</strong> simgesine dokun.
                </div>
              </div>
              <div className="flex items-start gap-3">
                <div className="w-9 h-9 rounded-xl bg-[#17171c] text-[#22c55e] flex items-center justify-center shrink-0">
                  <PlusSquare className="w-4 h-4" />
                </div>
                <div className="text-sm text-[#d4d4dc] leading-relaxed">
                  2. Listede aşağı kaydırıp{' '}
                  <strong className="text-[#f4f4f6]">Ana Ekrana Ekle</strong> seçeneğine dokun.
                </div>
              </div>
              <div className="text-xs text-[#a1a1af] pt-1 border-t border-[#26262e]">
                Ana ekrandan açıldığında tarayıcı çubuğu gizlenir ve iOS 16.4+ üzerinde yenileme bildirimleri desteklenir.
              </div>
            </div>

            <button
              type="button"
              onClick={() => setShowIOSGuide(false)}
              className="mt-5 w-full min-h-[48px] rounded-2xl bg-[#f4f4f6] text-black font-semibold text-sm hover:bg-white transition-colors cursor-pointer"
            >
              Anladım
            </button>
          </div>
        </div>
      )}
    </>
  );
}
