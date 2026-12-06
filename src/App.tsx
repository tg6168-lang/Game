import React, { useCallback, useEffect, useRef, useState } from 'react';
import { RotateCw } from 'lucide-react';
import { GameModals } from './components/GameModals';
import { LeftBezelControls, RightBezelControls } from './components/TouchControls';
import { BattleCityEngine } from './game/engine';
import { sound } from './game/sound';
import {
  CANVAS_HEIGHT,
  CANVAS_WIDTH,
  Direction,
  EnemyType,
  HudSnapshot,
} from './game/types';

const INITIAL_HUD: HudSnapshot = {
  phase: 'TITLE',
  stage: 1,
  timeLeft: 240,
  lives: 3,
  score: 0,
  highScore: 0,
  enemiesRemaining: 10,
  totalEnemies: 10,
  weaponLevel: 0,
  overdrive: 0,
  allyAlive: true,
  allyTactic: 'ATTACK',
  isBossStage: false,
  bossHp: 0,
  bossMaxHp: 0,
  stageKills: {
    [EnemyType.BASIC]: 0,
    [EnemyType.FAST]: 0,
    [EnemyType.RAPID]: 0,
    [EnemyType.ARMOR]: 0,
    [EnemyType.BOSS]: 0,
  },
  muted: false,
  eagleDead: false,
  shieldTimer: 0,
  freezeTimer: 0,
  shovelTimer: 0,
};

