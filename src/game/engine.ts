import { getLevel, parseMapGrid } from './levels';
import { sound } from './sound';
import {
  drawBullets,
  drawBushLayer,
  drawExplosions,
  drawLasers,
  drawMines,
  drawPowerUps,
  drawTank,
  drawTileBaseLayer,
} from './sprites';
import {
  AllyTactic,
  Bullet,
  CANVAS_HEIGHT,
  CANVAS_WIDTH,
  Direction,
  EAGLE_COL,
  EAGLE_ROW,
  EnemyType,
  Explosion,
  FloatingText,
  GamePhase,
  GRID_COLS,
  GRID_ROWS,
  HALF_TILE,
  HudSnapshot,
  InputState,
  LaserBeam,
  Mine,
  Particle,
  PowerUp,
  PowerUpType,
  Tank,
  TankFaction,
  TILE_SIZE,
  TileType,
} from './types';

const ENEMY_SPAWN_COLS = [0, 9, 18];
const HIGH_SCORE_KEY = 'battle_city_1990_highscore';

const DIR_DX: Record<Direction, number> = {
  [Direction.UP]: 0,
  [Direction.RIGHT]: 1,
  [Direction.DOWN]: 0,
  [Direction.LEFT]: -1,
};

const DIR_DY: Record<Direction, number> = {
  [Direction.UP]: -1,
  [Direction.RIGHT]: 0,
  [Direction.DOWN]: 1,
  [Direction.LEFT]: 0,
};

const ENEMY_SCORE: Record<EnemyType, number> = {
  [EnemyType.BASIC]: 100,
  [EnemyType.FAST]: 200,
  [EnemyType.RAPID]: 300,
  [EnemyType.ARMOR]: 400,
  [EnemyType.BOSS]: 2000,
};

export class BattleCityEngine {
  private canvas: HTMLCanvasElement;
  private ctx: CanvasRenderingContext2D;
  private onHudUpdate: (hud: HudSnapshot) => void;

  private rafId: number | null = null;
  private lastTimestamp: number = 0;
  private animTime: number = 0;
  private hudSyncTimer: number = 0;

  private phase: GamePhase = 'TITLE';
  private stage: number = 1;
  private timeLeft: number = 240;
  private lives: number = 3;
  private score: number = 0;
  private highScore: number = 0;
  private overdrive: number = 0;
  private playerWeaponLevel: number = 0;
  private allyTactic: AllyTactic = 'ATTACK';
  private isBossStage: boolean = false;

  private tiles: TileType[][] = [];
  private subMask: number[][] = [];
  private eagleDead: boolean = false;

  private tanks: Tank[] = [];
  private bullets: Bullet[] = [];
  private lasers: LaserBeam[] = [];
  private powerUps: PowerUp[] = [];
  private mines: Mine[] = [];
  private particles: Particle[] = [];
  private explosions: Explosion[] = [];
  private floatingTexts: FloatingText[] = [];

  private enemyQueue: EnemyType[] = [];
  private totalEnemiesInStage: number = 0;
  private enemySpawnTimer: number = 0;
  private spawnIndex: number = 0;
  private enemiesSpawnedCount: number = 0;

  private allyRespawnTimer: number = 0;
  private playerRespawnTimer: number = 0;

  private freezeTimer: number = 0;
  private shovelTimer: number = 0;
  private stageIntroTimer: number = 0;
  private stageClearTimer: number = 0;

  private hitstopTimer: number = 0;
  private shakeTimer: number = 0;
  private shakeIntensity: number = 0;

  private stageKills: Record<EnemyType, number> = {
    [EnemyType.BASIC]: 0,
    [EnemyType.FAST]: 0,
    [EnemyType.RAPID]: 0,
    [EnemyType.ARMOR]: 0,
    [EnemyType.BOSS]: 0,
  };

  private nextEntityId: number = 1;

  public input: InputState = {
    up: false,
    down: false,
    left: false,
    right: false,
    fireHeld: false,
    fireJustPressed: false,
    overdriveJustPressed: false,
  };

  constructor(canvas: HTMLCanvasElement, onHudUpdate: (hud: HudSnapshot) => void) {
    this.canvas = canvas;
    const context = canvas.getContext('2d');
    if (!context) {
      throw new Error('Could not acquire 2D canvas context');
    }
    this.ctx = context;
    this.ctx.imageSmoothingEnabled = false;
    this.onHudUpdate = onHudUpdate;

    try {
      const saved = localStorage.getItem(HIGH_SCORE_KEY);
      if (saved) this.highScore = parseInt(saved, 10) || 0;
    } catch {
      // ignore storage errors
    }

    this.loadStageMapOnly(1);
    this.emitHud();
  }

  public startLoop(): void {
    if (this.rafId !== null) return;
    this.lastTimestamp = performance.now();
    const tick = (now: number) => {
      const rawDt = (now - this.lastTimestamp) / 1000;
      this.lastTimestamp = now;
      const dt = Math.min(Math.max(rawDt, 0), 0.05);
      this.update(dt);
      this.render();
      this.rafId = requestAnimationFrame(tick);
    };
    this.rafId = requestAnimationFrame(tick);
  }

  public destroy(): void {
    if (this.rafId !== null) {
      cancelAnimationFrame(this.rafId);
      this.rafId = null;
    }
    sound.stopEngine();
  }

  public startNewGame(startStage: number = 1): void {
    sound.unlock();
    this.stage = startStage;
    this.lives = 3;
    this.score = 0;
    this.overdrive = 0;
    this.playerWeaponLevel = startStage >= 5 ? 2 : 0; // Boss challenge grants starter Lv2 cannon
    this.beginStage(startStage);
  }

  public nextStage(): void {
    this.stage += 1;
    this.beginStage(this.stage);
  }

  public pauseGame(): void {
    if (this.phase === 'PLAYING') {
      this.phase = 'PAUSED';
      sound.stopEngine();
      this.emitHud();
    }
  }

  public resumeGame(): void {
    if (this.phase === 'PAUSED') {
      sound.unlock();
      this.phase = 'PLAYING';
      this.emitHud();
    }
  }

  public returnToTitle(): void {
    this.phase = 'TITLE';
    sound.stopEngine();
    this.loadStageMapOnly(1);
    this.emitHud();
  }

  public toggleAllyTactic(): AllyTactic {
    this.allyTactic = this.allyTactic === 'ATTACK' ? 'DEFEND' : 'ATTACK';
    this.emitHud();
    return this.allyTactic;
  }

  public toggleMute(): boolean {
    const m = sound.toggleMute();
    this.emitHud();
    return m;
  }

  public clearInputs(): void {
    this.input.up = false;
    this.input.down = false;
    this.input.left = false;
    this.input.right = false;
    this.input.fireHeld = false;
    this.input.fireJustPressed = false;
    this.input.overdriveJustPressed = false;
  }

  private loadStageMapOnly(stageNum: number): void {
    const level = getLevel(stageNum);
    const parsed = parseMapGrid(level.map);
    this.tiles = parsed.tiles;
    this.subMask = parsed.subMask;
    this.eagleDead = false;
    this.tanks = [];
    this.bullets = [];
    this.lasers = [];
    this.powerUps = [];
    this.mines = [];
    this.particles = [];
    this.explosions = [];
    this.floatingTexts = [];
    this.spawnPlayerTank(true);
    this.spawnAllyTank();
  }

