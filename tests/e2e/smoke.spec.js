import { Buffer } from 'node:buffer';
import { readFile } from 'node:fs/promises';
import { expect, test } from '@playwright/test';
import { build2DRuntimeManifest } from '../../scripts/active-2d-runtime.mjs';
import { buildReviewHtml, RELEASE_LAYER_IDS } from '../../scripts/release-evidence.mjs';
import { reconcilePlan } from '../../js/day-plan.js';

test('top-right settings switches and remembers map styles without changing the trip', async ({
  page
}) => {
  await installMockAMap(page);
  await seedWorkspace(page, SEEDED_WORKSPACE, true);
  await page.goto('/');
  await page.waitForFunction(() => Boolean(window.__mockMap));
  const button = page.locator('#settings-btn');
  const box = await button.boundingBox();
  const viewport = page.viewportSize();
  expect(box.x + box.width).toBeGreaterThan(viewport.width - 25);
  expect(box.y).toBeLessThan(20);
  const before = await page.evaluate(
    () => JSON.parse(localStorage.getItem('trip-app:workspace')).workspace
  );
  await button.click();
  const dialog = page.getByRole('dialog', { name: '设置', exact: true });
  const styles = dialog.getByLabel('地图样式');
  await styles.selectOption('whitesmoke');
  expect(await page.evaluate(() => window.__mockMap.mapStyle)).toBe('amap://styles/whitesmoke');
  await page.keyboard.press('Escape');
  await expect(dialog).toHaveCount(0);
  await expect(button).toBeFocused();
  await page.reload();
  await page.waitForFunction(() => Boolean(window.__mockMap));
  expect(await page.evaluate(() => window.__mockMap.mapStyle)).toBe('amap://styles/whitesmoke');
  await button.click();
  await expect(styles).toHaveValue('whitesmoke');
  await expect(dialog.getByRole('switch', { name: '建筑投影' })).toBeDisabled();
  await styles.selectOption('normal');
  expect(await page.evaluate(() => window.__mockMap.mapStyle)).toBe('amap://styles/normal');
  await styles.selectOption('custom');
  expect(await page.evaluate(() => window.__mockMap.mapStyle)).toMatch(
    /^amap:\/\/styles\/[a-f0-9]{32}$/
  );
  expect(
    await page.evaluate(() => JSON.parse(localStorage.getItem('trip-app:workspace')).workspace)
  ).toEqual(before);
  const css = await button.evaluate(el => {
    const s = window.getComputedStyle(el),
      a = window.getComputedStyle(document.querySelector('#assess-trip-btn'));
    return {
      background: s.backgroundColor,
      otherBackground: a.backgroundColor,
      font: s.fontSize,
      otherFont: a.fontSize,
      radius: s.borderRadius,
      otherRadius: a.borderRadius
    };
  });
  expect(css.background).toBe('rgb(252, 252, 251)');
  expect(css.font).toBe(css.otherFont);
  expect(css.radius).toBe(css.otherRadius);
  await expect(dialog).toBeVisible();
  await page.screenshot({ path: test.info().outputPath('settings.png'), animations: 'disabled' });
  if (viewport.width >= 768) {
    await page.setViewportSize({ width: 320, height: 844 });
    const bounds = await dialog.boundingBox();
    expect(bounds.x).toBeGreaterThanOrEqual(0);
    expect(bounds.x + bounds.width).toBeLessThanOrEqual(320);
    await page.screenshot({
      path: test.info().outputPath('settings-320.png'),
      animations: 'disabled'
    });
    const clearance = await page.evaluate(() => ({
      tabsRight: document.querySelector('.workspace-tabs-track').getBoundingClientRect().right,
      settingsLeft: document.querySelector('#settings-btn').getBoundingClientRect().left
    }));
    expect(clearance.tabsRight).toBeLessThan(clearance.settingsLeft);
  }
  expect(await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth)).toBe(
    false
  );
});

test('settings explains unavailable styling on the local fallback map', async ({ page }) => {
  await page.route('**/webapi.amap.com/**', route => route.abort());
  await page.goto('/');
  await page.locator('#map[data-map-provider="local-fallback"]').waitFor({ state: 'attached' });
  await page.locator('#settings-btn').click();
  const dialog = page.getByRole('dialog', { name: '设置', exact: true });
  await expect(dialog.getByLabel('地图样式')).toBeDisabled();
  await expect(dialog.locator('.settings-message').first()).toContainText('暂不支持');
  await expect(dialog.getByRole('switch', { name: '建筑投影' })).toBeDisabled();
});

test('settings remembers building projection without changing the trip or inventing buildings', async ({
  page
}) => {
  await installMockAMap(page, false, true);
  let queries = 0;
  page.on('request', request => {
    if (request.url().includes('/_buildings')) queries += 1;
  });
  await seedWorkspace(page, SEEDED_WORKSPACE, true);
  await page.goto('/');
  await page.waitForFunction(() => Boolean(window.__mockMap));
  const before = await page.evaluate(
    () => JSON.parse(localStorage.getItem('trip-app:workspace')).workspace
  );
  await page.locator('#settings-btn').click();
  const toggle = page.getByRole('switch', { name: '建筑投影' });
  await expect(toggle).toBeEnabled();
  await expect(toggle).toBeChecked();
  await expect(page.locator('#building-shadows-message')).toBeHidden();
  await page.waitForFunction(() =>
    window.__mockMap.layers.some(layer => layer.url?.startsWith('blob:'))
  );
  await page.waitForFunction(async () => {
    const module = await import(document.querySelector('script[type="module"]').src);
    const stats = module.getBuildingShadowState()?.stats;
    return (
      stats?.targetTiles > 0 &&
      stats.readyTiles === stats.targetTiles &&
      stats.pendingBatches === 0 &&
      !module.getBuildingSceneState().animating &&
      !document.querySelector('.building-shadow-source')
    );
  });
  await expect(page.locator('.building-shadow-source')).toHaveCount(0);
  expect(await page.evaluate(() => window.__mockDestroyedMaps)).toBeGreaterThan(0);
  expect(queries).toBe(0);
  expect(
    await page.evaluate(() => window.__mockMap.layers.find(layer => layer.native).heightFactor)
  ).toBe(1);
  await toggle.uncheck();
  await expect(toggle).not.toBeChecked();
  expect(await page.evaluate(() => localStorage.getItem('trip-app:building-shadows'))).toBe(
    'false'
  );
  await page.reload();
  await page.waitForFunction(() => Boolean(window.__mockMap));
  await page.locator('#settings-btn').click();
  await expect(toggle).toBeEnabled();
  await expect(toggle).not.toBeChecked();
  await page.waitForFunction(() => window.__mockMap.getZoom() === 17);
  await toggle.check();
  await expect(page.locator('#building-shadows-message')).toBeHidden();
  await page.waitForFunction(() =>
    window.__mockMap.layers.some(layer => layer.url?.startsWith('blob:'))
  );
  await page.waitForFunction(async () => {
    const module = await import(document.querySelector('script[type="module"]').src);
    const stats = module.getBuildingShadowState()?.stats;
    return (
      stats?.targetTiles > 0 &&
      stats.readyTiles === stats.targetTiles &&
      stats.pendingBatches === 0 &&
      !module.getBuildingSceneState().animating &&
      !document.querySelector('.building-shadow-source')
    );
  });
  const cachedState = await page.evaluate(async () => {
    const module = await import(document.querySelector('script[type="module"]').src);
    return module.getBuildingShadowState();
  });
  expect(cachedState.stats.diskHits).toBeGreaterThan(0);
  expect(cachedState.stats.generatedTiles).toBe(0);
  const sceneState = await page.evaluate(async () => {
    const module = await import(document.querySelector('script[type="module"]').src);
    return module.getBuildingSceneState();
  });
  expect(sceneState).toMatchObject({ active: true, animating: false, growingTiles: 0 });
  expect(sceneState.displayTiles).toBeLessThanOrEqual(sceneState.limits.displayTiles);
  expect(sceneState.generateTiles).toBeLessThanOrEqual(sceneState.limits.generateTiles);
  await page.evaluate(() => window.__mockMap.setZoomAndCenter(12, window.__mockMap.center));
  await page.waitForFunction(async () => {
    const module = await import(document.querySelector('script[type="module"]').src);
    return (
      !module.getBuildingSceneState().active &&
      window.__mockMap.layers.filter(l => l.native).every(l => l.hidden)
    );
  });
  await expect(page.locator('.building-shadow-source')).toHaveCount(0);
  expect(queries).toBe(0);
  expect(
    await page.evaluate(() => JSON.parse(localStorage.getItem('trip-app:workspace')).workspace)
  ).toEqual(before);
  expect(await page.evaluate(() => window.__mockMap.getFeatures())).toContain('building');
});

test('building shadow cache keeps persistent Blobs within its 256-cell budget', async ({
  page
}) => {
  await installMockAMap(page);
  await seedWorkspace(page, SEEDED_WORKSPACE, true);
  await page.goto('/');
  const result = await page.evaluate(async () => {
    const cache = await import('/js/api/shadow-tile-cache.js');
    const entries = Array.from({ length: 260 }, (_, x) => ({
      key: `budget-test/${x}`,
      x,
      y: 0,
      bounds: [x, 0, x + 1, 0.01],
      blob: new Blob(['shadow'], { type: 'image/png' }),
      frames: [new Blob(['base']), new Blob(['spread'])],
      layer: () => {}
    }));
    await cache.writeShadowTiles(entries);
    const stored = await cache.readShadowTiles(entries.map(t => t.key));
    return {
      count: stored.length,
      blobs: stored.every(t => t.blob instanceof Blob),
      frames: stored.every(t => t.frames.length === 2 && t.frames.every(b => b instanceof Blob)),
      cleanRecords: stored.every(t => !('layer' in t))
    };
  });
  expect(result).toEqual({ count: 256, blobs: true, frames: true, cleanRecords: true });
});

test('assessment wizard retains drafts and saves a single stay without inventing an appointment', async ({
  page,
  isMobile
}) => {
  await installMockAMap(page);
  await seedWorkspace(page, SEEDED_WORKSPACE, true);
  await page.goto('/');
  await page.locator('#assess-trip-btn').click();
  const form = page.locator('.plan-form');
  await form.locator('[name=startTime]').fill('08:35');
  await form.locator('.plan-next').click();
  await expect(form.locator('[data-panel="2"]')).toBeVisible();
  await form.locator('.plan-stop').first().locator('[name=duration]').fill('42');
  await openBooking(form, 0);
  await form.locator('[name=fixed]').first().fill('09:00');
  if (isMobile) {
    await form.locator('.plan-next').click();
    await expect(form.locator('.plan-stop:visible')).toHaveCount(1);
    await expect(page.locator('.plan-count')).toHaveText('活动2/2');
    await form.locator('.plan-back').click();
    await expect(form.locator('[name=duration]').first()).toHaveValue('42');
  }
  await step(form, 1);
  await expect(form.locator('[name=startTime]')).toHaveValue('08:35');
  await saveAssessment(form);
  const saved = await page.evaluate(
    () => JSON.parse(localStorage.getItem('trip-app:workspace')).workspace.trips[0].days[0]
  );
  expect(saved.events[0].visit).toMatchObject({ min: 42, max: 42 });
  expect(saved.events[0].fixedStart).toBeNull();
  await expect(form.locator('.plan-panel:visible')).toHaveCount(1);
});

test('assessment groups only confirmed zero-duration same-place connections', async ({ page }) => {
  const workspace = structuredClone(SEEDED_WORKSPACE);
  const day = workspace.trips[0].days[0];
  day.events.forEach(event => {
    event.visit = { min: 20, max: 20, source: 'user' };
  });
  day.plan = reconcilePlan(day, {
    start: { locationId: day.events[0].locationId, minute: 540 },
    end: { locationId: day.events.at(-1).locationId, minute: 720 }
  });
  day.plan.legs.forEach(leg => {
    leg.mode = 'walking';
  });
  await installMockAMap(page);
  await seedWorkspace(page, workspace, true);
  await page.route('**/_AMapService/v3/direction/**', route =>
    route.fulfill({
      json: { status: '1', route: { paths: [{ duration: 600, distance: 1000, steps: [] }] } }
    })
  );
  await page.goto('/');
  await page.locator('#assess-trip-btn').click();
  const form = page.locator('.plan-form');
  await step(form, 3);
  await expect(form.locator('.plan-local-legs')).toBeHidden();
  await form.locator('.plan-calculate').click();
  await expect(form.locator('[data-panel="4"]')).toBeVisible();
  await step(form, 3);
  await expect(form.locator('.plan-local-legs > summary')).toHaveText('同地点连接2段 · 共0分钟');
  await expect(form.locator('.plan-leg')).toHaveCount(3);
});

test('assessment skips activity entry for an empty day and retains its terminal connection', async ({
  page
}) => {
  const workspace = structuredClone(SEEDED_WORKSPACE);
  workspace.trips[0].days[0].events = [];
  await installMockAMap(page);
  await seedWorkspace(page, workspace, true);
  await page.goto('/');
  await page.locator('#assess-trip-btn').click();
  const form = page.locator('.plan-form');
  await expect(page.locator('.plan-count')).toHaveText('0个活动 · 1段连接');
  await form.locator('.plan-next').click();
  await expect(form.locator('[data-panel="3"]')).toBeVisible();
  await expect(form.locator('.plan-stop')).toHaveCount(0);
  await expect(form.locator('.plan-leg')).toHaveCount(1);
});

