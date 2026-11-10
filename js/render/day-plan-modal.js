// Inline day assessment. The historical filename is retained in the 2D manifest.
import { escapeHTML } from '../utils.js';
import { reconcilePlan, evaluateDayPlan, formatPlanRange, shortenVisits } from '../day-plan.js';
import { ROUTE_MODE_OPTIONS } from '../route-config.js';

const sessions = new Map();
export function cancelDayPlanSessions() {
  for (const session of sessions.values()) {
    session.sequence++;
    session.busy = false;
    session.preview = null;
    session.exitCard?.remove();
    session.exitCard = null;
  }
}

export function requestDayPlanExit(dayId, onExit) {
  const group = document.querySelector(`.day-group[data-day-id="${CSS.escape(dayId)}"]`);
  group._planSession.requestExit(onExit);
}
const clock = minute =>
  minute == null
    ? ''
    : `${String(Math.floor((minute % 1440) / 60)).padStart(2, '0')}:${String(minute % 60).padStart(2, '0')}`;
const readClock = value =>
  value ? value.split(':').reduce((h, m) => Number(h) * 60 + Number(m)) : null;
const number = value => (value === '' ? null : Number(value));
const modeOptions = mode =>
  '<option value="">待确认</option>' +
  ROUTE_MODE_OPTIONS.map(
    o => `<option value="${o.id}" ${o.id === mode ? 'selected' : ''}>${o.label}</option>`
  ).join('');
const stamp = estimate =>
  estimate
    ? `历史估计 ${Math.ceil(estimate.seconds / 60)} 分钟 · 获取于 ${new Date(estimate.fetchedAt).toLocaleString()}`
    : '尚无可用于评估的真实耗时';