  private beginStage(stageNum: number): void {
    const level = getLevel(stageNum);
    const parsed = parseMapGrid(level.map);
    this.tiles = parsed.tiles;
    this.subMask = parsed.subMask;
    this.isBossStage = level.isBossStage;
    this.eagleDead = false;
    this.timeLeft = level.isBossStage ? 300 : 240;

    this.tanks = [];
    this.bullets = [];
    this.lasers = [];
    this.powerUps = [];
    this.mines = [];
    this.particles = [];
    this.explosions = [];
    this.floatingTexts = [];

    if (level.initialMines) {
      for (const m of level.initialMines) {
        this.mines.push({
          id: this.nextEntityId++,
          x: m.col * TILE_SIZE + HALF_TILE,
          y: m.row * TILE_SIZE + HALF_TILE,
          armTimer: 0,
          faction: 'ENEMY',
          blinkTimer: 0,
        });
      }
    }

    this.enemyQueue = [...level.enemies];
    this.totalEnemiesInStage = this.enemyQueue.length;
    this.enemySpawnTimer = 0.6;
    this.spawnIndex = 0;
    this.enemiesSpawnedCount = 0;

    this.freezeTimer = 0;
    this.shovelTimer = 0;
    this.allyRespawnTimer = 0;
    this.playerRespawnTimer = 0;
    this.hitstopTimer = 0;
    this.shakeTimer = 0;

    this.stageKills = {
      [EnemyType.BASIC]: 0,
      [EnemyType.FAST]: 0,
      [EnemyType.RAPID]: 0,
      [EnemyType.ARMOR]: 0,
      [EnemyType.BOSS]: 0,
    };

    this.spawnPlayerTank(true);
    this.spawnAllyTank();

    this.phase = 'STAGE_INTRO';
    this.stageIntroTimer = 1.65;
    sound.playStageStart();
    if (level.isBossStage) {
      setTimeout(() => {
        if (this.phase === 'PLAYING' || this.phase === 'STAGE_INTRO') {
          sound.playBossWarning();
        }
      }, 900);
    }
    this.emitHud();
  }

  private spawnPlayerTank(withShield: boolean): void {
    const tank: Tank = {
      id: this.nextEntityId++,
      faction: 'PLAYER',
      x: (EAGLE_COL - 2) * TILE_SIZE,
      y: EAGLE_ROW * TILE_SIZE,
      width: TILE_SIZE,
      height: TILE_SIZE,
      dir: Direction.UP,
      speed: 62,
      hp: 1,
      maxHp: 1,
      level: this.playerWeaponLevel,
      maxBullets: this.playerWeaponLevel >= 2 ? 2 : 1,
      bulletSpeed: this.playerWeaponLevel >= 1 ? 215 : 155,
      fireCooldown: 0,
      reloadTime: 0.24,
      shieldTimer: withShield ? 3.5 : 0,
      spawnTimer: 0.55,
      trackFrame: 0,
      hitFlashTimer: 0,
      isDropper: false,
      velX: 0,
      velY: 0,
      aiTurnTimer: 0,
      aiFireTimer: 0,
      bossMineTimer: 0,
      stuckCounter: 0,
      lastX: (EAGLE_COL - 2) * TILE_SIZE,
      lastY: EAGLE_ROW * TILE_SIZE,
    };
    this.tanks.push(tank);
  }

  private spawnAllyTank(): void {
    const tank: Tank = {
      id: this.nextEntityId++,
      faction: 'ALLY',
      x: (EAGLE_COL + 2) * TILE_SIZE,
      y: EAGLE_ROW * TILE_SIZE,
      width: TILE_SIZE,
      height: TILE_SIZE,
      dir: Direction.UP,
      speed: 58,
      hp: 2,
      maxHp: 2,
      level: 1,
      maxBullets: 2,
      bulletSpeed: 195,
      fireCooldown: 0,
      reloadTime: 0.35,
      shieldTimer: 3.0,
      spawnTimer: 0.6,
      trackFrame: 0,
      hitFlashTimer: 0,
      isDropper: false,
      velX: 0,
      velY: 0,
      aiTurnTimer: 0.4,
      aiFireTimer: 0.5,
      bossMineTimer: 0,
      stuckCounter: 0,
      lastX: (EAGLE_COL + 2) * TILE_SIZE,
      lastY: EAGLE_ROW * TILE_SIZE,
    };
    this.tanks.push(tank);
  }

  private spawnNextEnemy(): void {
    if (this.enemyQueue.length === 0) return;

    const nextType = this.enemyQueue[0];
    let spawnX = ENEMY_SPAWN_COLS[this.spawnIndex % ENEMY_SPAWN_COLS.length] * TILE_SIZE;
    let spawnY = 0;
    let width = TILE_SIZE;
    let height = TILE_SIZE;

    if (nextType === EnemyType.BOSS) {
      spawnX = 8 * TILE_SIZE;
      spawnY = 0;
      width = TILE_SIZE * 2;
      height = TILE_SIZE * 2;
    }

    // Check if spawn area is occupied
    for (const t of this.tanks) {
      if (this.rectsOverlap(spawnX + 1, spawnY + 1, width - 2, height - 2, t.x + 1, t.y + 1, t.width - 2, t.height - 2)) {
        this.spawnIndex = (this.spawnIndex + 1) % ENEMY_SPAWN_COLS.length;
        return;
      }
    }

    this.enemyQueue.shift();
    this.spawnIndex = (this.spawnIndex + 1) % ENEMY_SPAWN_COLS.length;
    this.enemiesSpawnedCount += 1;

    // Every 4th non-boss enemy carries a blinking power-up drop
    const isDropper = nextType !== EnemyType.BOSS && this.enemiesSpawnedCount % 4 === 0;

    let speed = 44;
    let hp = 1;
    let bulletSpeed = 145;
    let reloadTime = 0.85;
    let maxBullets = 1;

    if (nextType === EnemyType.FAST) {
      speed = 70;
      bulletSpeed = 155;
      reloadTime = 0.7;
    } else if (nextType === EnemyType.RAPID) {
      speed = 50;
      bulletSpeed = 205;
      reloadTime = 0.45;
      maxBullets = 2;
    } else if (nextType === EnemyType.ARMOR) {
      speed = 42;
      hp = 4;
      bulletSpeed = 170;
      reloadTime = 0.65;
    } else if (nextType === EnemyType.BOSS) {
      speed = 36;
      hp = 24 + Math.floor(this.stage / 5 - 1) * 8;
      bulletSpeed = 180;
      reloadTime = 1.05;
      maxBullets = 6;
    }

    const enemy: Tank = {
      id: this.nextEntityId++,
      faction: 'ENEMY',
      enemyType: nextType,
      x: spawnX,
      y: spawnY,
      width,
      height,
      dir: Direction.DOWN,
      speed,
      hp,
      maxHp: hp,
      level: nextType === EnemyType.RAPID ? 2 : 0,
      maxBullets,
      bulletSpeed,
      fireCooldown: 0.6,
      reloadTime,
      shieldTimer: 0,
      spawnTimer: 0.85,
      trackFrame: 0,
      hitFlashTimer: 0,
      isDropper,
      velX: 0,
      velY: 0,
      aiTurnTimer: 0.8 + Math.random() * 1.2,
      aiFireTimer: 0.5 + Math.random() * 0.7,
      bossMineTimer: 4.5,
      stuckCounter: 0,
      lastX: spawnX,
      lastY: spawnY,
    };

    this.tanks.push(enemy);
  }

