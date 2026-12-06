import {
  Bullet,
  CANVAS_HEIGHT,
  CANVAS_WIDTH,
  Direction,
  EnemyType,
  Explosion,
  FloatingText,
  GRID_COLS,
  GRID_ROWS,
  HALF_TILE,
  LaserBeam,
  Mine,
  Particle,
  PowerUp,
  PowerUpType,
  Tank,
  TILE_SIZE,
  TileType,
} from './types';

function drawSubBrick(ctx: CanvasRenderingContext2D, x: number, y: number): void {
  // 8x8 pixel brick block
  ctx.fillStyle = '#451a03';
  ctx.fillRect(x, y, HALF_TILE, HALF_TILE);

  // Top & bottom brick courses
  ctx.fillStyle = '#d9531e';
  ctx.fillRect(x, y + 1, 3, 3);
  ctx.fillRect(x + 4, y + 1, 4, 3);
  ctx.fillRect(x + 1, y + 5, 4, 3);
  ctx.fillRect(x + 6, y + 5, 2, 3);

  // Warm top highlight
  ctx.fillStyle = '#f59e0b';
  ctx.fillRect(x, y + 1, 3, 1);
  ctx.fillRect(x + 4, y + 1, 4, 1);
  ctx.fillRect(x + 1, y + 5, 4, 1);
}

function drawSubSteel(ctx: CanvasRenderingContext2D, x: number, y: number): void {
  ctx.fillStyle = '#475569';
  ctx.fillRect(x, y, HALF_TILE, HALF_TILE);
  ctx.fillStyle = '#cbd5e1';
  ctx.fillRect(x + 1, y + 1, HALF_TILE - 2, HALF_TILE - 2);
  ctx.fillStyle = '#f8fafc';
  ctx.fillRect(x + 1, y + 1, HALF_TILE - 3, 2);
  ctx.fillRect(x + 1, y + 1, 2, HALF_TILE - 3);
  ctx.fillStyle = '#64748b';
  ctx.fillRect(x + 3, y + 3, 2, 2);
}

export function drawTileBaseLayer(
  ctx: CanvasRenderingContext2D,
  tiles: TileType[][],
  subMask: number[][],
  animTime: number
): void {
  for (let r = 0; r < GRID_ROWS; r++) {
    for (let c = 0; c < GRID_COLS; c++) {
      const t = tiles[r][c];
      if (t === TileType.EMPTY || t === TileType.BUSH) continue;
      const x = c * TILE_SIZE;
      const y = r * TILE_SIZE;

      if (t === TileType.BRICK) {
        const mask = subMask[r][c];
        if (mask & 1) drawSubBrick(ctx, x, y);
        if (mask & 2) drawSubBrick(ctx, x + HALF_TILE, y);
        if (mask & 4) drawSubBrick(ctx, x, y + HALF_TILE);
        if (mask & 8) drawSubBrick(ctx, x + HALF_TILE, y + HALF_TILE);
      } else if (t === TileType.STEEL) {
        const mask = subMask[r][c];
        if (mask & 1) drawSubSteel(ctx, x, y);
        if (mask & 2) drawSubSteel(ctx, x + HALF_TILE, y);
        if (mask & 4) drawSubSteel(ctx, x, y + HALF_TILE);
        if (mask & 8) drawSubSteel(ctx, x + HALF_TILE, y + HALF_TILE);
      } else if (t === TileType.WATER) {
        ctx.fillStyle = '#1e3a8a';
        ctx.fillRect(x, y, TILE_SIZE, TILE_SIZE);
        const shift = Math.floor(animTime * 4) % 4;
        ctx.fillStyle = '#3b82f6';
        for (let wy = 2; wy < TILE_SIZE; wy += 5) {
          ctx.fillRect(x + ((shift + wy) % 5), y + wy, 5, 1);
          ctx.fillRect(x + ((shift + wy + 8) % 11), y + wy + 2, 4, 1);
        }
        ctx.fillStyle = '#93c5fd';
        ctx.fillRect(x + ((shift * 3) % 10) + 1, y + 4, 3, 1);
        ctx.fillRect(x + ((shift * 2 + 6) % 10) + 1, y + 11, 3, 1);
      } else if (t === TileType.ICE) {
        ctx.fillStyle = '#bae6fd';
        ctx.fillRect(x, y, TILE_SIZE, TILE_SIZE);
        ctx.fillStyle = '#e0f2fe';
        ctx.fillRect(x + 1, y + 1, TILE_SIZE - 2, TILE_SIZE - 2);
        ctx.fillStyle = '#7dd3fc';
        ctx.fillRect(x + 2, y + 3, 4, 1);
        ctx.fillRect(x + 9, y + 10, 5, 1);
        ctx.fillRect(x + 4, y + 12, 3, 1);
      } else if (t === TileType.BARREL) {
        // Explosive Red Fuel Barrel
        ctx.fillStyle = '#7f1d1d';
        ctx.fillRect(x + 3, y + 1, 10, 14);
        ctx.fillStyle = '#dc2626';
        ctx.fillRect(x + 4, y + 2, 8, 12);
        // Hazard yellow stripe
        ctx.fillStyle = '#facc15';
        ctx.fillRect(x + 3, y + 6, 10, 3);
        // Highlight & rim
        ctx.fillStyle = '#fca5a5';
        ctx.fillRect(x + 5, y + 3, 2, 3);
        ctx.fillRect(x + 5, y + 10, 2, 3);
        ctx.fillStyle = '#1f2937';
        ctx.fillRect(x + 3, y + 4, 10, 1);
        ctx.fillRect(x + 3, y + 11, 10, 1);
      } else if (t === TileType.EAGLE) {
        drawEagle(ctx, x, y, false);
      } else if (t === TileType.EAGLE_DEAD) {
        drawEagle(ctx, x, y, true);
      }
    }
  }
}