test('header assessment aligns its actions and confirms exit beside the visible card', async ({
  page
}) => {
  const workspace = structuredClone(SEEDED_WORKSPACE);
  const day = workspace.trips[0].days[0];
  for (let i = 0; i < 6; i++)
    day.events.push({ ...structuredClone(day.events[0]), id: `extra-${i}` });
  await installMockAMap(page);
  await seedWorkspace(page, workspace, true);
  await page.goto('/');
  const assess = page.locator('#assess-trip-btn');
  const bounds = await page.evaluate(() => {
    const rect = selector => {
      const r = document.querySelector(selector).getBoundingClientRect();
      return { top: r.top, bottom: r.bottom, left: r.left, width: r.width };
    };
    return {
      title: rect('#trip-title-text'),
      subtitle: rect('#trip-subtitle'),
      share: rect('#share-trip-btn'),
      assess: rect('#assess-trip-btn')
    };
  });
  expect(Math.abs(bounds.share.top - bounds.title.top)).toBeLessThanOrEqual(1.1);
  expect(Math.abs(bounds.assess.bottom - bounds.subtitle.bottom)).toBeLessThanOrEqual(1.1);
  expect(bounds.share.width).toBe(bounds.assess.width);
  expect(bounds.share.bottom).toBeLessThan(bounds.assess.top);
  await expect(page.locator('.day-title .day-plan-btn')).toHaveCount(0);
  await assess.click();
  await expect(assess).toHaveText('返回预览');
  const form = page.locator('.plan-form');
  await editStay(form, 0);
  await form.locator('[name=min]').first().fill('22');
  await form.locator('[name=max]').first().fill('33');
  await editStay(form, 3);
  const target = form.locator('.plan-stop').nth(3);
  await target.scrollIntoViewIfNeeded();
  const beforeScroll = await form.locator('.plan-scroll').evaluate(el => el.scrollTop);
  if (await page.evaluate(() => window.innerWidth >= 768)) expect(beforeScroll).toBeGreaterThan(0);
  await assess.click();
  const prompt = page.getByRole('dialog', { name: '保存时间评估', exact: true });
  await expect(prompt).toBeVisible();
  const position = await prompt.evaluate(el => {
    const r = el.getBoundingClientRect(),
      list = el.closest('.plan-scroll').getBoundingClientRect();
    const header = el.closest('.day-group').querySelector('.day-title').getBoundingClientRect();
    return {
      top: r.top,
      bottom: r.bottom,
      visibleTop: Math.max(list.top, header.bottom),
      visibleBottom: list.bottom,
      animation: window.getComputedStyle(el).animationName,
      next: el.nextElementSibling.className
    };
  });
  expect(position.top).toBeGreaterThanOrEqual(position.visibleTop - 1);
  expect(position.bottom).toBeLessThanOrEqual(position.visibleBottom);
  expect(position.next).toContain('card');
  expect(position.animation).toBe('plan-exit-enter');
  await expect(prompt.locator('.plan-exit-save')).toHaveCSS('background-color', 'rgb(201, 95, 74)');
  await page.screenshot({
    path: test.info().outputPath('exit-prompt.png'),
    animations: 'disabled'
  });
  await prompt.getByRole('button', { name: '继续编辑', exact: true }).click();
  await expect(prompt).toHaveCount(0);
  await expect(form.locator('[name=min]').first()).toHaveValue('22');
  await assess.click();
  await prompt.getByRole('button', { name: '不保存', exact: true }).click();
  await expect(assess).toHaveText('时间评估');
  await expect(form).toHaveCount(0);
  const stored = await page.evaluate(
    () => JSON.parse(localStorage.getItem('trip-app:workspace')).workspace.trips[0].days[0]
  );
  expect(stored.plan).toBeFalsy();
  expect(stored.events[0].visit).toBeFalsy();
  await assess.click();
  await expect(form.locator('[name=min]').first()).toHaveValue('');
});

test('assessment exit preserves edits on save failure and returns after successful retry', async ({
  page
}) => {
  await installMockAMap(page);
  await seedWorkspace(page, SEEDED_WORKSPACE, true);
  await page.goto('/');
  const assess = page.locator('#assess-trip-btn');
  await assess.click();
  const form = page.locator('.plan-form');
  await form.locator('[name=startTime]').fill('09:10');
  await editStay(form, 0);
  await form.locator('[name=min]').first().fill('20');
  await form.locator('[name=max]').first().fill('30');
  await page.evaluate(() => {
    window.__originalStorageSet = window.Storage.prototype.setItem;
    window.Storage.prototype.setItem = function (key, value) {
      if (key === 'trip-app:workspace')
        throw new DOMException('Controlled save failure', 'QuotaExceededError');
      return window.__originalStorageSet.call(this, key, value);
    };
  });
  await assess.click();
  const prompt = page.getByRole('dialog', { name: '保存时间评估', exact: true });
  await prompt.getByRole('button', { name: '保存并返回', exact: true }).click();
  await expect(prompt.getByRole('alert')).toContainText('保存失败');
  await expect(assess).toHaveText('返回预览');
  await expect(form.locator('[name=startTime]')).toHaveValue('09:10');
  await page.evaluate(() => {
    window.Storage.prototype.setItem = window.__originalStorageSet;
  });
  await prompt.getByRole('button', { name: '保存并返回', exact: true }).click();
  await expect(assess).toHaveText('时间评估');
  await expect(form).toHaveCount(0);
  await page.reload();
  await expect(form).toHaveCount(0);
  await assess.click();
  await expect(form.locator('[name=startTime]')).toHaveValue('09:10');
  await expect(form.locator('[name=min]').first()).toHaveValue('20');
});

test('day assessment enables, computes terminal legs, adopts and undoes, restores and shares', async ({
  page
}) => {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  await installMockAMap(page);
  await seedWorkspace(page, SEEDED_WORKSPACE, true);
  await page.route('**/_AMapService/v3/direction/**', route => {
    const url = new URL(route.request().url());
    const from = url.searchParams.get('origin');
    const to = url.searchParams.get('destination');
    return route.fulfill({
      json: {
        status: '1',
        route: {
          paths: [{ duration: 900, distance: 1000, steps: [{ polyline: from + ';' + to }] }]
        }
      }
    });
  });
  await page.goto('/');
  await expect(page.locator('#assess-trip-btn')).toBeVisible();
  await page.locator('#assess-trip-btn').click();
  const modal = page.locator('.day-group .plan-form');
  await modal.locator('[name=startLocation]').selectOption('loc_unscheduled');
  await modal.locator('[name=endLocation]').selectOption('loc_unscheduled');
  await modal.locator('[name=startTime]').fill('09:00');
  await modal.locator('[name=endTime]').fill('12:00');
  await modal.locator('.plan-date > summary').click();
  await modal.locator('[name=date]').fill('2026-10-08');
  await editStay(modal, 0);
  await modal.locator('[name=min]').nth(0).fill('60');
  await modal.locator('[name=max]').nth(0).fill('90');
  await editStay(modal, 1);
  await modal.locator('[name=min]').nth(1).fill('30');
  await modal.locator('[name=max]').nth(1).fill('45');
  await step(modal, 3);
  await modal.locator('.plan-batch-options > summary').click();
  await modal.locator('.plan-batch').selectOption('walking');
  await step(modal, 3);
  await modal.locator('.plan-calculate').click();
  await expect(modal.locator('.plan-results')).toContainText('预计结束 11:15—12:00');
  await expect(modal.locator('.plan-leg')).toHaveCount(3);
  await step(modal, 3);
  await modal.locator('[data-leg="1"] .plan-compare-options summary').click();
  await modal.locator('[data-leg="1"] [name=compareMode]').selectOption('driving');
  await modal.locator('.plan-compare').nth(1).click();
  await expect(modal.locator('.plan-preview')).toContainText('分别节省 0/0 分钟');
  await expect(modal.locator('.plan-suggestions')).toHaveAttribute('open', '');
  await modal.locator('.plan-apply').click();
  await expect(modal.locator('[data-leg="1"] [name=mode]')).toHaveValue('driving');
  await step(modal, 4);
  await modal.locator('.plan-undo').click();
  await expect(modal.locator('[data-leg="1"] [name=mode]')).toHaveValue('walking');
  await modal.locator('.plan-suggestions summary').click();
  await modal.locator('.plan-short').first().click();
  await expect(modal.locator('.plan-preview')).toContainText('分别节省 0/30 分钟');
  await modal.locator('.plan-apply').click();
  await expect(modal.locator('[name=max]').first()).toHaveValue('60');
  await step(modal, 4);
  await modal.locator('.plan-undo').click();
  await expect(modal.locator('[name=max]').first()).toHaveValue('90');
  await page.reload();
  await page.locator('#assess-trip-btn').click();
  await step(modal, 4);
  await expect(page.locator('.day-plan-summary')).toContainText('12:00');
  await step(modal, 1);
  await expect(modal.locator('[name=date]')).toHaveValue('2026-10-08');
  await step(modal, 4);
  await expect(modal.locator('.plan-results')).toContainText('没有额外缓冲');
  await step(modal, 1);
  const overflow = await modal.evaluate(el => el.scrollWidth > el.clientWidth);
  expect(overflow).toBe(false);
  if (test.info().project.name === 'chromium') {
    for (const [width, height] of [
      [360, 800],
      [390, 844],
      [768, 1024],
      [1440, 900],
      [1536, 1024]
    ]) {
      await page.setViewportSize({ width, height });
      await page.locator('#itinerary-container').evaluate(el => (el.scrollTop = 0));
      expect(await modal.evaluate(el => el.scrollWidth > el.clientWidth)).toBe(false);
      await page.screenshot({
        path: test.info().outputPath(`preview-${width}.png`)
      });
    }
  }
  await page.evaluate(() => {
    window.__shareLabels = [];
    const original = window.CanvasRenderingContext2D.prototype.fillText;
    window.CanvasRenderingContext2D.prototype.fillText = function (text, ...args) {
      window.__shareLabels.push(String(text));
      return original.call(this, text, ...args);
    };
  });
  await page.getByRole('button', { name: '分享长图' }).click();
  await expect(page.locator('.share-image-preview img')).toHaveAttribute(
    'src',
    /^data:image\/png/,
    { timeout: 15000 }
  );
  expect(
    await page.evaluate(() => window.__shareLabels.some(text => text.includes('到达 09:15')))
  ).toBe(true);
  expect(errors).toEqual([]);
});

test('day assessment leaves missing data incomplete and restores keyboard focus', async ({
  page
}) => {
  await installMockAMap(page);
  await seedWorkspace(page);
  await page.goto('/');
  await page.locator('#assess-trip-btn').click();
  const modal = page.locator('.day-group .plan-form');
  await expect(modal.locator('.plan-results')).toContainText('未完整计算');
  await expect(modal.locator('[data-leg] select').first()).toHaveValue('');
  await expect(page.locator('.day-plan-modal')).toHaveCount(0);
  await modal.locator('[name=startLocation]').focus();
  await page.keyboard.press('Tab');
  await expect(modal.locator('[name=startTime]')).toBeFocused();
});

test('day assessment cancels late route responses without saving stale estimates', async ({
  page
}) => {
  await installMockAMap(page);
  await seedWorkspace(page);
  await page.goto('/');
  await page.locator('#assess-trip-btn').click();
  const modal = page.locator('.day-group .plan-form');
  await modal.locator('[name=startLocation]').selectOption('loc_unscheduled');
  await modal.locator('[name=endLocation]').selectOption('loc_unscheduled');
  await modal.locator('[name=startTime]').fill('09:00');
  await modal.locator('[name=endTime]').fill('12:00');
  await step(modal, 3);
  await modal.locator('.plan-batch-options > summary').click();
  await modal.locator('.plan-batch').selectOption('walking');
  let pending;
  await page.route('**/_AMapService/v3/direction/walking**', route => {
    pending = route;
  });
  await step(modal, 3);
  await modal.locator('.plan-calculate').click();
  await expect.poll(() => Boolean(pending)).toBe(true);
  await expect(modal.locator('[name=startTime]')).toBeEnabled();
  await modal.locator('.plan-cancel').click();
  await step(modal, 1);
  await modal.locator('[name=startTime]').fill('09:30');
  await saveAssessment(modal);
  await pending.fulfill({
    status: 200,
    contentType: 'application/json',
    body: JSON.stringify({
      status: '1',
      route: {
        paths: [
          { duration: 600, distance: 1000, steps: [{ polyline: '116.409,39.91;116.397,39.908' }] }
        ]
      }
    })
  });
  await page.evaluate(async () => {
    await new Promise(r => requestAnimationFrame(() => requestAnimationFrame(r)));
  });
  const legs = await page.evaluate(
    () =>
      JSON.parse(localStorage.getItem('trip-app:workspace')).workspace.trips[0].days[0].plan.legs
  );
  expect(legs.every(leg => !leg.estimate)).toBe(true);
});

