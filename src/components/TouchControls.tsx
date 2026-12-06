import React, { useCallback, useRef, useState } from 'react';
import { Menu, Shield, Swords, Zap } from 'lucide-react';
import { Direction, HudSnapshot } from '../game/types';

interface TouchControlsProps {
  hud: HudSnapshot;
  onOpenMenu: () => void;
  onDirectionChange: (dir: Direction | null) => void;
  onFireChange: (pressed: boolean) => void;
  onOverdrive: () => void;
  onToggleAllyTactic: () => void;
}

export const LeftBezelControls: React.FC<
  Pick<TouchControlsProps, 'hud' | 'onOpenMenu' | 'onFireChange' | 'onOverdrive'>
> = ({ hud, onOpenMenu, onFireChange, onOverdrive }) => {
  const [fireActive, setFireActive] = useState(false);
  const firePointerId = useRef<number | null>(null);

  const handleFireDown = (e: React.PointerEvent<HTMLButtonElement>) => {
    e.preventDefault();
    e.currentTarget.setPointerCapture(e.pointerId);
    firePointerId.current = e.pointerId;
    setFireActive(true);
    onFireChange(true);
  };

  const handleFireUp = (e: React.PointerEvent<HTMLButtonElement>) => {
    if (firePointerId.current !== e.pointerId) return;
    e.preventDefault();
    firePointerId.current = null;
    setFireActive(false);
    onFireChange(false);
  };

  const overdriveReady = hud.overdrive >= 100;

  return (
    <div className="flex h-full flex-col justify-between items-center py-3 px-2 sm:py-4 sm:px-3 select-none">
      {/* Top-Left: Compact MENU Button */}
      <button
        type="button"
        onClick={onOpenMenu}
        className="flex items-center justify-center gap-2 min-h-[42px] px-3.5 py-2 rounded-lg border border-emerald-700/40 bg-[#0d1914] text-emerald-50 text-xs sm:text-sm font-semibold tracking-wide hover:bg-[#14271f] active:scale-95 transition-transform whitespace-nowrap shrink-0 cursor-pointer"
      >
        <Menu className="w-4 h-4 text-emerald-300" />
        <span>MENU</span>
      </button>

      {/* Bottom-Left: Overdrive + Large Crimson Fire Button */}
      <div className="flex flex-col items-center gap-2.5 mb-1 sm:mb-2">
        {/* Overdrive Laser Skill Button */}
        <button
          type="button"
          onPointerDown={(e) => {
            e.preventDefault();
            if (overdriveReady) onOverdrive();
          }}
          disabled={!overdriveReady}
          aria-label="Tuyệt kỹ Nộ khí"
          className={`relative flex items-center justify-center gap-1.5 min-h-[38px] px-3 py-1.5 rounded-lg border text-xs font-bold tracking-wide transition-transform whitespace-nowrap shrink-0 ${
            overdriveReady
              ? 'bg-sky-500 border-sky-200 text-slate-950 shadow-[0_0_14px_rgba(56,189,248,0.7)] active:scale-95 cursor-pointer'
              : 'bg-[#0e1a15] border-slate-700/70 text-slate-400 opacity-75 cursor-not-allowed'
          }`}
        >
          <Zap className={`w-3.5 h-3.5 ${overdriveReady ? 'text-slate-950 fill-slate-950' : 'text-sky-400'}`} />
          <span className="font-mono-hud">{overdriveReady ? 'XUYÊN PHÁ!' : `NỘ ${hud.overdrive}%`}</span>
        </button>

        {/* Large Glossy Crimson Fire Button */}
        <button
          type="button"
          onPointerDown={handleFireDown}
          onPointerUp={handleFireUp}
          onPointerCancel={handleFireUp}
          aria-label="Bắn đạn"
          className={`relative w-[74px] h-[74px] sm:w-[86px] sm:h-[86px] rounded-full border-[3px] border-amber-400/90 flex items-center justify-center transition-transform cursor-pointer touch-none ${
            fireActive ? 'scale-92 brightness-110' : 'scale-100'
          }`}
          style={{
            background:
              'radial-gradient(circle at 35% 30%, #ff6b6b 0%, #dc2626 48%, #7f1d1d 100%)',
            boxShadow: fireActive
              ? '0 0 18px rgba(239,68,68,0.8), inset 0 3px 8px rgba(0,0,0,0.5)'
              : '0 4px 14px rgba(0,0,0,0.7), inset 0 2px 6px rgba(255,255,255,0.35)',
          }}
        >
          {/* Classic Rocket / Shell Burst SVG matching reference */}
          <svg viewBox="0 0 40 40" className="w-10 h-10 sm:w-11 sm:h-11 drop-shadow">
            <path
              d="M27 9L17 19L15 15L11 21L6 19L11 24L8 29L15 26L18 32L21 26L26 28L22 22L31 13L27 9Z"
              fill="#ffffff"
            />
            <polygon points="31,8 22,13 26,17" fill="#fef08a" />
          </svg>
        </button>
      </div>
    </div>
  );
};

