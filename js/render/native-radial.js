import {
  RADIAL_LIMITS,
  RadialField,
  toMercator,
  cameraFrame,
  invertMatrix,
  multiplyMatrix,
  NativePresence
} from '../radial-scene.js';

const contexts = new WeakMap(),
  programs = new WeakSet(),
  shaders = new WeakSet(),
  currentPrograms = new WeakMap();
const uniformCache = new WeakMap(),
  installed = new WeakSet();
const shaderHits = new WeakMap(),
  wrappedExtensions = new WeakSet(),
  checkedPrograms = new WeakSet();
const bindingSerials = new WeakMap(),
  restoreBindings = new WeakMap();
const boundArrays = new WeakMap(),
  nativeLayouts = new WeakMap(),
  vertexSources = new WeakMap();
const componentReaders = {
  5126: ['getFloat32', 4],
  5122: ['getInt16', 2],
  5123: ['getUint16', 2],
  5120: ['getInt8', 1],
  5121: ['getUint8', 1],
  5124: ['getInt32', 4],
  5125: ['getUint32', 4]
};

function nativeBox(gl, program, args, renderer) {
  // 当前原生楼体以drawArrays提交；其他布局需随SDK适配复核，不能误读为坐标。
  if (args.length !== 3 || !Number.isInteger(args[1]) || !Number.isInteger(args[2])) {
    renderer.untrackedDraws++;
    return null;
  }
  const layout = nativeLayouts.get(gl),
    source = layout && vertexSources.get(layout.buffer);
  if (!source) {
    renderer.untrackedDraws++;
    return null;
  }
  const key = `${layout.offset}/${layout.stride}/${args[1]}/${args[2]}`;
  if (source.boxes.has(key)) return source.boxes.get(key);
  if (!source.view) {
    renderer.untrackedDraws++;
    return null;
  }
  if (!componentReaders[layout.type] || layout.size < 3) {
    renderer.untrackedDraws++;
    return null;
  }
  const [method, bytes] = componentReaders[layout.type],
    stride = layout.stride || layout.size * bytes;
  const first = args[1],
    count = args[2];
  let w = Infinity,
    s = Infinity,
    e = -Infinity,
    n = -Infinity,
    h = 0;
  for (let i = first; i < first + count; i++) {
    const p = layout.offset + i * stride;
    const x = source.view[method](p, true),
      y = source.view[method](p + bytes, true),
      z = source.view[method](p + bytes * 2, true);
    w = Math.min(w, x);
    e = Math.max(e, x);
    s = Math.min(s, y);
    n = Math.max(n, y);
    h = Math.max(h, z);
  }
  if (!source.transform) {
    const matrix = gl.getUniform(program, gl.getUniformLocation(program, 'u_matrix'));
    const delta = gl.getUniform(program, gl.getUniformLocation(program, 'u_localDeltaCenter'));
    const offset = gl.getUniform(program, gl.getUniformLocation(program, 'u_offset'));
    source.transform = multiplyMatrix(invertMatrix(renderer.frame().matrix), matrix);
    source.delta = [delta[0] + offset[0], delta[1] + offset[1]];
  }
  const m = source.transform,
    d = source.delta;
  let x0 = Infinity,
    y0 = Infinity,
    x1 = -Infinity,
    y1 = -Infinity,
    z1 = 0;
  for (let corner = 0; corner < 8; corner++) {
    const x = (corner & 1 ? e : w) + d[0],
      y = (corner & 2 ? n : s) + d[1],
      z = corner & 4 ? h : 0;
    const q = m[3] * x + m[7] * y + m[11] * z + m[15];
    const px = (m[0] * x + m[4] * y + m[8] * z + m[12]) / q,
      py = (m[1] * x + m[5] * y + m[9] * z + m[13]) / q;
    x0 = Math.min(x0, px);
    x1 = Math.max(x1, px);
    y0 = Math.min(y0, py);
    y1 = Math.max(y1, py);
    z1 = Math.max(z1, (m[2] * x + m[6] * y + m[10] * z + m[14]) / q);
  }
  const box = [x0, y0, x1, y1, z1];
  source.boxes.set(key, box);
  return box;
}
export const BIRTH_GLSL = `
float sceneProgressAt(float stamp, float duration) {
  if (stamp > 65534.5) return 1.0;
  if (stamp < 0.5) return 0.0;
  float age = u_sceneNow - (stamp - 1.0);
  if (age < -32767.0) age += 65534.0;
  if (age > 32767.0) age -= 65534.0;
  float t = clamp(age * 16.0 / duration, 0.0, 1.0);
  return t * t * (3.0 - 2.0 * t);
}
float sceneProgress(vec2 encoded, float duration) {
  return sceneProgressAt(floor(encoded.x * 255.0 + 0.5) * 256.0 + floor(encoded.y * 255.0 + 0.5), duration);
}`;