test('day assessment preserves partial prefix, incomplete edits and mobile view state', async ({
  page,
  isMobile
}) => {
  const form = await openComputedAssessment(page);
  await expect(form.locator('.plan-results')).toContainText('预计结束 11:45—12:30');
  await editStay(form, 1);
  await form.locator('[name=max]').nth(1).fill('');
  await saveAssessment(form);
  await expect(form.locator('.plan-results')).toContainText('未完整计算');
  await expect(form.locator('.plan-arrival').nth(0)).toContainText('09:20');
  await expect(form.locator('.plan-arrival').nth(1)).toContainText('10:50—11:20');
  await expect(form.locator('.plan-timeline')).toContainText(['交通已知小计', '离开 待计算']);
  await expect(form.locator('[name=min]').nth(1)).toHaveValue('30');
  await page.reload();
  await page.locator('#assess-trip-btn').click();
  await expect(form.locator('[name=max]').nth(1)).toHaveValue('');
  await expect(form.locator('[name=min]').nth(1)).toHaveValue('30');
  await expect(form.locator('.plan-leg')).toHaveCount(3);
  if (isMobile) {
    await editStay(form, 1);
    await form.locator('[name=min]').nth(1).fill('44');
    await page.locator('#mobile-map-tab').click();
    await expect(page.locator('#map-panel')).toBeVisible();
    await page.locator('#mobile-list-tab').click();
    await expect(form.locator('[name=min]').nth(1)).toHaveValue('44');
  }
  await page.screenshot({
    path: test.info().outputPath(`partial-${test.info().project.name}.png`)
  });
});

test('day assessment failed refresh retains original timestamps without using history as current', async ({
  page
}) => {
  const form = await openComputedAssessment(page);
  const stampBefore = await page.evaluate(
    () =>
      JSON.parse(localStorage.getItem('trip-app:workspace')).workspace.trips[0].days[0].plan.legs[0]
        .estimate.fetchedAt
  );
  await page.evaluate(async () => {
    (await import('/js/state.js')).getAppState().AMap.__fallback = true;
  });
  await page.route('**/_AMapService/v3/direction/**', route =>
    route.fulfill({
      contentType: 'application/json',
      body: JSON.stringify({ status: '0', info: 'CONTROLLED_REFRESH_FAILURE' })
    })
  );
  await step(form, 3);
  await form.locator('.plan-calculate').click();
  await expect(form.locator('.plan-route-status')).toContainText('未取得耗时');
  await step(form, 4);
  await expect(form.locator('.plan-results')).toContainText('未完整计算');
  await expect(form.locator('.plan-route-source').first()).toContainText('获取失败');
  const leg = await page.evaluate(
    () =>
      JSON.parse(localStorage.getItem('trip-app:workspace')).workspace.trips[0].days[0].plan.legs[0]
  );
  expect(leg.estimate).toBeNull();
  expect(leg.previousEstimate.fetchedAt).toBe(stampBefore);
  await page.reload();
  await page.locator('#assess-trip-btn').click();
  await expect(form.locator('.plan-route-source').first()).toContainText('获取失败');
  await expect(form.locator('.plan-results')).toContainText('未完整计算');
});

test('day assessment save failure offers retry and a JSON backup of adopted values', async ({
  page
}) => {
  const form = await openComputedAssessment(page);
  await page.evaluate(() => {
    window.__originalStorageSet = window.Storage.prototype.setItem;
    window.Storage.prototype.setItem = function (key, value) {
      if (key === 'trip-app:workspace')
        throw new DOMException('Controlled quota failure', 'QuotaExceededError');
      return window.__originalStorageSet.call(this, key, value);
    };
  });
  await step(form, 1);
  await form.locator('[name=endTime]').fill('13:00');
  await page.locator('#assess-trip-btn').click();
  await page.locator('.plan-exit-save').click();
  await page.locator('.plan-exit-edit').click();
  await expect(form.locator('.plan-message')).toContainText('保存失败');
  const downloadPromise = page.waitForEvent('download');
  await form.locator('.plan-export').click();
  const download = await downloadPromise;
  const backup = JSON.parse(await readFile(await download.path(), 'utf8'));
  expect(backup.workspace.trips[0].days[0].plan.end.minute).toBe(780);
  await page.evaluate(() => {
    window.Storage.prototype.setItem = window.__originalStorageSet;
  });
  await form.locator('.plan-retry').click();
  await expect(form.locator('.plan-message')).toContainText('已保存到浏览器本地');
  await page.reload();
  await page.locator('#assess-trip-btn').click();
  await expect(form.locator('[name=endTime]')).toHaveValue('13:00');
});

test('day assessment keeps ordinary source time neutral and confirmed appointments independent', async ({
  page
}) => {
  const form = await openComputedAssessment(page);
  await editStay(form, 0);
  await openBooking(form, 0);
  await form.locator('[name=fixed]').first().fill('09:10');
  await saveAssessment(form);
  await expect(form.locator('.plan-conflicts')).toHaveCount(0);
  await editStay(form, 0);
  await openBooking(form, 0);
  await form.locator('[name=fixed]').first().fill('09:10');
  await form.locator('[name=fixedConfirmed]').first().check();
  await saveAssessment(form);
  await expect(form.locator('.plan-conflicts')).toContainText('迟到 10 分钟');
  await editStay(form, 1);
  await form.locator('[name=max]').nth(1).fill('');
  await saveAssessment(form);
  await expect(form.locator('.plan-results')).toContainText('未完整计算');
  await expect(form.locator('.plan-conflicts')).toContainText('迟到 10 分钟');
});

test('day assessment local undo preserves unrelated edits and stale comparisons are discarded', async ({
  page
}) => {
  const form = await openComputedAssessment(page);
  await form.locator('.plan-suggestions summary').click();
  await form.locator('.plan-short').first().click();
  await form.locator('.plan-apply').click();
  await step(form, 1);
  await form.locator('[name=endTime]').fill('13:00');
  await saveAssessment(form);
  await step(form, 4);
  await form.locator('.plan-undo').click();
  await expect(form.locator('[name=max]').first()).toHaveValue('90');
  await expect(form.locator('[name=endTime]')).toHaveValue('13:00');
  await expect(form.locator('.plan-results')).toContainText('预计结束 11:45—12:30');
  const original = await page.evaluate(
    () => JSON.parse(localStorage.getItem('trip-app:workspace')).workspace.trips[0].guideSource
  );
  await step(form, 3);
  await form.locator('[data-leg="1"] .plan-compare-options summary').click();
  await form.locator('[data-leg="1"] [name=compareMode]').selectOption('driving');
  let pending;
  await page.route('**/_AMapService/v3/direction/driving**', route => {
    pending = route;
  });
  await form.locator('.plan-compare').nth(1).click();
  await expect.poll(() => Boolean(pending)).toBe(true);
  await editStay(form, 0);
  await form.locator('[name=min]').first().fill('61');
  await saveAssessment(form);
  await pending.fulfill({
    contentType: 'application/json',
    body: JSON.stringify({
      status: '1',
      route: { paths: [{ duration: 60, distance: 10, steps: [] }] }
    })
  });
  await page.evaluate(
    () => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)))
  );
  await expect(form.locator('.plan-apply')).toBeDisabled();
  const day = await page.evaluate(
    () => JSON.parse(localStorage.getItem('trip-app:workspace')).workspace.trips[0].days[0]
  );
  expect(day.plan.legs[1].mode).toBe('walking');
  expect(day.events[0].visit.min).toBe(61);
  expect(
    await page.evaluate(
      () => JSON.parse(localStorage.getItem('trip-app:workspace')).workspace.trips[0].guideSource
    )
  ).toEqual(original);
});

test('changing comparison mode cancels the pending preview without accepting its late result', async ({
  page
}) => {
  const form = await openComputedAssessment(page);
  await step(form, 3);
  await form.locator('[data-leg="1"] .plan-compare-options summary').click();
  await form.locator('[data-leg="1"] [name=compareMode]').selectOption('driving');
  let pending;
  await page.route('**/_AMapService/v3/direction/driving**', route => {
    pending = route;
  });
  await form.locator('.plan-compare').nth(1).click();
  await expect.poll(() => Boolean(pending)).toBe(true);
  await form.locator('[data-leg="1"] [name=compareMode]').selectOption('riding');
  await expect(form.locator('.plan-cancel')).toBeHidden();
  await pending.fulfill({
    contentType: 'application/json',
    body: JSON.stringify({
      status: '1',
      route: { paths: [{ duration: 60, distance: 10, steps: [] }] }
    })
  });
  await page.evaluate(
    () => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)))
  );
  await expect(form.locator('.plan-apply')).toBeDisabled();
  await expect(form.locator('.plan-preview')).not.toContainText('建议预计结束');
  const mode = await page.evaluate(
    () =>
      JSON.parse(localStorage.getItem('trip-app:workspace')).workspace.trips[0].days[0].plan.legs[1]
        .mode
  );
  expect(mode).toBe('walking');
});

test('switching trips cancels the old assessment preview without a late callback error', async ({
  page
}) => {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  const form = await openComputedAssessment(page);
  await step(form, 3);
  await form.locator('[data-leg="1"] .plan-compare-options summary').click();
  await form.locator('[data-leg="1"] [name=compareMode]').selectOption('driving');
  let pending;
  await page.route('**/_AMapService/v3/direction/driving**', route => {
    pending = route;
  });
  await form.locator('.plan-compare').nth(1).click();
  await expect.poll(() => Boolean(pending)).toBe(true);
  await page.getByRole('button', { name: '新建行程' }).click();
  await page.locator('.trip-title-input').fill('取消旧预览的新行程');
  await page.getByRole('button', { name: '确定' }).click();
  await expect(page.locator('#trip-title-text')).toHaveText('取消旧预览的新行程');
  await pending.fulfill({
    contentType: 'application/json',
    body: JSON.stringify({
      status: '1',
      route: { paths: [{ duration: 60, distance: 10, steps: [] }] }
    })
  });
  await page.evaluate(
    () => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)))
  );
  await expect(page.locator('.plan-preview')).toHaveCount(0);
  expect(errors).toEqual([]);
});

test('appointment waiting is displayed as an ascending interval across stay scenarios', async ({
  page
}) => {
  const form = await openComputedAssessment(page);
  await editStay(form, 1);
  await openBooking(form, 1);
  await form.locator('[name=fixed]').nth(1).fill('12:00');
  await form.locator('[name=fixedConfirmed]').nth(1).check();
  await saveAssessment(form);
  await form.locator('.plan-timeline > summary').first().click();
  await expect(form.locator('.plan-totals span').filter({ hasText: '等待' })).toContainText(
    '40—70 分钟'
  );
});

test('a day selected before the map loads remains selected after SDK readiness', async ({
  page
}) => {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  await installMockAMap(page);
  await page.addInitScript(() => {
    const load = window.AMapLoader.load;
    window.AMapLoader.load = (...args) =>
      new Promise(resolve => {
        window.releaseMap = () => resolve(load(...args));
      });
  });
  await seedWorkspace(page, SEEDED_WORKSPACE, true);
  await page.goto('/', { waitUntil: 'domcontentloaded' });
  await page.getByRole('button', { name: 'Day 1', exact: true }).click();
  await page.waitForTimeout(350);
  await page.evaluate(() => window.releaseMap());
  await page.evaluate(async () => {
    const { getAppState } = await import('/js/state.js');
    window.mapReady = () => Boolean(getAppState().map);
  });
  await page.waitForFunction(() => window.mapReady());
  await expect(page.getByRole('button', { name: 'Day 1', exact: true })).toHaveClass(/active/);
  expect(errors).toEqual([]);
});

async function step(form, number) {
  await form.locator(`.plan-step[data-step="${number}"]`).click();
}
async function editStay(form, index) {
  await step(form, 2);
  // The mobile picker and desktop card summaries select the same real activity.
  const picker = form.locator('.plan-mobile-picker');
  const card = form.locator('.plan-stop').nth(index);
  if (await picker.isVisible()) {
    if (!(await picker.evaluate(el => el.open))) await picker.locator(':scope > summary').click();
    await picker.locator(`[data-pick-event="${index}"]`).click();
  } else if (!(await card.evaluate(el => el.open))) await card.locator(':scope > summary').click();
  const range = card.locator('.plan-range');
  if (!(await range.evaluate(el => el.open))) await range.locator(':scope > summary').click();
}
async function openBooking(form, index) {
  const booking = form.locator('.plan-stop').nth(index).locator('.plan-booking');
  if (!(await booking.evaluate(el => el.open))) await booking.locator(':scope > summary').click();
}
async function saveAssessment(form) {
  const page = form.page();
  await page.locator('#assess-trip-btn').click();
  await page.locator('.plan-exit-save').click();
  await expect(page.locator('#assess-trip-btn')).toHaveText('时间评估');
  await page.locator('#assess-trip-btn').click();
  await step(form, 4);
}

async function openComputedAssessment(page) {
  await installMockAMap(page);
  await seedWorkspace(page, SEEDED_WORKSPACE, true);
  await page.route('**/_AMapService/v3/direction/**', route => {
    const url = new URL(route.request().url());
    const from = url.searchParams.get('origin'),
      to = url.searchParams.get('destination');
    const seconds = from === '116.409,39.91' ? 1200 : to === '116.409,39.91' ? 1500 : 1800;
    return route.fulfill({
      contentType: 'application/json',
      body: JSON.stringify({
        status: '1',
        route: {
          paths: [{ duration: seconds, distance: 1000, steps: [{ polyline: from + ';' + to }] }]
        }
      })
    });
  });
  await page.goto('/');
  await expect(page).toHaveTitle('Travel With Me');
  await page.locator('#assess-trip-btn').click();
  const form = page.locator('.day-group .plan-form');
  await form.locator('[name=startLocation]').selectOption('loc_unscheduled');
  await form.locator('[name=endLocation]').selectOption('loc_unscheduled');
  await form.locator('[name=startTime]').fill('09:00');
  await form.locator('[name=endTime]').fill('12:00');
  await editStay(form, 0);
  await form.locator('[name=min]').nth(0).fill('60');
  await form.locator('[name=max]').nth(0).fill('90');
  await editStay(form, 1);
  await form.locator('[name=min]').nth(1).fill('30');
  await form.locator('[name=max]').nth(1).fill('45');
  await step(form, 3);
  await form.locator('.plan-batch-options > summary').click();
  await form.locator('.plan-batch').selectOption('walking');
  await step(form, 3);
  await form.locator('.plan-calculate').click();
  await expect(form.locator('.plan-results')).toContainText('预计结束 11:45—12:30');
  return form;
}

