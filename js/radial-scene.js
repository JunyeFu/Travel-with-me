import { shadowWindow } from './shadow-projection.js';

const R = 6378137;
export const BUILDING_MIN_ZOOM = 16.8;
export const RADIAL_LIMITS = Object.freeze({
  shadowRadius: 1210,
  modelRadius: 2320,
  cellMeters: 10,
  fieldSize: 512,
  modelMs: 1100,
  settleMs: 180,
  shadowMs: 650
});
export const toMercator = ([lng, lat]) => [
  (R * lng * Math.PI) / 180,
  R * Math.log(Math.tan(Math.PI / 4 + (lat * Math.PI) / 360))
];
export const fromMercator = ([x, y]) => [
  ((x / R) * 180) / Math.PI,
  ((2 * Math.atan(Math.exp(y / R)) - Math.PI / 2) * 180) / Math.PI
];

export function invertMatrix(a) {
  const rows = Array.from({ length: 4 }, (_, r) =>
    Array.from({ length: 8 }, (_, c) => (c < 4 ? a[c * 4 + r] : Number(c - 4 === r)))
  );
  for (let c = 0; c < 4; c++) {
    let p = c;
    for (let r = c + 1; r < 4; r++) if (Math.abs(rows[r][c]) > Math.abs(rows[p][c])) p = r;
    [rows[c], rows[p]] = [rows[p], rows[c]];
    const scale = rows[c][c];
    for (let k = 0; k < 8; k++) rows[c][k] /= scale;
    for (let r = 0; r < 4; r++)
      if (r !== c) {
        const f = rows[r][c];
        for (let k = 0; k < 8; k++) rows[r][k] -= f * rows[c][k];
      }
  }
  return new Float32Array(Array.from({ length: 16 }, (_, i) => rows[i % 4][4 + Math.floor(i / 4)]));
}

export function multiplyMatrix(a, b) {
  return Array.from({ length: 16 }, (_, i) => {
    const r = i % 4,
      c = Math.floor(i / 4);
    return (
      a[r] * b[c * 4] + a[r + 4] * b[c * 4 + 1] + a[r + 8] * b[c * 4 + 2] + a[r + 12] * b[c * 4 + 3]
    );
  });
}

export function modelInView(box, frame, radius) {
  const [w, s, e, n, h] = box,
    [cx, cy] = frame.local;
  if (Math.hypot(Math.max(w - cx, 0, cx - e), Math.max(s - cy, 0, cy - n)) * frame.meters > radius)
    return false;
  let outside = 63;
  for (let corner = 0; corner < 8; corner++) {
    const x = corner & 1 ? e : w,
      y = corner & 2 ? n : s,
      z = corner & 4 ? h : 0;
    const m = frame.matrix;
    const a = m[0] * x + m[4] * y + m[8] * z + m[12],
      b = m[1] * x + m[5] * y + m[9] * z + m[13],
      c = m[2] * x + m[6] * y + m[10] * z + m[14],
      d = m[3] * x + m[7] * y + m[11] * z + m[15];
    outside &=
      (a < -d ? 1 : 0) |
      (a > d ? 2 : 0) |
      (b < -d ? 4 : 0) |
      (b > d ? 8 : 0) |
      (c < -d ? 16 : 0) |
      (c > d ? 32 : 0);
  }
  return outside === 0;
}

