import React, { useState } from 'react';
import { Download, Share, X } from 'lucide-react';
import { usePWAInstall } from '../hooks/usePWAInstall';

interface PWAInstallButtonProps {
  compact?: boolean;
}

export const PWAInstallButton: React.FC<PWAInstallButtonProps> = ({ compact = false }) => {
  const { isInstallable, isInstalled, isIOS, install } = usePWAInstall();
  const [showIOSGuide, setShowIOSGuide] = useState(false);

  if (isInstalled) {
    return null;
  }

  if (isInstallable) {
    return (
      <button
        type="button"
        onClick={install}
        className={`flex items-center justify-center gap-2 rounded-lg border border-emerald-500/60 bg-emerald-950/80 hover:bg-emerald-900/80 text-emerald-200 font-semibold transition-colors cursor-pointer whitespace-nowrap ${
          compact ? 'min-h-[42px] w-full px-4 text-sm' : 'min-h-[44px] px-4 py-2.5 text-sm'
        }`}
      >
        <Download className="w-4 h-4 text-emerald-400 shrink-0" />
        <span>Cài đặt lên màn hình chính</span>
      </button>
    );
  }

  if (isIOS) {
    return (
      <>
        <button
          type="button"
          onClick={() => setShowIOSGuide(true)}
          className={`flex items-center justify-center gap-2 rounded-lg border border-emerald-500/60 bg-emerald-950/80 hover:bg-emerald-900/80 text-emerald-200 font-semibold transition-colors cursor-pointer whitespace-nowrap ${
            compact ? 'min-h-[42px] w-full px-4 text-sm' : 'min-h-[44px] px-4 py-2.5 text-sm'
          }`}
        >
          <Share className="w-4 h-4 text-emerald-400 shrink-0" />
          <span>Thêm vào màn hình chính</span>
        </button>

        {showIOSGuide && (
          <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 p-4">
            <div className="w-full max-w-sm rounded-xl border border-emerald-700/60 bg-[#0b1511] p-5 text-left shadow-2xl">
              <div className="flex items-center justify-between mb-2">
                <h3 className="text-base font-bold text-amber-400">
                  Cài đặt trên iPhone / iPad
                </h3>
                <button
                  type="button"
                  onClick={() => setShowIOSGuide(false)}
                  aria-label="Đóng hướng dẫn"
                  className="p-1.5 rounded-lg text-slate-400 hover:text-white hover:bg-slate-800 cursor-pointer"
                >
                  <X className="w-4 h-4" />
                </button>
              </div>
              <ol className="space-y-2 text-xs sm:text-sm text-slate-200 list-decimal list-inside">
                <li>
                  Chạm nút <strong className="text-emerald-300">Chia sẻ (Share)</strong> trên thanh công cụ Safari.
                </li>
                <li>
                  Cuộn xuống và chọn <strong className="text-amber-300">Thêm vào MH chính (Add to Home Screen)</strong>.
                </li>
              </ol>
              <button
                type="button"
                onClick={() => setShowIOSGuide(false)}
                className="mt-4 w-full min-h-[40px] rounded-lg bg-amber-400 hover:bg-amber-300 text-slate-950 font-bold text-sm cursor-pointer"
              >
                Đã hiểu
              </button>
            </div>
          </div>
        )}
      </>
    );
  }

  return null;
};