  private update(dt: number): void {
    this.animTime += dt;

    if (this.phase === 'TITLE') {
      // Gentle idle animation on title screen
      return;
    }

    if (this.phase === 'STAGE_INTRO') {
      this.stageIntroTimer -= dt;
      // Animate spawn twinkles during intro
      for (const t of this.tanks) {
        if (t.spawnTimer > 0) t.spawnTimer = Math.max(0, t.spawnTimer - dt * 0.5);
      }
      if (this.stageIntroTimer <= 0) {
        this.phase = 'PLAYING';
        this.emitHud();
      }
      return;
    }

    if (this.phase === 'PAUSED') {
      sound.updateEngine(false, false);
      return;
    }

    if (this.phase === 'STAGE_CLEAR') {
      sound.updateEngine(false, false);
      this.updateEffects(dt);
      this.stageClearTimer -= dt;
      if (this.stageClearTimer <= 0) {
        this.nextStage();
      }
      return;
    }

    if (this.phase === 'GAME_OVER') {
      sound.updateEngine(false, false);
      this.updateEffects(dt);
      return;
    }

    // Active PLAYING phase
    if (this.hitstopTimer > 0) {
      this.hitstopTimer -= dt;
      this.updateEffects(dt);
      return;
    }

    if (this.shakeTimer > 0) {
      this.shakeTimer = Math.max(0, this.shakeTimer - dt);
    }

    // Stage countdown timer
    this.timeLeft = Math.max(0, this.timeLeft - dt);
    if (this.timeLeft <= 0 && !this.eagleDead) {
      this.triggerGameOver();
      return;
    }

    // Power-up global timers
    if (this.freezeTimer > 0) {
      this.freezeTimer = Math.max(0, this.freezeTimer - dt);
    }
    if (this.shovelTimer > 0) {
      const prev = this.shovelTimer;
      this.shovelTimer = Math.max(0, this.shovelTimer - dt);
      if (prev > 0 && this.shovelTimer === 0) {
        this.setEagleFortress(TileType.BRICK);
      }
    }

    // Enemy spawning (max 4 active enemies on screen, or 3 + Boss)
    const activeEnemies = this.tanks.filter((t) => t.faction === 'ENEMY');
    const maxConcurrent = this.isBossStage ? 3 : 4;
    if (this.enemyQueue.length > 0 && activeEnemies.length < maxConcurrent) {
      this.enemySpawnTimer -= dt;
      if (this.enemySpawnTimer <= 0) {
        this.spawnNextEnemy();
        this.enemySpawnTimer = 2.0;
      }
    }

    // Respawn Player if dead & lives left
    const player = this.tanks.find((t) => t.faction === 'PLAYER');
    if (!player && this.lives > 0) {
      this.playerRespawnTimer -= dt;
      if (this.playerRespawnTimer <= 0) {
        this.spawnPlayerTank(true);
      }
    }

    // Respawn Ally AI after cooldown
    const ally = this.tanks.find((t) => t.faction === 'ALLY');
    if (!ally && !this.eagleDead) {
      this.allyRespawnTimer -= dt;
      if (this.allyRespawnTimer <= 0) {
        this.spawnAllyTank();
      }
    }

    // Update all tanks
    let playerMoving = false;
    for (const tank of this.tanks) {
      if (tank.fireCooldown > 0) tank.fireCooldown = Math.max(0, tank.fireCooldown - dt);
      if (tank.shieldTimer > 0) tank.shieldTimer = Math.max(0, tank.shieldTimer - dt);
      if (tank.hitFlashTimer > 0) tank.hitFlashTimer = Math.max(0, tank.hitFlashTimer - dt);

      if (tank.spawnTimer > 0) {
        tank.spawnTimer = Math.max(0, tank.spawnTimer - dt);
        continue;
      }

      if (tank.faction === 'PLAYER') {
        playerMoving = this.updatePlayerTank(tank, dt);
      } else if (tank.faction === 'ALLY') {
        this.updateAllyAI(tank, dt);
      } else {
        if (this.freezeTimer <= 0) {
          this.updateEnemyAI(tank, dt);
        }
      }
    }

    sound.updateEngine(!!player, playerMoving);

    // Clear edge-triggered input flags after player update
    this.input.fireJustPressed = false;
    this.input.overdriveJustPressed = false;

    // Update bullets
    this.updateBullets(dt);

    // Update mines
    this.updateMines(dt);

    // Update powerups
    this.updatePowerUps(dt);

    // Update particles/explosions/lasers
    this.updateEffects(dt);

    // Check Stage Clear condition
    if (
      this.enemyQueue.length === 0 &&
      this.tanks.filter((t) => t.faction === 'ENEMY').length === 0 &&
      !this.eagleDead
    ) {
      this.phase = 'STAGE_CLEAR';
      this.stageClearTimer = 2.6;
      sound.playStageClear();
      this.emitHud();
      return;
    }

    // Throttled HUD update (~12Hz) so React stays lightweight
    this.hudSyncTimer += dt;
    if (this.hudSyncTimer >= 0.08) {
      this.hudSyncTimer = 0;
      this.emitHud();
    }
  }

  private updatePlayerTank(tank: Tank, dt: number): boolean {
    let desiredDir: Direction | null = null;
    if (this.input.up) desiredDir = Direction.UP;
    else if (this.input.down) desiredDir = Direction.DOWN;
    else if (this.input.left) desiredDir = Direction.LEFT;
    else if (this.input.right) desiredDir = Direction.RIGHT;

    let moving = false;
    if (desiredDir !== null) {
      tank.dir = desiredDir;
      moving = true;
      this.moveTank(tank, desiredDir, tank.speed * dt);
      if (this.isOnIce(tank)) {
        tank.velX = DIR_DX[desiredDir] * tank.speed * 0.72;
        tank.velY = DIR_DY[desiredDir] * tank.speed * 0.72;
      } else {
        tank.velX = 0;
        tank.velY = 0;
      }
    } else if (this.isOnIce(tank) && (Math.abs(tank.velX) > 2 || Math.abs(tank.velY) > 2)) {
      // Slippery ice glide
      const glideDir =
        Math.abs(tank.velX) > Math.abs(tank.velY)
          ? tank.velX > 0
            ? Direction.RIGHT
            : Direction.LEFT
          : tank.velY > 0
          ? Direction.DOWN
          : Direction.UP;
      this.moveTank(tank, glideDir, Math.hypot(tank.velX, tank.velY) * dt);
      tank.velX *= Math.pow(0.08, dt);
      tank.velY *= Math.pow(0.08, dt);
    } else {
      tank.velX = 0;
      tank.velY = 0;
    }

    if (this.input.fireJustPressed || this.input.fireHeld) {
      this.tryFire(tank);
    }

    if (this.input.overdriveJustPressed && this.overdrive >= 100) {
      this.activateOverdrive(tank);
    }

    return moving;
  }

  private activateOverdrive(tank: Tank): void {
    this.overdrive = 0;
    sound.playOverdriveLaser();
    this.hitstopTimer = 0.065;
    this.triggerShake(0.28, 3.5);

    const cx = tank.x + tank.width / 2;
    const cy = tank.y + tank.height / 2;
    this.lasers.push({
      x: cx,
      y: cy,
      dir: tank.dir,
      timer: 0.42,
      maxTimer: 0.42,
    });

    // Calculate laser corridor rect (14px wide from muzzle to map edge)
    let rx = cx - 7;
    let ry = cy - 7;
    let rw = 14;
    let rh = 14;

    if (tank.dir === Direction.UP) {
      ry = 0;
      rh = cy;
    } else if (tank.dir === Direction.DOWN) {
      ry = cy;
      rh = CANVAS_HEIGHT - cy;
    } else if (tank.dir === Direction.LEFT) {
      rx = 0;
      rw = cx;
    } else {
      rx = cx;
      rw = CANVAS_WIDTH - cx;
    }

    // Destroy all Bricks, Steel, Barrels in beam path (never destroy Eagle!)
    const c0 = Math.max(0, Math.floor(rx / TILE_SIZE));
    const c1 = Math.min(GRID_COLS - 1, Math.floor((rx + rw) / TILE_SIZE));
    const r0 = Math.max(0, Math.floor(ry / TILE_SIZE));
    const r1 = Math.min(GRID_ROWS - 1, Math.floor((ry + rh) / TILE_SIZE));

    for (let r = r0; r <= r1; r++) {
      for (let c = c0; c <= c1; c++) {
        const t = this.tiles[r][c];
        if (t === TileType.BRICK || t === TileType.STEEL) {
          this.tiles[r][c] = TileType.EMPTY;
          this.subMask[r][c] = 0;
          this.spawnDebris(c * TILE_SIZE + HALF_TILE, r * TILE_SIZE + HALF_TILE, t === TileType.STEEL ? '#cbd5e1' : '#ea580c', 6);
        } else if (t === TileType.BARREL) {
          this.detonateBarrel(c, r);
        }
      }
    }

    // Clear mines in beam path
    this.mines = this.mines.filter((m) => !this.rectsOverlap(m.x - 4, m.y - 4, 8, 8, rx, ry, rw, rh));

    // Damage/Vaporize every enemy tank in laser path
    const enemies = this.tanks.filter((t) => t.faction === 'ENEMY' && t.spawnTimer <= 0);
    for (const enemy of enemies) {
      if (this.rectsOverlap(enemy.x, enemy.y, enemy.width, enemy.height, rx, ry, rw, rh)) {
        this.damageTank(enemy, enemy.enemyType === EnemyType.BOSS ? 7 : 99, 'PLAYER');
      }
    }

    this.floatingTexts.push({
      x: cx,
      y: Math.max(12, cy - 10),
      text: 'XUYÊN PHÁ!',
      color: '#38bdf8',
      timer: 1.0,
    });
    this.emitHud();
  }