const SEEDED_WORKSPACE = {
  trips: [
    {
      id: 'trip-s1-desktop',
      title: 'S1 桌面验收行程',
      subtitle: '桌面端核心路径回归',
      city: '北京',
      locations: {
        loc_hotel: {
          name: '老城酒店',
          query: '老城酒店',
          addr: '北京市东城区旅居路 1 号',
          lnglat: [116.397, 39.908],
          resolved: true,
          photo: '',
          type: '住宿服务'
        },
        loc_cafe: {
          name: '胡同咖啡',
          query: '胡同咖啡',
          addr: '北京市东城区胡同 12 号',
          lnglat: [116.405, 39.912],
          resolved: true,
          photo: '',
          type: '餐饮服务;咖啡厅'
        },
        loc_unscheduled: {
          name: '备选书店',
          query: '备选书店',
          addr: '北京市东城区备选路 8 号',
          lnglat: [116.409, 39.91],
          resolved: true,
          photo: '',
          type: '购物服务;书店'
        }
      },
      days: [
        {
          id: 'day_1',
          title: '抵达与散步',
          events: [
            {
              id: 'event_hotel',
              title: '住进老城酒店',
              icon: 'hotel',
              note: '确认前台寄存行李',
              locationId: 'loc_hotel',
              routeToNext: { mode: 'driving' }
            },
            {
              id: 'event_cafe',
              title: '胡同咖啡休息',
              icon: 'coffee',
              timeSlot: 'evening',
              note: '靠窗位置适合整理照片',
              locationId: 'loc_cafe'
            }
          ]
        }
      ],
      unscheduled: [
        {
          id: 'event_unscheduled',
          title: '备选书店',
          icon: 'bookstore',
          note: '只在空闲时考虑',
          locationId: 'loc_unscheduled'
        }
      ],
      annotations: [
        {
          id: 'ann_view_cafe',
          type: 'viewpoint',
          lnglat: [116.405, 39.912],
          elevation: 42,
          title: '胡同视角',
          note: '适合作为 3D 标记回归点',
          createdAt: '2026-06-19T00:00:00.000Z'
        }
      ]
    }
  ],
  activeTripId: 'trip-s1-desktop'
};

const IMPORT_WORKSPACE = {
  trips: [
    {
      id: 'trip-s1-imported',
      title: 'S1 导入路线',
      subtitle: '导入导出回归',
      city: '北京',
      locations: {
        loc_imported: {
          name: '导入地点',
          query: '导入地点',
          addr: '北京市东城区导入路 9 号',
          lnglat: [116.411, 39.916],
          resolved: true,
          photo: '',
          type: '风景名胜'
        }
      },
      days: [
        {
          id: 'day_imported',
          title: '导入日程',
          events: [
            {
              id: 'event_imported',
              title: '导入事件',
              icon: 'place',
              note: '来自 JSON 导入',
              locationId: 'loc_imported'
            }
          ]
        }
      ],
      unscheduled: []
    }
  ],
  activeTripId: 'trip-s1-imported'
};

function createGeoAssetWorkspace() {
  const workspace = JSON.parse(JSON.stringify(SEEDED_WORKSPACE));
  workspace.trips[0].geoAssets = {
    buildings: [],
    landcover: [],
    landmarks: [],
    waterways: [
      {
        id: 'test-canal',
        centerline: [
          [116.397, 39.908],
          [116.405, 39.912]
        ],
        widthMeters: 14,
        provenance: {
          source: 'test-open-data',
          licence: 'ODbL',
          attribution: 'Test open data',
          updatedAt: '2026-06-21T00:00:00.000Z'
        }
      }
    ],
    roads: [
      {
        id: 'test-road',
        kind: 'local',
        centerline: [
          [116.397, 39.908],
          [116.405, 39.912]
        ],
        widthMeters: 6,
        provenance: {
          source: 'test-open-data',
          licence: 'ODbL',
          attribution: 'Test open data',
          updatedAt: '2026-06-21T00:00:00.000Z'
        }
      }
    ],
    bridges: [
      {
        id: 'test-bridge',
        centerline: [
          [116.4005, 39.909],
          [116.4015, 39.911]
        ],
        widthMeters: 8,
        deckHeightMeters: 5,
        provenance: {
          source: 'test-open-data',
          licence: 'ODbL',
          attribution: 'Test open data',
          updatedAt: '2026-06-21T00:00:00.000Z'
        }
      }
    ]
  };
  return workspace;
}

async function installMockAMap(page, unresolvedLocations = false, buildingShadows = false) {
  // Offline interaction fixtures use system fonts; a blocked external stylesheet
  // must not prevent DOMContentLoaded. Real visual/provider checks remain separate.
  await page.route('https://fonts.googleapis.com/**', route =>
    route.fulfill({ contentType: 'text/css', body: '' })
  );
  await page.route('**/_AMapService/**', route =>
    route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ status: '0', info: 'E2E_USE_SDK_FIXTURE' })
    })
  );
  await page.route('**/_config', route =>
    route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ amapJsKey: 'e2e-test-key' })
    })
  );
  await page.addInitScript(
    ({ unresolvedLocations, buildingShadows }) => {
      const toPair = value => {
        if (Array.isArray(value)) return [Number(value[0]), Number(value[1])];
        if (value && typeof value.getLng === 'function') return [value.getLng(), value.getLat()];
        return [Number(value?.lng ?? 116.397), Number(value?.lat ?? 39.908)];
      };

      class MockLngLat {
        constructor(lng, lat) {
          this.lng = Number(lng);
          this.lat = Number(lat);
        }
        getLng() {
          return this.lng;
        }
        getLat() {
          return this.lat;
        }
      }

      class MockMap {
        constructor(id, options = {}) {
          this.id = id;
          this.mapStyle = options.mapStyle;
          this.zoom = 16;
          this.center = options.center || [116.397, 39.908];
          this.handlers = new Map();
          this.layers = [];
          if (id === 'map') window.__mockMap = this;
          const canvas = document.createElement('canvas');
          canvas.width = canvas.height = 128;
          const context = canvas.getContext('2d');
          context.fillStyle = '#151515';
          context.fillRect(0, 0, 128, 128);
          this.context = { gl: { shaderSource() {}, canvas } };
          if (buildingShadows) this.customCoords = {};
        }
        getContext() {
          return this.context;
        }
        setMapStyle(style) {
          this.mapStyle = style;
        }
        getFeatures() {
          return this.features || ['bg', 'road', 'point', 'building'];
        }
        setFeatures(features) {
          this.features = features;
        }
        setPitch(pitch) {
          this.pitch = pitch;
        }
        getPitch() {
          return this.pitch || 0;
        }
        render() {}
        addControl() {}
        add(layer) {
          this.layers.push(layer);
        }
        remove(layer) {
          const removed = Array.isArray(layer) ? layer : [layer];
          this.layers = this.layers.filter(l => !removed.includes(l));
        }
        resize() {}
        on(event, handler) {
          const handlers = this.handlers.get(event) || [];
          handlers.push(handler);
          this.handlers.set(event, handlers);
          if (event === 'complete') Promise.resolve().then(handler);
        }
        off(event, handler) {
          this.handlers.set(
            event,
            (this.handlers.get(event) || []).filter(fn => fn !== handler)
          );
        }
        destroy() {
          window.__mockDestroyedMaps = (window.__mockDestroyedMaps || 0) + 1;
          this.handlers.clear();
        }
        emit(event) {
          (this.handlers.get(event) || []).forEach(handler => handler());
        }
        getZoom() {
          return this.zoom;
        }
        getCenter() {
          return new MockLngLat(this.center[0], this.center[1]);
        }
        getBounds() {
          return {
            getSouthWest: () => new MockLngLat(this.center[0] - 0.0001, this.center[1] - 0.0001),
            getNorthEast: () => new MockLngLat(this.center[0] + 0.0001, this.center[1] + 0.0001)
          };
        }
        getSize() {
          return { width: 2048, height: 2048 };
        }
        lngLatToContainer([lng, lat]) {
          return {
            x: 1024 + (lng - this.center[0]) * 50000,
            y: 1024 - (lat - this.center[1]) * 50000
          };
        }
        setZoomAndCenter(zoom, center) {
          this.zoom = Number(zoom);
          this.center = toPair(center);
          this.emit('zoomchange');
          this.emit('zoomend');
        }
        setFitView(markers, immediately, padding, maxZoom) {
          const positions = (markers || [])
            .map(marker => marker?.getPosition?.())
            .filter(Boolean)
            .map(toPair);
          if (positions.length) {
            this.center = positions
              .reduce((sum, position) => [sum[0] + position[0], sum[1] + position[1]], [0, 0])
              .map(value => Number((value / positions.length).toFixed(6)));
          }
          this.zoom = Math.min(maxZoom || 17, 17);
          this.emit('zoomchange');
          this.emit('zoomend');
        }
      }

      class MockMarker {
        constructor(options = {}) {
          this.position = options.position || [116.397, 39.908];
          this.handlers = new Map();
        }
        setPosition(position) {
          this.position = position;
        }
        getPosition() {
          const [lng, lat] = toPair(this.position);
          return new MockLngLat(lng, lat);
        }
        on(event, handler) {
          this.handlers.set(event, handler);
        }
        show() {}
        hide() {}
      }

      class MockPolyline {
        constructor(options = {}) {
          this.options = options;
        }
        getPath() {
          return this.options.path;
        }
        setOptions(options = {}) {
          this.options = { ...this.options, ...options };
        }
        show() {}
        hide() {}
      }

      class MockInfoWindow {
        setContent() {}
        open() {}
        close() {}
      }

      const buildPoi = (keyword, index = 0) => ({
        id: `mock-poi-${index}`,
        name: index === 0 ? `S1 测试${keyword}` : `备选${keyword}`,
        address: index === 0 ? '北京市东城区 S1 测试路 8 号' : '北京市东城区备选路 2 号',
        pname: '北京市',
        cityname: '北京市',
        adname: '东城区',
        type: '餐饮服务;咖啡厅',
        location: { lng: 116.409 + index * 0.001, lat: 39.914 + index * 0.001 },
        rating: '4.8',
        biz_ext: { cost: '42' },
        photos: []
      });

      class MockPlaceSearch {
        search(keyword, callback) {
          if (unresolvedLocations) {
            callback('no_data', {});
            return;
          }
          callback('complete', { info: 'OK', poiList: { pois: [buildPoi(keyword, 0)] } });
        }
        searchNearBy(keyword, center, radius, callback) {
          callback('complete', { info: 'OK', poiList: { pois: [buildPoi(keyword, 0)] } });
        }
      }

      class MockGeocoder {
        getLocation(keyword, callback) {
          if (unresolvedLocations) {
            callback('no_data', {});
            return;
          }
          callback('complete', {
            info: 'OK',
            geocodes: [
              {
                location: new MockLngLat(116.407, 39.913),
                formattedAddress: `北京市东城区${keyword}`,
                addressComponent: {
                  province: '北京市',
                  city: '北京市',
                  district: '东城区'
                }
              }
            ]
          });
        }
        getAddress(lnglat, callback) {
          callback('complete', {
            info: 'OK',
            regeocode: {
              formattedAddress: '北京市东城区测试地址',
              addressComponent: {
                province: '北京市',
                city: '北京市',
                district: '东城区'
              }
            }
          });
        }
      }

      class MockRouteService {
        search(origin, destination, optionsOrCallback, maybeCallback) {
          const callback =
            typeof optionsOrCallback === 'function' ? optionsOrCallback : maybeCallback;
          const [fromLng, fromLat] = toPair(origin);
          const [toLng, toLat] = toPair(destination);
          callback('complete', {
            info: 'OK',
            routes: [
              {
                distance: 1200,
                time: 900,
                path: [
                  [fromLng, fromLat],
                  [toLng, toLat]
                ],
                steps: []
              }
            ]
          });
        }
        clear() {}
      }

      const AMap = {
        ...(buildingShadows
          ? {
              Buildings: class {
                constructor(options) {
                  Object.assign(this, options);
                  this.native = true;
                }
                setStyle(style) {
                  this.style = style;
                }
                hide() {
                  this.hidden = true;
                }
                show() {
                  this.hidden = false;
                }
                setOpacity(value) {
                  this.opacity = value;
                }
              },
              ImageLayer: class {
                constructor(options) {
                  Object.assign(this, options);
                }
                show() {
                  this.hidden = false;
                }
                hide() {
                  this.hidden = true;
                }
                setImageUrl(url) {
                  this.url = url;
                }
                setBounds(bounds) {
                  this.bounds = bounds;
                }
                setCanvas(canvas) {
                  this.canvas = canvas;
                }
                reFresh() {}
              },
              Bounds: class {},
              Screenshot: class {
                toCanvas() {
                  const canvas = document.createElement('canvas');
                  canvas.width = canvas.height = 128;
                  const c = canvas.getContext('2d');
                  c.fillStyle = '#151515';
                  c.fillRect(0, 0, 128, 128);
                  return Promise.resolve(canvas);
                }
              }
            }
          : {}),
        Map: MockMap,
        ToolBar: class {},
        InfoWindow: MockInfoWindow,
        Pixel: class {
          constructor(x, y) {
            this.x = x;
            this.y = y;
          }
        },
        Marker: MockMarker,
        Polyline: MockPolyline,
        LngLat: MockLngLat,
        PlaceSearch: MockPlaceSearch,
        Geocoder: MockGeocoder,
        Driving: MockRouteService,
        Walking: MockRouteService,
        Riding: MockRouteService,
        Transfer: MockRouteService,
        DrivingPolicy: { LEAST_TIME: 0 },
        TransferPolicy: { LEAST_TIME: 0 }
      };

      window.AMapLoader = {
        load: () => Promise.resolve(AMap)
      };
    },
    { unresolvedLocations, buildingShadows }
  );
}