export function drawBushLayer(
  ctx: CanvasRenderingContext2D,
  tiles: TileType[][],
  animTime: number
): void {
  const sway = Math.floor(animTime * 2) % 2;
  for (let r = 0; r < GRID_ROWS; r++) {
    for (let c = 0; c < GRID_COLS; c++) {
      if (tiles[r][c] !== TileType.BUSH) continue;
      const x = c * TILE_SIZE;
      const y = r * TILE_SIZE;
      ctx.fillStyle = '#14532d';
      ctx.fillRect(x + 1, y + 1, 14, 14);
      ctx.fillStyle = '#16a34a';
      ctx.fillRect(x + 2, y + 2, 5, 5);
      ctx.fillRect(x + 9, y + 2, 5, 5);
      ctx.fillRect(x + 2, y + 9, 5, 5);
      ctx.fillRect(x + 9, y + 9, 5, 5);
      ctx.fillStyle = '#4ade80';
      ctx.fillRect(x + 3 + sway, y + 3, 2, 2);
      ctx.fillRect(x + 10, y + 4 - sway, 2, 2);
      ctx.fillRect(x + 4, y + 10, 2, 2);
      ctx.fillRect(x + 11 - sway, y + 11, 2, 2);
    }
  }
}

function drawEagle(ctx: CanvasRenderingContext2D, x: number, y: number, dead: boolean): void {
  if (dead) {
    ctx.fillStyle = '#374151';
    ctx.fillRect(x + 1, y + 4, 14, 10);
    ctx.fillStyle = '#6b7280';
    ctx.fillRect(x + 3, y + 6, 4, 6);
    ctx.fillRect(x + 9, y + 5, 5, 7);
    ctx.fillStyle = '#ef4444';
    ctx.fillRect(x + 6, y + 8, 2, 2);
    ctx.fillRect(x + 9, y + 10, 2, 2);
    return;
  }

  // Pixel Eagle Crest
  ctx.fillStyle = '#1e293b';
  ctx.fillRect(x + 1, y + 1, 14, 14);

  // Silver Wings
  ctx.fillStyle = '#94a3b8';
  ctx.fillRect(x + 2, y + 4, 4, 7);
  ctx.fillRect(x + 10, y + 4, 4, 7);
  ctx.fillStyle = '#e2e8f0';
  ctx.fillRect(x + 2, y + 4, 3, 2);
  ctx.fillRect(x + 11, y + 4, 3, 2);
  ctx.fillRect(x + 3, y + 7, 3, 2);
  ctx.fillRect(x + 10, y + 7, 3, 2);

  // Body & Crimson Core
  ctx.fillStyle = '#e2e8f0';
  ctx.fillRect(x + 6, y + 2, 4, 11);
  ctx.fillStyle = '#dc2626';
  ctx.fillRect(x + 7, y + 6, 2, 4);
  // Crown / Beak & Talons
  ctx.fillStyle = '#facc15';
  ctx.fillRect(x + 7, y + 2, 2, 2);
  ctx.fillRect(x + 5, y + 12, 6, 2);
}

