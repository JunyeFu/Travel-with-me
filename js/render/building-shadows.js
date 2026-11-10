import {
  homography,
  sceneWindow,
  shadowBatch,
  SHADOW_TILE_SIZE,
  SCENE_LIMITS
} from '../shadow-projection.js';
import { BUILDING_MIN_ZOOM } from '../radial-scene.js';

const MASK_SIZE = SHADOW_TILE_SIZE * 2;
const wait = ms => new Promise(resolve => setTimeout(resolve, ms));
const yieldPixels = () => globalThis.scheduler?.yield?.() || wait(0);

function groundTransform(sourceMap, image, bounds) {
  const [w, s, e, n] = bounds;
  const size = sourceMap.getSize();
  return homography(
    [
      [w, n],
      [e, n],
      [e, s],
      [w, s]
    ].map(pair => {
      const p = sourceMap.lngLatToContainer(pair);
      return [(p.x * image.width) / size.width, (p.y * image.height) / size.height];
    })
  );
}

// 每批16行让出主线程；内循环不再逐像素创建坐标数组。
export async function paintShadow(image, h, isCurrent) {
  const pixels = image.getContext('2d').getImageData(0, 0, image.width, image.height).data;
  const mask = document.createElement('canvas');
  mask.width = mask.height = MASK_SIZE;
  const context = mask.getContext('2d');
  const output = context.createImageData(MASK_SIZE, MASK_SIZE);
  const scale = 1 / (MASK_SIZE - 1);
  for (let start = 0; start < MASK_SIZE; start += 16) {
    if (!isCurrent()) return null;
    for (let y = start; y < Math.min(start + 16, MASK_SIZE); y++) {
      const v = y * scale;
      for (let x = 0; x < MASK_SIZE; x++) {
        const u = x * scale,
          d = h[6] * u + h[7] * v + 1;
        const ix = Math.round((h[0] * u + h[1] * v + h[2]) / d);
        const iy = Math.round((h[3] * u + h[4] * v + h[5]) / d);
        if (ix < 1 || iy < 1 || ix >= image.width - 1 || iy >= image.height - 1) continue;
        const k = (iy * image.width + ix) * 4;
        const intensity = Math.max(pixels[k], pixels[k + 1], pixels[k + 2]);
        if (pixels[k + 3] < 100 || intensity > 90) continue;
        const dest = (y * MASK_SIZE + x) * 4;
        output.data[dest] = 86;
        output.data[dest + 1] = 96;
        output.data[dest + 2] = 95;
        output.data[dest + 3] = Math.min(255, (90 - intensity) * 5);
      }
    }
    await yieldPixels();
  }
  if (!isCurrent()) return null;
  context.putImageData(output, 0, 0);
  const softened = document.createElement('canvas');
  softened.width = softened.height = MASK_SIZE;
  const soft = softened.getContext('2d');
  soft.filter = 'blur(0.8px)';
  soft.drawImage(mask, 0, 0);
  return softened;
}

// 从压平后的原生楼底向最终影形扩散；只在预生成时计算，展示时切换静态图片。
export async function spreadShadowFrames(shadow, base, isCurrent) {
  const size = shadow.width;
  const full = shadow.getContext('2d').getImageData(0, 0, size, size);
  const seeds = base.getContext('2d').getImageData(0, 0, size, size).data;
  const distance = new Float32Array(size * size);
  for (let i = 0; i < distance.length; i++) distance[i] = seeds[i * 4 + 3] > 128 ? 0 : 1e6;
  for (const forward of [true, false]) {
    for (let row = 0; row < size; row++) {
      if (!isCurrent()) return null;
      const y = forward ? row : size - 1 - row;
      for (let col = 0; col < size; col++) {
        const x = forward ? col : size - 1 - col,
          i = y * size + x;
        if (forward) {
          if (x) distance[i] = Math.min(distance[i], distance[i - 1] + 1);
          if (y) distance[i] = Math.min(distance[i], distance[i - size] + 1);
        } else {
          if (x + 1 < size) distance[i] = Math.min(distance[i], distance[i + 1] + 1);
          if (y + 1 < size) distance[i] = Math.min(distance[i], distance[i + size] + 1);
        }
      }
      if (row % 16 === 15) await yieldPixels();
    }
  }
  let extent = 1;
  for (let i = 0; i < distance.length; i++)
    if (full.data[i * 4 + 3] > 20 && distance[i] < 1e6) extent = Math.max(extent, distance[i]);
  const frames = [];
  for (const progress of [0.08, 0.38, 0.7]) {
    if (!isCurrent()) return null;
    const canvas = document.createElement('canvas');
    canvas.width = canvas.height = size;
    const context = canvas.getContext('2d'),
      pixels = context.createImageData(size, size);
    pixels.data.set(full.data);
    for (let y = 0; y < size; y++) {
      for (let x = 0; x < size; x++) {
        const i = y * size + x;
        pixels.data[i * 4 + 3] *= Math.max(
          0,
          Math.min(1, (extent * progress + 1.5 - distance[i]) / 1.5)
        );
      }
      if (y % 16 === 15) {
        await yieldPixels();
        if (!isCurrent()) return null;
      }
    }
    context.putImageData(pixels, 0, 0);
    frames.push(canvas);
  }
  return [...frames, shadow];
}

