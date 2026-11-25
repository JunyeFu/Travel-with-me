// Connect the review page's May 2026 itinerary fixture to real prototype overlays.
const page = await figma.getNodeByIdAsync('264:2806');
const ids = ['264:3175', '264:3150', '269:3479', '269:3568'];
const [day, settingsEntry, startSheet, endSheet] = await Promise.all(ids.map(id => figma.getNodeByIdAsync(id)));
if (page?.type !== 'PAGE' || !day || !settingsEntry || !startSheet || !endSheet) {
  throw new Error('Missing verified review nodes');
}
await figma.setCurrentPageAsync(page);
figma.skipInvisibleInstanceChildren = false;

const collectionName = 'Warm Android · Day picker prototype';
const existingCollection = (await figma.variables.getLocalVariableCollectionsAsync()).find(node => node.name === collectionName);
const mode = 'Prototype';
const collection = existingCollection ? $fig.getVarCollection(existingCollection.id) : $fig.varCollection({ name: collectionName, modes: [mode] });
const previous = (await figma.variables.getLocalVariablesAsync()).filter(variable => variable.variableCollectionId === existingCollection?.id);
function variable(name, kind, value) {
  const found = previous.find(candidate => candidate.name === name);
  return found ? $fig.getVar(found.id) : collection[kind]({ name, values: { [mode]: value } });
}
const str = (name, value) => variable(name, 'stringVar', value);
const bool = (name, value) => variable(name, 'boolVar', value);
const startScratch = { date: str('弹层/日期', '3'), hour: str('弹层/小时', '08'), minute: str('弹层/分钟', '30') };
const endScratch = { date: startScratch.date, hour: str('结束/弹层/小时', '20'), minute: str('结束/弹层/分钟', '00') };
const summaryDate = str('弹层/日期显示', '5月3日');
const reveal = { hour: bool('弹层/显示小时', false), minute: bool('弹层/显示分钟', false) };
const dateFlags = Array.from({ length: 31 }, (_, i) => bool('弹层/选中日期/' + (i + 1), i === 2));
function endpoint(name, sheet, row, start) {
  const initial = { date: '3', hour: start ? '08' : '20', minute: start ? '30' : '00' };
  return { row, name, sheet, scratch: start ? startScratch : endScratch,
    legacy: start ? 'VariableID:110:2481' : 'VariableID:110:2482',
    draft: Object.fromEntries(Object.entries(initial).map(([key, value]) => [key, str(name + '/草稿/' + key, value)])),
    saved: Object.fromEntries(Object.entries(initial).map(([key, value]) => [key, str(name + '/正式/' + key, value)])),
    summary: str(name + '/草稿/展示', '5月3日 ' + initial.hour + ':' + initial.minute),
  };
}
const endpoints = [endpoint('出发', startSheet, 'Action/A_DAY.start', true), endpoint('结束', endSheet, 'Action/A_DAY.end', false)];
const components = { ivory: $fig.getVar((await figma.variables.getLocalVariablesAsync()).find(v => v.name === 'sheet/surface').id),
  ink: $fig.getVar('VariableID:5:6'), accent: $fig.getVar('VariableID:5:8'), white: $fig.getVar('VariableID:5:5') };
const fill = color => [{ type: 'SOLID', color }];
const clear = [{ type: 'SOLID', color: '#FFFFFF', opacity: 0.001 }];
const fontName = { family: 'Noto Sans SC', style: 'Medium' };
const bounds = (node, parent = { x: 0, y: 0 }) => ({ x: node.x + parent.x, y: node.y + parent.y, width: node.width, height: node.height });
const bindings = [];
const reactions = [];
const literal = value => ({ type: typeof value === 'boolean' ? 'BOOLEAN' : 'STRING',
  resolvedType: typeof value === 'boolean' ? 'BOOLEAN' : 'STRING', value });