export function mountDayPlan(group, day, locations, handlers, ownerKey) {
  const key = ownerKey + '/' + day.id;
  if (!sessions.has(key))
    sessions.set(key, {
      draft: null,
      preview: null,
      undo: null,
      busy: false,
      sequence: 0,
      notice: ''
    });
  const session = sessions.get(key);
  session.preview = null;
  if (session.undo) {
    const patch = session.undo;
    const value =
      patch.type === 'visit'
        ? day.events.find(e => e.id === patch.id)?.visit
        : day.plan.legs.find(x => x.from === patch.from && x.to === patch.to);
    if (
      !value ||
      (patch.type === 'visit'
        ? value.min !== patch.after.min || value.max !== patch.after.max
        : value.mode !== patch.after.mode ||
          value.transitPreference !== patch.after.transitPreference)
    )
      session.undo = null;
  }
  session.root = group;
  session.locations = locations;
  group._planSession = session;
  const form = group.querySelector('.plan-form');
  const view = session.draft ? mergeDraft(day, session.draft) : day;
  const plan = reconcilePlan(view, view.plan);
  session.step ??= 1;
  session.activeEvent = Math.max(0, Math.min(session.activeEvent || 0, view.events.length - 1));
  const options = selected =>
    '<option value="">请选择</option>' +
    Object.entries(locations)
      .map(
        ([id, loc]) =>
          `<option value="${escapeHTML(id)}" ${id === selected ? 'selected' : ''}>${escapeHTML(loc.name)}</option>`
      )
      .join('');
  const collapse = content =>
    `<div class="collapse-grid"><div class="collapse-content">${content}</div></div>`;
  group
    .querySelector('.day-title')
    .insertAdjacentHTML(
      'beforeend',
      `<span class="plan-count">${view.events.length}个活动 · ${plan.legs.length}段连接</span>`
    );
  form.innerHTML = `
    <nav class="plan-stepper" aria-label="时间评估步骤">${['设置当天', '安排停留', '确认交通', '查看评估'].map((label, i) => `<button type="button" class="plan-step" data-step="${i + 1}"><span>${i + 1}</span>${label}</button>`).join('')}</nav>
    <div class="plan-scroll">
      <section class="plan-panel" data-panel="1" aria-label="设置当天">
        <div class="plan-settings">
          <div class="plan-grid">
            <label>出发地点<select name="startLocation">${options(plan.start.locationId)}</select></label>
            <label>出发时间<input name="startTime" type="time" value="${clock(plan.start.minute)}"></label>
            <label>结束地点<select name="endLocation">${options(plan.end.locationId)}</select></label>
            <label>希望抵达时间<input name="endTime" type="time" value="${clock(plan.end.minute)}"></label>
          </div>
          <details class="plan-date"><summary>旅行日期与跨天设置</summary>${collapse(`<div class="plan-grid"><label>旅行日期<input name="date" type="date" value="${escapeHTML(plan.travelDate || '')}"></label><label class="plan-checkbox"><input name="nextDay" type="checkbox" ${plan.end.minute >= 1440 ? 'checked' : ''}>次日结束</label></div><button type="button" class="text-button plan-search-endpoint">搜索新的起讫地点</button>`)}</details>
        </div>
      </section>
      <section class="plan-panel" data-panel="2" aria-label="安排停留">
        <details class="plan-mobile-picker"><summary>查看全部${view.events.length}个活动</summary>${collapse(view.events.map((event, i) => `<button type="button" class="text-button" data-pick-event="${i}">${i + 1}. ${escapeHTML(event.title)}</button>`).join(''))}</details>
        <div class="plan-stops">${view.events
          .map((event, i) => {
            const range = event.visit && event.visit.min !== event.visit.max;
            return `<details name="plan-stays" class="plan-event card plan-stop" data-event="${escapeHTML(event.id)}" ${i === session.activeEvent ? 'open' : ''}>
            <summary><span class="plan-stop-index">${i + 1}.</span><strong>${escapeHTML(event.title)}</strong><span class="plan-stay-summary"></span></summary>
            ${collapse(`<label class="plan-duration">停留时长<span><input name="duration" aria-label="停留时长（分钟）" type="number" min="0" step="1" value="${event.visit?.min ?? ''}">分钟</span></label>
              <details class="plan-range" ${range ? 'open' : ''}><summary>改用停留区间</summary>${collapse(`<div class="plan-grid"><label>最短（分钟）<input name="min" type="number" min="0" step="1" value="${event.visit?.min ?? ''}"></label><label>最长（分钟）<input name="max" type="number" min="0" step="1" value="${event.visit?.max ?? ''}"></label></div>`)}</details>
              <details class="plan-booking" ${event.fixedStart != null ? 'open' : ''}><summary>预约与固定时间</summary>${collapse(`<label class="plan-checkbox"><input name="fixedConfirmed" type="checkbox" ${event.fixedStart != null ? 'checked' : ''}>已确认预约</label><div class="plan-grid"><label>预约开始时间<input name="fixed" type="time" value="${clock(event.fixedStart ?? event.sourceFacts?.fixedCandidate)}"></label><label class="plan-checkbox"><input name="fixedNext" type="checkbox" ${event.fixedStart >= 1440 ? 'checked' : ''}>次日预约</label></div>`)}</details>
              ${event.sourceFacts?.quote || event.sourceQuote ? `<details class="plan-source"><summary>查看原文</summary>${collapse(`<p>${escapeHTML(event.sourceFacts?.quote || event.sourceQuote)}</p>`)}</details>` : ''}`)}
          </details>`;
          })
          .join('')}</div>
        <button type="button" class="text-button plan-mobile-next-stop"></button>
      </section>
      <section class="plan-panel" data-panel="3" aria-label="确认交通">
        <div class="plan-traffic-toolbar"><details class="plan-batch-options"><summary>统一设置交通</summary>${collapse(`<label>补充缺失交通<select class="plan-batch"><option value="">不修改</option>${ROUTE_MODE_OPTIONS.map(o => `<option value="${o.id}">${o.label}</option>`).join('')}</select></label>`)}</details></div>
        <div class="plan-route-status" role="status"></div>
        <div class="plan-legs">${plan.legs
          .map((leg, i) => {
            const name = (id, locationId) =>
              view.events.find(e => e.id === id)?.title ||
              locations[locationId]?.name ||
              '待选地点';
            return `<div class="plan-leg card" data-leg="${i}" aria-label="路段${i + 1}">
            <div class="plan-leg-main"><span class="plan-leg-name" data-from="${escapeHTML(leg.from)}">${escapeHTML(name(leg.from, leg.fromLocationId))}</span><span aria-hidden="true">→</span><span class="plan-leg-name" data-to="${escapeHTML(leg.to)}">${escapeHTML(name(leg.to, leg.toLocationId))}</span><select name="mode" aria-label="路段${i + 1}交通方式">${modeOptions(leg.mode)}</select></div>
            ${leg.transitPreference === 'subway' ? '<label class="plan-checkbox"><input name="acceptTransit" type="checkbox">接受公共交通替代地铁</label>' : ''}
            <span class="plan-route-source"></span>
            <details class="plan-compare-options"><summary>查看依据与比较方式</summary>${collapse(`<span class="plan-route-history"></span><label>比较交通<select name="compareMode" aria-label="路段${i + 1}比较方式">${modeOptions(leg.mode)}</select></label><button type="button" class="text-button plan-compare" data-index="${i}">预览所选方式</button>`)}</details>
          </div>`;
          })
          .join('')}</div>
        <details class="plan-local-legs" hidden><summary></summary>${collapse('<div class="plan-local-list"></div>')}</details>
        <button type="button" class="text-button plan-show-prefix" hidden>查看已计算前段</button>
      </section>
      <section class="plan-panel" data-panel="4" aria-label="查看评估">
        <div class="plan-results-slot"></div>
        <details class="plan-suggestions"><summary>查看调整建议</summary>${collapse(
          `${day.events
            .filter(e => e.visit?.max > e.visit?.min)
            .map(
              event =>
                `<button type="button" class="text-button plan-short" data-id="${escapeHTML(event.id)}">预览「${escapeHTML(event.title)}」按较短停留安排</button>`
            )
            .join(
              ''
            )}<p class="plan-preview"></p><button type="button" class="text-button plan-apply">采用建议</button>`
        )}</details>
        <button type="button" class="text-button plan-undo">撤销最近采用</button>
      </section>
    </div>
    <div class="plan-actions-slot"><p class="plan-message" role="status"></p><div class="plan-actions"><button type="button" class="text-button plan-back"></button><button type="button" class="modal-submit plan-next"></button><button type="button" class="modal-submit plan-calculate">保存设置并计算</button><button type="button" class="text-button plan-cancel">取消查询</button></div><div class="plan-save-recovery" hidden><button type="button" class="text-button plan-retry">重试保存</button><button type="button" class="text-button plan-export">导出JSON备份</button></div></div>`;
  const current = () => handlers.getDay();
  const notify = text => {
    session.notice = text;
    refreshDayPlan(current());
  };
  const cancel = () => {
    session.sequence++;
    session.busy = false;
    handlers.onCancel();
  };
  const read = (validate = true) => {
    if (validate && !form.checkValidity()) {
      const invalid = form.querySelector(':invalid');
      session.showStep(Number(invalid.closest('[data-panel]').dataset.panel));
      invalid.closest('.plan-event')?.setAttribute('open', '');
      form.reportValidity();
      return null;
    }
    const next = structuredClone(current());
    next.plan = {
      ...next.plan,
      travelDate: form.elements.date.value || null,
      start: {
        locationId: form.elements.startLocation.value || null,
        minute: readClock(form.elements.startTime.value)
      },
      end: {
        locationId: form.elements.endLocation.value || null,
        minute: readClock(form.elements.endTime.value)
      }
    };
    if (next.plan.end.minute != null && form.elements.nextDay.checked) next.plan.end.minute += 1440;
    if (
      validate &&
      next.plan.start.minute != null &&
      next.plan.end.minute != null &&
      next.plan.end.minute <= next.plan.start.minute
    ) {
      notify('结束须晚于出发，跨午夜请勾选次日。');
      return null;
    }
    for (const field of form.querySelectorAll('[data-event]')) {
      const event = next.events.find(e => e.id === field.dataset.event);
      const isRange = field.querySelector('.plan-range').open;
      const min = number(field.querySelector(isRange ? '[name=min]' : '[name=duration]').value),
        max = number(field.querySelector(isRange ? '[name=max]' : '[name=duration]').value);
      if (validate && min != null && max != null && max < min) {
        notify('最长停留不能小于最短停留。');
        return null;
      }
      event.visit =
        min == null && max == null
          ? null
          : {
              min,
              max,
              source:
                event.visit?.min === min && event.visit?.max === max ? event.visit.source : 'user'
            };
      const fixed = readClock(field.querySelector('[name=fixed]').value);
      event.fixedStart =
        field.querySelector('[name=fixedConfirmed]').checked && fixed != null
          ? fixed + (field.querySelector('[name=fixedNext]').checked ? 1440 : 0)
          : null;
    }
    next.plan.legs = next.plan.legs.map((leg, i) => {
      const field = form.querySelector(`[data-leg="${i}"]`);
      const mode = field.querySelector('[name=mode]').value || null;
      const preference =
        mode !== 'transit' || field.querySelector('[name=acceptTransit]')?.checked
          ? null
          : leg.transitPreference;
      const unchanged = mode === leg.mode && preference === leg.transitPreference;
      return {
        ...leg,
        mode,
        transitPreference: preference,
        modeSource: mode === leg.mode ? leg.modeSource : 'user',
        estimate: unchanged ? leg.estimate : null,
        previousEstimate: unchanged
          ? leg.previousEstimate
          : leg.estimate?.status === 'real'
            ? leg.estimate
            : leg.previousEstimate,
        queryState: unchanged ? leg.queryState : 'changed'
      };
    });
    next.plan = reconcilePlan(next, next.plan);
    return next;
  };
  const store = async next => {
    session.draft = null;
    session.preview = null;
    const sequence = session.sequence;
    const result = await handlers.onSave(next);
    session.storageFailed = !result.ok;
    if (sequence !== session.sequence) return result.ok;
    notify(result.ok ? '' : '保存失败；修改仅在当前页面有效，请重试或导出JSON备份。');
    return result.ok;
  };
  session.showStep = (step, focus = false) => {
    session.exitCard?.remove();
    session.exitCard = null;
    session.step = step;
    form.querySelectorAll('[data-panel]').forEach(panel => {
      panel.hidden = Number(panel.dataset.panel) !== step;
    });
    form.querySelectorAll('.plan-step').forEach(button => {
      button.setAttribute('aria-current', Number(button.dataset.step) === step ? 'step' : 'false');
    });
    form.querySelector('.plan-scroll').scrollTop = 0;
    refreshDayPlan(current());
    if (focus) form.querySelector(`.plan-step[data-step="${step}"]`).focus({ preventScroll: true });
  };
  const showEvent = index => {
    session.activeEvent = index;
    form.querySelectorAll('.plan-stop').forEach((card, i) => {
      card.open = i === index;
    });
    form.querySelector('.plan-mobile-picker').open = false;
    refreshDayPlan(current());
  };
  session.findMissing = () => {
    const next = read(false);
    if (
      !next.plan.start.locationId ||
      !next.plan.end.locationId ||
      next.plan.start.minute == null ||
      next.plan.end.minute == null
    ) {
      session.showStep(1);
      [
        ...form.querySelectorAll(
          '[data-panel="1"] input:not([type=checkbox]),[data-panel="1"] select'
        )
      ]
        .find(el => !el.value)
        ?.focus();
      return;
    }
    const index = next.events.findIndex(
      e => !e.visit || e.visit.min == null || e.visit.max == null || e.visit.max < e.visit.min
    );
    if (index >= 0) {
      session.showStep(2);
      showEvent(index);
      form.querySelectorAll('.plan-stop')[index].querySelector('input').focus();
    } else {
      session.showStep(3);
      const i = next.plan.legs.findIndex(
        leg => !leg.mode || !leg.estimate || leg.queryState === 'failed'
      );
      form.querySelector(`[data-leg="${Math.max(0, i)}"] [name=mode]`).focus();
    }
  };
  const mobile = () => window.matchMedia('(max-width: 767px)').matches;
  form
    .querySelectorAll('.plan-step')
    .forEach(button =>
      button.addEventListener('click', () => session.showStep(Number(button.dataset.step)))
    );
  form.querySelector('.plan-back').addEventListener('click', () => {
    if (session.step === 1) document.getElementById('assess-trip-btn').click();
    else if (session.step === 2 && mobile() && session.activeEvent > 0)
      showEvent(session.activeEvent - 1);
    else session.showStep(session.step === 4 ? 2 : session.step - 1);
  });
  form.querySelector('.plan-next').addEventListener('click', () => {
    if (session.step === 4) document.getElementById('assess-trip-btn').click();
    else if (session.step === 2 && mobile() && session.activeEvent < view.events.length - 1)
      showEvent(session.activeEvent + 1);
    else session.showStep(session.step === 1 && !view.events.length ? 3 : session.step + 1);
  });
  form
    .querySelectorAll('[data-pick-event]')
    .forEach(button =>
      button.addEventListener('click', () => showEvent(Number(button.dataset.pickEvent)))
    );
  form
    .querySelector('.plan-mobile-next-stop')
    .addEventListener('click', () => showEvent(session.activeEvent + 1));
  form.querySelector('.plan-show-prefix').addEventListener('click', () => session.showStep(4));
  form.querySelectorAll('.plan-stop').forEach((card, index) => {
    card.querySelector('summary').addEventListener('click', event => {
      session.activeEvent = index;
      if (mobile() && card.open) event.preventDefault();
    });
    card.addEventListener('toggle', () => {
      if (!card.open || !card.isConnected) return;
      session.activeEvent = index;
      form.querySelectorAll('.plan-stop').forEach(other => {
        if (other !== card) other.open = false;
      });
      refreshDayPlan(current());
    });
    card.querySelector('.plan-range').addEventListener('toggle', () => {
      card.querySelector('.plan-duration').hidden = card.querySelector('.plan-range').open;
    });
    card.querySelector('[name=duration]').addEventListener('input', event => {
      card.querySelector('[name=min]').value = event.target.value;
      card.querySelector('[name=max]').value = event.target.value;
    });
  });
  session.requestExit = (onExit, error = '') => {
    if (session.exitCard?.isConnected) {
      session.exitCard.focus({ preventScroll: true });
      return;
    }
    cancel();
    const scroller = form.querySelector('.plan-scroll');
    const viewport = scroller.getBoundingClientRect();
    const visibleTop = Math.max(
      viewport.top,
      group.querySelector('.day-title').getBoundingClientRect().bottom
    );
    const candidates = [
      ...form.querySelectorAll(
        '.plan-panel:not([hidden]) .plan-settings, .plan-panel:not([hidden]) .plan-results, .plan-panel:not([hidden]) .card'
      )
    ]
      .map(el => ({ el, rect: el.getBoundingClientRect() }))
      .filter(({ rect }) => rect.bottom > visibleTop && rect.top < viewport.bottom)
      .sort((a, b) => Math.abs(a.rect.top - visibleTop) - Math.abs(b.rect.top - visibleTop));
    const anchor =
      candidates[0]?.el || form.querySelector(`.plan-panel[data-panel="${session.step}"]`);
    const card = document.createElement('div');
    card.className = 'plan-exit-card';
    card.tabIndex = -1;
    card.setAttribute('role', 'dialog');
    card.setAttribute('aria-label', '保存时间评估');
    card.innerHTML = `<p class="plan-exit-title">保存这次时间评估设置？</p>
      <p class="plan-exit-error" role="alert" ${error ? '' : 'hidden'}>${escapeHTML(error)}</p>
      <div class="plan-exit-actions"><button type="button" class="text-button plan-exit-edit">继续编辑</button><button type="button" class="text-button plan-exit-discard">不保存</button><button type="button" class="text-button plan-exit-save">保存并返回</button></div>`;
    const dismiss = () => {
      card.remove();
      session.exitCard = null;
    };
    const continueEditing = () => {
      dismiss();
      document.getElementById('assess-trip-btn').focus({ preventScroll: true });
    };
    card.querySelector('.plan-exit-edit').addEventListener('click', continueEditing);
    card.addEventListener('keydown', event => {
      if (event.key === 'Escape') {
        event.preventDefault();
        continueEditing();
      }
    });
    card.querySelector('.plan-exit-discard').addEventListener('click', () => {
      session.draft = null;
      session.step = 1;
      session.preview = null;
      session.notice = '';
      dismiss();
      onExit();
    });
    card.querySelector('.plan-exit-save').addEventListener('click', async () => {
      const next = read();
      if (!next) return;
      card.querySelectorAll('button').forEach(button => {
        button.disabled = true;
      });
      cancel();
      const sequence = session.sequence;
      const saved = await store(next);
      if (sequence !== session.sequence) return;
      if (saved) {
        session.step = 1;
        dismiss();
        onExit();
      } else {
        session.exitCard = null;
        session.requestExit(onExit, '保存失败，请重试；当前修改仍保留在页面中。');
      }
    });
    const scrollTop = scroller.scrollTop;
    anchor.before(card);
    session.exitCard = card;
    scroller.scrollTop = scrollTop;
    const delta = card.getBoundingClientRect().top - visibleTop;
    if (delta < 0) scroller.scrollTop += delta;
    card.focus({ preventScroll: true });
  };
  form.addEventListener('input', e => {
    session.preview = null;
    if (session.busy) cancel();
    if (e.target.name === 'compareMode') {
      refreshDayPlan(current());
      return;
    }
    session.draft = read(false);
    session.notice = '';
    refreshDayPlan(current());
  });
  form.querySelector('.plan-batch').addEventListener('change', e => {
    for (const select of form.querySelectorAll('[data-leg] [name=mode]'))
      if (!select.value) select.value = e.target.value;
    session.draft = read(false);
  });
  form.addEventListener('submit', async e => {
    e.preventDefault();
    const next = read();
    if (!next) return;
    cancel();
    await store(next);
  });
  form.querySelector('.plan-calculate').addEventListener('click', async () => {
    const next = read();
    if (!next || session.busy) return;
    cancel();
    const run = session.sequence;
    session.busy = true;
    await store(next);
    if (run !== session.sequence) return;
    refreshDayPlan(current());
    await handlers.onCalculate();
    if (run !== session.sequence) return;
    session.busy = false;
    session.showStep(
      current().plan.legs.some(leg => ['failed', 'cancelled'].includes(leg.queryState)) ? 3 : 4
    );
    notify(session.storageFailed ? '保存失败，请重试或导出JSON备份。' : '');
  });
  form.querySelector('.plan-cancel').addEventListener('click', () => {
    cancel();
    notify('已取消查询；保留当前编辑，旧响应不会写回。');
  });
  form.querySelector('.plan-retry').addEventListener('click', async () => {
    const result = await handlers.onRetrySave();
    session.storageFailed = !result.ok;
    notify(result.ok ? '已保存到浏览器本地。' : '保存仍失败，请导出JSON备份。');
  });
  form.querySelector('.plan-export').addEventListener('click', handlers.onExport);
  form.querySelector('.plan-search-endpoint').addEventListener('click', () => {
    if (session.draft) {
      notify('先保存未完成设置，再搜索新地点。');
      return;
    }
    handlers.onSearchEndpoint();
  });
  const canPreview = () => {
    if (session.draft) {
      notify('请先保存修改，再预览单项调整。');
      return false;
    }
    return !session.busy;
  };
  form.querySelectorAll('.plan-short').forEach(button =>
    button.addEventListener('click', () => {
      if (!canPreview()) return;
      const before = current(),
        changed = shortenVisits(before, button.dataset.id);
      session.preview = {
        type: 'visit',
        id: button.dataset.id,
        before: structuredClone(before.events.find(e => e.id === button.dataset.id).visit),
        after: changed.events.find(e => e.id === button.dataset.id).visit,
        text: previewText(before, changed, '该站采用较短参观安排')
      };
      refreshDayPlan(before);
    })
  );
  form.querySelectorAll('.plan-compare').forEach(button =>
    button.addEventListener('click', async () => {
      if (!canPreview()) return;
      const index = Number(button.dataset.index),
        before = structuredClone(current()),
        next = structuredClone(before);
      const mode = button.closest('.plan-leg').querySelector('[name=compareMode]').value;
      if (!mode) {
        notify('先选择要比较的交通方式。');
        return;
      }
      next.plan.legs[index].mode = mode;
      next.plan.legs[index].modeSource = 'user';
      if (mode !== 'transit') next.plan.legs[index].transitPreference = null;
      next.plan.legs[index].estimate = null;
      cancel();
      const run = session.sequence;
      session.busy = true;
      refreshDayPlan(current());
      const estimate = await handlers.onCompare(next, index);
      if (run !== session.sequence) return;
      session.busy = false;
      if (!estimate) {
        notify('未取得替代方式耗时，不能承诺节省。');
        return;
      }
      next.plan.legs[index].estimate = estimate;
      next.plan.legs[index].queryState = 'success';
      const leg = before.plan.legs[index];
      session.showStep(4);
      session.preview = {
        type: 'leg',
        from: leg.from,
        to: leg.to,
        before: structuredClone(leg),
        after: next.plan.legs[index],
        text: previewText(before, next, '需确认费用、换乘与体验')
      };
      refreshDayPlan(current());
    })
  );
  form.querySelector('.plan-apply').addEventListener('click', async () => {
    if (!session.preview || session.draft || session.busy) return;
    const patch = session.preview;
    session.undo = patch;
    await store(applyPatch(current(), patch, 'after'));
  });
  form.querySelector('.plan-undo').addEventListener('click', async () => {
    if (!session.undo || session.draft || session.busy) return;
    const patch = session.undo;
    session.undo = null;
    await store(applyPatch(current(), patch, 'before'));
  });
  session.showStep(session.step);
  refreshDayPlan(day);
}