  private updateAllyAI(ally: Tank, dt: number): void {
    const cx = ally.x + ally.width / 2;
    const cy = ally.y + ally.height / 2;
    const eagleX = EAGLE_COL * TILE_SIZE + HALF_TILE;
    const eagleY = EAGLE_ROW * TILE_SIZE + HALF_TILE;

    // 1. Evasion: check incoming enemy bullets aligned with Ally
    let dodgeDir: Direction | null = null;
    for (const b of this.bullets) {
      if (b.faction !== 'ENEMY') continue;
      const dist = Math.hypot(b.x - cx, b.y - cy);
      if (dist > 64) continue;

      const approachingHoriz =
        (b.dir === Direction.RIGHT && b.x < cx) || (b.dir === Direction.LEFT && b.x > cx);
      const approachingVert =
        (b.dir === Direction.DOWN && b.y < cy) || (b.dir === Direction.UP && b.y > cy);

      if (approachingHoriz && Math.abs(b.y - cy) < 11) {
        dodgeDir = cy > eagleY - 32 ? Direction.UP : Math.random() < 0.5 ? Direction.UP : Direction.DOWN;
        break;
      }
      if (approachingVert && Math.abs(b.x - cx) < 11) {
        dodgeDir = cx < eagleX ? Direction.LEFT : Direction.RIGHT;
        break;
      }
    }

    if (dodgeDir !== null) {
      ally.dir = dodgeDir;
      this.moveTank(ally, dodgeDir, ally.speed * dt);
      return;
    }

    // 2. Check urgent base threat
    const enemies = this.tanks.filter((t) => t.faction === 'ENEMY' && t.spawnTimer <= 0);
    let urgentThreat: Tank | null = null;
    let bestThreatDist = Infinity;

    for (const e of enemies) {
      const ex = e.x + e.width / 2;
      const ey = e.y + e.height / 2;
      const distToEagle = Math.hypot(ex - eagleX, ey - eagleY);
      if (distToEagle < 105 || ey > 8.5 * TILE_SIZE) {
        if (distToEagle < bestThreatDist) {
          bestThreatDist = distToEagle;
          urgentThreat = e;
        }
      }
    }

    // 3. Pick target point (Urgent threat -> Powerup -> Mode target)
    let targetX = eagleX;
    let targetY = (EAGLE_ROW - 2) * TILE_SIZE + HALF_TILE;
    let targetTank: Tank | null = urgentThreat;

    if (!targetTank && this.powerUps.length > 0 && this.allyTactic === 'ATTACK') {
      // Go collect nearest powerup
      let bestP = this.powerUps[0];
      let bestPDist = Math.hypot(bestP.x + 8 - cx, bestP.y + 8 - cy);
      for (const p of this.powerUps) {
        const d = Math.hypot(p.x + 8 - cx, p.y + 8 - cy);
        if (d < bestPDist) {
          bestPDist = d;
          bestP = p;
        }
      }
      targetX = bestP.x + HALF_TILE;
      targetY = bestP.y + HALF_TILE;
    } else {
      if (!targetTank && enemies.length > 0) {
        if (this.allyTactic === 'ATTACK') {
          let bestDist = Infinity;
          for (const e of enemies) {
            const d = Math.hypot(e.x + e.width / 2 - cx, e.y + e.height / 2 - cy);
            if (d < bestDist) {
              bestDist = d;
              targetTank = e;
            }
          }
        } else {
          // DEFEND mode: pick enemy closest to Eagle
          let bestDist = Infinity;
          for (const e of enemies) {
            const d = Math.hypot(e.x + e.width / 2 - eagleX, e.y + e.height / 2 - eagleY);
            if (d < bestDist) {
              bestDist = d;
              targetTank = e;
            }
          }
        }
      }

      if (this.allyTactic === 'DEFEND' && !urgentThreat) {
        // Patrol near Eagle upper perimeter
        const patrolOffset = Math.sin(this.animTime * 0.9) * 44;
        targetX = eagleX + patrolOffset;
        targetY = (EAGLE_ROW - 2.2) * TILE_SIZE;
      } else if (targetTank) {
        targetX = targetTank.x + targetTank.width / 2;
        targetY = targetTank.y + targetTank.height / 2;
      }
    }

    // 4. Fire check: if aligned with ANY enemy (or barrel near enemy) and NOT aiming at Eagle!
    let shouldFire = false;
    for (const e of enemies) {
      const ex = e.x + e.width / 2;
      const ey = e.y + e.height / 2;
      const tol = e.width * 0.55;
      if (Math.abs(ex - cx) <= tol) {
        const fireDir = ey < cy ? Direction.UP : Direction.DOWN;
        if (!this.wouldHitEagle(cx, cy, fireDir)) {
          ally.dir = fireDir;
          shouldFire = true;
          break;
        }
      } else if (Math.abs(ey - cy) <= tol) {
        const fireDir = ex < cx ? Direction.LEFT : Direction.RIGHT;
        if (!this.wouldHitEagle(cx, cy, fireDir)) {
          ally.dir = fireDir;
          shouldFire = true;
          break;
        }
      }
    }

    if (shouldFire) {
      this.tryFire(ally);
    }

    // 5. Movement steering
    ally.aiTurnTimer -= dt;
    const movedDist = Math.hypot(ally.x - ally.lastX, ally.y - ally.lastY);
    if (movedDist < 0.15) {
      ally.stuckCounter += dt;
    } else {
      ally.stuckCounter = 0;
    }
    ally.lastX = ally.x;
    ally.lastY = ally.y;

    if (ally.stuckCounter > 0.35) {
      // Blocked: shoot brick ahead if safe, else pick random open direction
      if (!this.wouldHitEagle(cx, cy, ally.dir) && this.isFacingBrick(ally)) {
        this.tryFire(ally);
      } else {
        ally.dir = this.pickBestOpenDirection(ally, targetX, targetY);
      }
      ally.stuckCounter = 0;
      ally.aiTurnTimer = 0.45;
    } else if (ally.aiTurnTimer <= 0 && !shouldFire) {
      ally.dir = this.pickBestOpenDirection(ally, targetX, targetY);
      ally.aiTurnTimer = 0.35 + Math.random() * 0.35;
    }

    this.moveTank(ally, ally.dir, ally.speed * dt);
  }

  private updateEnemyAI(enemy: Tank, dt: number): void {
    const eagleX = EAGLE_COL * TILE_SIZE + HALF_TILE;
    const eagleY = EAGLE_ROW * TILE_SIZE + HALF_TILE;
    const cx = enemy.x + enemy.width / 2;
    const cy = enemy.y + enemy.height / 2;

    enemy.aiTurnTimer -= dt;
    enemy.aiFireTimer -= dt;

    // Boss special: drop landmine periodically
    if (enemy.enemyType === EnemyType.BOSS) {
      enemy.bossMineTimer -= dt;
      if (enemy.bossMineTimer <= 0 && this.mines.length < 6) {
        enemy.bossMineTimer = 5.5;
        this.mines.push({
          id: this.nextEntityId++,
          x: cx,
          y: cy,
          armTimer: 1.5,
          faction: 'ENEMY',
          blinkTimer: 0,
        });
        sound.playMineBeep();
      }
    }

    // Check stuck
    const moved = Math.hypot(enemy.x - enemy.lastX, enemy.y - enemy.lastY);
    if (moved < 0.1) enemy.stuckCounter += dt;
    else enemy.stuckCounter = 0;
    enemy.lastX = enemy.x;
    enemy.lastY = enemy.y;

    if (enemy.stuckCounter > 0.4 || enemy.aiTurnTimer <= 0) {
      // Bias downward toward Eagle & Player
      const r = Math.random();
      if (r < 0.48) {
        enemy.dir = cy < eagleY ? Direction.DOWN : cx < eagleX ? Direction.RIGHT : Direction.LEFT;
      } else if (r < 0.78) {
        enemy.dir = cx < eagleX ? Direction.RIGHT : Direction.LEFT;
      } else {
        enemy.dir = Math.floor(Math.random() * 4) as Direction;
      }
      enemy.stuckCounter = 0;
      enemy.aiTurnTimer = 0.7 + Math.random() * 1.4;
    }

    this.moveTank(enemy, enemy.dir, enemy.speed * dt);

    // Boss crushes brick tiles on contact
    if (enemy.enemyType === EnemyType.BOSS) {
      this.crushBricksUnderTank(enemy);
    }

    if (enemy.aiFireTimer <= 0) {
      this.tryFire(enemy);
      enemy.aiFireTimer = enemy.reloadTime + Math.random() * 0.65;
    }
  }