function ref(v) {
  return { type: 'VARIABLE_ALIAS', resolvedType: 'STRING', value: { type: 'VARIABLE_ALIAS', id: v.id } };
}
function expr(type, args, resolvedType) {
  return { type: 'EXPRESSION', resolvedType, value: { expressionFunction: type, expressionArguments: args } };
}
const cat = (...args) => args.reduce((left, right) => expr('ADDITION', [left, right], 'STRING'));
const eq = (left, right) => expr('EQUALS', [left, right], 'BOOLEAN');
const write = (variable, variableValue) => ({ type: 'SET_VARIABLE', variableId: typeof variable === 'string' ? variable : variable.id, variableValue });
const close = { type: 'CLOSE' };
const order = defaultActions => [{ trigger: { type: 'ON_CLICK' }, actions: defaultActions }];
const find = (root, name) => {
  const node = root.findOne(child => child.name === name);
  if (!node) throw new Error('Missing ' + name);
  return node;
};
function key(root, name, geometry, visual = clear) {
  const existing = root.children.find(child => child.name === name);
  if (existing) return $fig.get(existing.id);
  const element = $fig.rectangle({ name, ...geometry, fills: visual });
  $fig.get(root.id).append(element);
  return element;
}
function edit(plan, getActions) { reactions.push([plan, getActions]); }
function options(sheet, base, kind, count, scratch) {
  const name = '日期时分/' + kind + '/选项';
  const existing = sheet.children.find(child => child.name === name);
  const selector = existing ? $fig.get(existing.id) : $fig.frame({
    name, x: 28, y: 750, width: 785, height: 448, cornerRadius: 28,
    fills: fill(components.ivory), clipsContent: true, overflowDirection: 'VERTICAL',
  });
  const field = find(base, (kind === 'hour' ? '小时' : '分钟') + ' · 输入框');
  edit(key(sheet, '日期时分/' + kind + '/打开', bounds(field, base)), () =>
    [write(reveal[kind === 'hour' ? 'minute' : 'hour'], literal(false)), write(reveal[kind], literal(true))]);
  const cancelName = '日期时分/' + kind + '/关闭';
  const cancelNode = existing?.children.find(child => child.name === cancelName);
  const cancel = cancelNode ? $fig.get(cancelNode.id) : $fig.frame({
    name: cancelName, x: 0, y: 0, width: 785, height: 112, fills: fill(components.accent),
  }, [$fig.text({ name: '标签', x: 28, y: 31, characters: kind === 'hour' ? '选择小时 · 返回' : '选择分钟 · 返回',
    fontName, fontSize: 38, fills: fill(components.white) })]);
  if (!cancelNode) selector.append(cancel);
  edit(cancel, () => [write(reveal[kind], literal(false))]);
  Array.from({ length: count }, (_, index) => String(index).padStart(2, '0')).forEach((label, index) => {
    const existingOption = existing?.children.find(child => child.name === label);
    const option = existingOption ? $fig.get(existingOption.id) : $fig.frame({
      name: label, x: (index % 5) * 157, y: 112 + Math.floor(index / 5) * 112, width: 157, height: 112,
      fills: fill(components.white),
    }, [$fig.text({ name: '值', x: 0, y: 28, width: 157, characters: label, textAutoResize: 'HEIGHT',
      textAlignHorizontal: 'CENTER', fontName, fontSize: 38, fills: fill(components.ink) })]);
    if (!existingOption) selector.append(option);
    edit(option, () => [write(scratch[kind], literal(label)), write(reveal[kind], literal(false))]);
  });
  if (!existing) $fig.get(sheet.id).append(selector);
  bindings.push([selector, 'visible', reveal[kind]]);
}

