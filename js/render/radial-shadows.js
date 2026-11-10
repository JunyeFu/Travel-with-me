import { BUILDING_MIN_ZOOM, toMercator } from '../radial-scene.js';
import { BIRTH_GLSL } from './native-radial.js';

const VERTEX = `
attribute vec2 a_point;
attribute vec2 a_uv;
uniform mat4 u_matrix;
varying highp vec2 v_ground;
varying vec2 v_uv;
void main(){v_ground=a_point;v_uv=a_uv;gl_Position=u_matrix*vec4(a_point,0.2,1.0);}`;
const FRAGMENT = `
precision highp float;
uniform sampler2D u_image0;
uniform sampler2D u_image1;
uniform sampler2D u_image2;
uniform sampler2D u_image3;
uniform sampler2D u_sceneBirth;
uniform vec4 u_sceneGrid;
uniform vec2 u_camera;
uniform float u_meters;
uniform float u_radius;
uniform float u_sceneNow;
uniform float u_sceneShadowMs;
varying highp vec2 v_ground;
varying vec2 v_uv;
${BIRTH_GLSL}
void main(){
  if(distance(v_ground,u_camera)*u_meters>u_radius)discard;
  vec4 birth=texture2D(u_sceneBirth,(v_ground-u_sceneGrid.xy)/u_sceneGrid.zw);
  float growth=min(sceneProgress(birth.ba,u_sceneShadowMs),sceneProgress(birth.rg,u_sceneShadowMs));
  if(growth<0.001)discard;
  vec4 shade;
  float t=growth*3.0;
  if(t<1.0)shade=mix(texture2D(u_image0,v_uv),texture2D(u_image1,v_uv),t);
  else if(t<2.0)shade=mix(texture2D(u_image1,v_uv),texture2D(u_image2,v_uv),t-1.0);
  else shade=mix(texture2D(u_image2,v_uv),texture2D(u_image3,v_uv),t-2.0);
  gl_FragColor=vec4(shade.rgb,shade.a*0.22);
}`;