function mergeDraft(day, draft) {
  const next = structuredClone(day);
  next.plan = {
    ...next.plan,
    start: draft.plan.start,
    end: draft.plan.end,
    travelDate: draft.plan.travelDate
  };
  next.plan.legs = next.plan.legs.map(
    leg => draft.plan.legs.find(x => x.from === leg.from && x.to === leg.to) || leg
  );
  for (const event of next.events) {
    const prior = draft.events.find(e => e.id === event.id);
    if (prior) {
      event.visit = prior.visit;
      event.fixedStart = prior.fixedStart;
    }
  }
  return next;
}

function applyPatch(day, patch, side) {
  const next = structuredClone(day);
  if (patch.type === 'visit')
    next.events.find(e => e.id === patch.id).visit = structuredClone(patch[side]);
  else {
    const leg = next.plan.legs.find(x => x.from === patch.from && x.to === patch.to);
    Object.assign(leg, structuredClone(patch[side]));
  }
  return next;
}

function previewText(before, after, cost) {
  const a = evaluateDayPlan(before),
    b = evaluateDayPlan(after);
  return a.completion && b.completion
    ? `当前预计结束 ${formatPlanRange(a.completion)} → 建议预计结束 ${formatPlanRange(b.completion)}；较短/较长情景分别节省 ${a.completion.map((value, i) => Math.round((value - b.completion[i]) / 60)).join('/')} 分钟（负数表示增加）。代价：${cost}。`
    : `资料尚缺，不能计算整日节省。代价：${cost}。`;
}