// 当前画面实际提交的楼体是出场依据；数据缓存不代表模型已经展示。
export class NativePresence {
  constructor(field, origin) {
    this.field = field;
    this.origin = origin;
    this.records = new Map();
    this.byGeometry = new WeakMap();
    this.seen = new Set();
    this.nextId = 0;
    this.dirty = false;
    this.coverage = new Float64Array(field.size ** 2);
    this.appearances = 0;
    this.pendingCount = 0;
  }
  observe(box, frame, now, immediate = false) {
    if (!modelInView(box, frame, this.field.limits.modelRadius)) return 0;
    // 原生缓冲重建时按位置匹配，避免把同一栋稳定建筑当成新模型。
    let record = this.byGeometry.get(box);
    if (record && !this.records.has(record.id)) record = null;
    if (!record)
      for (const r of this.records.values())
        if (box.every((v, i) => Math.abs(v - r.box[i]) < 1)) {
          record = r;
          break;
        }
    if (!record) {
      record = { id: ++this.nextId, box, born: now, complete: immediate };
      this.records.set(record.id, record);
      this.appearances++;
      if (!immediate) this.pendingCount++;
      this.dirty = true;
    }
    this.byGeometry.set(box, record);
    this.seen.add(record.id);
    return record.complete ? 65535 : tickAt(record.born);
  }
  refresh(frame) {
    if (!this.frame || this.frame.local.some((v, i) => v !== frame.local[i])) this.dirty = true;
    this.frame = frame;
    for (const [key, r] of this.records)
      if (!modelInView(r.box, frame, this.field.limits.modelRadius)) {
        this.records.delete(key);
        if (!r.complete) this.pendingCount--;
        this.dirty = true;
      }
  }
  finish(frame, now) {
    for (const [key, r] of this.records)
      if (!this.seen.has(key)) {
        this.records.delete(key);
        if (!r.complete) this.pendingCount--;
        this.dirty = true;
      }
    this.seen.clear();
    this.frame = frame;
    return this.rebuild(now);
  }
  settle(now, immediate = false) {
    const l = this.field.limits;
    for (const r of this.records.values())
      if (!r.complete && (immediate || now - r.born >= l.modelMs + l.settleMs + l.shadowMs + 16)) {
        r.complete = true;
        this.pendingCount--;
        this.dirty = true;
      }
    return this.rebuild(now);
  }
  rebuild(now, force = false) {
    const f = this.field,
      frame = this.frame;
    if (!frame || !f.step || (!this.dirty && !force)) return false;
    this.dirty = false;
    this.coverage.fill(0);
    for (const r of this.records.values()) {
      if (!modelInView(r.box, frame, f.limits.shadowRadius)) continue;
      const [w, s, e, n, h] = r.box;
      // 只控制既有投影的出场时序，不改变投影图形；覆盖原生楼高可能影响的邻域。
      const pad = h * 2 + f.step * 2;
      const x0 = Math.max(f.minX, Math.floor((w - pad + this.origin[0]) / f.step));
      const x1 = Math.min(f.minX + f.size - 1, Math.floor((e + pad + this.origin[0]) / f.step));
      const y0 = Math.max(f.minY, Math.floor((s - pad + this.origin[1]) / f.step));
      const y1 = Math.min(f.minY + f.size - 1, Math.floor((n + pad + this.origin[1]) / f.step));
      const ready = r.complete ? 1 : r.born + f.limits.modelMs + f.limits.settleMs;
      for (let y = y0; y <= y1; y++)
        for (let x = x0; x <= x1; x++) {
          const index = (y - f.minY) * f.size + x - f.minX;
          this.coverage[index] = Math.max(this.coverage[index], ready);
        }
    }
    let changed = false;
    for (let i = 0; i < this.coverage.length; i++) {
      const value = this.coverage[i],
        encoded = !value ? 0 : value === 1 ? 65535 : tickAt(value);
      if (f.read(i * 4, 0) !== encoded) {
        f.write(i * 4, 0, encoded);
        changed = true;
      }
    }
    if (changed) f.version++;
    return changed;
  }
  get pending() {
    return this.pendingCount > 0;
  }
  getState(now) {
    return {
      visibleModels: this.records.size,
      appearedModels: this.appearances,
      growingModels: [...this.records.values()].filter(
        r => !r.complete && now - r.born < this.field.limits.modelMs
      ).length
    };
  }
  reset() {
    this.records.clear();
    this.seen.clear();
    this.pendingCount = 0;
    this.dirty = true;
  }
}

export function cameraFrame(map, origin) {
  const camera = map.customCoords.getCameraParams();
  const point = fromMercator([origin[0] + camera.position[0], origin[1] + camera.position[1]]);
  return {
    point,
    xy: [origin[0] + camera.position[0], origin[1] + camera.position[1]],
    local: camera.position.slice(0, 2),
    meters: Math.cos((point[1] * Math.PI) / 180),
    matrix: new Float32Array(map.customCoords.getMVPMatrix())
  };
}

