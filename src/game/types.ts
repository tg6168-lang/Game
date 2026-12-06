export const GRID_COLS = 19;
export const GRID_ROWS = 13;
export const TILE_SIZE = 16;
export const HALF_TILE = 8;
export const CANVAS_WIDTH = GRID_COLS * TILE_SIZE; // 304
export const CANVAS_HEIGHT = GRID_ROWS * TILE_SIZE; // 208

export const EAGLE_COL = 9;
export const EAGLE_ROW = 12;

export enum Direction {
  UP = 0,
  RIGHT = 1,
  DOWN = 2,
  LEFT = 3,
}

export enum TileType {
  EMPTY = 0,
  BRICK = 1,
  STEEL = 2,
  BUSH = 3,
  WATER = 4,
  ICE = 5,
  BARREL = 6,
  EAGLE = 7,
  EAGLE_DEAD = 8,
}

export enum EnemyType {
  BASIC = 'BASIC',
  FAST = 'FAST',
  RAPID = 'RAPID',
  ARMOR = 'ARMOR',
  BOSS = 'BOSS',
}

export enum PowerUpType {
  STAR = 'STAR',
  SHIELD = 'SHIELD',
  CLOCK = 'CLOCK',
  SHOVEL = 'SHOVEL',
  GRENADE = 'GRENADE',
  TANK = 'TANK',
}

export type AllyTactic = 'ATTACK' | 'DEFEND';

export type GamePhase =
  | 'TITLE'
  | 'STAGE_INTRO'
  | 'PLAYING'
  | 'PAUSED'
  | 'STAGE_CLEAR'
  | 'GAME_OVER';

export type TankFaction = 'PLAYER' | 'ALLY' | 'ENEMY';

export interface Tank {
  id: number;
  faction: TankFaction;
  enemyType?: EnemyType;
  x: number;
  y: number;
  width: number;
  height: number;
  dir: Direction;
  speed: number;
  hp: number;
  maxHp: number;
  level: number; // 0..3 for player/ally weapon tier
  maxBullets: number;
  bulletSpeed: number;
  fireCooldown: number;
  reloadTime: number;
  shieldTimer: number;
  spawnTimer: number; // spawn twinkle animation before active
  trackFrame: number;
  hitFlashTimer: number;
  isDropper: boolean; // flashes red to drop powerup
  // Ice momentum
  velX: number;
  velY: number;
  // AI fields
  aiTurnTimer: number;
  aiFireTimer: number;
  bossMineTimer: number;
  stuckCounter: number;
  lastX: number;
  lastY: number;
}

export interface Bullet {
  id: number;
  ownerId: number;
  faction: TankFaction;
  x: number;
  y: number;
  dir: Direction;
  speed: number;
  power: number; // 1 = normal, 2 = steel-piercing
  damage: number;
}

export interface LaserBeam {
  x: number;
  y: number;
  dir: Direction;
  timer: number;
  maxTimer: number;
}

export interface PowerUp {
  id: number;
  type: PowerUpType;
  x: number;
  y: number;
  timer: number;
  blinkTimer: number;
}

export interface Mine {
  id: number;
  x: number;
  y: number;
  armTimer: number; // > 0 means arming, <= 0 armed
  faction: TankFaction;
  blinkTimer: number;
}

export interface Particle {
  x: number;
  y: number;
  vx: number;
  vy: number;
  life: number;
  maxLife: number;
  size: number;
  color: string;
}

export interface Explosion {
  x: number;
  y: number;
  radius: number;
  timer: number;
  maxTimer: number;
  big: boolean;
}

export interface FloatingText {
  x: number;
  y: number;
  text: string;
  color: string;
  timer: number;
}

export interface InputState {
  up: boolean;
  down: boolean;
  left: boolean;
  right: boolean;
  fireHeld: boolean;
  fireJustPressed: boolean;
  overdriveJustPressed: boolean;
}

export interface HudSnapshot {
  phase: GamePhase;
  stage: number;
  timeLeft: number;
  lives: number;
  score: number;
  highScore: number;
  enemiesRemaining: number;
  totalEnemies: number;
  weaponLevel: number;
  overdrive: number; // 0..100
  allyAlive: boolean;
  allyTactic: AllyTactic;
  isBossStage: boolean;
  bossHp: number;
  bossMaxHp: number;
  stageKills: Record<EnemyType, number>;
  muted: boolean;
  eagleDead: boolean;
  shieldTimer: number;
  freezeTimer: number;
  shovelTimer: number;
}