async function installMockAmapPlaceText(page) {
  await page.route('**/_AMapService/v3/place/text**', async route => {
    const url = new URL(route.request().url());
    const keyword = url.searchParams.get('keywords') || '';
    const poi = buildMockBffPoi(keyword);
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({
        status: '1',
        info: 'OK',
        count: '1',
        pois: [poi]
      })
    });
  });
}

function buildMockBffPoi(keyword) {
  if (keyword.includes('书店')) {
    return {
      id: 'mock-bff-bookstore',
      name: 'S1 测试书店',
      address: '北京市东城区 S1 测试路 8 号',
      pname: '北京市',
      cityname: '北京市',
      adname: '东城区',
      type: '购物服务;书店',
      location: '116.409,39.914',
      biz_ext: { rating: '4.8', cost: '42' },
      photos: []
    };
  }
  if (keyword.includes('鼓楼')) {
    return {
      id: 'mock-bff-gulou',
      name: '鼓楼',
      address: '北京市东城区钟鼓楼广场',
      pname: '北京市',
      cityname: '北京市',
      adname: '东城区',
      type: '风景名胜',
      location: '116.397,39.940',
      biz_ext: { rating: '4.7' },
      photos: []
    };
  }
  return {
    id: 'mock-bff-summer-palace',
    name: keyword || '颐和园',
    address: '北京市海淀区新建宫门路 19 号',
    pname: '北京市',
    cityname: '北京市',
    adname: '海淀区',
    type: '风景名胜',
    location: '116.275,39.999',
    biz_ext: { rating: '4.9' },
    photos: []
  };
}

async function seedWorkspace(page, workspace = SEEDED_WORKSPACE, once = false) {
  await page.addInitScript(
    ({ seed, once }) => {
      if (once && window.localStorage.getItem('trip-app:workspace')) return;
      window.localStorage.setItem(
        'trip-app:workspace',
        JSON.stringify({
          version: 5,
          savedAt: Date.now(),
          workspace: seed
        })
      );
    },
    { seed: workspace, once }
  );
}

async function openSeededDesktop(page, isMobile, options = {}) {
  test.skip(isMobile, 'desktop S1 path');
  if (options.mockAMap !== false) await installMockAMap(page);
  if (options.forceAmapFailure) {
    await page.addInitScript(() => {
      window.AMapLoader = {
        load: () => Promise.reject(new Error('AMAP_E2E_FORCED_FAILURE'))
      };
    });
  }
  if (options.blockAmapLoader) {
    await page.route('https://webapi.amap.com/loader.js', async route => route.abort('failed'));
  }
  await seedWorkspace(page, options.workspace || SEEDED_WORKSPACE);
  await page.goto('/', { waitUntil: 'domcontentloaded', timeout: 30_000 });
  await expect(page.locator('#trip-title-text')).toHaveText(
    options.workspace?.trips?.[0]?.title || 'S1 桌面验收行程',
    { timeout: 15_000 }
  );
  if (options.mockAMap !== false && !options.forceAmapFailure) {
    await expect.poll(() => page.evaluate(() => Boolean(window.__mockMap))).toBe(true);
  }
}

async function enter3DFrom2DSelection(page, lnglat = getSeededRouteCenter()) {
  await page.locator('#map-3d-toggle').click();
  await expect(page.locator('.map-3d-selection-pin')).toBeVisible({ timeout: 5_000 });
  await expect(page.locator('#map-3d-toggle')).toHaveAttribute('data-state', 'selecting-3d-center');
  if (lnglat) {
    await page.evaluate(center => {
      const toLngLat = () => ({
        lng: center[0],
        lat: center[1],
        getLng: () => center[0],
        getLat: () => center[1]
      });
      const patchMap = map => {
        if (!map) return;
        map.setCenter?.(center);
        map.containerToLngLat = toLngLat;
        map.unproject = () => center;
      };
      const map = document.querySelector('#map')?.__mapInstance;
      patchMap(map);
      patchMap(window.__mockAMapLastMap);
      (window.__mockAMapMaps || []).forEach(patchMap);
    }, lnglat);
  }
  const map = page.locator('#map');
  const box = await map.boundingBox();
  const x = Math.round((box?.x || 0) + (box?.width || 800) / 2);
  const y = Math.round((box?.y || 0) + (box?.height || 600) / 2);
  await page.mouse.click(x, y);
}

function getSeededRouteCenter(workspace = SEEDED_WORKSPACE) {
  const trip =
    workspace.trips?.find(item => item.id === workspace.activeTripId) || workspace.trips?.[0];
  const firstDay = trip?.days?.[0];
  const events = firstDay?.events || [];
  for (let index = 0; index < events.length - 1; index += 1) {
    const from = trip.locations?.[events[index].locationId]?.lnglat;
    const to = trip.locations?.[events[index + 1].locationId]?.lnglat;
    if (isLngLat(from) && isLngLat(to)) {
      return [(Number(from[0]) + Number(to[0])) / 2, (Number(from[1]) + Number(to[1])) / 2];
    }
  }
  return null;
}

function isLngLat(value) {
  return (
    Array.isArray(value) && Number.isFinite(Number(value[0])) && Number.isFinite(Number(value[1]))
  );
}

async function openTripMenu(page) {
  await page.getByRole('button', { name: '行程菜单' }).click();
}

test('responsive workbenches contain cards and preserve the shared rail', async ({
  page,
  isMobile
}) => {
  test.skip(isMobile, 'explicit four-viewport matrix');
  test.setTimeout(90_000);
  const sample = JSON.parse(
    await readFile(
      new URL('../../work/user-simulation/routes.workspace.json', import.meta.url),
      'utf8'
    )
  );
  await installMockAMap(page, true);
  await seedWorkspace(page, sample.workspace);
  await page.route('**/_AMapService/**', route =>
    route.fulfill({
      contentType: 'application/json',
      body: JSON.stringify({ status: '1', pois: [], geocodes: [] })
    })
  );
  for (const width of [1440, 768, 390, 320]) {
    await page.setViewportSize({ width, height: 900 });
    await page.goto('/');
    await expect(page.locator('.card').first()).toBeVisible();
    const sidebar = await page.locator('.sidebar').boundingBox();
    await page.locator('#share-trip-btn').click();
    await expect(page.locator('.share-image-preview img')).toBeVisible();
    if (width >= 768) {
      const rail = await page.locator('.workbench-rail').boundingBox();
      expect(Math.abs(rail.width - sidebar.width)).toBeLessThan(1);
    }
    await page.getByRole('button', { name: '返回行程', exact: true }).click();
    await page.locator('.workspace-tab-wrap.active .workspace-tab-menu-btn').click();
    const chooser = page.waitForEvent('filechooser');
    await page.getByRole('button', { name: '导入工作区 JSON', exact: true }).click();
    await (
      await chooser
    ).setFiles({
      name: 'responsive-workspace.json',
      mimeType: 'application/json',
      buffer: Buffer.from(JSON.stringify(sample))
    });
    await expect(page.locator('.import-trip-card')).toHaveCount(3);
    const geometry = await page.locator('.workbench-stage').evaluate(stage => {
      const bounds = stage.getBoundingClientRect();
      const style = window.getComputedStyle(stage);
      const cards = [...stage.querySelectorAll('.import-trip-card')].map(card => {
        const rect = card.getBoundingClientRect();
        return { left: rect.left, right: rect.right, width: rect.width };
      });
      return {
        left: bounds.left + parseFloat(style.paddingLeft),
        right: bounds.right - parseFloat(style.paddingRight),
        clientWidth: stage.clientWidth,
        scrollWidth: stage.scrollWidth,
        background: style.backgroundColor,
        cards
      };
    });
    expect(geometry.scrollWidth).toBeLessThanOrEqual(geometry.clientWidth + 1);
    expect(geometry.background).toBe('rgb(245, 245, 243)');
    for (const card of geometry.cards) {
      expect(Math.abs(card.left - geometry.left)).toBeLessThan(1);
      expect(Math.abs(card.right - geometry.right)).toBeLessThan(1);
      expect(Math.abs(card.width - geometry.cards[0].width)).toBeLessThan(1);
    }
    await page.locator('.workspace-workbench').evaluate(el => (el.scrollTop = el.scrollHeight));
    await page.getByRole('button', { name: '取消导入', exact: true }).click();
    await expect(page.locator('.import-workbench')).toHaveCount(0);
    await expect(page.locator('#trip-title-text')).toHaveText(sample.workspace.trips[0].title);
    if (width < 768) {
      await page.evaluate(async () => {
        const { openGuidePreviewModal } = await import('/js/render/guide-preview-modal.js');
        openGuidePreviewModal({
          draft: {
            title: '视觉回归样本',
            city: '杭州',
            guideType: 'daily_itinerary',
            sourceText: '第一天沿西湖散步。',
            warnings: [],
            events: [
              {
                id: 'visual-event',
                day: 1,
                placeName: '断桥残雪',
                note: '预留休息时间。',
                matched: false,
                searchResults: []
              }
            ]
          },
          handlers: {}
        });
      });
      const card = page.locator('.guide-preview-event');
      await expect(card).toBeVisible();
      const bodyWidth = await page.locator('.guide-preview-body').evaluate(body => ({
        content: body.scrollWidth,
        available: body.clientWidth
      }));
      expect(bodyWidth.content).toBeLessThanOrEqual(bodyWidth.available);
      const main = await card.locator('.guide-preview-event-main').boundingBox();
      const controls = await card.locator('.guide-preview-event-controls').boundingBox();
      const input = card.locator('.guide-preview-event-note-input');
      const inputBounds = await input.boundingBox();
      expect(controls.y + controls.height).toBeLessThanOrEqual(main.y);
      expect(Math.abs(inputBounds.width - main.width)).toBeLessThan(1);
      await input.fill('手机全宽备注编辑验证');
      await card.getByRole('button', { name: '更多操作', exact: true }).click();
      await expect(card.locator('.guide-preview-action-menu')).toBeVisible();
      await card.locator('.guide-preview-day-select').selectOption('2');
      await expect(page.locator('.guide-preview-event-note-input')).toHaveValue(
        '手机全宽备注编辑验证'
      );
      await page.getByRole('button', { name: '关闭', exact: true }).click();
    }
  }
});

test('release closure fits a 320px viewport with long revision identifiers', async ({
  page,
  isMobile
}) => {
  test.skip(isMobile, 'explicit 320px viewport');
  await page.setViewportSize({ width: 320, height: 844 });
  const commit = 'a'.repeat(40);
  const html = buildReviewHtml({
    schemaVersion: '2d-release-evidence/v1',
    generatedAt: '2026-09-28T00:00:00.000Z',
    candidate: {
      commit,
      branch: 'feature/visual-regression-fixes',
      clean: true,
      frozen: true,
      dirtyScope: [],
      rollback: { revision: 'b'.repeat(40), verified: true }
    },
    layers: RELEASE_LAYER_IDS.map(id => ({
      id,
      status: 'PASS',
      command: `verify ${id}`,
      startedAt: '2026-09-28T00:00:00.000Z',
      finishedAt: '2026-09-28T00:01:00.000Z',
      candidateCommit: commit,
      artifact: { path: `evidence/${id}.json`, sha256: 'c'.repeat(64) },
      actor: ['human-review', 'release-authorization'].includes(id) ? 'visual-test-fixture' : ''
    }))
  });
  await page.setContent(html);
  await page.getByRole('link', { name: '发布收口', exact: true }).click();
  await expect(page.locator('#closure')).toBeInViewport();
  const widths = await page.evaluate(() => ({
    viewport: window.innerWidth,
    content: document.documentElement.scrollWidth
  }));
  expect(widths.content).toBeLessThanOrEqual(widths.viewport);
  const closure = await page.locator('#closure aside').evaluate(aside => {
    const bounds = aside.getBoundingClientRect();
    const style = window.getComputedStyle(aside);
    return {
      right: bounds.right - parseFloat(style.paddingRight),
      children: [...aside.children].map(child => child.getBoundingClientRect().right)
    };
  });
  for (const right of closure.children) expect(right).toBeLessThanOrEqual(closure.right);
});