export function radialWindow(camera, limits) {
  const bounds = radius => {
    const delta = radius / camera.meters;
    return [
      ...fromMercator([camera.xy[0] - delta, camera.xy[1] - delta]),
      ...fromMercator([camera.xy[0] + delta, camera.xy[1] + delta])
    ];
  };
  const select = radius =>
    shadowWindow(bounds(radius), 0)
      .map(tile => {
        const sw = toMercator(tile.bounds.slice(0, 2)),
          ne = toMercator(tile.bounds.slice(2));
        const x = Math.max(sw[0], Math.min(ne[0], camera.xy[0])),
          y = Math.max(sw[1], Math.min(ne[1], camera.xy[1]));
        const distance = Math.hypot(x - camera.xy[0], y - camera.xy[1]) * camera.meters;
        const middle =
          Math.hypot((sw[0] + ne[0]) / 2 - camera.xy[0], (sw[1] + ne[1]) / 2 - camera.xy[1]) *
          camera.meters;
        return {
          ...tile,
          visible: distance <= limits.shadowRadius,
          priority: (distance <= limits.shadowRadius ? 0 : 10000) + middle,
          distance
        };
      })
      .filter(t => t.distance <= radius)
      .sort((a, b) => a.priority - b.priority);
  const generate = select(limits.modelRadius);
  return {
    display: generate,
    generate,
    resident: select(Math.min(limits.modelRadius, limits.shadowRadius + 100)),
    near: generate.filter(t => t.visible)
  };
}

const tickAt = time => (Math.floor(time / 16) % 65534) + 1;
const ageAt = (tick, now) => {
  if (tick === 65535) return Infinity;
  let age = tickAt(now) - tick;
  if (age < -32767) age += 65534;
  if (age > 32767) age -= 65534;
  return age * 16;
};