  private crushBricksUnderTank(tank: Tank): void {
    const c0 = Math.max(0, Math.floor(tank.x / TILE_SIZE));
    const c1 = Math.min(GRID_COLS - 1, Math.floor((tank.x + tank.width - 1) / TILE_SIZE));
    const r0 = Math.max(0, Math.floor(tank.y / TILE_SIZE));
    const r1 = Math.min(GRID_ROWS - 1, Math.floor((tank.y + tank.height - 1) / TILE_SIZE));

    for (let r = r0; r <= r1; r++) {
      for (let c = c0; c <= c1; c++) {
        if (this.tiles[r][c] === TileType.BRICK) {
          this.tiles[r][c] = TileType.EMPTY;
          this.subMask[r][c] = 0;
          this.spawnDebris(c * TILE_SIZE + HALF_TILE, r * TILE_SIZE + HALF_TILE, '#ea580c', 4);
        }
      }
    }
  }

  private wouldHitEagle(x: number, y: number, dir: Direction): boolean {
    const ex = EAGLE_COL * TILE_SIZE + HALF_TILE;
    const ey = EAGLE_ROW * TILE_SIZE + HALF_TILE;
    if (dir === Direction.DOWN && Math.abs(x - ex) < 16 && y < ey) return true;
    if (dir === Direction.LEFT && Math.abs(y - ey) < 16 && x > ex) return true;
    if (dir === Direction.RIGHT && Math.abs(y - ey) < 16 && x < ex) return true;
    return false;
  }

  private isFacingBrick(tank: Tank): boolean {
    const tx = tank.x + tank.width / 2 + DIR_DX[tank.dir] * 12;
    const ty = tank.y + tank.height / 2 + DIR_DY[tank.dir] * 12;
    const c = Math.floor(tx / TILE_SIZE);
    const r = Math.floor(ty / TILE_SIZE);
    if (c < 0 || c >= GRID_COLS || r < 0 || r >= GRID_ROWS) return false;
    return this.tiles[r][c] === TileType.BRICK;
  }

  private pickBestOpenDirection(tank: Tank, targetX: number, targetY: number): Direction {
    const cx = tank.x + tank.width / 2;
    const cy = tank.y + tank.height / 2;
    const dx = targetX - cx;
    const dy = targetY - cy;

    const candidates: Direction[] = [];
    if (Math.abs(dx) > Math.abs(dy)) {
      candidates.push(dx > 0 ? Direction.RIGHT : Direction.LEFT);
      candidates.push(dy > 0 ? Direction.DOWN : Direction.UP);
      candidates.push(dy > 0 ? Direction.UP : Direction.DOWN);
      candidates.push(dx > 0 ? Direction.LEFT : Direction.RIGHT);
    } else {
      candidates.push(dy > 0 ? Direction.DOWN : Direction.UP);
      candidates.push(dx > 0 ? Direction.RIGHT : Direction.LEFT);
      candidates.push(dx > 0 ? Direction.LEFT : Direction.RIGHT);
      candidates.push(dy > 0 ? Direction.UP : Direction.DOWN);
    }

    for (const d of candidates) {
      const nx = tank.x + DIR_DX[d] * 3;
      const ny = tank.y + DIR_DY[d] * 3;
      if (!this.collidesTank(tank, nx, ny)) {
        return d;
      }
    }
    return candidates[0];
  }

  private moveTank(tank: Tank, dir: Direction, dist: number): void {
    const dx = DIR_DX[dir] * dist;
    const dy = DIR_DY[dir] * dist;
    const nx = tank.x + dx;
    const ny = tank.y + dy;

    if (!this.collidesTank(tank, nx, ny)) {
      tank.x = nx;
      tank.y = ny;
      tank.trackFrame += dist * 0.25;
      return;
    }

    // Corner Sliding (Auto-Alignment) on near-edge wall clip
    const slideDist = Math.min(dist, 1.4);
    const tolerance = 6;

    if (dir === Direction.UP || dir === Direction.DOWN) {
      // Snap toward nearest 8px/16px column lane if unblocked
      const mod = tank.x % HALF_TILE;
      const leftSnap = tank.x - mod;
      const rightSnap = leftSnap + HALF_TILE;

      if (mod > 0 && mod <= tolerance && !this.collidesTank(tank, leftSnap, ny)) {
        tank.x = Math.max(leftSnap, tank.x - slideDist);
        tank.trackFrame += slideDist * 0.25;
      } else if (HALF_TILE - mod <= tolerance && !this.collidesTank(tank, rightSnap, ny)) {
        tank.x = Math.min(rightSnap, tank.x + slideDist);
        tank.trackFrame += slideDist * 0.25;
      }
    } else {
      const mod = tank.y % HALF_TILE;
      const upSnap = tank.y - mod;
      const downSnap = upSnap + HALF_TILE;

      if (mod > 0 && mod <= tolerance && !this.collidesTank(tank, nx, upSnap)) {
        tank.y = Math.max(upSnap, tank.y - slideDist);
        tank.trackFrame += slideDist * 0.25;
      } else if (HALF_TILE - mod <= tolerance && !this.collidesTank(tank, nx, downSnap)) {
        tank.y = Math.min(downSnap, tank.y + slideDist);
        tank.trackFrame += slideDist * 0.25;
      }
    }
  }

  private collidesTank(tank: Tank, x: number, y: number): boolean {
    const inset = tank.enemyType === EnemyType.BOSS ? 2 : 1;
    const rx = x + inset;
    const ry = y + inset;
    const rw = tank.width - inset * 2;
    const rh = tank.height - inset * 2;

    if (rx < 0 || ry < 0 || rx + rw > CANVAS_WIDTH || ry + rh > CANVAS_HEIGHT) {
      return true;
    }

    // Tile collision (check sub-quadrants for Brick & Steel)
    const c0 = Math.floor(rx / TILE_SIZE);
    const c1 = Math.floor((rx + rw - 0.01) / TILE_SIZE);
    const r0 = Math.floor(ry / TILE_SIZE);
    const r1 = Math.floor((ry + rh - 0.01) / TILE_SIZE);

    for (let r = r0; r <= r1; r++) {
      for (let c = c0; c <= c1; c++) {
        const t = this.tiles[r][c];
        if (t === TileType.EMPTY || t === TileType.BUSH || t === TileType.ICE) continue;

        if (t === TileType.BRICK) {
          // Boss crushes brick instead of stopping!
          if (tank.enemyType === EnemyType.BOSS) continue;
          if (this.subMaskOverlaps(c, r, rx, ry, rw, rh)) return true;
        } else if (t === TileType.STEEL) {
          if (this.subMaskOverlaps(c, r, rx, ry, rw, rh)) return true;
        } else if (
          t === TileType.WATER ||
          t === TileType.BARREL ||
          t === TileType.EAGLE ||
          t === TileType.EAGLE_DEAD
        ) {
          return true;
        }
      }
    }

    // Other tanks collision
    for (const other of this.tanks) {
      if (other.id === tank.id) continue;
      if (other.spawnTimer > 0) continue;
      const oInset = other.enemyType === EnemyType.BOSS ? 2 : 1;
      if (
        this.rectsOverlap(
          rx,
          ry,
          rw,
          rh,
          other.x + oInset,
          other.y + oInset,
          other.width - oInset * 2,
          other.height - oInset * 2
        )
      ) {
        return true;
      }
    }

    return false;
  }