export function createRadialShadows(map, AMap, renderer) {
  if (!AMap.GLCustomLayer) return null;
  const gl = renderer.gl,
    tiles = new Map();
  const extension = gl.createVertexArray ? null : gl.getExtension('OES_vertex_array_object');
  if (!gl.createVertexArray && !extension) return null;
  const vao = {
    create: () =>
      gl.createVertexArray ? gl.createVertexArray() : extension.createVertexArrayOES(),
    bind: value =>
      gl.bindVertexArray ? gl.bindVertexArray(value) : extension.bindVertexArrayOES(value),
    get: () => gl.getParameter(gl.VERTEX_ARRAY_BINDING || extension.VERTEX_ARRAY_BINDING_OES)
  };
  let program,
    customLayer,
    enabled = true,
    draws = 0,
    textureUploads = 0;
  const uniforms = {};
  function shader(type, source) {
    const s = gl.createShader(type);
    gl.shaderSource(s, source);
    gl.compileShader(s);
    if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(s));
    return s;
  }
  function init() {
    program = gl.createProgram();
    const vertex = shader(gl.VERTEX_SHADER, VERTEX),
      fragment = shader(gl.FRAGMENT_SHADER, FRAGMENT);
    gl.attachShader(program, vertex);
    gl.attachShader(program, fragment);
    gl.linkProgram(program);
    gl.deleteShader(vertex);
    gl.deleteShader(fragment);
    if (!gl.getProgramParameter(program, gl.LINK_STATUS))
      throw new Error(gl.getProgramInfoLog(program));
    for (const name of [
      'matrix',
      'camera',
      'meters',
      'radius',
      'sceneNow',
      'sceneShadowMs',
      'sceneGrid',
      'sceneBirth',
      'image0',
      'image1',
      'image2',
      'image3'
    ])
      uniforms[name] = gl.getUniformLocation(program, `u_${name}`);
  }
  function render() {
    if (!enabled || !renderer.active || !renderer.nativeReady || !tiles.size) return;
    if (!program) init();
    const frame = renderer.frame();
    const previous = {
      program: gl.getParameter(gl.CURRENT_PROGRAM),
      buffer: gl.getParameter(gl.ARRAY_BUFFER_BINDING),
      vao: vao.get(),
      active: gl.getParameter(gl.ACTIVE_TEXTURE),
      depthMask: gl.getParameter(gl.DEPTH_WRITEMASK),
      blend: gl.isEnabled(gl.BLEND),
      depth: gl.isEnabled(gl.DEPTH_TEST),
      cull: gl.isEnabled(gl.CULL_FACE),
      src: gl.getParameter(gl.BLEND_SRC_RGB),
      dst: gl.getParameter(gl.BLEND_DST_RGB),
      srcA: gl.getParameter(gl.BLEND_SRC_ALPHA),
      dstA: gl.getParameter(gl.BLEND_DST_ALPHA),
      textures: []
    };
    for (let i = 0; i < 4; i++) {
      gl.activeTexture(gl.TEXTURE0 + i);
      previous.textures.push(gl.getParameter(gl.TEXTURE_BINDING_2D));
    }
    let restoreBirth;
    try {
      gl.useProgram(program);
      restoreBirth = renderer.bindBirth();
      gl.enable(gl.DEPTH_TEST);
      gl.disable(gl.CULL_FACE);
      gl.depthMask(false);
      gl.enable(gl.BLEND);
      gl.blendFuncSeparate(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA, gl.ONE, gl.ONE_MINUS_SRC_ALPHA);
      gl.uniformMatrix4fv(uniforms.matrix, false, frame.matrix);
      gl.uniform2fv(uniforms.camera, frame.local);
      gl.uniform1f(uniforms.meters, frame.meters);
      gl.uniform1f(uniforms.radius, renderer.field.limits.shadowRadius);
      gl.uniform4fv(uniforms.sceneGrid, renderer.grid());
      gl.uniform1i(uniforms.sceneBirth, renderer.unit);
      gl.uniform1f(uniforms.sceneNow, Math.floor(performance.now() / 16) % 65534);
      gl.uniform1f(uniforms.sceneShadowMs, renderer.field.limits.shadowMs);
      for (let i = 0; i < 4; i++) gl.uniform1i(uniforms[`image${i}`], i);
      for (const tile of tiles.values()) {
        if (!tile.shown || (!tile.bitmaps && !tile.textures)) continue;
        if (!tile.textures) {
          tile.textures = tile.bitmaps.map((image, i) => {
            gl.activeTexture(gl.TEXTURE0 + i);
            const texture = gl.createTexture();
            gl.bindTexture(gl.TEXTURE_2D, texture);
            gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
            gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
            gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
            gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
            gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, image);
            image.close();
            textureUploads++;
            return texture;
          });
          tile.bitmaps = null;
          tile.vao = vao.create();
          vao.bind(tile.vao);
          tile.buffer = gl.createBuffer();
          gl.bindBuffer(gl.ARRAY_BUFFER, tile.buffer);
          const [w, s, e, n] = tile.bounds,
            sw = toMercator([w, s]),
            ne = toMercator([e, n]);
          const x0 = sw[0] - renderer.origin[0],
            y0 = sw[1] - renderer.origin[1],
            x1 = ne[0] - renderer.origin[0],
            y1 = ne[1] - renderer.origin[1];
          gl.bufferData(
            gl.ARRAY_BUFFER,
            new Float32Array([x0, y0, 0, 0, x1, y0, 1, 0, x0, y1, 0, 1, x1, y1, 1, 1]),
            gl.STATIC_DRAW
          );
          const p = gl.getAttribLocation(program, 'a_point'),
            uv = gl.getAttribLocation(program, 'a_uv');
          gl.enableVertexAttribArray(p);
          gl.vertexAttribPointer(p, 2, gl.FLOAT, false, 16, 0);
          gl.enableVertexAttribArray(uv);
          gl.vertexAttribPointer(uv, 2, gl.FLOAT, false, 16, 8);
          renderer.shadowReady(tile.bounds);
          continue;
        }
        for (let i = 0; i < 4; i++) {
          gl.activeTexture(gl.TEXTURE0 + i);
          gl.bindTexture(gl.TEXTURE_2D, tile.textures[Math.min(i, tile.textures.length - 1)]);
        }
        vao.bind(tile.vao);
        gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
        draws++;
      }
    } finally {
      restoreBirth?.();
      vao.bind(previous.vao);
      gl.bindBuffer(gl.ARRAY_BUFFER, previous.buffer);
      for (let i = 0; i < 4; i++) {
        gl.activeTexture(gl.TEXTURE0 + i);
        gl.bindTexture(gl.TEXTURE_2D, previous.textures[i]);
      }
      gl.activeTexture(previous.active);
      gl.useProgram(previous.program);
      gl.depthMask(previous.depthMask);
      for (const [flag, value] of [
        [gl.BLEND, previous.blend],
        [gl.DEPTH_TEST, previous.depth],
        [gl.CULL_FACE, previous.cull]
      ])
        if (value) gl.enable(flag);
        else gl.disable(flag);
      gl.blendFuncSeparate(previous.src, previous.dst, previous.srcA, previous.dstA);
    }
  }
  function ensureLayer() {
    if (customLayer) return;
    customLayer = new AMap.GLCustomLayer({ zIndex: 13, zooms: [BUILDING_MIN_ZOOM, 20], render });
    map.add(customLayer);
  }
  return {
    addTile(entry) {
      ensureLayer();
      const tile = { bounds: entry.bounds, shown: true, disposed: false };
      tiles.set(entry.key, tile);
      Promise.all(
        [...(entry.frames || []), entry.blob].map(blob =>
          globalThis.createImageBitmap(blob, {
            imageOrientation: 'flipY',
            premultiplyAlpha: 'none'
          })
        )
      ).then(images => {
        if (tile.disposed) images.forEach(i => i.close());
        else {
          tile.bitmaps = images;
          map.render();
        }
      });
      return {
        show: () => {
          if (!tile.shown && tile.textures) renderer.shadowReady(tile.bounds);
          tile.shown = true;
        },
        hide: () => {
          tile.shown = false;
        },
        dispose: () => {
          tile.disposed = true;
          tile.bitmaps?.forEach(i => i.close());
          tile.textures?.forEach(t => gl.deleteTexture(t));
          if (tile.buffer) gl.deleteBuffer(tile.buffer);
          if (tile.vao) {
            if (gl.deleteVertexArray) gl.deleteVertexArray(tile.vao);
            else extension.deleteVertexArrayOES(tile.vao);
          }
          tiles.delete(entry.key);
        }
      };
    },
    hide() {
      enabled = false;
      customLayer?.hide();
    },
    show() {
      enabled = true;
      customLayer?.show();
    },
    getState: () => ({
      tiles: tiles.size,
      draws,
      textureUploads,
      textureBytes: [...tiles.values()].reduce(
        (n, t) => n + (t.textures?.length || 0) * 256 * 256 * 4,
        0
      )
    })
  };
}