export function attachBuildingShadows(
  map,
  AMap,
  { enabled, captureMap, tileCache, onStateChange, modelScene }
) {
  const available = Boolean(AMap.Buildings && AMap.ImageLayer);
  const cache = new Map();
  let active = enabled && available,
    revision = 0,
    running = false,
    moving = false;
  let wanted = new Map(),
    resident = new Map(),
    queue = [],
    source,
    timer,
    viewFrame,
    storageError = '',
    failures = new Set(),
    revealTimer;
  const revealing = new Set();
  const reduced = () => globalThis.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
  const metrics = { generatedTiles: 0, diskHits: 0, batches: 0, captureCount: 0, generationMs: 0 };
  const getState = () => {
    const radialGpu = modelScene?.radialRenderer?.shadows?.getState();
    const required = [...wanted.values()].filter(t => t.visible);
    const ready = required.filter(t => cache.has(t.key)).length;
    return {
      available,
      enabled: active,
      message: !available
        ? '当前地图暂不支持建筑投影。'
        : !active
          ? ''
          : map.getZoom() < BUILDING_MIN_ZOOM
            ? '放大地图后显示建筑投影。'
            : storageError ||
              (ready < required.length
                ? failures.size
                  ? '部分区域未生成建筑投影。'
                  : '正在生成建筑投影…'
                : ''),
      stats: {
        ...metrics,
        cachedTiles: cache.size,
        visibleTiles: required.length,
        visibleReady: ready,
        targetTiles: wanted.size,
        readyTiles: [...wanted.keys()].filter(key => cache.has(key)).length,
        pendingBatches: queue.length + (running ? 1 : 0),
        generating: running,
        revealingTiles: revealing.size,
        limits: modelScene?.radialRenderer ? modelScene.getState().limits : SCENE_LIMITS,
        attachedTiles: [...cache.values()].filter(t => t.layer).length,
        encodedBytes: [...cache.values()].reduce(
          (sum, t) => sum + t.blob.size + (t.frames || []).reduce((n, b) => n + b.size, 0),
          0
        ),
        textureBytes: radialGpu
          ? radialGpu.textureBytes
          : [...cache.values()].filter(t => t.layer).length * SHADOW_TILE_SIZE ** 2 * 4
      }
    };
  };
  const notify = () => onStateChange(getState());
  const usable = () =>
    active &&
    !moving &&
    map.getZoom() >= BUILDING_MIN_ZOOM &&
    (!modelScene?.radialRenderer || modelScene.radialRenderer.active);

  function detach(tile) {
    if (!tile.layer) return;
    if (tile.radial) {
      tile.layer.dispose();
      tile.layer = null;
      tile.shown = false;
      return;
    }
    map.remove(tile.layer);
    tile.urls.forEach(url => URL.revokeObjectURL(url));
    revealing.delete(tile);
    tile.layer = null;
    tile.urls = null;
    tile.shown = false;
  }
  function display(tile) {
    const presenter = modelScene?.radialRenderer?.shadows;
    if (presenter) {
      if (!active || map.getZoom() < BUILDING_MIN_ZOOM) {
        tile.layer?.hide();
        tile.shown = false;
        return;
      }
      if (!tile.layer) {
        tile.layer = presenter.addTile(tile);
        tile.radial = true;
      }
      tile.layer.show();
      tile.shown = true;
      return;
    }
    const model = modelScene?.getTileState(tile.key);
    if (!active || map.getZoom() < BUILDING_MIN_ZOOM || (modelScene && !model?.ready)) {
      tile.layer?.hide();
      tile.shown = false;
      revealing.delete(tile);
      return;
    }
    if (tile.shown) return;
    const animate =
      modelScene && tile.frames?.length && tile.lastReadyAt !== model.readyAt && !reduced();
    if (!tile.layer) {
      tile.urls = [...(tile.frames || []), tile.blob].map(blob => URL.createObjectURL(blob));
      tile.layer = new AMap.ImageLayer({
        url: tile.urls[animate ? 0 : tile.urls.length - 1],
        bounds: tile.bounds,
        zIndex: 10,
        opacity: 0.22,
        zooms: [BUILDING_MIN_ZOOM, 20]
      });
      map.add(tile.layer);
    }
    if (animate) {
      tile.revealStart = performance.now();
      tile.revealPhase = 0;
      tile.layer.setImageUrl(tile.urls[0]);
      revealing.add(tile);
      scheduleReveal();
    } else tile.layer.setImageUrl?.(tile.urls[tile.urls.length - 1]);
    tile.lastReadyAt = model?.readyAt;
    tile.layer.show();
    tile.shown = true;
  }
  function scheduleReveal() {
    if (revealTimer || !revealing.size) return;
    revealTimer = setTimeout(() => {
      revealTimer = null;
      for (const tile of revealing) {
        const next = Math.min(
          tile.urls.length - 1,
          Math.floor((performance.now() - tile.revealStart) / 110)
        );
        if (next !== tile.revealPhase) {
          tile.layer.setImageUrl(tile.urls[next]);
          tile.revealPhase = next;
        }
        if (next === tile.urls.length - 1) revealing.delete(tile);
      }
      scheduleReveal();
    }, 55);
  }
  function syncLayers() {
    const candidates = [...cache.values()].filter(t => resident.has(t.key));
    candidates.sort((a, b) => resident.get(a.key).priority - resident.get(b.key).priority);
    const selected = new Set(candidates.slice(0, SCENE_LIMITS.residentTiles).map(t => t.key));
    cache.forEach(tile => (selected.has(tile.key) ? display(tile) : detach(tile)));
  }
  function updateWindow() {
    if (modelScene?.radialRenderer) {
      const window = modelScene.getWindow();
      wanted = new Map(window.generate.map(t => [t.key, t]));
      resident = new Map(window.resident.map(t => [t.key, t]));
      syncLayers();
      return window.generate;
    }
    const bounds = map.getBounds(),
      sw = bounds.getSouthWest(),
      ne = bounds.getNorthEast();
    const rectangle = [sw.getLng(), sw.getLat(), ne.getLng(), ne.getLat()];
    const center = map.getCenter();
    const window = sceneWindow(rectangle, [center.getLng(), center.getLat()]);
    const tiles = window.generate;
    wanted = new Map(tiles.map(t => [t.key, t]));
    resident = new Map(window.resident.map(t => [t.key, t]));
    syncLayers();
    return tiles;
  }
  const updateCachedView = () => {
    if (viewFrame || !active || map.getZoom() < BUILDING_MIN_ZOOM) return;
    viewFrame = requestAnimationFrame(() => {
      viewFrame = null;
      if (!active || map.getZoom() < BUILDING_MIN_ZOOM) return;
      updateWindow();
    });
  };
  function keep(entry) {
    if (cache.has(entry.key)) return;
    cache.set(entry.key, entry);
    // 远处只保留压缩结果；当前窗口的纹理不因新块生成而消失。
    if (cache.size > SCENE_LIMITS.cacheTiles) {
      const farthest = [...cache.values()].sort(
        (a, b) =>
          (wanted.get(b.key)?.priority ?? 1000000) - (wanted.get(a.key)?.priority ?? 1000000)
      );
      for (const tile of farthest) {
        if (cache.size <= SCENE_LIMITS.cacheTiles) break;
        detach(tile);
        cache.delete(tile.key);
      }
    }
  }

  function createSource(center) {
    const aux = document.createElement('div');
    aux.className = 'building-shadow-source';
    aux.setAttribute('aria-hidden', 'true');
    document.body.append(aux);
    const buildings = new AMap.Buildings({
      heightFactor: 1,
      zIndex: 11,
      zooms: [BUILDING_MIN_ZOOM, 20],
      roofColor: '#151515',
      wallColor: '#151515'
    });
    const base = new AMap.Buildings({
      heightFactor: 0.01,
      zIndex: 11,
      zooms: [BUILDING_MIN_ZOOM, 20],
      roofColor: '#151515',
      wallColor: '#151515'
    });
    // 固定批次的结果不能随当前摄像头圈改变；圈裁切在主图GPU里完成。
    const scope = { hideWithoutStyle: false, areas: [] };
    buildings.setStyle(scope);
    base.setStyle(scope);
    base.hide();
    const sourceMap = new AMap.Map(aux, {
      center,
      zoom: 17,
      viewMode: '3D',
      pitch: 45,
      rotation: -45,
      layers: [buildings, base],
      features: ['building'],
      showBuildingBlock: false,
      showLabel: false,
      showIndoorMap: false,
      skyColor: '#fcfcfb',
      mapStyle: 'amap://styles/whitesmoke',
      WebGLParams: { preserveDrawingBuffer: true }
    });
    let resolveReady,
      disposed = false;
    const ready = new Promise(resolve => {
      resolveReady = resolve;
    });
    const completed = () => resolveReady();
    sourceMap.on('complete', completed);
    const release = () => {
      if (disposed) return;
      disposed = true;
      sourceMap.off('complete', completed);
      sourceMap.destroy();
      aux.remove();
      resolveReady();
    };
    return { map: sourceMap, ready, release, buildings, base };
  }
  async function capture(sourceMap, isCurrent) {
    let previous = -1;
    for (let i = 0; i < 24; i++) {
      await wait(150);
      if (!isCurrent()) return null;
      const image = await captureMap(sourceMap);
      metrics.captureCount++;
      if (!isCurrent()) return null;
      const pixels = image.getContext('2d').getImageData(0, 0, image.width, image.height).data;
      let count = 0;
      for (let k = 0; k < pixels.length; k += 16)
        if (pixels[k + 3] > 100 && Math.max(pixels[k], pixels[k + 1], pixels[k + 2]) < 90) count++;
      if (count > 100 && Math.abs(count - previous) <= Math.max(5, count * 0.002)) return image;
      previous = count;
    }
    throw new Error('原生建筑轮廓未稳定出现');
  }
  function cancelCapture() {
    revision++;
    queue = [];
    source?.release();
    source = null;
  }
  function pause() {
    moving = true;
    cancelCapture();
  }

  async function pump() {
    if (running || !usable() || !queue.length) return;
    running = true;
    const current = revision,
      isCurrent = () => current === revision && usable();
    try {
      while (queue.length && isCurrent()) {
        const batch = queue.shift();
        if (batch.tiles.every(t => cache.has(t.key))) continue;
        const started = performance.now();
        try {
          if (!source) {
            source = createSource(batch.center);
            await source.ready;
          } else source.map.setZoomAndCenter(17, batch.center, true);
          if (!isCurrent()) break;
          const image = await capture(source.map, isCurrent);
          if (!image || !isCurrent()) break;
          const h = groundTransform(source.map, image, batch.bounds);
          const canvas = await paintShadow(image, h, isCurrent);
          if (!canvas || !isCurrent()) break;
          source.buildings.hide();
          source.base.show();
          const baseImage = await capture(source.map, isCurrent);
          if (!baseImage || !isCurrent()) break;
          const baseCanvas = await paintShadow(baseImage, h, isCurrent);
          if (!baseCanvas || !isCurrent()) break;
          source.base.hide();
          source.buildings.show();
          const frames = await spreadShadowFrames(canvas, baseCanvas, isCurrent);
          if (!frames || !isCurrent()) break;
          const entries = await Promise.all(
            batch.tiles
              .filter(t => wanted.has(t.key) && !cache.has(t.key))
              .map(async tile => {
                const x = (tile.x % 2) * SHADOW_TILE_SIZE,
                  y = (tile.y % 2) * SHADOW_TILE_SIZE;
                const blobs = await Promise.all(
                  frames.map(async frame => {
                    const piece = document.createElement('canvas');
                    piece.width = piece.height = SHADOW_TILE_SIZE;
                    piece
                      .getContext('2d')
                      .drawImage(
                        frame,
                        x,
                        y,
                        SHADOW_TILE_SIZE,
                        SHADOW_TILE_SIZE,
                        0,
                        0,
                        SHADOW_TILE_SIZE,
                        SHADOW_TILE_SIZE
                      );
                    return new Promise(resolve => piece.toBlob(resolve, 'image/png'));
                  })
                );
                return { ...tile, frames: blobs.slice(0, -1), blob: blobs.at(-1) };
              })
          );
          if (!isCurrent()) break;
          entries.forEach(keep);
          syncLayers();
          metrics.generatedTiles += entries.length;
          metrics.batches++;
          metrics.generationMs += performance.now() - started;
          try {
            await tileCache.write(entries);
          } catch (error) {
            storageError = '阴影已显示，本地缓存保存失败。';
            console.warn(storageError, error.message);
          }
          notify();
          await wait(80);
        } catch (error) {
          if (!isCurrent()) break;
          failures.add(batch.key);
          console.warn('建筑投影生成失败：', error.message);
          notify();
        }
      }
    } finally {
      source?.release();
      source = null;
      running = false;
      notify();
      if (queue.length && usable()) pump();
    }
  }

  async function refresh() {
    if (!available) return;
    cancelCapture();
    storageError = '';
    if (!active || map.getZoom() < BUILDING_MIN_ZOOM) {
      cache.forEach(t => {
        t.layer?.hide();
        t.shown = false;
      });
      revealing.clear();
      wanted = new Map();
      notify();
      return;
    }
    const current = revision;
    const tiles = updateWindow();
    failures = new Set();
    notify();
    try {
      const stored = await tileCache.read(
        [...new Set([...resident.keys(), ...wanted.keys()])].filter(key => !cache.has(key))
      );
      if (current !== revision) return;
      stored.forEach(entry => {
        keep(entry);
        metrics.diskHits++;
      });
      syncLayers();
    } catch (error) {
      storageError = '本地阴影缓存读取失败。';
      console.warn(storageError, error.message);
    }
    if (current !== revision || !usable()) return;
    const batches = new Map();
    for (const tile of tiles)
      if (!cache.has(tile.key)) {
        const batch = shadowBatch(tile);
        if (!batches.has(batch.key)) batches.set(batch.key, batch);
      }
    queue = [...batches.values()];
    notify();
    pump();
  }
  const schedule = () => {
    moving = false;
    clearTimeout(timer);
    timer = setTimeout(refresh, 200);
  };
  function setEnabled(value) {
    active = value && available;
    moving = false;
    refresh();
  }
  if (available) {
    map.on('movestart', pause);
    map.on('zoomstart', pause);
    map.on('rotatestart', pause);
    map.on('pitchstart', pause);
    map.on('moveend', schedule);
    map.on('zoomend', schedule);
    map.on('rotateend', schedule);
    map.on('pitchend', schedule);
    map.on('resize', schedule);
    map.on('mapmove', updateCachedView);
    map.on('zoomchange', updateCachedView);
    map.on('rotatechange', updateCachedView);
    map.on('pitchchange', updateCachedView);
    modelScene?.onChange(() => {
      if (modelScene.radialRenderer) {
        updateWindow();
        clearTimeout(timer);
        if (!moving && active) timer = setTimeout(refresh, 200);
      } else syncLayers();
    });
  }
  setEnabled(enabled);
  return { getState, setEnabled };
}