  private subMaskOverlaps(col: number, row: number, rx: number, ry: number, rw: number, rh: number): boolean {
    const mask = this.subMask[row][col];
    if (mask === 0) return false;
    const tx = col * TILE_SIZE;
    const ty = row * TILE_SIZE;
    if ((mask & 1) && this.rectsOverlap(rx, ry, rw, rh, tx, ty, HALF_TILE, HALF_TILE)) return true;
    if ((mask & 2) && this.rectsOverlap(rx, ry, rw, rh, tx + HALF_TILE, ty, HALF_TILE, HALF_TILE)) return true;
    if ((mask & 4) && this.rectsOverlap(rx, ry, rw, rh, tx, ty + HALF_TILE, HALF_TILE, HALF_TILE)) return true;
    if ((mask & 8) && this.rectsOverlap(rx, ry, rw, rh, tx + HALF_TILE, ty + HALF_TILE, HALF_TILE, HALF_TILE)) return true;
    return false;
  }

  private tryFire(tank: Tank): void {
    if (tank.fireCooldown > 0) return;
    const activeOwned = this.bullets.filter((b) => b.ownerId === tank.id).length;
    if (activeOwned >= tank.maxBullets) return;

    tank.fireCooldown = tank.reloadTime;
    const cx = tank.x + tank.width / 2;
    const cy = tank.y + tank.height / 2;
    const muzzleDist = tank.width / 2 + 1;

    if (tank.enemyType === EnemyType.BOSS) {
      // Triple spread shot from Mega Boss
      const perpX = DIR_DY[tank.dir];
      const perpY = DIR_DX[tank.dir];
      for (const offset of [-8, 0, 8]) {
        this.bullets.push({
          id: this.nextEntityId++,
          ownerId: tank.id,
          faction: tank.faction,
          x: cx + DIR_DX[tank.dir] * muzzleDist + perpX * offset,
          y: cy + DIR_DY[tank.dir] * muzzleDist + perpY * offset,
          dir: tank.dir,
          speed: tank.bulletSpeed,
          power: 1,
          damage: 1,
        });
      }
      sound.playShoot(true);
      return;
    }

    this.bullets.push({
      id: this.nextEntityId++,
      ownerId: tank.id,
      faction: tank.faction,
      x: cx + DIR_DX[tank.dir] * muzzleDist,
      y: cy + DIR_DY[tank.dir] * muzzleDist,
      dir: tank.dir,
      speed: tank.bulletSpeed,
      power: tank.level >= 3 ? 2 : 1,
      damage: 1,
    });

    if (tank.faction === 'PLAYER') {
      sound.playShoot(tank.level >= 1);
    }
  }

  private updateBullets(dt: number): void {
    const toRemove = new Set<number>();

    for (const b of this.bullets) {
      if (toRemove.has(b.id)) continue;
      b.x += DIR_DX[b.dir] * b.speed * dt;
      b.y += DIR_DY[b.dir] * b.speed * dt;

      // Map bounds
      if (b.x < 0 || b.y < 0 || b.x > CANVAS_WIDTH || b.y > CANVAS_HEIGHT) {
        toRemove.add(b.id);
        this.spawnDebris(b.x, b.y, '#cbd5e1', 3);
        continue;
      }

      // Bullet vs Bullet
      let hitOtherBullet = false;
      for (const ob of this.bullets) {
        if (ob.id === b.id || toRemove.has(ob.id)) continue;
        if ((b.faction === 'ENEMY') === (ob.faction === 'ENEMY')) continue;
        if (Math.abs(b.x - ob.x) < 4 && Math.abs(b.y - ob.y) < 4) {
          toRemove.add(b.id);
          toRemove.add(ob.id);
          this.spawnDebris(b.x, b.y, '#fde047', 4);
          hitOtherBullet = true;
          break;
        }
      }
      if (hitOtherBullet) continue;

      // Bullet vs Tiles (wide impact strip perpendicular to travel for crisp 16px corridor clearing)
      const hitW = b.dir === Direction.UP || b.dir === Direction.DOWN ? 10 : 4;
      const hitH = b.dir === Direction.LEFT || b.dir === Direction.RIGHT ? 10 : 4;
      const bx = b.x - hitW / 2;
      const by = b.y - hitH / 2;

      const c0 = Math.max(0, Math.floor(bx / TILE_SIZE));
      const c1 = Math.min(GRID_COLS - 1, Math.floor((bx + hitW) / TILE_SIZE));
      const r0 = Math.max(0, Math.floor(by / TILE_SIZE));
      const r1 = Math.min(GRID_ROWS - 1, Math.floor((by + hitH) / TILE_SIZE));

      let tileHit = false;
      let hitSteelOnly = false;

      for (let r = r0; r <= r1; r++) {
        for (let c = c0; c <= c1; c++) {
          const t = this.tiles[r][c];
          if (t === TileType.EAGLE) {
            // Ally AI bullets never damage Eagle
            if (b.faction === 'ALLY') {
              toRemove.add(b.id);
              tileHit = true;
              break;
            }
            this.tiles[r][c] = TileType.EAGLE_DEAD;
            this.eagleDead = true;
            toRemove.add(b.id);
            this.explosions.push({
              x: c * TILE_SIZE + HALF_TILE,
              y: r * TILE_SIZE + HALF_TILE,
              radius: 22,
              timer: 0.6,
              maxTimer: 0.6,
              big: true,
            });
            this.triggerGameOver();
            tileHit = true;
            break;
          } else if (t === TileType.BARREL) {
            toRemove.add(b.id);
            this.detonateBarrel(c, r);
            tileHit = true;
            break;
          } else if (t === TileType.BRICK || t === TileType.STEEL) {
            const mask = this.subMask[r][c];
            if (mask === 0) continue;
            const tx = c * TILE_SIZE;
            const ty = r * TILE_SIZE;
            const quads: Array<[number, number, number]> = [
              [1, tx, ty],
              [2, tx + HALF_TILE, ty],
              [4, tx, ty + HALF_TILE],
              [8, tx + HALF_TILE, ty + HALF_TILE],
            ];
            let touchedSub = false;
            for (const [bit, qx, qy] of quads) {
              if ((mask & bit) && this.rectsOverlap(bx, by, hitW, hitH, qx, qy, HALF_TILE, HALF_TILE)) {
                touchedSub = true;
                if (t === TileType.BRICK || b.power >= 2) {
                  this.subMask[r][c] &= ~bit;
                  this.spawnDebris(qx + 4, qy + 4, t === TileType.STEEL ? '#cbd5e1' : '#ea580c', 3);
                } else {
                  hitSteelOnly = true;
                }
              }
            }
            if (touchedSub) {
              if (this.subMask[r][c] === 0) {
                this.tiles[r][c] = TileType.EMPTY;
              }
              tileHit = true;
            }
          }
        }
      }

      if (tileHit) {
        toRemove.add(b.id);
        if (hitSteelOnly && b.faction === 'PLAYER') {
          sound.playSteelClink();
        } else if (!hitSteelOnly && b.faction === 'PLAYER') {
          sound.playBrickHit();
        }
        continue;
      }

      // Bullet vs Tanks
      for (const tank of this.tanks) {
        if (tank.spawnTimer > 0) continue;
        if (b.faction === tank.faction) continue;
        // Disable friendly fire between Player and Ally AI
        if (
          (b.faction === 'PLAYER' && tank.faction === 'ALLY') ||
          (b.faction === 'ALLY' && tank.faction === 'PLAYER')
        ) {
          continue;
        }

        if (this.rectsOverlap(b.x - 2, b.y - 2, 4, 4, tank.x + 1, tank.y + 1, tank.width - 2, tank.height - 2)) {
          toRemove.add(b.id);
          this.damageTank(tank, b.damage, b.faction);
          break;
        }
      }
    }

    if (toRemove.size > 0) {
      this.bullets = this.bullets.filter((b) => !toRemove.has(b.id));
    }
  }