export function refreshDayPlan(day) {
  const group = document.querySelector(`.day-group[data-day-id="${CSS.escape(day.id)}"]`);
  const session = group?._planSession;
  if (!session) return;
  const form = group.querySelector('.plan-form');
  const view = session.draft ? mergeDraft(day, session.draft) : day;
  const result = evaluateDayPlan(view);
  const minutes = values => {
    const bounds = values.map(x => Math.ceil(x / 60)).sort((a, b) => a - b);
    return bounds[0] === bounds[1] ? String(bounds[0]) : bounds.join('—');
  };
  const disclosure = (label, content) =>
    `<details class="plan-timeline"><summary>${label}</summary><div class="collapse-grid"><div class="collapse-content">${content}</div></div></details>`;
  const stops = result.stops
    .map(stop => {
      const event = view.events.find(e => e.id === stop.eventId);
      return `<div class="plan-arrival"><span>${escapeHTML(event.title)}</span><time>${formatPlanRange(stop.arrival)}</time>${event.fixedStart != null ? `<small>${clock(event.fixedStart)}预约</small>` : ''}</div>`;
    })
    .join('');
  const labels = {
    'within-window': '预计可以按时结束',
    'possible-overrun': '可能超时',
    overrun: '预计超时',
    incomplete: '未完整计算'
  };
  let slack = '';
  if (result.slack) {
    const [low, high] = result.slack;
    slack =
      low >= 0
        ? `余量 ${minutes([low, high])} 分钟`
        : high < 0
          ? `超时 ${minutes([-high, -low])} 分钟`
          : `最多超时 ${minutes([-low])} 分钟`;
    if (low === 0) slack += ' · 没有额外缓冲';
  }
  const slot = form.querySelector('.plan-results-slot');
  slot.innerHTML = `<section class="plan-results day-plan-summary" data-plan-day="${escapeHTML(day.id)}" tabindex="-1" aria-live="polite">
    <h3>${labels[result.status]}</h3>
    ${result.completion ? `<div class="plan-completion"><span>预计结束 </span><strong>${formatPlanRange(result.completion)}</strong></div><div class="plan-target">目标结束 <time>${clock(view.plan.end.minute)}${view.plan.end.minute >= 1440 ? ' 次日' : ''}</time></div><p class="plan-slack">${slack}</p>` : `<button type="button" class="text-button plan-find-missing">定位缺项</button>`}
    ${result.conflicts.length ? `<div class="plan-conflicts">${result.conflicts.map(conflict => `<div class="plan-conflict"><strong>${escapeHTML(view.events.find(e => e.id === conflict.eventId).title)}</strong><span>预约 ${clock(view.events.find(e => e.id === conflict.eventId).fixedStart)} · 到达 ${formatPlanRange(result.stops.find(stop => stop.eventId === conflict.eventId).arrival)}</span><span>迟到 ${minutes(conflict.late.filter(x => x != null))} 分钟</span></div>`).join('')}</div>` : ''}
    </section><section class="plan-overview"><h3>当天概览</h3>${stops || '<p>暂无活动</p>'}</section>
    ${disclosure('查看计算明细', `<div class="plan-totals"><span>交通${result.completion ? '' : '已知小计'}<strong>${Math.ceil(result.travelSeconds / 60)} 分钟</strong></span><span>活动<strong>${minutes(result.activity)} 分钟</strong></span><span>等待<strong>${minutes(result.waiting)} 分钟</strong></span></div>`)}
    ${disclosure('展开时间明细', `<ol>${result.stops.map(stop => `<li>${escapeHTML(view.events.find(e => e.id === stop.eventId).title)}：到达 ${formatPlanRange(stop.arrival)}；开始 ${formatPlanRange(stop.start)}；离开 ${formatPlanRange(stop.departure)}</li>`).join('')}</ol>`)}
    <div class="plan-adjust"><button type="button" class="text-button" data-adjust="1">修改出发与结束时间</button><button type="button" class="text-button" data-adjust="2">调整停留</button></div>`;
  form.querySelector('.plan-find-missing')?.addEventListener('click', session.findMissing);
  form
    .querySelectorAll('[data-adjust]')
    .forEach(button =>
      button.addEventListener('click', () => session.showStep(Number(button.dataset.adjust)))
    );
  for (const [index, leg] of view.plan.legs.entries()) {
    const editor = form.querySelector(`[data-leg="${index}"]`);
    const valid =
      leg.estimate?.status === 'real' &&
      !['failed', 'changed', 'cancelled', 'pending'].includes(leg.queryState);
    const local =
      valid &&
      leg.mode &&
      leg.transitPreference !== 'subway' &&
      leg.fromLocationId &&
      leg.fromLocationId === leg.toLocationId &&
      leg.estimate.seconds === 0;
    (local ? form.querySelector('.plan-local-list') : form.querySelector('.plan-legs')).appendChild(
      editor
    );
    editor.querySelector('.plan-route-source').textContent = valid
      ? `${Math.ceil(leg.estimate.seconds / 60)} 分钟`
      : leg.queryState === 'failed'
        ? '获取失败'
        : leg.queryState === 'pending'
          ? '查询中'
          : leg.queryState === 'cancelled'
            ? '已取消'
            : '待获取耗时';
    editor.querySelector('.plan-route-history').textContent = valid
      ? stamp(leg.estimate)
      : stamp(leg.previousEstimate);
    editor.classList.toggle('is-failed', leg.queryState === 'failed');
    if (!session.draft) editor.querySelector('[name=mode]').value = leg.mode || '';
    for (const end of ['from', 'to'])
      if (['start', 'end'].includes(leg[end]))
        editor.querySelector(`[data-${end}]`).textContent =
          session.locations[leg[end + 'LocationId']]?.name || '待选地点';
  }
  const localCount = form.querySelector('.plan-local-list').children.length;
  form.querySelector('.plan-local-legs').hidden = !localCount;
  form.querySelector('.plan-local-legs > summary').textContent =
    `同地点连接${localCount}段 · 共0分钟`;
  const missingRoutes = view.plan.legs.filter(
    leg => !leg.estimate || ['failed', 'changed', 'cancelled', 'pending'].includes(leg.queryState)
  ).length;
  const failed = view.plan.legs.some(leg => ['failed', 'cancelled'].includes(leg.queryState));
  form.querySelector('.plan-route-status').textContent = failed
    ? `还有${missingRoutes}段路程未取得耗时 · ${view.plan.legs.length - missingRoutes}/${view.plan.legs.length}段已有耗时`
    : '';
  form.querySelector('.plan-show-prefix').hidden = !failed;
  form.querySelectorAll('.plan-stop').forEach((card, i) => {
    const event = view.events[i];
    card.querySelector('.plan-stay-summary').textContent =
      event.visit?.min != null && event.visit?.max != null
        ? `${event.visit.min === event.visit.max ? event.visit.min : event.visit.min + '—' + event.visit.max}分钟${event.fixedStart != null ? ' · ' + clock(event.fixedStart) + '预约' : ''}`
        : '待设置';
  });
  form.querySelector('.plan-preview').textContent = session.preview?.text || '';
  if (session.preview) {
    form.querySelector('.plan-suggestions').open = true;
  }
  form.querySelector('.plan-message').textContent = session.busy
    ? '正在获取路段耗时…'
    : session.notice;
  form.querySelector('.plan-apply').disabled =
    !session.preview || Boolean(session.draft) || session.busy;
  form.querySelector('.plan-apply').hidden = !session.preview;
  form.querySelector('.plan-undo').hidden = !session.undo;
  form.querySelector('.plan-undo').disabled = Boolean(session.draft) || session.busy;
  form.querySelector('.plan-calculate').hidden = session.step !== 3;
  form.querySelector('.plan-calculate').disabled = session.busy;
  form.querySelector('.plan-calculate').textContent = failed
    ? '重新获取路段耗时'
    : '保存设置并计算';
  form.querySelector('.plan-cancel').hidden = !session.busy;
  form.querySelector('.plan-save-recovery').hidden = !session.storageFailed;
  const mobile = window.matchMedia('(max-width: 767px)').matches;
  const next = form.querySelector('.plan-next');
  next.hidden = session.step === 3;
  next.textContent =
    session.step === 4
      ? '完成并返回预览'
      : session.step === 2 && mobile && session.activeEvent < view.events.length - 1
        ? '确认并下一站'
        : session.step === 1
          ? view.events.length
            ? '下一步：安排停留'
            : '下一步：确认交通'
          : '下一步：确认交通';
  form.querySelector('.plan-back').textContent =
    session.step === 1
      ? '返回'
      : session.step === 4
        ? '调整安排'
        : session.step === 2 && mobile && session.activeEvent > 0
          ? '上一站'
          : session.step === 2
            ? '上一步：设置当天'
            : '上一步：安排停留';
  const nextEvent = view.events[session.activeEvent + 1];
  form.querySelector('.plan-mobile-next-stop').textContent = nextEvent
    ? `下一站：${nextEvent.title}`
    : '';
  form.querySelector('.plan-mobile-next-stop').hidden = !nextEvent;
  group.querySelector('.plan-count').textContent =
    mobile && session.step === 2 && view.events.length
      ? `活动${session.activeEvent + 1}/${view.events.length}`
      : `${view.events.length}个活动 · ${view.plan.legs.length}段连接`;
}
