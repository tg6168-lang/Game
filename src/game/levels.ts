import { EnemyType, EAGLE_COL, EAGLE_ROW, GRID_COLS, GRID_ROWS, TileType } from './types';

export interface LevelDefinition {
  name: string;
  map: string[];
  enemies: EnemyType[];
  initialMines?: Array<{ col: number; row: number }>;
  isBossStage: boolean;
}

// Legend (19 cols x 13 rows):
// '.' = Empty
// '#' = Brick
// '@' = Steel
// '%' = Bush
// '~' = Water
// '-' = Ice
// 'X' = Explosive Fuel Barrel
// 'E' = Eagle Base (at col 9, row 12)

const STAGE_1_MAP: string[] = [
  '.##.#.#.....#.#.##.',
  '.##.#.#.##..#.#.##.',
  '.##.............##.',
  '..###..##.##..###..',
  '%.....##...##.....%',
  '##..@.#.###.#.@..##',
  '##..X.#.....#.X..##',
  '##.##.#.###.#.##.##',
  '##.##...#.#...##.##',
  '##.##.##...##.##.##',
  '##.##.........##.##',
  '........###........',
  '.......#E#.........', // corrected below in helper to guarantee exact fortress
];

// Let's write every row explicitly at exact 19 chars for crystal clarity:
const RAW_MAPS: string[][] = [
  // Stage 1: Classic Battle City Frontline (matches screenshot proportions)
  [
    '.##.#.#.....#.#.##.',
    '.##.#.#.##..#.#.##.',
    '...................'.replace(/^.{19}$/, '.##.............##.'),
    '..###..##.##..###..',
    '%.....##...##.....%',
    '##..@.#.###.#.@..##',
    '##..X.#.....#.X..##',
    '##.##.#.###.#.##.##',
    '##.##...#.#...##.##',
    '##.##.##...##.##.##',
    '##.##.........##.##',
    '........###........',
    '........#E#........',
  ],
  // Stage 2: River Crossing & Steel Bastions
  [
    '.#..#.........#..#.',
    '.#.##..@@.@@..##.#.',
    '.#....%.....%....#.',
    '~~~--~~~...~~~--~~~',
    '~~~--~~~.X.~~~--~~~',
    '.%%..#..###..#..%%.',
    '.##..#.#...#.#..##.',
    '..@..X...#...X..@..',
    '.##.##.##.##.##.##.',
    '.##....#...#....##.',
    '.#..%%.......%%..#.',
    '........###........',
    '........#E#........',
  ],
  // Stage 3: Frozen Citadel
  [
    '.##....@...@....##.',
    '.##.##.-----.##.##.',
    '....##.--X--.##....',
    '.@@....-----....@@.',
    '.%%.##..###..##.%%.',
    '....#..#...#..#....',
    '.##.X.@.....@.X.##.',
    '.##.#..##.##..#.##.',
    '.--.#...#.#...#--..',
    '.--.##.......##--..',
    '.##....##.##....##.',
    '........###........',
    '........#E#........',
  ],
  // Stage 4: Steel Maze & Ambush Forest
  [
    '.@..#.........#..@.',
    '.@..#.%%.#.%%.#..@.',
    '.##...%%...%%...##.',
    '..#.##.@...X.##.#..',
    '.%%....#...#....%%.',
    '.##.@@.#.#.#.@@.##.',
    '....##...X...##....',
    '.~~.###.###.###.~~.',
    '.~~.#.........#.~~.',
    '.##.#.##.#.##.#.##.',
    '.##......#......##.',
    '........###........',
    '........#E#........',
  ],
  // Stage 5: MEGA BOSS CITADEL (top center open 3x2 for 2x2 Boss spawn)
  [
    '.@@.............@@.',
    '.@@.............@@.',
    '.#..%%.......%%..#.',
    '.#..X..@...@..X..#.',
    '...###.......###...',
    '.@....##...##....@.',
    '.%..X....@....X..%.',
    '.%..##..###..##..%.',
    '.##.##.......##.##.',
    '.##....##.##....##.',
    '....%%.......%%....',
    '........###........',
    '........#E#........',
  ],
];

// Keep Stage 1 clean without unused warning
void STAGE_1_MAP;