interface TankPalette {
  dark: string;
  mid: string;
  light: string;
  track: string;
}

function getTankPalette(tank: Tank, animTime: number): TankPalette {
  if (tank.hitFlashTimer > 0) {
    return {
      dark: '#ffffff',
      mid: '#fef08a',
      light: '#ffffff',
      track: '#e2e8f0',
    };
  }

  if (tank.faction === 'PLAYER') {
    return {
      dark: '#a16207',
      mid: '#eab308',
      light: '#fef08a',
      track: '#713f12',
    };
  }

  if (tank.faction === 'ALLY') {
    return {
      dark: '#15803d',
      mid: '#22c55e',
      light: '#bbf7d0',
      track: '#14532d',
    };
  }

  // Flashing red dropper enemy
  if (tank.isDropper && Math.floor(animTime * 10) % 2 === 0) {
    return {
      dark: '#991b1b',
      mid: '#ef4444',
      light: '#fecaca',
      track: '#7f1d1d',
    };
  }

  switch (tank.enemyType) {
    case EnemyType.FAST:
      return {
        dark: '#0e7490',
        mid: '#38bdf8',
        light: '#e0f2fe',
        track: '#164e63',
      };
    case EnemyType.RAPID:
      return {
        dark: '#3f6212',
        mid: '#84cc16',
        light: '#ecfccb',
        track: '#365314',
      };
    case EnemyType.ARMOR:
      if (tank.hp >= 4) {
        return { dark: '#115e59', mid: '#14b8a6', light: '#ccfbf1', track: '#134e4a' };
      }
      if (tank.hp === 3) {
        return { dark: '#854d0e', mid: '#f59e0b', light: '#fef3c7', track: '#713f12' };
      }
      if (tank.hp === 2) {
        return { dark: '#4d7c0f', mid: '#a3e635', light: '#f7fee7', track: '#3f6212' };
      }
      return { dark: '#475569', mid: '#cbd5e1', light: '#f8fafc', track: '#334155' };
    case EnemyType.BOSS:
      return {
        dark: '#7f1d1d',
        mid: '#dc2626',
        light: '#fca5a5',
        track: '#334155',
      };
    default: // BASIC
      return {
        dark: '#475569',
        mid: '#cbd5e1',
        light: '#f8fafc',
        track: '#334155',
      };
  }
}