for (const slug of ['hangzhou', 'chengdu', 'suzhou']) {
  test(`synthetic user route ${slug}: import, edit, persist and share`, async ({
    page
  }, testInfo) => {
    test.setTimeout(60_000);
    const errors = [];
    const mapTileRequests = [];
    page.on('request', request => {
      if (request.url().includes('/_AMapTile')) mapTileRequests.push(request.url());
    });
    page.on('pageerror', error => errors.push(error.message));
    page.on('console', message => {
      if (message.type() === 'error') errors.push(message.text());
    });
    const fixture = new URL('../../work/user-simulation/routes.workspace.json', import.meta.url);
    const sample = JSON.parse(await readFile(fixture, 'utf8'));
    const trip = sample.workspace.trips.find(item => item.id === `sample-${slug}`);
    await installMockAMap(page, true);
    // Keep synthetic locations unresolved; do not spend live API calls or assign mock Beijing POIs.
    await page.route('**/_AMapService/**', route =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ status: '1', info: 'OK', pois: [], geocodes: [] })
      })
    );
    await page.goto('/', { waitUntil: 'domcontentloaded' });
    await expect(page).toHaveTitle(/Trip App|Travel With Me/i);
    await openTripMenu(page);
    const chooserPromise = page.waitForEvent('filechooser');
    await page.getByRole('button', { name: '导入工作区 JSON' }).click();
    await (
      await chooserPromise
    ).setFiles({
      name: 'synthetic-routes.workspace.json',
      mimeType: 'application/json',
      buffer: Buffer.from(JSON.stringify(sample))
    });
    await expect(page.locator('.import-validation-result')).toHaveText('文件可导入');
    await expect(page.getByRole('button', { name: '保存恢复点并替换' })).toBeEnabled();
    await expect(page.locator('.import-trip-card')).toHaveCount(3);
    await page.getByRole('button', { name: '保存恢复点并替换' }).click();
    await page.getByRole('tab', { name: trip.title, exact: true }).click();
    await expect(page.locator('#trip-title-text')).toHaveText(trip.title);
    await page.getByRole('button', { name: 'Day 1', exact: true }).click();
    await expect(page.locator('.day-group:visible')).toHaveCount(1);
    const event = trip.days[0].events[0];
    const card = page.locator(`.card[data-event-id="${event.id}"]`);
    await card.hover();
    await card.locator('[data-action="edit"]').click();
    const updatedNote = `${event.note} 模拟用户修改：下午留出休息时间。`;
    await page.locator('.editor-note-input').fill(updatedNote);
    await page.getByRole('button', { name: '保存', exact: true }).click();
    await expect(page.locator('.event-note').first()).toHaveText(updatedNote);
    await expect
      .poll(async () =>
        page.evaluate(
          ({ tripId, eventId }) => {
            const saved = JSON.parse(localStorage.getItem('trip-app:workspace'));
            return saved.workspace.trips
              .find(item => item.id === tripId)
              .days[0].events.find(item => item.id === eventId).note;
          },
          { tripId: trip.id, eventId: event.id }
        )
      )
      .toBe(updatedNote);
    await page.reload({ waitUntil: 'domcontentloaded' });
    await expect(page.locator('#trip-title-text')).toHaveText(trip.title);
    await expect(page.getByText(updatedNote, { exact: true })).toBeVisible();
    expect(
      await page.evaluate(
        ({ tripId, locationId }) => {
          const saved = JSON.parse(localStorage.getItem('trip-app:workspace'));
          const location = saved.workspace.trips.find(item => item.id === tripId).locations[
            locationId
          ];
          return {
            resolved: location.resolved,
            hasCoordinates: Array.isArray(location.lnglat) && location.lnglat.length === 2
          };
        },
        { tripId: trip.id, locationId: event.locationId }
      )
    ).toEqual({ resolved: false, hasCoordinates: false });
    const screenshot = testInfo.outputPath(`${slug}-itinerary.png`);
    await page.screenshot({ path: screenshot });
    await testInfo.attach(`${slug}-itinerary`, { path: screenshot, contentType: 'image/png' });
    await page.getByRole('button', { name: '分享长图', exact: true }).click();
    await expect(page.getByRole('dialog', { name: '分享长图' })).toBeVisible();
    await expect(page.locator('.share-image-preview img')).toHaveAttribute(
      'src',
      /^data:image\/png/
    );
    const shareScreenshot = testInfo.outputPath(`${slug}-share-workbench.png`);
    await page.screenshot({ path: shareScreenshot });
    await testInfo.attach(`${slug}-share-workbench`, {
      path: shareScreenshot,
      contentType: 'image/png'
    });
    const downloadPromise = page.waitForEvent('download');
    await page.getByRole('button', { name: '下载长图', exact: true }).click();
    const download = await downloadPromise;
    const sharePath = testInfo.outputPath(`${slug}-app-share.png`);
    await download.saveAs(sharePath);
    await testInfo.attach(`${slug}-app-share`, { path: sharePath, contentType: 'image/png' });
    expect(mapTileRequests).toEqual([]);
    expect(errors).toEqual([]);
  });
}

test('loads the trip planner shell', async ({ page, isMobile }) => {
  await installMockAMap(page);
  await page.goto('/', { waitUntil: 'commit' });

  await expect(page).toHaveTitle(/Trip App|Travel With Me/i);
  if (isMobile) await expect(page.getByRole('tab', { name: '地图' })).toBeVisible();
  else await expect(page.locator('#map-panel')).toBeVisible();
  await expect(page.locator('body')).toContainText(/行程|旅行|地点/);
});

test('startup preserves invalid local workspace source instead of overwriting it', async ({
  page,
  isMobile
}) => {
  test.skip(isMobile, 'single startup persistence assertion');
  await installMockAMap(page);
  const raw = '{invalid-workspace-json';
  await page.addInitScript(value => {
    localStorage.setItem('trip-app:workspace', value);
  }, raw);
  await page.goto('/', { waitUntil: 'domcontentloaded' });

  expect(await page.evaluate(() => localStorage.getItem('trip-app:workspace'))).toBe(raw);
  await page.getByRole('button', { name: '新建行程' }).click();
  await page.locator('.trip-title-input').fill('仅内存行程');
  await page.getByRole('button', { name: '确定' }).click();
  await page.waitForTimeout(200);
  expect(await page.evaluate(() => localStorage.getItem('trip-app:workspace'))).toBe(raw);

  page.on('dialog', dialog => dialog.accept());
  await openTripMenu(page);
  const fileChooserPromise = page.waitForEvent('filechooser');
  await page.getByRole('button', { name: '导入工作区 JSON' }).click();
  const fileChooser = await fileChooserPromise;
  await fileChooser.setFiles({
    name: 'recover-workspace.json',
    mimeType: 'application/json',
    buffer: Buffer.from(JSON.stringify(IMPORT_WORKSPACE))
  });
  await page.getByRole('button', { name: '保存恢复点并替换' }).click();
  await expect(page.locator('#trip-title-text')).toHaveText('S1 导入路线');

  await openTripMenu(page);
  await page.getByRole('button', { name: '修改名称' }).click();
  await page.locator('.trip-title-input').fill('保护解除后可保存');
  await page.getByRole('button', { name: '保存' }).click();
  await expect
    .poll(async () => {
      const saved = await page.evaluate(() => localStorage.getItem('trip-app:workspace'));
      return JSON.parse(saved).workspace.trips[0].title;
    })
    .toBe('保护解除后可保存');
});

test('2D runtime does not load or expose archived 3D surfaces', async ({ page, isMobile }) => {
  const forbiddenRequests = [];
  page.on('request', request => {
    if (/\/three\/|\/_elevation|\/_geo-assets/.test(request.url())) {
      forbiddenRequests.push(request.url());
    }
  });
  await installMockAMap(page);
  await page.goto('/', { waitUntil: 'networkidle' });

  if (isMobile) await page.getByRole('tab', { name: '地图' }).click();
  await expect(page.locator('#map')).toBeVisible();
  await expect(page.locator('#map-3d')).toHaveCount(0);
  await expect(page.locator('#map-3d-toggle')).toHaveCount(0);
  expect(forbiddenRequests).toEqual([]);

  expect((await page.request.get('/_elevation?latitude=39&longitude=116')).status()).toBe(404);
  expect((await page.request.get('/_geo-assets?points=116,39')).status()).toBe(404);
  expect((await page.request.get('/three/build/three.module.js')).status()).toBe(404);

  const runtimeManifest = await build2DRuntimeManifest(process.cwd());
  for (const projectPath of runtimeManifest.activeJavaScriptPaths) {
    const response = await page.request.get(`/${projectPath}`);
    expect(response.status(), `active 2D module must be served: ${projectPath}`).toBe(200);
  }
  for (const projectPath of runtimeManifest.inactiveJavaScriptPaths) {
    const response = await page.request.get(`/${projectPath}`);
    expect(response.status(), `inactive JavaScript must stay sealed: ${projectPath}`).toBe(404);
  }
});

test('mobile can switch between itinerary and map views', async ({ page, isMobile }) => {
  test.skip(!isMobile, 'mobile-only layout behavior');
  await installMockAMap(page);

  await page.goto('/', { waitUntil: 'commit' });

  await expect(page.locator('.sidebar')).toBeVisible();
  await expect(page.locator('.map-container')).toBeHidden();
  await expect(page.locator('#status-panel')).toBeAttached();
  await expect(page.locator('#status-panel')).toHaveAttribute('aria-live', 'polite');

  await page.getByRole('button', { name: 'Day 2' }).click();
  const selectedCard = page.getByRole('article', { name: '在地图上查看人大通州校区转转' });
  await selectedCard.click();
  const listScrollTop = await page
    .locator('.itinerary-list')
    .evaluate(element => element.scrollTop);
  await expect(selectedCard).toHaveAttribute('aria-current', 'true');

  await page.getByRole('tab', { name: '地图' }).click();
  await expect(page.locator('.map-container')).toBeVisible();
  await expect(page.locator('.sidebar')).toBeHidden();

  await page.getByRole('tab', { name: '行程', exact: true }).click();
  await expect(page.locator('.sidebar')).toBeVisible();
  await expect(page.getByRole('button', { name: 'Day 2' })).toHaveClass(/active/);
  await expect(selectedCard).toHaveAttribute('aria-current', 'true');
  await expect
    .poll(() => page.locator('.itinerary-list').evaluate(element => element.scrollTop))
    .toBe(listScrollTop);
  await expect
    .poll(() =>
      page.evaluate(
        () => document.documentElement.scrollWidth - document.documentElement.clientWidth
      )
    )
    .toBe(0);
});

test('desktop can create and rename a trip', async ({ page, isMobile }) => {
  test.skip(isMobile, 'desktop S1 path');
  await installMockAMap(page);

  await page.goto('/', { waitUntil: 'commit' });

  await page.getByRole('button', { name: '新建行程' }).click();
  await expect(page.getByRole('dialog', { name: '新建旅行路线' })).toBeVisible();
  await page.locator('.trip-title-input').fill('S1 新建桌面路线');
  await page.getByRole('button', { name: '确定' }).click();

  await expect(page.locator('#trip-title-text')).toHaveText('S1 新建桌面路线');

  await openTripMenu(page);
  await page.getByRole('button', { name: '修改名称' }).click();
  await expect(page.getByRole('dialog', { name: '修改旅行标题' })).toBeVisible();
  await page.locator('.trip-title-input').fill('S1 已重命名路线');
  await page.getByRole('button', { name: '保存' }).click();

  await expect(page.locator('#trip-title-text')).toHaveText('S1 已重命名路线');
  await expect(page.locator('#status-panel')).toContainText('旅行标题已更新');
});

test('workspace tabs support arrow wrap and Home End with retained focus', async ({ page }) => {
  await installMockAMap(page);
  await page.goto('/', { waitUntil: 'commit' });
  await page.getByRole('button', { name: '新建行程' }).click();
  await page.locator('.trip-title-input').fill('键盘行程');
  await page.getByRole('button', { name: '确定' }).click();
  const tabs = page.locator('[data-trip-id]');
  await expect(tabs).toHaveCount(2);
  await tabs.nth(1).focus();
  for (const [key, index] of [
    ['ArrowRight', 0],
    ['ArrowLeft', 1],
    ['Home', 0],
    ['End', 1]
  ]) {
    await page.keyboard.press(key);
    await expect(tabs.nth(index)).toBeFocused();
    await expect(tabs.nth(index)).toHaveAttribute('aria-selected', 'true');
    await expect(page.locator('#trip-title-text')).toHaveText(await tabs.nth(index).innerText());
    await expect(page.locator('body')).toHaveAttribute('data-mobile-view', 'list');
    await expect(page.locator('body')).not.toHaveAttribute('tabindex');
  }
});

test('desktop modal traps focus, isolates the background, and restores its trigger', async ({
  page,
  isMobile
}) => {
  test.skip(isMobile, 'desktop keyboard modal behavior');
  await installMockAMap(page);
  await page.goto('/', { waitUntil: 'commit' });

  const trigger = page.getByRole('button', { name: '新建行程' });
  await trigger.focus();
  await trigger.press('Enter');
  const dialog = page.getByRole('dialog', { name: '新建旅行路线' });
  await expect(dialog).toBeVisible();
  await expect(page.locator('.workspace-shell')).toHaveAttribute('inert', '');
  await expect(page.locator('.trip-title-input')).toBeFocused();

  await page.locator('.modal-submit').focus();
  await page.keyboard.press('Tab');
  await expect(page.locator('.modal-close')).toBeFocused();
  await page.keyboard.press('Shift+Tab');
  await expect(page.locator('.modal-submit')).toBeFocused();

  await page.keyboard.press('Escape');
  await expect(dialog).toBeHidden();
  await expect(trigger).toBeFocused();
  await expect(page.locator('body > :not(.modal-overlay)[inert]')).toHaveCount(0);
});

