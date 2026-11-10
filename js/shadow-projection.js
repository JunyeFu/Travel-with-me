export function homography(points) {
  const targets = [
    [0, 0],
    [1, 0],
    [1, 1],
    [0, 1]
  ];
  const a = [];
  targets.forEach(([u, v], i) => {
    const [x, y] = points[i];
    a.push([u, v, 1, 0, 0, 0, -u * x, -v * x, x]);
    a.push([0, 0, 0, u, v, 1, -u * y, -v * y, y]);
  });
  for (let col = 0; col < 8; col++) {
    let pivot = col;
    for (let row = col + 1; row < 8; row++)
      if (Math.abs(a[row][col]) > Math.abs(a[pivot][col])) pivot = row;
    [a[col], a[pivot]] = [a[pivot], a[col]];
    if (Math.abs(a[col][col]) < 1e-10) throw new Error('地面投影参考点退化');
    const n = a[col][col];
    for (let k = col; k < 9; k++) a[col][k] /= n;
    for (let row = 0; row < 8; row++)
      if (row !== col) {
        const f = a[row][col];
        for (let k = col; k < 9; k++) a[row][k] -= f * a[col][k];
      }
  }
  return a.map(row => row[8]);
}

export function project(h, u, v) {
  const d = h[6] * u + h[7] * v + 1;
  return [(h[0] * u + h[1] * v + h[2]) / d, (h[3] * u + h[4] * v + h[5]) / d];
}

export const SHADOW_TILE_ZOOM = 16;
export const SHADOW_TILE_SIZE = 256;
const GRID = 2 ** SHADOW_TILE_ZOOM;
const longitude = x => (x / GRID) * 360 - 180;
const latitude = y => (Math.atan(Math.sinh(Math.PI * (1 - (2 * y) / GRID))) * 180) / Math.PI;
const tileX = lng => Math.floor(((lng + 180) / 360) * GRID);
const tileY = lat =>
  Math.floor(((1 - Math.asinh(Math.tan((lat * Math.PI) / 180)) / Math.PI) / 2) * GRID);

export function shadowTile(x, y) {
  return {
    x,
    y,
    key: `native-v6/${SHADOW_TILE_ZOOM}/${x}/${y}`,
    bounds: [longitude(x), latitude(y + 1), longitude(x + 1), latitude(y)]
  };
}

export function shadowWindow(bounds, halo = 1) {
  const [w, s, e, n] = bounds;
  const left = tileX(w),
    right = tileX(e),
    top = tileY(n),
    bottom = tileY(s);
  const centerX = (left + right) / 2,
    centerY = (top + bottom) / 2;
  const tiles = [];
  for (let y = top - halo; y <= bottom + halo; y++)
    for (let x = left - halo; x <= right + halo; x++) {
      const visible = x >= left && x <= right && y >= top && y <= bottom;
      tiles.push({
        ...shadowTile(x, y),
        visible,
        priority: (visible ? 0 : 1000) + Math.hypot(x - centerX, y - centerY)
      });
    }
  return tiles.sort((a, b) => a.priority - b.priority);
}

export function shadowBatch(tile) {
  const x = Math.floor(tile.x / 2) * 2,
    y = Math.floor(tile.y / 2) * 2;
  return {
    key: `${x}:${y}`,
    center: [longitude(x + 1), latitude(y + 1)],
    bounds: [longitude(x), latitude(y + 2), longitude(x + 2), latitude(y)],
    tiles: [shadowTile(x, y), shadowTile(x + 1, y), shadowTile(x, y + 1), shadowTile(x + 1, y + 1)]
  };
}

export const SCENE_LIMITS = Object.freeze({
  displayRadius: 1800,
  generateRadius: 2400,
  maintainRadius: 3200,
  displayTiles: 49,
  generateTiles: 81,
  residentTiles: 128,
  cacheTiles: 256
});

export const tilePath = ({ bounds: [w, s, e, n] }) => [
  [w, n],
  [e, n],
  [e, s],
  [w, s]
];

export function tileDistance(tile, center) {
  const rad = Math.PI / 180;
  return Math.max(
    ...tilePath(tile).map(([lng, lat]) => {
      const a =
        Math.sin(((lat - center[1]) * rad) / 2) ** 2 +
        Math.cos(lat * rad) *
          Math.cos(center[1] * rad) *
          Math.sin(((lng - center[0]) * rad) / 2) ** 2;
      return 12742000 * Math.asin(Math.sqrt(a));
    })
  );
}

// 先截断地理范围再枚举，远端地平线不会扩大生成队列。
export function sceneWindow(bounds, center) {
  const latSpan = SCENE_LIMITS.maintainRadius / 110000;
  const lngSpan = latSpan / Math.cos((center[1] * Math.PI) / 180);
  const clipped = [
    Math.max(bounds[0], center[0] - lngSpan),
    Math.max(bounds[1], center[1] - latSpan),
    Math.min(bounds[2], center[0] + lngSpan),
    Math.min(bounds[3], center[1] + latSpan)
  ];
  const select = (halo, radius, limit) =>
    shadowWindow(clipped, halo)
      .filter(t => tileDistance(t, center) <= radius)
      .slice(0, limit);
  return {
    display: select(0, SCENE_LIMITS.displayRadius, SCENE_LIMITS.displayTiles),
    generate: select(1, SCENE_LIMITS.generateRadius, SCENE_LIMITS.generateTiles),
    resident: select(2, SCENE_LIMITS.maintainRadius, SCENE_LIMITS.residentTiles)
  };
}