  private detonateBarrel(col: number, row: number): void {
    if (this.tiles[row]?.[col] !== TileType.BARREL) return;
    this.tiles[row][col] = TileType.EMPTY;
    this.subMask[row][col] = 0;

    const cx = col * TILE_SIZE + HALF_TILE;
    const cy = row * TILE_SIZE + HALF_TILE;

    sound.playExplosion(true);
    this.triggerShake(0.22, 3);
    this.explosions.push({
      x: cx,
      y: cy,
      radius: 26,
      timer: 0.45,
      maxTimer: 0.45,
      big: true,
    });
    this.spawnDebris(cx, cy, '#f97316', 14);
    this.floatingTexts.push({
      x: cx,
      y: cy - 6,
      text: 'BÙM!',
      color: '#fde047',
      timer: 0.7,
    });

    // Blast radius ~42px: destroy bricks, chain adjacent barrels, damage enemy tanks
    const blastRadius = 42;
    for (let r = Math.max(0, row - 2); r <= Math.min(GRID_ROWS - 1, row + 2); r++) {
      for (let c = Math.max(0, col - 2); c <= Math.min(GRID_COLS - 1, col + 2); c++) {
        const tx = c * TILE_SIZE + HALF_TILE;
        const ty = r * TILE_SIZE + HALF_TILE;
        if (Math.hypot(tx - cx, ty - cy) <= blastRadius) {
          if (this.tiles[r][c] === TileType.BRICK) {
            this.tiles[r][c] = TileType.EMPTY;
            this.subMask[r][c] = 0;
          } else if (this.tiles[r][c] === TileType.BARREL) {
            this.detonateBarrel(c, r);
          }
        }
      }
    }

    const targets = [...this.tanks];
    for (const t of targets) {
      if (t.faction === 'ENEMY' && t.spawnTimer <= 0) {
        const tx = t.x + t.width / 2;
        const ty = t.y + t.height / 2;
        if (Math.hypot(tx - cx, ty - cy) <= blastRadius) {
          this.damageTank(t, 4, 'PLAYER');
        }
      }
    }
  }

  private updateMines(dt: number): void {
    const remaining: Mine[] = [];
    for (const m of this.mines) {
      m.blinkTimer += dt;
      if (m.armTimer > 0) {
        m.armTimer = Math.max(0, m.armTimer - dt);
        remaining.push(m);
        continue;
      }

      let detonated = false;
      for (const tank of this.tanks) {
        if (tank.spawnTimer > 0) continue;
        if (tank.faction === m.faction) continue;
        if (this.rectsOverlap(m.x - 4, m.y - 4, 8, 8, tank.x + 1, tank.y + 1, tank.width - 2, tank.height - 2)) {
          detonated = true;
          sound.playExplosion(false);
          this.explosions.push({
            x: m.x,
            y: m.y,
            radius: 16,
            timer: 0.35,
            maxTimer: 0.35,
            big: false,
          });
          this.damageTank(tank, 2, m.faction);
          break;
        }
      }

      if (!detonated) {
        remaining.push(m);
      }
    }
    this.mines = remaining;
  }

  private damageTank(tank: Tank, dmg: number, attackerFaction: TankFaction): void {
    if (tank.shieldTimer > 0) {
      sound.playSteelClink();
      return;
    }

    // Power-up carrier enemy drops an item on first hit or death!
    if (tank.faction === 'ENEMY' && tank.isDropper) {
      tank.isDropper = false;
      this.spawnRandomPowerUp();
    }

    tank.hp -= dmg;
    tank.hitFlashTimer = 0.08;

    if (tank.hp > 0) {
      sound.playSteelClink();
      return;
    }

    // Destroyed!
    this.tanks = this.tanks.filter((t) => t.id !== tank.id);
    const cx = tank.x + tank.width / 2;
    const cy = tank.y + tank.height / 2;
    const isBoss = tank.enemyType === EnemyType.BOSS;

    sound.playExplosion(isBoss || tank.faction === 'PLAYER');
    this.explosions.push({
      x: cx,
      y: cy,
      radius: isBoss ? 30 : 16,
      timer: isBoss ? 0.65 : 0.38,
      maxTimer: isBoss ? 0.65 : 0.38,
      big: isBoss,
    });
    this.spawnDebris(cx, cy, tank.faction === 'ENEMY' ? '#f8fafc' : '#fde047', isBoss ? 22 : 10);

    if (tank.faction === 'ENEMY' && tank.enemyType) {
      const pts = ENEMY_SCORE[tank.enemyType];
      this.addScore(pts);
      this.stageKills[tank.enemyType] += 1;
      this.floatingTexts.push({
        x: cx,
        y: cy,
        text: `+${pts}`,
        color: '#fde047',
        timer: 0.75,
      });

      if (attackerFaction === 'PLAYER') {
        this.overdrive = Math.min(100, this.overdrive + (isBoss ? 50 : tank.enemyType === EnemyType.ARMOR ? 24 : 15));
      } else {
        this.overdrive = Math.min(100, this.overdrive + 8);
      }

      if (isBoss) {
        this.hitstopTimer = 0.07;
        this.triggerShake(0.35, 4);
      } else {
        this.triggerShake(0.1, 1.5);
      }
    } else if (tank.faction === 'PLAYER') {
      this.lives -= 1;
      this.playerWeaponLevel = Math.max(0, this.playerWeaponLevel - 1);
      this.triggerShake(0.25, 3);
      if (this.lives <= 0) {
        this.triggerGameOver();
      } else {
        this.playerRespawnTimer = 1.4;
      }
    } else if (tank.faction === 'ALLY') {
      this.allyRespawnTimer = 7.0;
      this.floatingTexts.push({
        x: cx,
        y: cy,
        text: 'ĐỒNG ĐỘI HỒI SINH 7s',
        color: '#4ade80',
        timer: 1.2,
      });
    }

    this.emitHud();
  }

  private spawnRandomPowerUp(): void {
    const types = [
      PowerUpType.STAR,
      PowerUpType.SHIELD,
      PowerUpType.CLOCK,
      PowerUpType.SHOVEL,
      PowerUpType.GRENADE,
      PowerUpType.TANK,
    ];
    const type = types[Math.floor(Math.random() * types.length)];

    // Find a valid non-water, non-eagle tile
    let px = Math.floor(Math.random() * (GRID_COLS - 2) + 1) * TILE_SIZE;
    let py = Math.floor(Math.random() * (GRID_ROWS - 3) + 1) * TILE_SIZE;
    for (let attempt = 0; attempt < 15; attempt++) {
      const c = Math.floor(Math.random() * (GRID_COLS - 2) + 1);
      const r = Math.floor(Math.random() * (GRID_ROWS - 3) + 1);
      if (this.tiles[r][c] !== TileType.WATER && this.tiles[r][c] !== TileType.EAGLE) {
        px = c * TILE_SIZE;
        py = r * TILE_SIZE;
        break;
      }
    }

    this.powerUps.push({
      id: this.nextEntityId++,
      type,
      x: px,
      y: py,
      timer: 13.0,
      blinkTimer: 0,
    });
    sound.playPowerUpSpawn();
  }

  private updatePowerUps(dt: number): void {
    const remaining: PowerUp[] = [];
    for (const p of this.powerUps) {
      p.timer -= dt;
      if (p.timer <= 0) continue;

      let pickedBy: Tank | null = null;
      for (const t of this.tanks) {
        if (t.spawnTimer > 0) continue;
        if (t.faction === 'PLAYER' || t.faction === 'ALLY') {
          if (this.rectsOverlap(p.x, p.y, 16, 16, t.x, t.y, t.width, t.height)) {
            pickedBy = t;
            break;
          }
        }
      }

      if (pickedBy) {
        this.applyPowerUp(p, pickedBy);
      } else {
        remaining.push(p);
      }
    }
    this.powerUps = remaining;
  }