export const RightBezelControls: React.FC<
  Pick<TouchControlsProps, 'hud' | 'onDirectionChange' | 'onToggleAllyTactic'>
> = ({ hud, onDirectionChange, onToggleAllyTactic }) => {
  const dpadRef = useRef<HTMLDivElement | null>(null);
  const activePointerId = useRef<number | null>(null);
  const [activeDir, setActiveDir] = useState<Direction | null>(null);

  const computeDirFromPointer = useCallback(
    (clientX: number, clientY: number) => {
      const el = dpadRef.current;
      if (!el) return;
      const rect = el.getBoundingClientRect();
      const cx = rect.left + rect.width / 2;
      const cy = rect.top + rect.height / 2;
      const dx = clientX - cx;
      const dy = clientY - cy;
      const dist = Math.hypot(dx, dy);

      if (dist < 10) {
        setActiveDir(null);
        onDirectionChange(null);
        return;
      }

      let dir: Direction;
      if (Math.abs(dx) > Math.abs(dy)) {
        dir = dx > 0 ? Direction.RIGHT : Direction.LEFT;
      } else {
        dir = dy > 0 ? Direction.DOWN : Direction.UP;
      }

      setActiveDir(dir);
      onDirectionChange(dir);
    },
    [onDirectionChange]
  );

  const handlePadDown = (e: React.PointerEvent<HTMLDivElement>) => {
    e.preventDefault();
    e.currentTarget.setPointerCapture(e.pointerId);
    activePointerId.current = e.pointerId;
    computeDirFromPointer(e.clientX, e.clientY);
  };

  const handlePadMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (activePointerId.current !== e.pointerId) return;
    e.preventDefault();
    computeDirFromPointer(e.clientX, e.clientY);
  };

  const handlePadUp = (e: React.PointerEvent<HTMLDivElement>) => {
    if (activePointerId.current !== e.pointerId) return;
    e.preventDefault();
    activePointerId.current = null;
    setActiveDir(null);
    onDirectionChange(null);
  };

  return (
    <div className="flex h-full flex-col justify-between items-center py-2.5 px-2 sm:py-3.5 sm:px-3 select-none">
      {/* Top-Right: HUD Panel + Quick Ally AI Tactic Toggle */}
      <div className="w-full max-w-[168px] flex flex-col gap-1.5">
        <div className="w-full rounded-lg border border-emerald-700/40 bg-[#0d1814] px-2.5 py-2 text-[11px] sm:text-xs">
          <div className="flex items-center justify-between border-b border-emerald-900/50 pb-1 mb-1">
            <span className="font-bold text-emerald-300 tracking-wide">
              MÀN {hud.stage}
            </span>
            <span className="font-mono-hud text-slate-300 text-[11px]">
              ĐỊCH {hud.enemiesRemaining}
            </span>
          </div>

          <div className="grid grid-cols-2 gap-x-2 gap-y-0.5 font-mono-hud text-[11px]">
            <div className="flex items-center justify-between text-slate-300">
              <span>TIME</span>
              <span className="text-white font-bold">{hud.timeLeft}</span>
            </div>
            <div className="flex items-center justify-between text-rose-400">
              <span>♥ LEFT</span>
              <span className="text-white font-bold">{hud.lives}</span>
            </div>
            <div className="col-span-2 flex items-center justify-between text-slate-300">
              <span>SCORE</span>
              <span className="text-amber-400 font-bold">
                {String(hud.score).padStart(6, '0')}
              </span>
            </div>
          </div>

          {/* Upgrade Tier & Overdrive Bar */}
          <div className="mt-1.5 pt-1 border-t border-emerald-900/40 flex items-center justify-between text-[10px] font-mono-hud">
            <span className="text-amber-300">★ CẤP {hud.weaponLevel + 1}</span>
            <span className={hud.overdrive >= 100 ? 'text-sky-300 font-bold' : 'text-slate-400'}>
              NỘ {hud.overdrive}%
            </span>
          </div>
          <div className="mt-1 h-1.5 w-full rounded-full bg-slate-900 overflow-hidden">
            <div
              className={`h-full transition-all duration-100 ${
                hud.overdrive >= 100 ? 'bg-sky-400' : 'bg-amber-400'
              }`}
              style={{ width: `${hud.overdrive}%` }}
            />
          </div>

          {/* Boss HP Strip when on Boss Stage */}
          {hud.isBossStage && hud.bossMaxHp > 0 && (
            <div className="mt-1.5 pt-1 border-t border-rose-900/50">
              <div className="flex items-center justify-between text-[10px] font-mono-hud text-rose-300">
                <span>BOSS</span>
                <span>
                  {hud.bossHp}/{hud.bossMaxHp}
                </span>
              </div>
              <div className="mt-0.5 h-1.5 w-full rounded-full bg-slate-900 overflow-hidden">
                <div
                  className="h-full bg-rose-500 transition-all duration-100"
                  style={{ width: `${Math.round((hud.bossHp / hud.bossMaxHp) * 100)}%` }}
                />
              </div>
            </div>
          )}
        </div>

        {/* Quick Ally AI Tactic Toggle */}
        <button
          type="button"
          onClick={onToggleAllyTactic}
          className={`w-full flex items-center justify-center gap-1.5 min-h-[34px] px-2 py-1 rounded-md border text-[11px] font-semibold transition-colors cursor-pointer whitespace-nowrap ${
            hud.allyTactic === 'ATTACK'
              ? 'bg-emerald-950/80 border-emerald-600/60 text-emerald-200 hover:bg-emerald-900/70'
              : 'bg-sky-950/80 border-sky-500/60 text-sky-200 hover:bg-sky-900/70'
          }`}
        >
          {hud.allyTactic === 'ATTACK' ? (
            <>
              <Swords className="w-3.5 h-3.5 text-emerald-400 shrink-0" />
              <span>AI: Tấn công tự do</span>
            </>
          ) : (
            <>
              <Shield className="w-3.5 h-3.5 text-sky-400 shrink-0" />
              <span>AI: Thủ căn cứ</span>
            </>
          )}
        </button>
      </div>

      {/* Bottom-Right: Continuous-Slide Circular Cross D-Pad */}
      <div
        ref={dpadRef}
        onPointerDown={handlePadDown}
        onPointerMove={handlePadMove}
        onPointerUp={handlePadUp}
        onPointerCancel={handlePadUp}
        role="group"
        aria-label="Phím di chuyển 4 hướng"
        className="relative w-[118px] h-[118px] sm:w-[136px] sm:h-[136px] rounded-full border border-slate-600/60 bg-[#0c1614]/80 flex items-center justify-center touch-none cursor-pointer"
      >
        {/* Cross Arms */}
        {/* Vertical Arm */}
        <div className="absolute w-[36%] h-[84%] rounded-md bg-[#263244] border border-slate-500/40" />
        {/* Horizontal Arm */}
        <div className="absolute h-[36%] w-[84%] rounded-md bg-[#263244] border border-slate-500/40" />
        {/* Inner Cross Fill to hide seam */}
        <div className="absolute w-[34%] h-[82%] rounded-md bg-[#263244]" />
        <div className="absolute h-[34%] w-[82%] rounded-md bg-[#263244]" />

        {/* Directional Highlight & Triangles */}
        <div
          className={`absolute top-[11%] flex items-center justify-center w-7 h-7 rounded ${
            activeDir === Direction.UP ? 'bg-emerald-500/35' : ''
          }`}
        >
          <span className="text-[10px] text-slate-100 leading-none">▲</span>
        </div>
        <div
          className={`absolute bottom-[11%] flex items-center justify-center w-7 h-7 rounded ${
            activeDir === Direction.DOWN ? 'bg-emerald-500/35' : ''
          }`}
        >
          <span className="text-[10px] text-slate-100 leading-none">▼</span>
        </div>
        <div
          className={`absolute left-[11%] flex items-center justify-center w-7 h-7 rounded ${
            activeDir === Direction.LEFT ? 'bg-emerald-500/35' : ''
          }`}
        >
          <span className="text-[10px] text-slate-100 leading-none">◀</span>
        </div>
        <div
          className={`absolute right-[11%] flex items-center justify-center w-7 h-7 rounded ${
            activeDir === Direction.RIGHT ? 'bg-emerald-500/35' : ''
          }`}
        >
          <span className="text-[10px] text-slate-100 leading-none">▶</span>
        </div>

        {/* Center Pivot */}
        <div className="relative z-10 w-5 h-5 rounded-full border border-slate-500/60 bg-[#1e293b]" />
      </div>
    </div>
  );
};
