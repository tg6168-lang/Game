import React from 'react';
import { Volume2, VolumeX, Play, RotateCcw, Swords, Shield, Skull } from 'lucide-react';
import { EnemyType, HudSnapshot } from '../game/types';
import { PWAInstallButton } from './PWAInstallButton';

interface GameModalsProps {
  hud: HudSnapshot;
  onStartGame: (stage: number) => void;
  onResume: () => void;
  onRestart: () => void;
  onReturnToTitle: () => void;
  onToggleMute: () => void;
  onToggleAllyTactic: () => void;
}

export const GameModals: React.FC<GameModalsProps> = ({
  hud,
  onStartGame,
  onResume,
  onRestart,
  onReturnToTitle,
  onToggleMute,
  onToggleAllyTactic,
}) => {
  if (hud.phase === 'PLAYING' || hud.phase === 'STAGE_INTRO') {
    return null;
  }

  if (hud.phase === 'TITLE') {
    return (
      <div className="fixed inset-0 z-30 flex items-center justify-center bg-black/75 p-4">
        <div className="w-full max-w-lg rounded-xl border border-emerald-700/50 bg-[#0b1511] px-6 py-5 text-center shadow-2xl">
          {/* Bespoke SVG Tank Emblem */}
          <div className="mx-auto mb-2 flex items-center justify-center">
            <svg viewBox="0 0 64 40" className="w-20 h-12">
              {/* Left & Right Treads */}
              <rect x="8" y="8" width="10" height="26" rx="2" fill="#713f12" />
              <rect x="46" y="8" width="10" height="26" rx="2" fill="#713f12" />
              {/* Chassis */}
              <rect x="18" y="10" width="28" height="22" rx="2" fill="#eab308" />
              <rect x="20" y="12" width="10" height="18" fill="#fef08a" opacity="0.7" />
              {/* Turret & Barrel */}
              <rect x="24" y="15" width="16" height="12" rx="2" fill="#a16207" />
              <rect x="29" y="1" width="6" height="16" fill="#fef08a" />
              <rect x="27" y="1" width="10" height="3" fill="#f59e0b" />
            </svg>
          </div>

          <h1 className="text-2xl sm:text-3xl font-bold tracking-wider text-amber-400">
            ĐẠI CHIẾN XE TĂNG 1990
          </h1>
          <p className="mt-1 text-xs sm:text-sm text-emerald-200/80">
            Bảo vệ căn cứ Đại Bàng · Sát cánh cùng Đồng đội AI · Tuyệt kỹ Nộ khí
          </p>

          <div className="mt-4 flex flex-wrap items-center justify-center gap-3">
            <button
              type="button"
              onClick={() => onStartGame(1)}
              className="flex items-center justify-center gap-2 min-h-[44px] px-6 py-2.5 rounded-lg bg-amber-400 hover:bg-amber-300 text-slate-950 font-bold text-sm tracking-wide transition-colors cursor-pointer whitespace-nowrap"
            >
              <Play className="w-4 h-4 fill-slate-950" />
              <span>BẮT ĐẦU (MÀN 1)</span>
            </button>

            <button
              type="button"
              onClick={() => onStartGame(5)}
              className="flex items-center justify-center gap-2 min-h-[44px] px-4 py-2.5 rounded-lg border border-rose-500/60 bg-rose-950/60 hover:bg-rose-900/70 text-rose-200 font-semibold text-sm transition-colors cursor-pointer whitespace-nowrap"
            >
              <Skull className="w-4 h-4 text-rose-400" />
              <span>ĐẤU BOSS (MÀN 5)</span>
            </button>

            <button
              type="button"
              onClick={onToggleMute}
              aria-label="Bật hoặc tắt âm thanh"
              className="flex items-center justify-center min-h-[44px] min-w-[44px] rounded-lg border border-emerald-700/50 bg-[#102019] hover:bg-[#162d23] text-emerald-200 transition-colors cursor-pointer"
            >
              {hud.muted ? <VolumeX className="w-5 h-5 text-rose-400" /> : <Volume2 className="w-5 h-5 text-emerald-300" />}
            </button>
          </div>

          <div className="mt-3 flex justify-center">
            <PWAInstallButton />
          </div>

          <div className="mt-4 pt-3 border-t border-emerald-900/50 text-[11px] text-slate-400 font-mono-hud">
            WASD / D-Pad: Di chuyển · Space / Nút đỏ: Bắn · K / Nộ: Laser xuyên phá · Esc: Menu
          </div>
          {hud.highScore > 0 && (
            <div className="mt-1.5 text-xs font-mono-hud text-amber-300/90">
              KỶ LỤC CAO NHẤT: {String(hud.highScore).padStart(6, '0')}
            </div>
          )}
        </div>
      </div>
    );
  }

  if (hud.phase === 'PAUSED') {
    return (
      <div className="fixed inset-0 z-30 flex items-center justify-center bg-black/75 p-4">
        <div className="w-full max-w-sm rounded-xl border border-emerald-700/50 bg-[#0b1511] p-5 shadow-2xl">
          <h2 className="text-xl font-bold text-center text-emerald-300 tracking-wide mb-4">
            TẠM DỪNG · MÀN {hud.stage}
          </h2>

          <div className="flex flex-col gap-2.5">
            <button
              type="button"
              onClick={onResume}
              className="flex items-center justify-center gap-2 min-h-[44px] w-full rounded-lg bg-amber-400 hover:bg-amber-300 text-slate-950 font-bold text-sm cursor-pointer"
            >
              <Play className="w-4 h-4 fill-slate-950" />
              <span>Tiếp tục chiến đấu</span>
            </button>

            <button
              type="button"
              onClick={onToggleMute}
              className="flex items-center justify-between min-h-[42px] w-full px-4 rounded-lg border border-emerald-800/60 bg-[#101e18] hover:bg-[#162920] text-emerald-100 text-sm cursor-pointer"
            >
              <span>Âm thanh 8-bit</span>
              <span className={`font-mono-hud font-bold ${hud.muted ? 'text-rose-400' : 'text-emerald-400'}`}>
                {hud.muted ? 'ĐANG TẮT' : 'ĐANG BẬT'}
              </span>
            </button>

            <button
              type="button"
              onClick={onToggleAllyTactic}
              className="flex items-center justify-between min-h-[42px] w-full px-4 rounded-lg border border-emerald-800/60 bg-[#101e18] hover:bg-[#162920] text-emerald-100 text-sm cursor-pointer"
            >
              <span>Đồng đội AI</span>
              <span className="flex items-center gap-1.5 font-semibold text-sky-300">
                {hud.allyTactic === 'ATTACK' ? (
                  <>
                    <Swords className="w-4 h-4" />
                    <span>Tấn công tự do</span>
                  </>
                ) : (
                  <>
                    <Shield className="w-4 h-4" />
                    <span>Thủ căn cứ</span>
                  </>
                )}
              </span>
            </button>

            <PWAInstallButton compact />

            <div className="grid grid-cols-2 gap-2 pt-1">
              <button
                type="button"
                onClick={onRestart}
                className="flex items-center justify-center gap-1.5 min-h-[42px] rounded-lg border border-slate-600/70 bg-slate-800/70 hover:bg-slate-700/70 text-slate-100 text-xs font-semibold cursor-pointer"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                <span>Chơi lại</span>
              </button>

              <button
                type="button"
                onClick={onReturnToTitle}
                className="flex items-center justify-center min-h-[42px] rounded-lg border border-rose-800/60 bg-rose-950/50 hover:bg-rose-900/60 text-rose-200 text-xs font-semibold cursor-pointer"
              >
                Màn hình chính
              </button>
            </div>
          </div>
        </div>
      </div>
    );
  }

  if (hud.phase === 'STAGE_CLEAR') {
    const k = hud.stageKills;
    return (
      <div className="fixed inset-0 z-30 flex items-center justify-center bg-black/75 p-4">
        <div className="w-full max-w-sm rounded-xl border border-amber-500/60 bg-[#0b1511] p-5 text-center shadow-2xl">
          <h2 className="text-xl font-bold text-amber-400 tracking-wide">
            HOÀN THÀNH MÀN {hud.stage}!
          </h2>
          <p className="text-xs text-emerald-300 mt-0.5">Đang chuyển sang màn tiếp theo...</p>

          <div className="mt-3 space-y-1.5 text-xs font-mono-hud border-y border-emerald-900/50 py-3">
            <div className="flex justify-between text-slate-300">
              <span>Xe Thường (100)</span>
              <span>× {k[EnemyType.BASIC]}</span>
            </div>
            <div className="flex justify-between text-sky-300">
              <span>Xe Nhanh (200)</span>
              <span>× {k[EnemyType.FAST]}</span>
            </div>
            <div className="flex justify-between text-lime-300">
              <span>Xe Bắn Nhanh (300)</span>
              <span>× {k[EnemyType.RAPID]}</span>
            </div>
            <div className="flex justify-between text-amber-300">
              <span>Xe Bọc Thép (400)</span>
              <span>× {k[EnemyType.ARMOR]}</span>
            </div>
            {k[EnemyType.BOSS] > 0 && (
              <div className="flex justify-between text-rose-400 font-bold">
                <span>Siêu Xe Trùm (2000)</span>
                <span>× {k[EnemyType.BOSS]}</span>
              </div>
            )}
          </div>

          <div className="mt-3 flex justify-between items-center font-mono-hud text-sm font-bold">
            <span className="text-slate-300">TỔNG ĐIỂM</span>
            <span className="text-amber-400">{String(hud.score).padStart(6, '0')}</span>
          </div>
        </div>
      </div>
    );
  }

  // GAME_OVER
  return (
    <div className="fixed inset-0 z-30 flex items-center justify-center bg-black/80 p-4">
      <div className="w-full max-w-sm rounded-xl border border-rose-600/60 bg-[#120b0d] p-5 text-center shadow-2xl">
        <h2 className="text-2xl font-bold text-rose-500 tracking-wider">GAME OVER</h2>
        <p className="mt-1 text-xs text-slate-300">
          {hud.eagleDead ? 'Căn cứ Đại Bàng đã bị phá hủy!' : 'Bạn đã hết mạng chiến đấu!'}
        </p>

        <div className="mt-4 rounded-lg border border-rose-900/50 bg-black/40 p-3 space-y-1.5 font-mono-hud text-xs">
          <div className="flex justify-between text-slate-300">
            <span>MÀN ĐẠT ĐƯỢC</span>
            <span className="text-white font-bold">{hud.stage}</span>
          </div>
          <div className="flex justify-between text-slate-300">
            <span>ĐIỂM SỐ</span>
            <span className="text-amber-400 font-bold">{String(hud.score).padStart(6, '0')}</span>
          </div>
          <div className="flex justify-between text-slate-400">
            <span>KỶ LỤC</span>
            <span className="text-emerald-300 font-bold">{String(hud.highScore).padStart(6, '0')}</span>
          </div>
        </div>

        <div className="mt-4 flex gap-2.5">
          <button
            type="button"
            onClick={onRestart}
            className="flex-1 flex items-center justify-center gap-2 min-h-[44px] rounded-lg bg-amber-400 hover:bg-amber-300 text-slate-950 font-bold text-sm cursor-pointer"
          >
            <RotateCcw className="w-4 h-4" />
            <span>CHƠI LẠI</span>
          </button>
          <button
            type="button"
            onClick={onReturnToTitle}
            className="min-h-[44px] px-4 rounded-lg border border-slate-600/70 bg-slate-800/70 hover:bg-slate-700/70 text-slate-200 text-xs font-semibold cursor-pointer"
          >
            Trang chủ
          </button>
        </div>
      </div>
    </div>
  );
};