const scratchKeys = Object.keys(startScratch);
const dayBack = find(day, 'Action/A_DAY.back');
const dayDone = find(day, 'Action/A_DAY.done');
function previousActions(node) {
  return (node.reactions[0]?.actions ?? []).filter(action => action.type !== 'BACK');
}
for (const endpoint of endpoints) {
  const { sheet, scratch } = endpoint;
  const base = sheet.children.find(child => child.type === 'INSTANCE');
  const calendar = find(base, '月历 · 7 列');
  $fig.get(sheet.id).set({ fills: [] });
  const shade = sheet.children.find(child => child.name === '日期时分/遮罩');
  const dim = shade ? $fig.get(shade.id) : $fig.rectangle({
    name: '日期时分/遮罩', x: 0, y: 0, width: sheet.width, height: sheet.height,
    fills: [{ type: 'SOLID', color: '#30271F', opacity: 0.44 }],
  });
  if (!shade) $fig.get(sheet.id).addAt(0, dim);
  edit(dim, () => [close]);
  const surfaceName = '日期时分/弹层表面';
  const existingSurface = sheet.children.find(child => child.name === surfaceName);
  const sheetSurface = existingSurface ? $fig.get(existingSurface.id) : $fig.rectangle({
    name: surfaceName, ...bounds(base), fills: clear,
  });
  if (!existingSurface) $fig.get(sheet.id).addAt(2, sheetSurface);
  edit(sheetSurface, () => [write(scratch.date, ref(scratch.date))]);

  bindings.push([$fig.get(find(base, '小时 · 当前值').id), 'characters', scratch.hour]);
  bindings.push([$fig.get(find(base, '分钟 · 当前值').id), 'characters', scratch.minute]);
  const dateTitle = find(base, '月份 · 标签');
  $fig.get(dateTitle.id).set({ characters: '日期' });
  const shortDate = sheet.children.find(child => child.name === '日期时分/当前日期');
  const dateValue = find(base, '月份 · 当前值');
  const shortText = shortDate ? $fig.get(shortDate.id) : $fig.text({
    name: '日期时分/当前日期', ...bounds(dateValue, base), height: undefined, characters: '5月3日',
    fontName, fontSize: 37, textAutoResize: 'HEIGHT', fills: fill(components.ink),
  });
  $fig.get(dateValue.id).set({ visible: false });
  if (!shortDate) $fig.get(sheet.id).append(shortText);
  bindings.push([shortText, 'characters', summaryDate]);

  const calendarOrigin = { x: base.x + calendar.x, y: base.y + calendar.y };
  calendar.children.filter(node => /^2026-05-\d{2}$/.test(node.name)).forEach(cell => {
    const value = String(Number(cell.name.slice(-2)));
    $fig.get(cell.id).set({ fills: [] });
    const label = cell.children.find(child => child.type === 'TEXT');
    $fig.get(label.id).set({ fills: fill(components.ink) });
    const rect = bounds(cell, calendarOrigin);
    const markName = '日期时分/选中/' + value;
    const oldMarker = sheet.children.find(child => child.name === markName);
    const marker = oldMarker ? $fig.get(oldMarker.id) : $fig.frame({
      name: markName, ...rect, cornerRadius: 23, fills: fill(components.accent),
    }, [$fig.text({ name: '选中日期', x: 0, y: 23, width: rect.width, characters: value,
      textAutoResize: 'HEIGHT', textAlignHorizontal: 'CENTER', fontName, fontSize: 37, fills: fill(components.white) })]);
    if (!oldMarker) $fig.get(sheet.id).append(marker);
    bindings.push([marker, 'visible', dateFlags[Number(value) - 1]]);
    edit(key(sheet, '日期时分/日期/' + value, rect), () => [
      ...dateFlags.map((flag, index) => write(flag, literal(index + 1 === Number(value)))),
      write(scratch.date, literal(value)), write(summaryDate, literal('5月' + value + '日')),
    ]);
  });

  edit(key(sheet, '日期时分/取消', bounds(find(base, '取消'), base)), () => [close]);
  edit(key(sheet, '日期时分/确认', bounds(find(base, '确认'), base)), () => [
    ...scratchKeys.map(key => write(endpoint.draft[key], ref(scratch[key]))),
    write(endpoint.legacy, cat(ref(scratch.hour), literal(':'), ref(scratch.minute))),
    write(endpoint.summary, cat(ref(summaryDate), literal(' '), ref(scratch.hour), literal(':'), ref(scratch.minute))),
    close,
  ]);
  options(sheet, base, 'hour', 24, scratch);
  options(sheet, base, 'minute', 60, scratch);

  const source = find(day, endpoint.row);
  const sourceValue = source.findOne(node => node.type === 'TEXT' &&
    [endpoint.legacy, endpoint.summary.id].includes(node.boundVariables?.characters?.id) &&
    !!node.boundVariables?.characters?.id);
  if (!sourceValue) throw new Error('Missing source draft text: ' + endpoint.name);
  bindings.push([$fig.get(sourceValue.id), 'characters', endpoint.summary]);
  edit($fig.get(source.id), () => [
    ...scratchKeys.map(key => write(scratch[key], ref(endpoint.draft[key]))),
    write(summaryDate, cat(literal('5月'), ref(endpoint.draft.date), literal('日'))),
    ...dateFlags.map((flag, index) => write(flag, eq(ref(endpoint.draft.date), literal(String(index + 1))))),
    write(reveal.hour, literal(false)), write(reveal.minute, literal(false)),
    { type: 'NODE', navigation: 'OVERLAY', destinationId: sheet.id, transition: null },
  ]);
}

