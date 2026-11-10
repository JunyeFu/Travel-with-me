// 只复制辅助地图的 WebGL 画布；不克隆页面、不编码 PNG，也不截图行程 DOM。
export function captureMapCanvas(map) {
  const source = map.getContext().gl.canvas;
  const image = document.createElement('canvas');
  image.width = 1024;
  image.height = Math.round((source.height * image.width) / source.width);
  image.getContext('2d').drawImage(source, 0, 0, image.width, image.height);
  return image;
}