test('desktop can edit day, event, and route settings', async ({ page, isMobile }) => {
  await openSeededDesktop(page, isMobile);

  const dayGroup = page.locator('.day-group', { hasText: 'Day 1 · 抵达与散步' }).first();
  await dayGroup.locator('.day-title-main .day-edit-btn').click();
  await expect(page.getByRole('dialog', { name: '编辑这一天' })).toBeVisible();
  await page.locator('.day-title-input').fill('S1 桌面编辑日');
  await page.locator('.day-editor-modal .modal-submit').click();
  await expect(page.getByText('Day 1 · S1 桌面编辑日')).toBeVisible();

  const eventCard = page.locator('.card', { hasText: '住进老城酒店' }).first();
  await eventCard.locator('.event-add-time-btn').click();
  await expect(page.getByRole('dialog', { name: '编辑日程' })).toBeVisible();
  await page.locator('.editor-title-input').fill('S1 桌面编辑事件');
  await page.locator('.editor-note-input').fill('S1 桌面备注已保存');
  await page.getByRole('button', { name: '保存' }).click();

  await expect(page.getByText('S1 桌面编辑事件')).toBeVisible();
  await expect(page.getByText('S1 桌面备注已保存')).toBeVisible();

  await page.getByRole('button', { name: 'Day 1' }).click();
  await page.locator('.route-card').first().locator('.route-edit-btn').click({ force: true });
  await expect(page.getByRole('dialog', { name: '编辑路线' })).toBeVisible();
  await page.getByRole('radio', { name: '步行' }).click();
  await page.getByRole('button', { name: '保存' }).click();

  await expect(page.locator('.route-card').first()).toContainText('步行');
});

test('desktop keyboard activates itinerary and route map links', async ({ page, isMobile }) => {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('console', message => {
    if (message.type() === 'error') errors.push(message.text());
  });
  await openSeededDesktop(page, isMobile);
  await page.getByRole('button', { name: 'Day 1' }).click();
  const routeOptions = () =>
    page.evaluate(async () => {
      const { getAppState } = await import('/js/state.js');
      return [...getAppState().routeOverlays.values()].flatMap(entry =>
        entry.polylines.map(line => line.options)
      );
    });
  await expect.poll(async () => (await routeOptions()).length).toBe(1);
  expect((await routeOptions())[0]).toMatchObject({ showDir: true, strokeWeight: 7 });

  const eventCard = page.locator('.card', { hasText: '住进老城酒店' }).first();
  await eventCard.focus();
  await page.keyboard.press('Enter');
  await expect(eventCard).toHaveClass(/active/);
  await expect.poll(() => page.evaluate(() => window.__mockMap?.center)).toEqual([116.397, 39.908]);

  const routeCard = page.locator('.route-card').first();
  await routeCard.focus();
  await page.keyboard.press('Space');
  await expect.poll(() => page.evaluate(() => window.__mockMap?.center)).toEqual([116.401, 39.91]);
  expect((await routeOptions())[0]).toMatchObject({ showDir: true, strokeWeight: 9 });
  await page.getByRole('button', { name: '全部日期' }).click();
  await expect.poll(async () => (await routeOptions()).length).toBe(0);
  expect(errors).toEqual([]);
});

test('desktop can add a searched place to the itinerary', async ({ page, isMobile }) => {
  await openSeededDesktop(page, isMobile);
  await installMockAmapPlaceText(page);

  await page.getByRole('button', { name: 'Day 1' }).click();
  const dayGroup = page.locator('.day-group', { hasText: 'Day 1 · 抵达与散步' }).first();
  await dayGroup.locator('.day-add-btn').click();
  await expect(page.getByRole('dialog', { name: '搜索并添加地点' })).toBeVisible();

  await page.locator('.modal-search-input').fill('书店');
  await page.locator('.modal-search-btn').click();
  await expect(page.locator('.modal-result-item').first()).toContainText('S1 测试书店');
  await page.locator('.modal-result-item').first().click();

  await page.locator('.modal-event-title').fill('S1 新增搜索地点');
  await page.locator('.modal-event-form .modal-submit').click();

  await expect(page.getByText('S1 新增搜索地点')).toBeVisible();
});

test('desktop keeps a user-selected place when background geocoding returns late', async ({
  page,
  isMobile
}) => {
  test.skip(isMobile, 'desktop async ownership path');
  await installMockAMap(page);
  const workspace = JSON.parse(JSON.stringify(SEEDED_WORKSPACE));
  workspace.trips[0].locations.loc_hotel = {
    name: '旧坐标地点',
    query: '旧坐标地点',
    addr: '待解析地址',
    resolved: false
  };

  let releaseOldRequest;
  let markOldRequestStarted;
  const oldRequestStarted = new Promise(resolve => {
    markOldRequestStarted = resolve;
  });
  await page.route('**/_AMapService/v3/place/text**', async route => {
    const keyword = new URL(route.request().url()).searchParams.get('keywords') || '';
    if (keyword === '旧坐标地点') {
      markOldRequestStarted();
      await new Promise(resolve => {
        releaseOldRequest = resolve;
      });
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          status: '1',
          info: 'OK',
          pois: [
            {
              id: 'stale-geocode',
              name: '旧坐标地点',
              address: '不应覆盖用户选择的旧返回地址',
              location: '116.2,39.8'
            }
          ]
        })
      });
      return;
    }
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ status: '1', info: 'OK', pois: [buildMockBffPoi(keyword)] })
    });
  });

  await seedWorkspace(page, workspace);
  await page.goto('/', { waitUntil: 'domcontentloaded' });
  await oldRequestStarted;

  const eventCard = page.locator('.card', { hasText: '住进老城酒店' }).first();
  await eventCard.locator('.event-add-time-btn').click();
  await page.locator('.editor-location-change-btn').click();
  await page.locator('.editor-search-input').fill('书店');
  await page.locator('.editor-search-btn').click();
  await page.locator('.modal-result-item').first().click();
  await page.getByRole('button', { name: '保存' }).click();

  releaseOldRequest();
  await page.waitForTimeout(500);
  await eventCard.locator('.event-add-time-btn').click();
  await expect(page.locator('.editor-location-addr')).toHaveText('北京市东城区 S1 测试路 8 号');
});

test('desktop can export and import workspace JSON', async ({ page, isMobile }) => {
  await openSeededDesktop(page, isMobile);

  await openTripMenu(page);
  const downloadPromise = page.waitForEvent('download');
  await page.getByRole('button', { name: '导出工作区 JSON' }).click();
  const download = await downloadPromise;
  expect(download.suggestedFilename()).toMatch(
    /^travel-with-me-workspace-\d{4}-\d{2}-\d{2}\.json$/
  );

  await openTripMenu(page);
  const fileChooserPromise = page.waitForEvent('filechooser');
  await page.getByRole('button', { name: '导入工作区 JSON' }).click();
  const fileChooser = await fileChooserPromise;
  await fileChooser.setFiles({
    name: 's1-import-workspace.json',
    mimeType: 'application/json',
    buffer: Buffer.from(
      JSON.stringify({
        format: 'travel-with-me.workspace',
        formatVersion: 1,
        schemaVersion: 5,
        exportedAt: new Date().toISOString(),
        workspace: IMPORT_WORKSPACE
      })
    )
  });

  await expect(page.getByRole('dialog', { name: '导入工作区 JSON' })).toBeVisible();
  await expect(page.locator('.import-validation-result')).toHaveText('文件可导入');
  await expect(page.getByRole('button', { name: '保存恢复点并替换' })).toBeEnabled();
  await expect(page.locator('.import-trip-card')).toHaveCount(1);
  await expect(page.locator('#trip-title-text')).not.toHaveText('S1 导入路线');
  await page.getByRole('button', { name: '保存恢复点并替换' }).click();

  await expect(page.locator('#trip-title-text')).toHaveText('S1 导入路线');
  await expect(page.getByText('导入事件')).toBeVisible();
});

test('desktop can import an AI guide through the preview flow', async ({ page, isMobile }) => {
  await openSeededDesktop(page, isMobile);
  await installMockAmapPlaceText(page);
  await page.route('**/_ai/status', async route => {
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ available: true })
    });
  });
  await page.route('**/_ai/extract-guide', async route => {
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({
        guide_type: 'daily_itinerary',
        city: '北京',
        title_suggestion: 'S1 AI 导入路线',
        warnings: [],
        events: [
          {
            day: 1,
            place_name: '颐和园',
            note: '上午游览昆明湖和长廊',
            source_quote: '上午去颐和园'
          },
          {
            day: 1,
            place_name: '鼓楼',
            note: '傍晚看老城街区',
            source_quote: '傍晚去鼓楼'
          }
        ]
      })
    });
  });

  await page.getByRole('button', { name: '从攻略导入' }).click();
  await expect(page.getByRole('dialog', { name: '从攻略导入' })).toBeVisible();
  await expect(page.locator('.guide-import-city')).toBeFocused();
  await page.locator('.guide-import-city').fill('北京');
  await page.locator('.guide-import-textarea').fill('旅行'.repeat(2501));
  await expect(page.locator('.guide-import-error')).toBeVisible();
  await page
    .locator('.guide-import-textarea')
    .fill(
      '第一天上午去颐和园，从东宫门进入，沿着昆明湖和长廊慢慢逛。下午可以回到老城休息，傍晚去鼓楼附近看看街区和小店，晚上找一家附近餐厅吃饭。'
    );
  await expect(page.locator('.guide-import-error')).toBeHidden();
  await expect(page.getByLabel('攻略文字（50–5000 字）', { exact: true })).toBeVisible();
  await expect(page.locator('.guide-import-submit')).toBeEnabled();
  await page.locator('.guide-import-submit').click();

  await expect(page.getByRole('dialog', { name: '导入预览' })).toBeVisible({ timeout: 20_000 });
  await expect(page.locator('.guide-preview-title')).toBeFocused();
  await expect(page.locator('.workspace-shell')).toHaveAttribute('inert', '');
  await expect(page.locator('.modal-overlay')).toHaveCount(1);
  await expect(page.locator('.guide-preview-event')).toHaveCount(2);

  const previewEvents = page.locator('.guide-preview-event');
  await previewEvents.nth(0).locator('.guide-preview-event-title-input').fill('S2 改名颐和园');
  await previewEvents.nth(0).locator('.guide-preview-event-note-input').fill('S2 预览备注已修正');
  await previewEvents.nth(0).locator('.guide-preview-action-toggle').click();
  await page.getByRole('button', { name: '更换地点', exact: true }).click();
  await page.locator('.guide-preview-search-input').fill('测试书店');
  await page.locator('.guide-preview-search-btn').click();
  await page.locator('.guide-preview-place-result').first().click();
  await expect(previewEvents.nth(0)).toContainText('S1 测试路 8 号');
  await previewEvents.nth(1).locator('.guide-preview-action-toggle').click();
  await page.keyboard.press('Escape');
  await expect(page.getByRole('dialog', { name: '导入预览' })).toBeVisible();
  await previewEvents.nth(1).locator('.guide-preview-action-toggle').click();
  await expect(previewEvents.nth(1).locator('.guide-preview-action-menu')).toBeVisible();
  await previewEvents.nth(1).locator('.guide-preview-day-select').selectOption('2');
  await page.locator('.guide-preview-event').nth(1).locator('.guide-preview-action-toggle').click();
  await page
    .locator('.guide-preview-event')
    .nth(1)
    .locator('.guide-preview-time-slot-select')
    .selectOption('evening');

  await page.locator('.guide-preview-confirm').click();

  await expect(page.locator('#trip-title-text')).toHaveText('S1 AI 导入路线');
  await expect(page.getByText('S2 改名颐和园')).toBeVisible();
  await expect(page.getByText('S2 预览备注已修正')).toBeVisible();
  await expect(page.locator('.card', { hasText: '鼓楼' })).toBeVisible();
  await page.getByRole('button', { name: 'Day 2' }).click();
  await expect(page.getByText('晚上')).toBeVisible();
});