export function drawTank(ctx: CanvasRenderingContext2D, tank: Tank, animTime: number): void {
  const x = Math.round(tank.x);
  const y = Math.round(tank.y);

  // Spawn twinkle effect
  if (tank.spawnTimer > 0) {
    const phase = Math.floor(animTime * 14) % 4;
    const cx = x + tank.width / 2;
    const cy = y + tank.height / 2;
    const size = [3, 5, 7, 5][phase];
    ctx.fillStyle = tank.faction === 'PLAYER' ? '#fde047' : tank.faction === 'ALLY' ? '#4ade80' : '#f8fafc';
    ctx.fillRect(cx - size, cy - 1, size * 2, 2);
    ctx.fillRect(cx - 1, cy - size, 2, size * 2);
    return;
  }

  const pal = getTankPalette(tank, animTime);

  // 2x2 Mega Boss Tank rendering
  if (tank.enemyType === EnemyType.BOSS) {
    drawBossTank(ctx, tank, pal, animTime);
    return;
  }

  ctx.save();
  ctx.translate(x + 8, y + 8);
  ctx.rotate((tank.dir * Math.PI) / 2);

  // Left & Right Treads with animated links
  const treadOffset = Math.floor(tank.trackFrame) % 2;
  ctx.fillStyle = pal.track;
  ctx.fillRect(-7, -7, 3, 14);
  ctx.fillRect(4, -7, 3, 14);

  ctx.fillStyle = pal.light;
  for (let ty = -6 + treadOffset; ty < 7; ty += 3) {
    ctx.fillRect(-7, ty, 3, 1);
    ctx.fillRect(4, ty, 3, 1);
  }

  // Chassis Body
  ctx.fillStyle = pal.dark;
  ctx.fillRect(-4, -5, 8, 11);
  ctx.fillStyle = pal.mid;
  ctx.fillRect(-3, -4, 6, 9);
  ctx.fillStyle = pal.light;
  ctx.fillRect(-3, -4, 2, 7);

  // Turret
  ctx.fillStyle = pal.dark;
  ctx.fillRect(-2, -2, 5, 5);
  ctx.fillStyle = pal.light;
  ctx.fillRect(-1, -1, 3, 3);

  // Gun Barrel (scales visually with level)
  ctx.fillStyle = pal.light;
  const barrelWidth = tank.level >= 2 ? 2 : 2;
  const barrelLen = tank.level >= 1 ? 8 : 6;
  ctx.fillRect(-1, -barrelLen - 1, barrelWidth, barrelLen);
  if (tank.level >= 3) {
    // Muzzle brake accent for Level 3 Steel-Piercing
    ctx.fillStyle = '#facc15';
    ctx.fillRect(-2, -8, 4, 2);
  }

  ctx.restore();

  // Shield Invulnerability Aura
  if (tank.shieldTimer > 0) {
    const blink = Math.floor(animTime * 16) % 2;
    ctx.strokeStyle = blink === 0 ? '#f8fafc' : '#38bdf8';
    ctx.lineWidth = 1;
    ctx.strokeRect(x - 1.5, y - 1.5, tank.width + 3, tank.height + 3);
  }
}

function drawBossTank(
  ctx: CanvasRenderingContext2D,
  tank: Tank,
  pal: TankPalette,
  animTime: number
): void {
  const x = Math.round(tank.x);
  const y = Math.round(tank.y);

  ctx.save();
  ctx.translate(x + 16, y + 16);
  ctx.rotate((tank.dir * Math.PI) / 2);

  // Massive Treads
  const offset = Math.floor(tank.trackFrame) % 2;
  ctx.fillStyle = '#1e293b';
  ctx.fillRect(-15, -14, 6, 28);
  ctx.fillRect(9, -14, 6, 28);
  ctx.fillStyle = '#94a3b8';
  for (let ty = -13 + offset * 2; ty < 13; ty += 4) {
    ctx.fillRect(-15, ty, 6, 2);
    ctx.fillRect(9, ty, 6, 2);
  }

  // Heavy Armored Hull
  ctx.fillStyle = pal.dark;
  ctx.fillRect(-10, -12, 20, 24);
  ctx.fillStyle = pal.mid;
  ctx.fillRect(-8, -10, 16, 20);
  ctx.fillStyle = pal.light;
  ctx.fillRect(-8, -10, 3, 16);

  // Glowing Reactor Turret
  ctx.fillStyle = '#111827';
  ctx.fillRect(-6, -6, 12, 12);
  const pulse = Math.floor(animTime * 8) % 2 === 0;
  ctx.fillStyle = pulse ? '#facc15' : '#f97316';
  ctx.fillRect(-3, -3, 6, 6);

  // Triple Cannon Barrels
  ctx.fillStyle = '#e2e8f0';
  ctx.fillRect(-2, -16, 4, 10);
  ctx.fillStyle = '#94a3b8';
  ctx.fillRect(-7, -14, 2, 7);
  ctx.fillRect(5, -14, 2, 7);

  ctx.restore();

  // Boss mini HP bar above Boss
  const hpRatio = Math.max(0, tank.hp / tank.maxHp);
  ctx.fillStyle = '#09090b';
  ctx.fillRect(x, y - 4, 32, 3);
  ctx.fillStyle = hpRatio > 0.4 ? '#ef4444' : '#facc15';
  ctx.fillRect(x + 1, y - 3, Math.round(30 * hpRatio), 1);
}