// RG=模型进入时间，BA=阴影进入时间。只更新跨圈单元及到期批次，不逐帧重算像素。
export class RadialField {
  constructor(limits = RADIAL_LIMITS) {
    this.limits = { ...limits };
    this.size = limits.fieldSize;
    this.data = new Uint8Array(this.size ** 2 * 4);
    this.version = 0;
    this.pending = [];
    this.counts = [0, 0];
  }
  read(index, channel) {
    return this.data[index + channel] * 256 + this.data[index + channel + 1];
  }
  write(index, channel, value) {
    this.data[index + channel] = value >> 8;
    this.data[index + channel + 1] = value & 255;
  }
  index(x, y) {
    const i = x - this.minX,
      j = y - this.minY;
    return i >= 0 && j >= 0 && i < this.size && j < this.size ? (j * this.size + i) * 4 : -1;
  }
  span(camera, radius, y) {
    if (!camera) return [1, 0];
    const dy = (y + 0.5) * this.step - camera.xy[1];
    const r = radius / this.meters;
    if (Math.abs(dy) > r) return [1, 0];
    const dx = Math.sqrt(r * r - dy * dy);
    return [
      Math.max(this.minX, Math.ceil((camera.xy[0] - dx) / this.step - 0.5)),
      Math.min(this.minX + this.size - 1, Math.floor((camera.xy[0] + dx) / this.step - 0.5))
    ];
  }
  rebase(camera) {
    const nextX = Math.floor(camera.xy[0] / this.step) - this.size / 2;
    const nextY = Math.floor(camera.xy[1] / this.step) - this.size / 2;
    const previous = this.data,
      previousX = this.minX,
      previousY = this.minY;
    this.minX = nextX;
    this.minY = nextY;
    this.data = new Uint8Array(previous.length);
    if (previousX !== undefined) {
      const left = Math.max(nextX, previousX),
        right = Math.min(nextX + this.size, previousX + this.size);
      for (
        let y = Math.max(nextY, previousY);
        y < Math.min(nextY + this.size, previousY + this.size);
        y++
      )
        if (right > left)
          this.data.set(
            previous.subarray(
              ((y - previousY) * this.size + left - previousX) * 4,
              ((y - previousY) * this.size + right - previousX) * 4
            ),
            ((y - nextY) * this.size + left - nextX) * 4
          );
    }
    this.version++;
  }
  update(camera, now, force = false) {
    if (this.step && Math.abs(camera.meters / this.meters - 1) > 0.001) {
      this.reset();
      this.step = null;
      this.minX = this.minY = undefined;
    }
    if (!this.step) {
      this.meters = camera.meters;
      this.step = this.limits.cellMeters / this.meters;
      this.rebase(camera);
    }
    const moved = this.camera
      ? Math.hypot(camera.xy[0] - this.camera.xy[0], camera.xy[1] - this.camera.xy[1]) * this.meters
      : Infinity;
    if (!force && moved < this.limits.cellMeters) return false;
    const margin = this.limits.modelRadius / this.meters + this.step * 2;
    const cx = camera.xy[0] / this.step - this.minX,
      cy = camera.xy[1] / this.step - this.minY;
    if (Math.min(cx, cy, this.size - cx, this.size - cy) * this.step < margin) this.rebase(camera);
    this.counts = [0, 0];
    for (const [channel, radius] of [
      [0, this.limits.modelRadius],
      [2, this.limits.shadowRadius]
    ]) {
      const entered = [];
      let latestAt =
        now + (channel === 0 ? this.limits.modelMs + this.limits.settleMs : this.limits.shadowMs);
      for (let y = this.minY; y < this.minY + this.size; y++) {
        const [l, r] = this.span(camera, radius, y),
          [ol, or] = this.span(this.camera, radius, y);
        this.counts[channel / 2] += Math.max(0, r - l + 1);
        const put = (x, entering) => {
          const index = this.index(x, y);
          if (index < 0) return;
          if (!entering) {
            this.write(index, channel, 0);
            return;
          }
          if (this.nativeDriven) {
            this.write(index, channel, channel === 0 ? 0 : tickAt(now));
            if (channel === 2) entered.push(x, y);
            return;
          }
          const delay =
            channel === 2
              ? Math.max(
                  0,
                  this.limits.modelMs + this.limits.settleMs - ageAt(this.read(index, 0), now)
                )
              : 0;
          this.write(index, channel, tickAt(now + delay));
          latestAt = Math.max(
            latestAt,
            now +
              delay +
              (channel === 0 ? this.limits.modelMs + this.limits.settleMs : this.limits.shadowMs)
          );
          entered.push(x, y);
        };
        for (let x = l; x <= Math.min(r, ol - 1); x++) put(x, true);
        for (let x = Math.max(l, or + 1); x <= r; x++) put(x, true);
        for (let x = ol; x <= Math.min(or, l - 1); x++) put(x, false);
        for (let x = Math.max(ol, r + 1); x <= or; x++) put(x, false);
      }
      if (entered.length)
        this.pending.push({
          at: latestAt + 16,
          channel,
          cells: entered
        });
    }
    this.camera = camera;
    this.version++;
    return true;
  }
  settle(now) {
    let changed = false;
    this.pending = this.pending.filter(batch => {
      if (now < batch.at) return true;
      for (let i = 0; i < batch.cells.length; i += 2) {
        const index = this.index(batch.cells[i], batch.cells[i + 1]);
        if (index < 0) continue;
        const value = this.read(index, batch.channel);
        if (
          value &&
          value !== 65535 &&
          ageAt(value, now) >=
            (batch.channel === 0
              ? this.limits.modelMs + this.limits.settleMs
              : this.limits.shadowMs)
        ) {
          this.write(index, batch.channel, 65535);
          changed = true;
        }
      }
      return false;
    });
    if (changed) this.version++;
  }
  shadowDataReady(bounds, now) {
    const sw = toMercator(bounds.slice(0, 2)),
      ne = toMercator(bounds.slice(2));
    const cells = [];
    let latestAt = now + this.limits.shadowMs;
    for (
      let y = Math.max(this.minY, Math.floor(sw[1] / this.step));
      y <= Math.min(this.minY + this.size - 1, Math.floor(ne[1] / this.step));
      y++
    )
      for (
        let x = Math.max(this.minX, Math.floor(sw[0] / this.step));
        x <= Math.min(this.minX + this.size - 1, Math.floor(ne[0] / this.step));
        x++
      ) {
        const index = this.index(x, y);
        if (!this.read(index, 2)) continue;
        const delay = this.nativeDriven
          ? 0
          : Math.max(
              0,
              this.limits.modelMs + this.limits.settleMs - ageAt(this.read(index, 0), now)
            );
        this.write(index, 2, tickAt(now + delay));
        latestAt = Math.max(latestAt, now + delay + this.limits.shadowMs);
        cells.push(x, y);
      }
    if (cells.length) {
      this.pending.push({
        at: latestAt + 16,
        channel: 2,
        cells
      });
      this.version++;
    }
  }
  getState() {
    return {
      modelCells: this.counts[0],
      nearCells: this.counts[1],
      middleCells: this.counts[0] - this.counts[1],
      growingCells: this.pending
        .filter(b => b.channel === 0)
        .reduce((n, b) => n + b.cells.length / 2, 0),
      spreadingCells: this.pending
        .filter(b => b.channel === 2)
        .reduce((n, b) => n + b.cells.length / 2, 0),
      fieldBytes: this.data.byteLength,
      uploads: this.version
    };
  }
  reset() {
    this.data.fill(0);
    this.camera = null;
    this.pending = [];
    this.counts = [0, 0];
    this.version++;
  }
}