  private applyPowerUp(p: PowerUp, collector: Tank): void {
    sound.playPowerUpPickup();
    this.addScore(500);
    const labelMap: Record<PowerUpType, string> = {
      [PowerUpType.STAR]: 'NÂNG CẤP NÒNG!',
      [PowerUpType.SHIELD]: 'KHIÊN BẢO VỆ!',
      [PowerUpType.CLOCK]: 'ĐÓNG BĂNG ĐỊCH!',
      [PowerUpType.SHOVEL]: 'GIA CỐ THÉP!',
      [PowerUpType.GRENADE]: 'LỰU ĐẠN NỔ!',
      [PowerUpType.TANK]: '+1 MẠNG!',
    };
    this.floatingTexts.push({
      x: p.x + 8,
      y: p.y,
      text: labelMap[p.type],
      color: '#4ade80',
      timer: 1.1,
    });

    const player = this.tanks.find((t) => t.faction === 'PLAYER');

    switch (p.type) {
      case PowerUpType.STAR:
        if (collector.faction === 'PLAYER' || !player) {
          this.playerWeaponLevel = Math.min(3, this.playerWeaponLevel + 1);
          if (player) {
            player.level = this.playerWeaponLevel;
            player.maxBullets = player.level >= 2 ? 2 : 1;
            player.bulletSpeed = player.level >= 3 ? 225 : 215;
          }
        } else {
          collector.level = Math.min(3, collector.level + 1);
          collector.maxBullets = 2;
        }
        break;
      case PowerUpType.SHIELD:
        collector.shieldTimer = 10.0;
        if (player && collector.id !== player.id) player.shieldTimer = 8.0;
        break;
      case PowerUpType.CLOCK:
        this.freezeTimer = 8.0;
        break;
      case PowerUpType.SHOVEL:
        this.shovelTimer = 14.0;
        this.setEagleFortress(TileType.STEEL);
        break;
      case PowerUpType.GRENADE: {
        const enemies = this.tanks.filter((t) => t.faction === 'ENEMY' && t.spawnTimer <= 0);
        for (const e of enemies) {
          this.damageTank(e, e.enemyType === EnemyType.BOSS ? 5 : 99, 'PLAYER');
        }
        this.triggerShake(0.25, 3);
        break;
      }
      case PowerUpType.TANK:
        this.lives += 1;
        break;
    }

    this.emitHud();
  }

  private setEagleFortress(tileType: TileType): void {
    const coords = [
      [EAGLE_COL - 1, EAGLE_ROW - 1],
      [EAGLE_COL, EAGLE_ROW - 1],
      [EAGLE_COL + 1, EAGLE_ROW - 1],
      [EAGLE_COL - 1, EAGLE_ROW],
      [EAGLE_COL + 1, EAGLE_ROW],
    ];
    for (const [c, r] of coords) {
      this.tiles[r][c] = tileType;
      this.subMask[r][c] = 0b1111;
    }
  }

  private triggerGameOver(): void {
    if (this.phase === 'GAME_OVER') return;
    this.phase = 'GAME_OVER';
    sound.stopEngine();
    sound.playGameOver();
    this.emitHud();
  }

  private addScore(points: number): void {
    this.score += points;
    if (this.score > this.highScore) {
      this.highScore = this.score;
      try {
        localStorage.setItem(HIGH_SCORE_KEY, String(this.highScore));
      } catch {
        // ignore
      }
    }
  }

  private spawnDebris(x: number, y: number, color: string, count: number): void {
    for (let i = 0; i < count; i++) {
      const ang = Math.random() * Math.PI * 2;
      const spd = 25 + Math.random() * 65;
      this.particles.push({
        x,
        y,
        vx: Math.cos(ang) * spd,
        vy: Math.sin(ang) * spd,
        life: 0.25 + Math.random() * 0.25,
        maxLife: 0.5,
        size: Math.random() < 0.5 ? 2 : 1,
        color,
      });
    }
  }

  private updateEffects(dt: number): void {
    for (const p of this.particles) {
      p.x += p.vx * dt;
      p.y += p.vy * dt;
      p.life -= dt;
    }
    this.particles = this.particles.filter((p) => p.life > 0);

    for (const e of this.explosions) {
      e.timer -= dt;
    }
    this.explosions = this.explosions.filter((e) => e.timer > 0);

    for (const l of this.lasers) {
      l.timer -= dt;
    }
    this.lasers = this.lasers.filter((l) => l.timer > 0);

    for (const ft of this.floatingTexts) {
      ft.y -= 14 * dt;
      ft.timer -= dt;
    }
    this.floatingTexts = this.floatingTexts.filter((ft) => ft.timer > 0);
  }

  private triggerShake(duration: number, intensity: number): void {
    this.shakeTimer = Math.max(this.shakeTimer, duration);
    this.shakeIntensity = Math.max(this.shakeIntensity, intensity);
  }

  private isOnIce(tank: Tank): boolean {
    const c = Math.floor((tank.x + tank.width / 2) / TILE_SIZE);
    const r = Math.floor((tank.y + tank.height / 2) / TILE_SIZE);
    if (c < 0 || c >= GRID_COLS || r < 0 || r >= GRID_ROWS) return false;
    return this.tiles[r][c] === TileType.ICE;
  }

  private rectsOverlap(
    ax: number,
    ay: number,
    aw: number,
    ah: number,
    bx: number,
    by: number,
    bw: number,
    bh: number
  ): boolean {
    return ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by;
  }

  private render(): void {
    const ctx = this.ctx;
    ctx.save();
    ctx.fillStyle = '#000000';
    ctx.fillRect(0, 0, CANVAS_WIDTH, CANVAS_HEIGHT);

    if (this.shakeTimer > 0) {
      const sx = (Math.random() * 2 - 1) * this.shakeIntensity;
      const sy = (Math.random() * 2 - 1) * this.shakeIntensity;
      ctx.translate(Math.round(sx), Math.round(sy));
    }

    drawTileBaseLayer(ctx, this.tiles, this.subMask, this.animTime);
    drawMines(ctx, this.mines, this.animTime);
    drawPowerUps(ctx, this.powerUps, this.animTime);

    for (const tank of this.tanks) {
      drawTank(ctx, tank, this.animTime);
    }

    drawBullets(ctx, this.bullets);
    drawLasers(ctx, this.lasers);

    // Bushes render ON TOP of tanks & bullets (authentic Battle City stealth)
    drawBushLayer(ctx, this.tiles, this.animTime);

    drawExplosions(ctx, this.explosions, this.particles, this.floatingTexts);

    // Freeze tint indicator
    if (this.freezeTimer > 0) {
      ctx.strokeStyle = 'rgba(125, 211, 252, 0.5)';
      ctx.lineWidth = 2;
      ctx.strokeRect(1, 1, CANVAS_WIDTH - 2, CANVAS_HEIGHT - 2);
    }

    // Stage Intro overlay banner directly on canvas for retro arcade authenticity
    if (this.phase === 'STAGE_INTRO') {
      ctx.fillStyle = 'rgba(0, 0, 0, 0.72)';
      ctx.fillRect(0, CANVAS_HEIGHT / 2 - 22, CANVAS_WIDTH, 44);
      ctx.fillStyle = this.isBossStage ? '#ef4444' : '#fde047';
      ctx.font = 'bold 14px monospace';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'middle';
      ctx.fillText(
        this.isBossStage ? `MÀN ${this.stage} · BOSS XUẤT HIỆN!` : `MÀN ${this.stage}`,
        CANVAS_WIDTH / 2,
        CANVAS_HEIGHT / 2 - 4
      );
      ctx.fillStyle = '#94a3b8';
      ctx.font = 'bold 8px monospace';
      ctx.fillText('CHUẨN BỊ CHIẾN ĐẤU', CANVAS_WIDTH / 2, CANVAS_HEIGHT / 2 + 12);
    }

    ctx.restore();
  }

  private emitHud(): void {
    const boss = this.tanks.find((t) => t.enemyType === EnemyType.BOSS);
    const activeEnemies = this.tanks.filter((t) => t.faction === 'ENEMY').length;
    const ally = this.tanks.find((t) => t.faction === 'ALLY');

    this.onHudUpdate({
      phase: this.phase,
      stage: this.stage,
      timeLeft: Math.ceil(this.timeLeft),
      lives: Math.max(0, this.lives),
      score: this.score,
      highScore: this.highScore,
      enemiesRemaining: this.enemyQueue.length + activeEnemies,
      totalEnemies: this.totalEnemiesInStage,
      weaponLevel: this.playerWeaponLevel,
      overdrive: Math.round(this.overdrive),
      allyAlive: !!ally,
      allyTactic: this.allyTactic,
      isBossStage: this.isBossStage,
      bossHp: boss ? Math.max(0, boss.hp) : 0,
      bossMaxHp: boss ? boss.maxHp : 0,
      stageKills: { ...this.stageKills },
      muted: sound.isMuted(),
      eagleDead: this.eagleDead,
      shieldTimer: 0,
      freezeTimer: this.freezeTimer,
      shovelTimer: this.shovelTimer,
    });
  }
}