export function drawBullets(ctx: CanvasRenderingContext2D, bullets: Bullet[]): void {
  for (const b of bullets) {
    const bx = Math.round(b.x);
    const by = Math.round(b.y);
    ctx.fillStyle = b.power >= 2 ? '#fde047' : '#f8fafc';
    if (b.dir === Direction.UP || b.dir === Direction.DOWN) {
      ctx.fillRect(bx - 1, by - 2, 3, 4);
    } else {
      ctx.fillRect(bx - 2, by - 1, 4, 3);
    }
  }
}

export function drawLasers(ctx: CanvasRenderingContext2D, lasers: LaserBeam[]): void {
  for (const l of lasers) {
    const alpha = Math.max(0, l.timer / l.maxTimer);
    ctx.save();
    ctx.globalAlpha = alpha;
    const thickness = Math.max(4, Math.round(12 * alpha));
    const half = thickness / 2;

    if (l.dir === Direction.UP) {
      ctx.fillStyle = '#38bdf8';
      ctx.fillRect(l.x - half, 0, thickness, l.y);
      ctx.fillStyle = '#ffffff';
      ctx.fillRect(l.x - 1, 0, 2, l.y);
    } else if (l.dir === Direction.DOWN) {
      ctx.fillStyle = '#38bdf8';
      ctx.fillRect(l.x - half, l.y, thickness, CANVAS_HEIGHT - l.y);
      ctx.fillStyle = '#ffffff';
      ctx.fillRect(l.x - 1, l.y, 2, CANVAS_HEIGHT - l.y);
    } else if (l.dir === Direction.LEFT) {
      ctx.fillStyle = '#38bdf8';
      ctx.fillRect(0, l.y - half, l.x, thickness);
      ctx.fillStyle = '#ffffff';
      ctx.fillRect(0, l.y - 1, l.x, 2);
    } else {
      ctx.fillStyle = '#38bdf8';
      ctx.fillRect(l.x, l.y - half, CANVAS_WIDTH - l.x, thickness);
      ctx.fillStyle = '#ffffff';
      ctx.fillRect(l.x, l.y - 1, CANVAS_WIDTH - l.x, 2);
    }
    ctx.restore();
  }
}

export function drawMines(ctx: CanvasRenderingContext2D, mines: Mine[], animTime: number): void {
  for (const m of mines) {
    const mx = Math.round(m.x);
    const my = Math.round(m.y);
    ctx.fillStyle = '#1e293b';
    ctx.fillRect(mx - 4, my - 4, 8, 8);
    ctx.fillStyle = '#475569';
    ctx.fillRect(mx - 3, my - 3, 6, 6);
    const blink = Math.floor(animTime * (m.armTimer > 0 ? 12 : 4)) % 2 === 0;
    ctx.fillStyle = blink ? '#ef4444' : '#facc15';
    ctx.fillRect(mx - 1, my - 1, 2, 2);
  }
}