function buildEnemyWave(stage: number): { enemies: EnemyType[]; isBossStage: boolean } {
  const isBossStage = stage % 5 === 0;
  if (isBossStage) {
    const wave: EnemyType[] = [
      EnemyType.BOSS,
      EnemyType.FAST,
      EnemyType.RAPID,
      EnemyType.ARMOR,
      EnemyType.FAST,
      EnemyType.RAPID,
      EnemyType.ARMOR,
      EnemyType.BASIC,
      EnemyType.RAPID,
      EnemyType.ARMOR,
    ];
    return { enemies: wave, isBossStage: true };
  }

  const total = Math.min(20, 10 + (stage - 1) * 2);
  const wave: EnemyType[] = [];
  for (let i = 0; i < total; i++) {
    if (stage === 1) {
      if (i % 5 === 4) wave.push(EnemyType.ARMOR);
      else if (i % 3 === 1) wave.push(EnemyType.FAST);
      else if (i % 4 === 2) wave.push(EnemyType.RAPID);
      else wave.push(EnemyType.BASIC);
    } else if (stage === 2) {
      if (i % 4 === 3) wave.push(EnemyType.ARMOR);
      else if (i % 3 === 0) wave.push(EnemyType.FAST);
      else if (i % 3 === 1) wave.push(EnemyType.RAPID);
      else wave.push(EnemyType.BASIC);
    } else {
      if (i % 3 === 2) wave.push(EnemyType.ARMOR);
      else if (i % 3 === 0) wave.push(EnemyType.RAPID);
      else wave.push(EnemyType.FAST);
    }
  }
  return { enemies: wave, isBossStage: false };
}

export function getLevel(stage: number): LevelDefinition {
  const isBossStage = stage % 5 === 0;
  const mapIdx = isBossStage ? 4 : (stage - 1) % 4;
  const map = RAW_MAPS[mapIdx];
  const { enemies } = buildEnemyWave(stage);

  const initialMines: Array<{ col: number; row: number }> = [];
  if (stage >= 3) {
    initialMines.push({ col: 4, row: 4 }, { col: 14, row: 4 });
  }
  if (isBossStage) {
    initialMines.push({ col: 6, row: 7 }, { col: 12, row: 7 });
  }

  return {
    name: isBossStage ? `MÀN ${stage} · TRÙM CUỐI` : `MÀN ${stage}`,
    map,
    enemies,
    initialMines,
    isBossStage,
  };
}

export function parseMapGrid(mapRows: string[]): {
  tiles: TileType[][];
  subMask: number[][];
} {
  const tiles: TileType[][] = [];
  const subMask: number[][] = [];

  for (let r = 0; r < GRID_ROWS; r++) {
    const rowTiles: TileType[] = [];
    const rowMask: number[] = [];
    const rowStr = (mapRows[r] || '').padEnd(GRID_COLS, '.');
    for (let c = 0; c < GRID_COLS; c++) {
      const ch = rowStr[c];
      let t = TileType.EMPTY;
      if (ch === '#') t = TileType.BRICK;
      else if (ch === '@') t = TileType.STEEL;
      else if (ch === '%') t = TileType.BUSH;
      else if (ch === '~') t = TileType.WATER;
      else if (ch === '-') t = TileType.ICE;
      else if (ch === 'X') t = TileType.BARREL;
      else if (ch === 'E') t = TileType.EAGLE;

      rowTiles.push(t);
      rowMask.push(t === TileType.BRICK || t === TileType.STEEL ? 0b1111 : 0);
    }
    tiles.push(rowTiles);
    subMask.push(rowMask);
  }

  // Enforce Eagle fortress & spawn clearances for guaranteed playability
  const eagleWallCoords = [
    [EAGLE_COL - 1, EAGLE_ROW - 1],
    [EAGLE_COL, EAGLE_ROW - 1],
    [EAGLE_COL + 1, EAGLE_ROW - 1],
    [EAGLE_COL - 1, EAGLE_ROW],
    [EAGLE_COL + 1, EAGLE_ROW],
  ];
  for (const [c, r] of eagleWallCoords) {
    tiles[r][c] = TileType.BRICK;
    subMask[r][c] = 0b1111;
  }
  tiles[EAGLE_ROW][EAGLE_COL] = TileType.EAGLE;
  subMask[EAGLE_ROW][EAGLE_COL] = 0;

  // Clear Player 1 (7, 12), Ally AI (11, 12), and Enemy Spawns (0,0), (9,0), (18,0)
  const clearCoords = [
    [EAGLE_COL - 2, EAGLE_ROW],
    [EAGLE_COL + 2, EAGLE_ROW],
    [0, 0],
    [9, 0],
    [18, 0],
  ];
  for (const [c, r] of clearCoords) {
    tiles[r][c] = TileType.EMPTY;
    subMask[r][c] = 0;
  }

  return { tiles, subMask };
}