const daySave = previousActions(dayDone);
const normalDateCondition = daySave.find(action => action.type === 'CONDITIONAL');
if (!normalDateCondition) throw new Error('Missing existing evaluation invalidation condition');
function refreshSummary(endpoint) {
  return write(endpoint.summary, cat(literal('5月'), ref(endpoint.draft.date), literal('日 '),
    ref(endpoint.draft.hour), literal(':'), ref(endpoint.draft.minute)));
}
const settingsActions = previousActions(settingsEntry);
await $fig.done();
const localVariables = await figma.variables.getLocalVariablesAsync();
const resolved = new Map(localVariables.map(v => [v.id, v]));
for (const [node, property, v] of bindings) {
  if (!resolved.has(v.id)) throw new Error('Missing prototype value for ' + property + ': ' + v.id);
  node.node.setBoundVariable(property, resolved.get(v.id));
}
const customCollection = resolved.get(startScratch.date.id).variableCollectionId;
const customIds = new Set(localVariables.filter(v => v.variableCollectionId === customCollection).map(v => v.id));
function retain(actions) {
  return actions.filter(action => !customIds.has(action.variableId) &&
    !action.conditionalBlocks?.some(block => block.condition?.value?.expressionArguments?.some(arg => customIds.has(arg.value?.id))));
}
const resets = endpoints.flatMap(e => [...scratchKeys.map(k => write(e.draft[k], ref(e.saved[k]))), refreshSummary(e)]);
const navigate = settingsActions.find(action => action.type === 'NODE');
edit($fig.get(settingsEntry.id), () => [...retain(settingsActions).filter(action => action.type !== 'NODE'), ...resets, navigate]);
edit($fig.get(dayBack.id), () => [...retain(previousActions(dayBack)), ...resets, { type: 'BACK' }]);
edit($fig.get(dayDone.id), () => [
  ...retain(daySave),
  ...endpoints.map(e => ({ type: 'CONDITIONAL', conditionalBlocks: [{
    condition: expr('NOT_EQUAL', [ref(e.draft.date), ref(e.saved.date)], 'BOOLEAN'),
    actions: normalDateCondition.conditionalBlocks[0].actions,
  }] })),
  ...endpoints.flatMap(e => scratchKeys.map(k => write(e.saved[k], ref(e.draft[k])))),
  { type: 'BACK' },
]);
await $fig.done();
await Promise.all(reactions.map(([plan, actions]) => plan.node.setReactionsAsync(order(actions()))));
return { overlays: endpoints.map(e => e.sheet.id), calendarDaysPerOverlay: 31, hours: 24, minutes: 60,
  touchedControls: reactions.length, preservedDaySubmitActions: retain(daySave).length };
