import { writeFileSync } from 'node:fs';
import { evaluateDayPlan } from '../../js/day-plan.js';
const leg = seconds => ({ mode: 'walking', estimate: { status: 'real', seconds } });
const event = (id, min, max, fixedStart) => ({
  id,
  title: id,
  locationId: 'm',
  visit: { min, max },
  ...(fixedStart == null ? {} : { fixedStart })
});
const day = (events, travel, start = 540, end = 720) => ({
  id: 'd',
  title: '评估测试',
  events,
  plan: {
    start: { locationId: 's', minute: start },
    end: { locationId: 'm', minute: end },
    legs: travel.map(leg)
  }
});
const cases = [
  ['late-600', day([event('e', 10, 10, 550)], [1200, 0])],
  ['wait-1200', day([event('e', 10, 20, 570)], [600, 0])],
  ['possible-late', day([event('e1', 10, 30), event('e2', 10, 10, 570)], [600, 600, 0])],
  ['on-time', day([event('e', 10, 10, 560)], [1200, 0])],
  ['midnight', day([event('e', 10, 20, 1450)], [1200, 0], 1430, 1500)],
  ['fractional-visit', day([event('e', 10.5, 20.5)], [0, 0])],
  ['missing-max', day([event('e', 10, null)], [1200, 0])],
  ['missing-leg', day([event('e', 10, 20)], [1200])],
  ['negative-visit', day([event('e', -30, null)], [1200, 0]), false],
  ['reversed-visit', day([event('e', 20, 10)], [1200, 0]), false],
  ['invalid-fixed', day([event('e', 10, 10, 2880)], [1200, 0]), false]
].map(([id, day, accepted = true]) => {
  const evaluation = evaluateDayPlan(day);
  return {
    id,
    day,
    accepted,
    expected: {
      status: evaluation.status,
      completion: evaluation.completion,
      conflicts: evaluation.conflicts
    }
  };
});
writeFileSync(new URL('./day-cases.json', import.meta.url), JSON.stringify(cases, null, 2));