export default function App() {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const engineRef = useRef<BattleCityEngine | null>(null);
  const [hud, setHud] = useState<HudSnapshot>(INITIAL_HUD);
  const [dismissPortraitHint, setDismissPortraitHint] = useState(false);

  // Initialize isolated 60fps Canvas Game Engine once
  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;

    const engine = new BattleCityEngine(canvas, (snapshot) => {
      setHud(snapshot);
    });
    engineRef.current = engine;
    engine.startLoop();

    return () => {
      engine.destroy();
      engineRef.current = null;
    };
  }, []);

  // Keyboard support + window blur input cleanup
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      const eng = engineRef.current;
      if (!eng) return;

      const code = e.code;
      if (
        ['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight', 'Space'].includes(code)
      ) {
        e.preventDefault();
      }

      if (code === 'Escape' || code === 'KeyP') {
        setHud((curr) => {
          if (curr.phase === 'PLAYING') eng.pauseGame();
          else if (curr.phase === 'PAUSED') eng.resumeGame();
          return curr;
        });
        return;
      }

      if (code === 'KeyW' || code === 'ArrowUp') eng.input.up = true;
      if (code === 'KeyS' || code === 'ArrowDown') eng.input.down = true;
      if (code === 'KeyA' || code === 'ArrowLeft') eng.input.left = true;
      if (code === 'KeyD' || code === 'ArrowRight') eng.input.right = true;

      if (code === 'Space' || code === 'KeyJ') {
        if (!eng.input.fireHeld) {
          eng.input.fireJustPressed = true;
        }
        eng.input.fireHeld = true;
      }

      if (code === 'KeyK' || code === 'KeyE' || code === 'ShiftLeft' || code === 'ShiftRight') {
        eng.input.overdriveJustPressed = true;
      }
    };

    const handleKeyUp = (e: KeyboardEvent) => {
      const eng = engineRef.current;
      if (!eng) return;
      const code = e.code;
      if (code === 'KeyW' || code === 'ArrowUp') eng.input.up = false;
      if (code === 'KeyS' || code === 'ArrowDown') eng.input.down = false;
      if (code === 'KeyA' || code === 'ArrowLeft') eng.input.left = false;
      if (code === 'KeyD' || code === 'ArrowRight') eng.input.right = false;
      if (code === 'Space' || code === 'KeyJ') eng.input.fireHeld = false;
    };

    const handleBlur = () => {
      engineRef.current?.clearInputs();
    };

    window.addEventListener('keydown', handleKeyDown);
    window.addEventListener('keyup', handleKeyUp);
    window.addEventListener('blur', handleBlur);
    return () => {
      window.removeEventListener('keydown', handleKeyDown);
      window.removeEventListener('keyup', handleKeyUp);
      window.removeEventListener('blur', handleBlur);
    };
  }, []);

  const requestLandscapeFullscreen = useCallback(() => {
    try {
      const el = document.documentElement as HTMLElement & {
        webkitRequestFullscreen?: () => Promise<void>;
      };
      if (!document.fullscreenElement && el.requestFullscreen) {
        el.requestFullscreen().catch(() => {});
      } else if (!document.fullscreenElement && el.webkitRequestFullscreen) {
        el.webkitRequestFullscreen().catch(() => {});
      }
      const orientation = screen.orientation as ScreenOrientation & {
        lock?: (o: string) => Promise<void>;
      };
      if (orientation?.lock) {
        orientation.lock('landscape').catch(() => {});
      }
    } catch {
      // Ignore in sandboxed iframe or desktop browsers
    }
  }, []);

  const handleStartGame = useCallback(
    (startStage: number = 1) => {
      sound.unlock();
      requestLandscapeFullscreen();
      engineRef.current?.startNewGame(startStage);
    },
    [requestLandscapeFullscreen]
  );

  const handleDirectionChange = useCallback((dir: Direction | null) => {
    const eng = engineRef.current;
    if (!eng) return;
    eng.input.up = dir === Direction.UP;
    eng.input.down = dir === Direction.DOWN;
    eng.input.left = dir === Direction.LEFT;
    eng.input.right = dir === Direction.RIGHT;
  }, []);

  const handleFireChange = useCallback((pressed: boolean) => {
    const eng = engineRef.current;
    if (!eng) return;
    sound.unlock();
    if (pressed && !eng.input.fireHeld) {
      eng.input.fireJustPressed = true;
    }
    eng.input.fireHeld = pressed;
  }, []);

  const handleOverdrive = useCallback(() => {
    const eng = engineRef.current;
    if (!eng) return;
    sound.unlock();
    eng.input.overdriveJustPressed = true;
  }, []);

  const handleOpenMenu = useCallback(() => {
    sound.unlock();
    engineRef.current?.pauseGame();
  }, []);

  const handleResume = useCallback(() => {
    engineRef.current?.resumeGame();
  }, []);

  const handleRestart = useCallback(() => {
    sound.unlock();
    engineRef.current?.startNewGame(1);
  }, []);

  const handleReturnToTitle = useCallback(() => {
    engineRef.current?.returnToTitle();
  }, []);

  const handleToggleMute = useCallback(() => {
    sound.unlock();
    engineRef.current?.toggleMute();
  }, []);

  const handleToggleAllyTactic = useCallback(() => {
    sound.unlock();
    engineRef.current?.toggleAllyTactic();
  }, []);

  return (
    <main
      onContextMenu={(e) => e.preventDefault()}
      className="relative w-screen h-[100dvh] bg-[#08110d] overflow-hidden flex items-center justify-between select-none"
    >
      {/* Left Control Bezel */}
      <aside className="flex-1 min-w-[104px] h-full z-10">
        <LeftBezelControls
          hud={hud}
          onOpenMenu={handleOpenMenu}
          onFireChange={handleFireChange}
          onOverdrive={handleOverdrive}
        />
      </aside>

      {/* Center 19x13 Battle City Canvas Arena */}
      <section className="relative h-full flex items-center justify-center shrink-0">
        <div
          className="relative aspect-[19/13] bg-black border-x border-emerald-950/80 shadow-[0_0_40px_rgba(0,0,0,0.9)]"
          style={{
            height: 'min(100dvh, calc((100vw - 236px) * 13 / 19))',
          }}
        >
          <canvas
            ref={canvasRef}
            width={CANVAS_WIDTH}
            height={CANVAS_HEIGHT}
            className="w-full h-full pixel-canvas block"
          />
        </div>
      </section>

      {/* Right Control Bezel & HUD */}
      <aside className="flex-1 min-w-[122px] h-full z-10">
        <RightBezelControls
          hud={hud}
          onDirectionChange={handleDirectionChange}
          onToggleAllyTactic={handleToggleAllyTactic}
        />
      </aside>

      {/* Title / Pause / Stage Clear / Game Over Modals */}
      <GameModals
        hud={hud}
        onStartGame={handleStartGame}
        onResume={handleResume}
        onRestart={handleRestart}
        onReturnToTitle={handleReturnToTitle}
        onToggleMute={handleToggleMute}
        onToggleAllyTactic={handleToggleAllyTactic}
      />

      {/* Mobile Portrait Orientation Prompt */}
      {!dismissPortraitHint && (
        <div className="portrait-warning fixed inset-0 z-50 flex-col items-center justify-center bg-[#08110d]/95 p-6 text-center">
          <RotateCw className="w-12 h-12 text-amber-400 mb-3 animate-spin" style={{ animationDuration: '3s' }} />
          <h2 className="text-lg font-bold text-white">Xoay ngang điện thoại để chơi</h2>
          <p className="mt-1.5 text-sm text-emerald-200/80 max-w-xs">
            Tựa game được thiết kế tối ưu cho màn hình ngang (Landscape) với cụm điều khiển 2 bên.
          </p>
          <button
            type="button"
            onClick={() => {
              requestLandscapeFullscreen();
              setDismissPortraitHint(true);
            }}
            className="mt-5 min-h-[44px] px-5 py-2.5 rounded-lg border border-emerald-700 bg-[#11221b] text-emerald-200 text-sm font-semibold cursor-pointer"
          >
            Tiếp tục
          </button>
        </div>
      )}
    </main>
  );
}