test('AI preview fallback search stays scoped to the draft city', async ({ page, isMobile }) => {
  test.skip(isMobile, 'desktop AI preview search path');
  await installMockAMap(page);
  await page.addInitScript(() => {
    const originalLoad = window.AMapLoader.load;
    window.AMapLoader.load = async () => {
      const AMap = await originalLoad();
      AMap.PlaceSearch = class {
        search(_keyword, callback) {
          callback('no_data', { info: 'NO_DATA', poiList: { pois: [] } });
        }
        searchNearBy(_keyword, _center, _radius, callback) {
          callback('no_data', { info: 'NO_DATA', poiList: { pois: [] } });
        }
      };
      AMap.Geocoder = class {
        getLocation(_keyword, callback) {
          callback('no_data', { info: 'NO_DATA', geocodes: [] });
        }
      };
      return AMap;
    };
  });
  await seedWorkspace(page, SEEDED_WORKSPACE);
  let fallbackSearchCity = null;
  await page.route('**/_AMapService/**', async route => {
    const url = new URL(route.request().url());
    const keyword = url.searchParams.get('keywords') || '';
    if (url.pathname.endsWith('/v3/place/text') && keyword === '人工选择') {
      fallbackSearchCity = url.searchParams.get('city');
      await route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({
          status: '1',
          info: 'OK',
          pois: [
            {
              id: 'manual-shanghai',
              name: '人工选择地点',
              address: '上海市黄浦区测试路 1 号',
              cityname: '上海市',
              location: '121.49,31.23'
            }
          ]
        })
      });
      return;
    }
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ status: '0', info: 'NO_DATA', pois: [], geocodes: [] })
    });
  });
  await page.route('**/_ai/status', route =>
    route.fulfill({ status: 200, contentType: 'application/json', body: '{"available":true}' })
  );
  await page.route('**/_ai/extract-guide', route =>
    route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({
        guide_type: 'daily_itinerary',
        city: '上海',
        title_suggestion: '上海手动匹配',
        warnings: [],
        events: [{ day: 1, place_name: '待匹配地点', note: '', source_quote: '' }]
      })
    })
  );
  await page.goto('/', { waitUntil: 'domcontentloaded' });

  await page.getByRole('button', { name: '从攻略导入' }).click();
  await page.locator('.guide-import-city').fill('上海');
  await page
    .locator('.guide-import-textarea')
    .fill(
      '这是一段用于验证上海行程地点匹配范围的中文旅行攻略文字，包含足够长度的信息以进入预览流程，并允许用户手动修正未匹配地点。'
    );
  await page.locator('.guide-import-submit').click();
  await expect(page.getByRole('dialog', { name: '导入预览' })).toBeVisible();
  await expect(page.locator('.guide-preview-event')).toHaveClass(/unmatched/);
  await page.locator('.guide-preview-action-toggle').click();
  await page.locator('.guide-preview-search-toggle').click();
  await page.locator('.guide-preview-search-input').fill('人工选择');
  await page.locator('.guide-preview-search-btn').click();
  await expect(page.locator('.guide-preview-place-result')).toContainText('人工选择地点');
  expect(fallbackSearchCity).toBe('上海');
});

test('desktop can enter and exit nonblank 3D map view @archived-3d', async ({ page, isMobile }) => {
  test.setTimeout(60_000);
  await openSeededDesktop(page, isMobile);

  await page.route('**/_elevation**', async route => {
    const url = new URL(route.request().url());
    const count =
      (url.searchParams.get('latitude') || '').split(',').filter(Boolean).length || 1600;
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify({ elevation: Array.from({ length: count }, (_, i) => 40 + (i % 8)) })
    });
  });

  await expect(page.locator('#map-3d-toggle')).toBeVisible();
  await enter3DFrom2DSelection(page);

  await expect(page.locator('#map-3d canvas')).toBeVisible({ timeout: 30_000 });
  await expect(page.locator('#map-3d-toggle')).toContainText('2D');
  await expect(page.locator('#map-3d')).toHaveAttribute(
    'data-work-area-source',
    'selected-2d-point'
  );
  await expect(page.locator('#map-3d')).toHaveAttribute('data-work-area-span-meters', /^\d+$/);
  await expect(page.locator('#map-3d')).toHaveAttribute(
    'data-terrain-mode',
    /citywalk|micro-street/
  );
  await expect(page.locator('#map-3d')).toHaveAttribute(
    'data-terrain-confidence',
    /sampled|low-relief|flat-fallback/
  );
  await expect(page.locator('#map-3d')).toHaveAttribute('data-elevation-range', /^\d+$/);
  await expect(page.locator('.terrain-insight-panel')).toBeVisible();
  await expect(page.locator('#map-3d')).toHaveAttribute('data-annotation-count', '1');
  await page.locator('#map-3d canvas').click({ position: { x: 360, y: 260 } });
  await expect(page.getByRole('dialog', { name: '添加 3D 标记' })).toBeVisible({
    timeout: 10_000
  });
  await page.locator('.annotation-type-input').selectOption('risk');
  await page.locator('.annotation-title-input').fill('坡道路口');
  await page.getByRole('button', { name: '保存' }).click();
  await expect(page.locator('#map-3d')).toHaveAttribute('data-annotation-count', '2');
  await expect
    .poll(async () =>
      page.locator('#map-3d canvas').evaluate(canvas => {
        const gl = canvas.getContext('webgl2') || canvas.getContext('webgl');
        if (!gl) return 0;
        let drawnSamples = 0;
        const pixel = new Uint8Array(4);
        const samples = [
          [0.5, 0.5],
          [0.34, 0.44],
          [0.66, 0.44],
          [0.42, 0.62],
          [0.58, 0.62]
        ];
        for (const [xRatio, yRatio] of samples) {
          gl.readPixels(
            Math.floor(canvas.width * xRatio),
            Math.floor(canvas.height * yRatio),
            1,
            1,
            gl.RGBA,
            gl.UNSIGNED_BYTE,
            pixel
          );
          if (pixel[3] > 0) drawnSamples += 1;
        }
        return drawnSamples;
      })
    )
    .toBeGreaterThan(3);

  await page.locator('#map-3d-toggle').click();
  await expect(page.locator('#map-3d')).toBeHidden({ timeout: 15_000 });
});

test('desktop 3D anchors empty off-route selections to location context @archived-3d', async ({
  page,
  isMobile
}) => {
  test.setTimeout(60_000);
  await openSeededDesktop(page, isMobile);

  await enter3DFrom2DSelection(page, [116.6, 39.9]);

  await expect(page.locator('#map-3d canvas')).toBeVisible({ timeout: 30_000 });
  await expect(page.locator('#map-3d')).toHaveAttribute(
    'data-work-area-source',
    'selected-2d-point'
  );
  await expect(page.locator('#map-3d')).toHaveAttribute('data-work-area-anchor-adjusted', 'true');
  await expect(page.locator('#map-3d')).toHaveAttribute('data-work-area-anchor-type', 'location');
  await expect(page.locator('#map-3d')).toHaveAttribute(
    'data-work-area-anchor-distance-meters',
    /^[1-9]\d*$/
  );
  await expect
    .poll(
      async () =>
        page.evaluate(() => ({
          phase: window.__threeDebug__?.phase,
          passed: window.__threeDebug__?.quality?.passed,
          anchorAdjusted: window.__threeDebug__?.workArea?.anchorAdjusted,
          anchorType: window.__threeDebug__?.workArea?.anchorType,
          routeSegments: window.__threeDebug__?.counts?.routeSegments || 0,
          buildingMassings: window.__threeDebug__?.counts?.buildingMassings || 0
        })),
      { timeout: 15_000 }
    )
    .toMatchObject({
      phase: 'steady',
      passed: true,
      anchorAdjusted: true,
      anchorType: 'location'
    });

  const debug = await page.evaluate(() => window.__threeDebug__ || {});
  expect(debug.counts?.buildingMassings || 0).toBeGreaterThan(0);
});

test('desktop 3D renders attributable water, roads, and deck-first bridges @archived-3d', async ({
  page,
  isMobile
}) => {
  test.setTimeout(75_000);
  await openSeededDesktop(page, isMobile, { workspace: createGeoAssetWorkspace() });

  await page.getByRole('button', { name: 'Day 1' }).click();
  await enter3DFrom2DSelection(page);

  await expect(page.locator('#map-3d canvas')).toBeVisible({ timeout: 30_000 });
  await expect(page.locator('#map-3d')).toHaveAttribute('data-water-carve-count', '1');
  await expect(page.locator('#map-3d')).toHaveAttribute('data-waterway-count', '1');
  await expect(page.locator('#map-3d')).toHaveAttribute('data-road-count', '1');
  await expect(page.locator('#map-3d')).toHaveAttribute('data-bridge-count', '1');

  await expect
    .poll(async () =>
      page.evaluate(() => {
        const debug = window.__threeDebug__ || {};
        return {
          waterwayCount: debug.geoAssetCounts?.waterways || 0,
          roadCount: debug.geoAssetCounts?.roads || 0,
          bridgeCount: debug.geoAssetCounts?.bridges || 0,
          waterMeshes: debug.counts?.waterMeshes || 0,
          roadMeshes: debug.counts?.roadMeshes || 0,
          bridgeDecks: debug.counts?.bridgeDecks || 0,
          bridgePiers: debug.counts?.bridgePiers || 0,
          providers: debug.provenance?.providers || []
        };
      })
    )
    .toMatchObject({
      waterwayCount: 1,
      roadCount: 1,
      bridgeCount: 1,
      waterMeshes: 1,
      roadMeshes: 1,
      bridgeDecks: 1,
      bridgePiers: 0
    });
  const geoDebug = await page.evaluate(() => window.__threeDebug__ || {});
  expect(geoDebug.provenance?.providers || []).toContain('test-open-data');
});

test('desktop 3D camera supports unlocked WASD translation with terrain y clamp @archived-3d', async ({
  page,
  isMobile
}) => {
  test.setTimeout(75_000);
  await openSeededDesktop(page, isMobile);

  await page.getByRole('button', { name: 'Day 1' }).click();
  await enter3DFrom2DSelection(page);

  await expect(page.locator('#map-3d canvas')).toBeVisible({ timeout: 30_000 });
  await expect
    .poll(async () => page.evaluate(() => window.__threeDebug__?.phase), { timeout: 15_000 })
    .toBe('steady');

  const before = await page.evaluate(() => window.__threeDebug__?.camera);
  const metrics = await page.evaluate(() => window.__threeDebug__?.geometryMetrics || {});
  expect(metrics.routeClearanceP95Meters).toBeGreaterThan(0);
  expect(metrics.routeClearanceP95Meters).toBeLessThanOrEqual(0.3);
  expect(metrics.buildingBaseTerrainErrorP95Meters).toBeLessThanOrEqual(0.25);

  await page.keyboard.down('KeyW');
  await page.waitForTimeout(350);
  await page.keyboard.up('KeyW');
  const afterForward = await page.evaluate(() => window.__threeDebug__?.camera);

  expect(afterForward.position.x).not.toBe(before.position.x);
  expect(afterForward.position.z).not.toBe(before.position.z);
  expect(afterForward.clearance).toBeGreaterThanOrEqual(afterForward.minClearance);
  expect(afterForward.clearance).toBeLessThanOrEqual(afterForward.maxClearance);

  await page.keyboard.down('KeyD');
  await page.waitForTimeout(350);
  await page.keyboard.up('KeyD');
  const afterRight = await page.evaluate(() => window.__threeDebug__?.camera);

  expect(afterRight.position.x).not.toBe(afterForward.position.x);
  expect(afterRight.position.z).not.toBe(afterForward.position.z);
  expect(afterRight.clearance).toBeGreaterThanOrEqual(afterRight.minClearance);
  expect(afterRight.clearance).toBeLessThanOrEqual(afterRight.maxClearance);
});

test('desktop falls back to local 2D map when AMap JS SDK fails', async ({ page, isMobile }) => {
  test.setTimeout(60_000);
  await openSeededDesktop(page, isMobile, {
    mockAMap: false,
    forceAmapFailure: true,
    blockAmapLoader: true
  });

  await expect(page.locator('#map')).toHaveAttribute('data-map-provider', 'local-fallback', {
    timeout: 20_000
  });
  await expect(page.locator('#status-panel')).toContainText(/本地 2D|已完成|路线/);
  await expect(page.locator('.fallback-map')).toBeVisible();
});

test('desktop 3D stays open after 60 seconds idle @archived-3d', async ({ page, isMobile }) => {
  test.setTimeout(110_000);
  await openSeededDesktop(page, isMobile);

  await page.getByRole('button', { name: 'Day 1' }).click();
  await enter3DFrom2DSelection(page);

  await expect(page.locator('#map-3d canvas')).toBeVisible({ timeout: 30_000 });
  await expect(page.locator('#map-3d-toggle')).toContainText('2D');
  await expect
    .poll(async () => page.evaluate(() => window.__threeDebug__?.phase), { timeout: 15_000 })
    .toBe('steady');

  await page.waitForTimeout(61_000);

  await expect(page.locator('#map-3d')).toBeVisible();
  await expect(page.locator('#map-3d-toggle')).toContainText('2D');
  await expect
    .poll(async () => page.evaluate(() => window.__threeDebug__?.phase), { timeout: 15_000 })
    .toBe('steady');
});

test('desktop can open share image preview from seeded trip', async ({ page, isMobile }) => {
  await openSeededDesktop(page, isMobile);

  await page.getByRole('button', { name: '分享长图' }).click();
  await expect(page.getByRole('dialog', { name: '分享长图' })).toBeVisible({ timeout: 15_000 });
  await expect(page.locator('.share-modal .modal-close')).toBeFocused();
  await expect(page.locator('.share-image-preview img')).toHaveAttribute('src', /^data:image\/png/);
  await expect(page.locator('.share-include-notes')).toBeChecked();
  await expect(page.locator('.share-include-routes')).not.toBeChecked();
  await expect(page.locator('.share-include-unscheduled')).not.toBeChecked();
  await expect(page.locator('.share-include-annotations')).toHaveCount(0);

  const firstSrc = await page.locator('.share-image-preview img').getAttribute('src');
  await page.locator('.share-include-notes').uncheck();
  await expect(page.locator('.share-image-loading')).toBeHidden({ timeout: 15_000 });
  await expect(page.locator('.share-image-preview img')).not.toHaveAttribute('src', firstSrc || '');

  const secondSrc = await page.locator('.share-image-preview img').getAttribute('src');
  await page.locator('.share-include-unscheduled').check();
  await expect(page.locator('.share-image-loading')).toBeHidden({ timeout: 15_000 });
  await expect(page.locator('.share-image-preview img')).not.toHaveAttribute(
    'src',
    secondSrc || ''
  );
  await expect(page.getByRole('button', { name: '下载长图' })).toBeVisible();
  await page.locator('.share-modal .modal-close').click();
  await expect(page.getByRole('button', { name: '分享长图' })).toBeFocused();
});