export function patchNativeShader(source) {
  if (
    source.includes('uniform float u_heightFactor') &&
    source.includes('attribute vec4 a_pos') &&
    /gl_Position\s*=\s*u_matrix\s*\*\s*vec4\(pos.xyz,\s*1\)/.test(source)
  ) {
    const declarations = `
uniform highp float u_sceneEnabled;
uniform mat4 u_sceneInverse;
uniform float u_sceneNow;
uniform float u_sceneModelMs;
uniform float u_sceneObjectBirth;
varying highp vec2 v_sceneGround;
varying highp float v_sceneGrow;
${BIRTH_GLSL}
`;
    return source.replace('void main()', declarations + '\nvoid main()').replace(
      /gl_Position\s*=\s*u_matrix\s*\*\s*vec4\(pos.xyz,\s*1\)\s*;/,
      `
    if (u_sceneEnabled > 0.5) {
      vec4 ground = u_sceneInverse * (u_matrix * vec4(pos.xy, 0.0, 1.0));
      v_sceneGround = ground.xy / ground.w;
      v_sceneGrow = sceneProgressAt(u_sceneObjectBirth, u_sceneModelMs);
      pos.z *= v_sceneGrow;
    }
    gl_Position = u_matrix * vec4(pos.xyz, 1.0);`
    );
  }
  if (
    source.includes('varying float v_fullHeight') &&
    source.includes('v_fragHeight') &&
    !source.includes('attribute vec4 a_pos')
  ) {
    return source.replace(
      /void main\s*\(\s*\)\s*\{/,
      `
uniform highp float u_sceneEnabled;
uniform highp vec2 u_sceneCamera;
uniform highp float u_sceneMeters;
uniform highp float u_sceneOuter;
varying highp vec2 v_sceneGround;
varying highp float v_sceneGrow;
void main() {
  if (u_sceneEnabled > 0.5 && (v_sceneGrow < 0.001 || distance(v_sceneGround, u_sceneCamera) * u_sceneMeters > u_sceneOuter)) discard;
`
    );
  }
  return source;
}

function locations(gl, program) {
  let values = uniformCache.get(program);
  if (!values) {
    values = Object.fromEntries(
      ['Enabled', 'Inverse', 'Now', 'ModelMs', 'ObjectBirth', 'Camera', 'Meters', 'Outer'].map(
        n => [n, gl.getUniformLocation(program, `u_scene${n}`)]
      )
    );
    uniformCache.set(program, values);
    values.Position = gl.getAttribLocation(program, 'a_pos');
  }
  return values;
}

// 保留原生网格，仅从现有上传数据计算绘制包围盒，用于实际出现/消失判定。
export function installNativeRadialHooks() {
  function aroundDraw(gl, draw, args) {
    const program = currentPrograms.get(gl),
      renderer = contexts.get(gl);
    if (!program || !programs.has(program)) return draw.apply(gl, args);
    const u = locations(gl, program);
    if (!renderer?.active) return draw.apply(gl, args);
    renderer.beginNative();
    if (u.bindingSerial !== bindingSerials.get(gl)) {
      u.bindingSerial = bindingSerials.get(gl);
      const frame = renderer.frame();
      u.frame = frame;
      gl.uniform1f(u.Enabled, 1);
      gl.uniformMatrix4fv(u.Inverse, false, invertMatrix(frame.matrix));
      gl.uniform1f(u.Now, Math.floor(performance.now() / 16) % 65534);
      gl.uniform1f(u.ModelMs, renderer.field.limits.modelMs);
      gl.uniform2fv(u.Camera, frame.local);
      gl.uniform1f(u.Meters, frame.meters);
      gl.uniform1f(u.Outer, renderer.field.limits.modelRadius);
      renderer.uniformUpdates++;
    }
    const box = nativeBox(gl, program, args, renderer);
    const born = box
      ? renderer.models.observe(box, u.frame, performance.now(), renderer.reducedMotion)
      : 0;
    if (u.lastBorn !== born || u.lastBornSerial !== u.bindingSerial) {
      gl.uniform1f(u.ObjectBirth, born);
      u.lastBorn = born;
      u.lastBornSerial = u.bindingSerial;
    }
    if (renderer.models.pending) renderer.animate();
    renderer.nativeDraws++;
    return draw.apply(gl, args);
  }
  for (const Type of [globalThis.WebGLRenderingContext, globalThis.WebGL2RenderingContext]) {
    if (!Type || installed.has(Type.prototype)) continue;
    const p = Type.prototype;
    installed.add(p);
    const shaderSource = p.shaderSource,
      attachShader = p.attachShader,
      linkProgram = p.linkProgram,
      useProgram = p.useProgram,
      getExtension = p.getExtension,
      bindBuffer = p.bindBuffer,
      bufferData = p.bufferData,
      bufferSubData = p.bufferSubData,
      vertexAttribPointer = p.vertexAttribPointer,
      deleteBuffer = p.deleteBuffer;
    p.bindBuffer = function (target, buffer) {
      if (target === this.ARRAY_BUFFER) boundArrays.set(this, buffer);
      return bindBuffer.call(this, target, buffer);
    };
    p.bufferData = function (target, data, ...rest) {
      if (target === this.ARRAY_BUFFER && contexts.has(this)) {
        const buffer = boundArrays.get(this);
        if (buffer) {
          vertexSources.set(buffer, {
            view:
              typeof data === 'number'
                ? null
                : new DataView(data.buffer || data, data.byteOffset || 0, data.byteLength),
            size: typeof data === 'number' ? data : data.byteLength,
            owner: contexts.get(this),
            boxes: new Map()
          });
        }
      }
      return bufferData.call(this, target, data, ...rest);
    };
    p.bufferSubData = function (target, offset, data, ...rest) {
      const source = target === this.ARRAY_BUFFER && vertexSources.get(boundArrays.get(this));
      if (source) {
        if (!source.owned) {
          source.owned = new Uint8Array(source.size);
          if (source.view)
            source.owned.set(
              new Uint8Array(source.view.buffer, source.view.byteOffset, source.view.byteLength)
            );
          source.view = new DataView(source.owned.buffer);
          source.owner.snapshotBytes += source.owned.byteLength;
        }
        source.owned.set(
          new Uint8Array(data.buffer || data, data.byteOffset || 0, data.byteLength),
          offset
        );
        source.boxes.clear();
        source.transform = null;
      }
      return bufferSubData.call(this, target, offset, data, ...rest);
    };
    p.vertexAttribPointer = function (index, size, type, normalized, stride, offset) {
      const program = currentPrograms.get(this);
      if (program && programs.has(program) && index === locations(this, program).Position) {
        const source = vertexSources.get(boundArrays.get(this));
        if (source?.view && !source.owned) {
          source.owned = new Uint8Array(
            source.view.buffer,
            source.view.byteOffset,
            source.view.byteLength
          ).slice();
          source.view = new DataView(source.owned.buffer);
          source.owner.snapshotBytes += source.owned.byteLength;
        }
        nativeLayouts.set(this, { buffer: boundArrays.get(this), size, type, stride, offset });
      }
      return vertexAttribPointer.call(this, index, size, type, normalized, stride, offset);
    };
    p.deleteBuffer = function (buffer) {
      vertexSources.delete(buffer);
      return deleteBuffer.call(this, buffer);
    };
    p.shaderSource = function (shader, source) {
      const changed = patchNativeShader(source);
      if (changed !== source) {
        const hits = shaderHits.get(this) || { vertex: 0, fragment: 0 };
        hits[source.includes('attribute vec4 a_pos') ? 'vertex' : 'fragment']++;
        shaderHits.set(this, hits);
      }
      if (changed !== source && source.includes('attribute vec4 a_pos')) shaders.add(shader);
      return shaderSource.call(this, shader, changed);
    };
    p.attachShader = function (program, shader) {
      if (shaders.has(shader)) programs.add(program);
      return attachShader.call(this, program, shader);
    };
    p.linkProgram = function (program) {
      if (
        this.getAttachedShaders(program)?.some(
          shader =>
            shaders.has(shader) ||
            (/u_heightFactor/.test(this.getShaderSource(shader) || '') &&
              /u_sceneEnabled/.test(this.getShaderSource(shader) || ''))
        )
      )
        programs.add(program);
      const result = linkProgram.call(this, program);
      if (programs.has(program) && !this.getProgramParameter(program, this.LINK_STATUS)) {
        const hits = shaderHits.get(this) || {};
        hits.linkError = this.getProgramInfoLog(program);
        shaderHits.set(this, hits);
      }
      return result;
    };
    p.useProgram = function (program) {
      restoreBindings.get(this)?.();
      restoreBindings.delete(this);
      bindingSerials.set(this, (bindingSerials.get(this) || 0) + 1);
      if (program && !checkedPrograms.has(program)) {
        checkedPrograms.add(program);
        if (
          this.getUniformLocation(program, 'u_heightFactor') !== null &&
          this.getUniformLocation(program, 'u_sceneEnabled') !== null
        )
          programs.add(program);
      }
      currentPrograms.set(this, program);
      const value = useProgram.call(this, program);
      if (program && programs.has(program)) {
        const renderer = contexts.get(this);
        if (renderer) renderer.nativeProgramBinds++;
        this.uniform1f(locations(this, program).Enabled, 0);
      }
      return value;
    };
    p.getExtension = function (name) {
      const extension = getExtension.call(this, name);
      if (extension && !wrappedExtensions.has(extension) && /instanced|multi_draw/i.test(name)) {
        wrappedExtensions.add(extension);
        for (const method of [
          'drawElementsInstancedANGLE',
          'drawArraysInstancedANGLE',
          'multiDrawElementsWEBGL',
          'multiDrawArraysWEBGL',
          'multiDrawElementsInstancedWEBGL',
          'multiDrawArraysInstancedWEBGL'
        ])
          if (typeof extension[method] === 'function') {
            const original = extension[method].bind(extension),
              gl = this;
            extension[method] = (...args) => aroundDraw(gl, original, args);
          }
      }
      return extension;
    };
    for (const name of ['drawElements', 'drawArrays']) {
      const draw = p[name];
      p[name] = function (...args) {
        return aroundDraw(this, draw, args);
      };
    }
  }
}

installNativeRadialHooks();

export function createRadialRenderer(map, limits = RADIAL_LIMITS) {
  const gl = map.getContext?.()?.gl;
  if (
    !map.customCoords?.getCameraParams ||
    !gl?.getParameter ||
    gl.getParameter(gl.MAX_VERTEX_TEXTURE_IMAGE_UNITS) < 1
  )
    return null;
  const center = map.getCenter().toArray();
  map.customCoords.setCenter(center);
  const origin = toMercator(center),
    field = new RadialField(limits);
  field.nativeDriven = true;
  const models = new NativePresence(field, origin);
  const motionPreference = globalThis.matchMedia?.('(prefers-reduced-motion: reduce)');
  let texture,
    uploaded = -1,
    loop,
    lastCamera,
    cameraChanged;
  const renderer = {
    gl,
    field,
    models,
    origin,
    active: false,
    nativeReady: false,
    startedAt: null,
    nativeDraws: 0,
    nativeProgramBinds: 0,
    uniformUpdates: 0,
    textureUploads: 0,
    untrackedDraws: 0,
    snapshotBytes: 0,
    get reducedMotion() {
      return Boolean(motionPreference?.matches);
    },
    unit: gl.getParameter(gl.MAX_COMBINED_TEXTURE_IMAGE_UNITS) - 1,
    frame: () => cameraFrame(map, origin),
    grid: () =>
      new Float32Array([
        field.minX * field.step - origin[0],
        field.minY * field.step - origin[1],
        field.size * field.step,
        field.size * field.step
      ]),
    onCamera(fn) {
      cameraChanged = fn;
    },
    beginNative() {
      if (renderer.nativeReady) return;
      renderer.nativeReady = true;
      renderer.startedAt = performance.now();
      field.reset();
      models.reset();
      renderer.update(true);
    },
    update(force = false) {
      const frame = renderer.frame();
      lastCamera = frame;
      if (!renderer.nativeReady) return frame;
      const changed = field.update(frame, performance.now(), force);
      models.refresh(frame);
      models.rebuild(performance.now(), changed);
      if (changed) {
        renderer.animate();
        cameraChanged?.();
      }
      return frame;
    },
    setLimits(next) {
      field.limits = { ...field.limits, ...next };
      field.reset();
      renderer.update(true);
    },
    setActive(value) {
      renderer.active = value;
      if (!value) {
        if (loop) cancelAnimationFrame(loop);
        loop = null;
        renderer.nativeReady = false;
        renderer.startedAt = null;
        field.reset();
        models.reset();
      } else renderer.update();
    },
    animate() {
      if (loop || !renderer.active) return;
      if (renderer.reducedMotion) {
        models.settle(performance.now(), true);
        field.settle(
          performance.now() +
            field.limits.modelMs +
            field.limits.settleMs +
            field.limits.shadowMs +
            32
        );
      }
      const tick = () => {
        if (!renderer.active) {
          loop = null;
          return;
        }
        field.settle(performance.now());
        models.settle(performance.now());
        map.render();
        loop = null;
        if (field.pending.length || models.pending) loop = requestAnimationFrame(tick);
      };
      loop = requestAnimationFrame(tick);
    },
    bindBirth() {
      const active = gl.getParameter(gl.ACTIVE_TEXTURE);
      gl.activeTexture(gl.TEXTURE0 + renderer.unit);
      const previous = gl.getParameter(gl.TEXTURE_BINDING_2D);
      if (!texture) {
        texture = gl.createTexture();
        gl.bindTexture(gl.TEXTURE_2D, texture);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.NEAREST);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.NEAREST);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
        gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
        gl.texImage2D(
          gl.TEXTURE_2D,
          0,
          gl.RGBA,
          field.size,
          field.size,
          0,
          gl.RGBA,
          gl.UNSIGNED_BYTE,
          field.data
        );
        uploaded = field.version;
        renderer.textureUploads++;
      } else {
        gl.bindTexture(gl.TEXTURE_2D, texture);
        if (uploaded !== field.version) {
          gl.texSubImage2D(
            gl.TEXTURE_2D,
            0,
            0,
            0,
            field.size,
            field.size,
            gl.RGBA,
            gl.UNSIGNED_BYTE,
            field.data
          );
          uploaded = field.version;
          renderer.textureUploads++;
        }
      }
      gl.activeTexture(active);
      return () => {
        gl.activeTexture(gl.TEXTURE0 + renderer.unit);
        gl.bindTexture(gl.TEXTURE_2D, previous);
        gl.activeTexture(active);
      };
    },
    shadowReady(bounds) {
      field.shadowDataReady(bounds, performance.now());
      renderer.animate();
    },
    finishNativeFrame() {
      if (
        renderer.active &&
        renderer.nativeReady &&
        models.finish(renderer.frame(), performance.now())
      )
        renderer.animate();
    },
    getState: () => ({
      ...field.getState(),
      ...models.getState(performance.now()),
      untrackedDraws: renderer.untrackedDraws,
      snapshotBytes: renderer.snapshotBytes,
      nativeReady: renderer.nativeReady,
      startedAt: renderer.startedAt,
      camera: lastCamera?.point,
      radius1: field.limits.shadowRadius,
      radius2: field.limits.modelRadius,
      nativeDraws: renderer.nativeDraws,
      nativeProgramBinds: renderer.nativeProgramBinds,
      uniformUpdates: renderer.uniformUpdates,
      shaderHits: shaderHits.get(gl),
      textureUploads: renderer.textureUploads,
      animating: Boolean(loop)
    })
  };
  contexts.set(gl, renderer);
  return renderer;
}
