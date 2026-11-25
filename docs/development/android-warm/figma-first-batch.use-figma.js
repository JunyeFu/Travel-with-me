// Figma use_figma script for the editable #62 review page.
const page = await figma.getNodeByIdAsync('264:2806');
if (page?.type !== 'PAGE') throw new Error('Review page 264:2806 is missing');
await figma.setCurrentPageAsync(page);

const ids = ['264:2807', '264:2930', '264:2984', '264:3051', '264:3080', '264:3137', '264:3175'];
const [trip, map, explore, library, results, settings, day] = await Promise.all(
  ids.map(id => figma.getNodeByIdAsync(id)),
);
const screens = [trip, map, explore, library, results, settings, day];
if (screens.some(screen => screen?.type !== 'FRAME' || screen.parent?.id !== page.id)) {
  throw new Error('Expected seven top-level review frames on the same page');
}

const labels = ['行程', '地图', '探索', '行程库'];
const destinations = [trip, map, explore, library];
const click = actions => [{ trigger: { type: 'ON_CLICK' }, actions }];
const go = destination => ({
  type: 'NODE',
  navigation: 'NAVIGATE',
  destinationId: destination.id,
  transition: null,
  resetScrollPosition: false,
});
const settingsTrail = [
  [trip, 'Action/H01.map', map],
  [trip, 'Action/H01.settings', settings],
  [settings, 'Action/A_SETTINGS.day', day],
  [settings, 'Action/A_SETTINGS.back', null],
  [day, 'Action/A_DAY.back', null],
].map(([screen, name, destination]) => {
  const action = screen.findOne(node => node.name === name);
  if (!action) throw new Error('Missing source control: ' + name);
  const state = (action.reactions[0]?.actions ?? []).filter(item => item.type === 'SET_VARIABLE');
  return [action, click([...state, destination ? go(destination) : { type: 'BACK' }])];
});

const hits = [];
const bars = [];
[...destinations, results].forEach((screen, index) => {
  const bar = screen.children.find(child => child.name === 'Navigation Bar: Vertical items');
  if (bar?.type !== 'INSTANCE' || bar.children.length !== labels.length) {
    throw new Error('Shared four-tab navigation missing in ' + screen.name);
  }
  const selected = index === 4 ? 2 : index;
  bars.push(bar);
  $fig.get(bar.id).set({ width: 628, x: 106.5 });
  labels.forEach((label, tab) => {
    // Repeated taps on the selected tab retain the active root. Taps on other
    // tabs keep the original full-width target even though the bar is narrower.
    const name = 'Hit/底栏/' + label;
    const existing = screen.children.find(node => node.name === name);
    const hit = existing ? $fig.get(existing.id) : $fig.rectangle({
      name, x: 28 + tab * 196.25, y: 1663, width: 196.25, height: 168,
      fills: [{ type: 'SOLID', color: '#FFFFFF', opacity: 0.001 }],
    });
    if (!existing) $fig.get(screen.id).append(hit);
    hits.push([hit, tab === selected ? [] : click([go(destinations[tab])])]);
  });
});

await $fig.done();
await Promise.all(bars.flatMap(bar => bar.children.map(child => child.setReactionsAsync([]))));
await Promise.all(hits.map(([hit, reaction]) => hit.node.setReactionsAsync(reaction)));
await Promise.all(settingsTrail.map(([source, reaction]) => source.setReactionsAsync(reaction)));
page.flowStartingPoints = [{ nodeId: trip.id, name: '暖色 Android · 四根导航与当天设置' }];

return {
  page: page.id,
  firstFrame: trip.id,
  rootTransitions: hits.slice(0, 16).filter(([, reactions]) => reactions.length > 0).length,
  touchTargets: hits.length,
  widths: bars.map(bar => ({ id: bar.id, width: bar.width, center: bar.x + bar.width / 2 })),
};
