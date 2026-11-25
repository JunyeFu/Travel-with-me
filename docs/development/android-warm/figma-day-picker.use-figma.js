// Figma authoring script. Creates editable layout samples from the verified Day 3 fixture.
const page = await figma.getNodeByIdAsync('264:2806');
if (page?.type !== 'PAGE') throw new Error('Review page 264:2806 is missing');
await figma.setCurrentPageAsync(page);
const names = ['A_DAY · 出发时间弹层', 'A_DAY · 结束时间弹层', 'A_DAY · 窄屏大字样本'];
if (page.children.some(node => names.includes(node.name))) {
  return { status: 'already-created', frames: page.children.filter(node => names.includes(node.name)).map(node => node.id) };
}

const tokens = $fig.varCollection({ name: 'Warm Android · Date picker', modes: ['暖色'] });
const ivory = tokens.colorVar({ name: 'sheet/surface', values: { 暖色: '#FFF9ED' } });
const outline = tokens.colorVar({ name: 'field/outline', values: { 暖色: '#B6A79B' } });
const surface = $fig.getVar('VariableID:5:5');
const ink = $fig.getVar('VariableID:5:6');
const muted = $fig.getVar('VariableID:5:7');
const primary = $fig.getVar('VariableID:5:8');
const paper = $fig.getVar('VariableID:5:4');
const fill = color => [{ type: 'SOLID', color }];
const px = value => Math.round(value * 841 / 360);
const font = style => ({ family: 'Noto Sans SC', style });
function textNode(name, characters, x, y, width, size, color, extra = {}) {
  return $fig.text({
    name, characters, x: px(x), y: px(y), width: px(width),
    textAutoResize: 'HEIGHT', fontName: font('Regular'), fontSize: px(size),
    fills: fill(color), ...extra,
  });
}
function field(name, label, value, x, y, width, large) {
  const size = large ? 28 : 14;
  const top = large ? 33 : 22;
  const box = $fig.rectangle({
    name: name + ' · 输入框', x: px(x), y: px(y + top), width: px(width), height: px(large ? 56 : 48),
    cornerRadius: px(10), fills: fill(surface), strokes: fill(outline),
  });
  return [box, textNode(name + ' · 标签', label, x, y, width, size, muted),
    textNode(name + ' · 当前值', value, x + 8, y + top + (large ? 5 : 10), width - 16, large ? 30 : 16, ink)];
}
function button(name, x, y, width, large, emphasized) {
  return $fig.frame({
    name, x: px(x), y: px(y), width: px(width), height: px(48), cornerRadius: px(12),
    fills: emphasized ? fill(primary) : [], strokes: emphasized ? [] : fill(outline),
  }, [textNode('标签', name, 0, large ? 4 : 10, width, large ? 30 : 16, emphasized ? surface : ink,
      { fontName: font('Medium'), textAlignHorizontal: 'CENTER' })]);
}
function component(large) {
  const width = large ? 320 : 360;
  const calendarY = large ? 196 : 145;
  const timeY = large ? 413 : 429;
  const footerY = large ? 524 : 516;
  const innerWidth = width - 24;
  const column = (innerWidth - 8) / 2;
  const title = textNode('时间类型', '选择出发时间', 12, 16, innerWidth, large ? 36 : 20, ink, { fontName: font('Bold') }).textProp('标题');
  const year = field('年份', '年份', '2026', 12, large ? 94 : 60, column, large);
  const month = field('月份', '月份', '5月', 20 + column, large ? 94 : 60, column, large);
  const hour = field('小时', '小时', '08', 12, timeY, column, large);
  hour[2].textProp('小时');
  const minute = field('分钟', '分钟', '30', 20 + column, timeY, column, large);
  minute[2].textProp('分钟');
  const calendar = $fig.frame({ name: large ? '日期列表 · 纵向滚动视口' : '月历 · 7 列', x: px(12), y: px(calendarY),
    width: px(innerWidth), height: px(large ? 192 : 272), fills: [], clipsContent: true,
    ...(large ? { overflowDirection: 'VERTICAL' } : {}) });
  if (!large) Array.from('一二三四五六日').forEach((label, index) => {
    calendar.append(textNode('星期' + label, label, index * 48, 0, 48, 14, muted, { textAlignHorizontal: 'CENTER' }));
  });
  for (let date = 1; date <= 31; date += 1) {
    const position = date + 3; // 2026-05-01 is Friday, in a Monday-first grid.
    const x = large ? 0 : (position % 7) * 48;
    const y = large ? (date - 1) * 48 : 28 + Math.floor(position / 7) * 48;
    const w = large ? innerWidth : 48;
    const selected = date === 3;
    const label = textNode('日期', date + (large ? '日' : ''), large ? 10 : 0, large ? 4 : 10,
      w - (large ? 20 : 0), large ? 30 : 16, selected ? surface : ink,
      large ? {} : { textAlignHorizontal: 'CENTER' });
    calendar.append($fig.frame({ name: '2026-05-' + String(date).padStart(2, '0'), x: px(x), y: px(y), width: px(w), height: px(48),
      fills: selected ? fill(primary) : [], cornerRadius: px(10) }, [label]));
  }
  return $fig.component({
    name: large ? '日期时分弹层 / 窄屏大字' : '日期时分弹层 / 默认', x: large ? 2820 : 1880,
    y: 3840, width: px(width), height: px(footerY + 60), cornerRadius: px(24), fills: fill(ivory),
  }, [title, ...year, ...month, calendar, ...hour, ...minute, button('取消', 12, footerY, column, large, false),
    button('确认', 20 + column, footerY, column, large, true)]);
}
const defaultSheet = component(false);
const largeSheet = component(true);
const frames = [
  { name: names[0], x: 1880, component: defaultSheet, title: '选择出发时间', hour: '08', minute: '30', width: 841 },
  { name: names[1], x: 2820, component: defaultSheet, title: '选择结束时间', hour: '20', minute: '00', width: 841 },
  { name: names[2], x: 3760, component: largeSheet, title: '选择出发时间', hour: '08', minute: '30', width: px(320) },
].map(sample => $fig.frame({ name: sample.name, x: sample.x, y: 1970, width: sample.width, height: 1870, fills: fill(paper) }, [
  $fig.instance(sample.component, {
    name: '共享日期和时分组件', x: 0, y: 1870 - px(sample.width === 841 ? 576 : 584),
    props: { 标题: sample.title, 小时: sample.hour, 分钟: sample.minute },
  }),
]));
await $fig.done();
return { frames: frames.map(frame => [frame.node.id, frame.node.width, frame.node.height]),
  components: [defaultSheet.node.id, largeSheet.node.id] };