export function drawPowerUps(ctx: CanvasRenderingContext2D, powerUps: PowerUp[], animTime: number): void {
  for (const p of powerUps) {
    // Classic Battle City blink near expiry or rhythmic pulse
    if (p.timer < 3 && Math.floor(animTime * 12) % 2 === 0) continue;
    if (Math.floor(animTime * 6) % 5 === 0) continue;

    const x = Math.round(p.x);
    const y = Math.round(p.y);

    // Badge frame
    ctx.fillStyle = '#0f172a';
    ctx.fillRect(x, y, 16, 16);
    ctx.fillStyle = '#cbd5e1';
    ctx.fillRect(x + 1, y + 1, 14, 14);
    ctx.fillStyle = '#1e293b';
    ctx.fillRect(x + 2, y + 2, 12, 12);

    switch (p.type) {
      case PowerUpType.STAR:
        ctx.fillStyle = '#facc15';
        ctx.fillRect(x + 7, y + 3, 2, 10);
        ctx.fillRect(x + 3, y + 6, 10, 2);
        ctx.fillRect(x + 5, y + 5, 6, 5);
        break;
      case PowerUpType.SHIELD:
        ctx.fillStyle = '#38bdf8';
        ctx.fillRect(x + 4, y + 4, 8, 6);
        ctx.fillRect(x + 5, y + 10, 6, 2);
        ctx.fillStyle = '#f8fafc';
        ctx.fillRect(x + 6, y + 5, 4, 3);
        break;
      case PowerUpType.CLOCK:
        ctx.fillStyle = '#f8fafc';
        ctx.fillRect(x + 4, y + 4, 8, 8);
        ctx.fillStyle = '#dc2626';
        ctx.fillRect(x + 7, y + 5, 1, 4);
        ctx.fillRect(x + 7, y + 8, 3, 1);
        break;
      case PowerUpType.SHOVEL:
        ctx.fillStyle = '#eab308';
        ctx.fillRect(x + 4, y + 9, 8, 4);
        ctx.fillStyle = '#cbd5e1';
        ctx.fillRect(x + 7, y + 3, 2, 7);
        break;
      case PowerUpType.GRENADE:
        ctx.fillStyle = '#ef4444';
        ctx.fillRect(x + 5, y + 5, 6, 7);
        ctx.fillStyle = '#facc15';
        ctx.fillRect(x + 7, y + 3, 3, 2);
        break;
      case PowerUpType.TANK:
        ctx.fillStyle = '#22c55e';
        ctx.fillRect(x + 4, y + 5, 8, 7);
        ctx.fillStyle = '#bbf7d0';
        ctx.fillRect(x + 7, y + 3, 2, 5);
        break;
    }
  }
}

export function drawExplosions(
  ctx: CanvasRenderingContext2D,
  explosions: Explosion[],
  particles: Particle[],
  floatingTexts: FloatingText[]
): void {
  for (const e of explosions) {
    const progress = 1 - e.timer / e.maxTimer;
    const r = e.radius * (0.45 + 0.75 * Math.sin(progress * Math.PI));
    const cx = Math.round(e.x);
    const cy = Math.round(e.y);

    // Retro pixel starburst layers matching the reference screenshot!
    ctx.fillStyle = '#fef2f2';
    ctx.fillRect(cx - r * 0.7, cy - r * 0.3, r * 1.4, r * 0.6);
    ctx.fillRect(cx - r * 0.3, cy - r * 0.7, r * 0.6, r * 1.4);

    ctx.fillStyle = '#f97316';
    ctx.fillRect(cx - r * 0.45, cy - r * 0.45, r * 0.9, r * 0.9);

    ctx.fillStyle = '#ef4444';
    ctx.fillRect(cx - r * 0.2, cy - r * 0.2, r * 0.4, r * 0.4);
  }

  for (const p of particles) {
    ctx.fillStyle = p.color;
    ctx.fillRect(Math.round(p.x), Math.round(p.y), p.size, p.size);
  }

  for (const ft of floatingTexts) {
    ctx.fillStyle = '#000000';
    ctx.font = 'bold 7px monospace';
    ctx.textAlign = 'center';
    ctx.fillText(ft.text, Math.round(ft.x) + 1, Math.round(ft.y) + 1);
    ctx.fillStyle = ft.color;
    ctx.fillText(ft.text, Math.round(ft.x), Math.round(ft.y));
  }
}
