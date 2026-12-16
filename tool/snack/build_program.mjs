#!/usr/bin/env node
// 스낵 편성 생성기(이슈 #208). contracts/snack/fixtures/sessions.json의 스낵 48개(16주 × 아침·점심·오후)로
// contracts/snack/fixtures/program.json(112일, days[0] = 2027-03-01 월요일)을 만든다. 두 앱은 program.json만 읽는다.
//
//   node tool/snack/build_program.mjs            program.json을 다시 쓰고 주마다 요약을 찍는다
//   node tool/snack/build_program.mjs --check    디스크의 program.json이 생성 결과와 다르면 exit 1(CI)
//   옵션: --root <dir>  저장소 루트(기본: 이 checkout. 테스트는 임시 복사본을 쓴다)
//
// 섞는 규칙(소유자 2026-12-16 "일주일치를 적절히 섞도록해서 12~20장 주에 볼수 있도록"):
// - 시간대마다 월·수·금과 주말은 그 주 스낵, 화·목은 복습 스낵이다.
// - 복습 스낵은 그 주보다 단계가 높지 않은 가장 가까운 지난 주의 같은 시간대 스낵이다(8주차 → 4주차, 15주차 → 8주차).
//   주 단계는 그 주 스낵 3개에 든 동작 level의 최댓값이다(level이 없으면 1).
// - 복습하는 시간대 수는 3부터 줄여 가며, 평일 5일에 하는 서로 다른 동작이 12~20개가 되는 가장 큰 수를 쓴다.
//   같은 수 안에서는 동작이 더 많은 조합, 그래도 같으면 아침·점심·오후 순서로 앞선 조합이다.
// - 1주차는 지난 주가 없어서 화·목 점심에 2주차 점심을 미리 한다.
// 종료 코드: 0 통과, 1 규칙을 못 맞추거나 program.json이 어긋남, 2 사용법 오류
import { readFileSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

export const DEFAULT_ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');
export const SESSIONS_FILE = 'contracts/snack/fixtures/sessions.json';
export const PROGRAM_FILE = 'contracts/snack/fixtures/program.json';
export const SLOTS = ['morning', 'lunch', 'afternoon'];
export const WEEKS = 16;
export const MIN_MOVES = 12;
export const MAX_MOVES = 20;
export const WEEKDAYS = 5; // 주마다 days 0~4가 월~금
export const REVIEW_DAYS = [1, 3]; // 화·목
export const PREVIEW = { week: 1, from: 2, slots: ['lunch'] };

const PROGRAM = { id: 'semester-16w', title: '1학기 16주 편성', startDate: '2027-03-01' };
const NOTE =
  '1학기 16주 편성(112일). 2027-03-01(월)이 days[0]이에요. tool/snack/build_program.mjs가 만든 파일이라 고칠 때는 스크립트를 고쳐 다시 만들어요. ' +
  '시간대마다 월·수·금과 주말은 그 주 스낵, 화·목은 복습 스낵(그 주보다 단계가 높지 않은 가장 가까운 지난 주)이고, ' +
  '평일 5일에 서로 다른 동작이 12~20개가 되도록 복습하는 시간대 수를 정해요. 1주차 화·목 점심은 2주차 점심을 미리 해요. ' +
  '8주·15~16주는 시험 주간이라 가볍게 편성했어요(학사일정이 나오면 옮겨요).';
const SLOT_KO = { morning: '아침', lunch: '점심', afternoon: '오후' };

export const sessionId = (week, slot) => `w${String(week).padStart(2, '0')}-${slot}`;

function lookup(sessions) {
  const byId = new Map(sessions.map((s) => [s.id, s]));
  return (id) => {
    const session = byId.get(id);
    if (!session) throw new Error(`${SESSIONS_FILE}에 ${id}가 없어요`);
    return session;
  };
}

/** levels[w] = w주차 단계(1부터). 단계가 이번 주보다 높지 않은 가장 가까운 지난 주, 없으면 null. */
export function reviewWeek(levels, week) {
  for (let past = week - 1; past >= 1; past--) if (levels[past] <= levels[week]) return past;
  return null;
}

function combinations(items, k) {
  if (k === 0) return [[]];
  return items.flatMap((item, i) => combinations(items.slice(i + 1), k - 1).map((rest) => [item, ...rest]));
}

function weekDays(week, partner, reviewSlots) {
  return Array.from({ length: 7 }, (_, day) =>
    Object.fromEntries(
      SLOTS.map((slot) => [slot, sessionId(REVIEW_DAYS.includes(day) && reviewSlots.includes(slot) ? partner : week, slot)]),
    ),
  );
}

function weekdayMoves(get, days) {
  return new Set(days.slice(0, WEEKDAYS).flatMap((day) => SLOTS.flatMap((slot) => get(day[slot]).moves.map((m) => m.exerciseId))));
}

/** 주마다 { week, level, partner, reviewSlots, moveCount, days(7일) }. 12~20개를 못 맞추는 주가 있으면 throw. */
export function planWeeks(sessions, weeks = WEEKS) {
  const get = lookup(sessions);
  const levels = [];
  for (let week = 1; week <= weeks; week++) {
    levels[week] = Math.max(...SLOTS.flatMap((slot) => get(sessionId(week, slot)).moves.map((m) => m.level ?? 1)));
  }
  return Array.from({ length: weeks }, (_, i) => {
    const week = i + 1;
    const partner = week === PREVIEW.week ? PREVIEW.from : reviewWeek(levels, week);
    const groups = week === PREVIEW.week ? [[PREVIEW.slots]] : partner === null ? [[[]]] : [3, 2, 1, 0].map((k) => combinations(SLOTS, k));
    for (const group of groups) {
      let best = null;
      for (const reviewSlots of group) {
        const days = weekDays(week, partner, reviewSlots);
        const moveCount = weekdayMoves(get, days).size;
        if (moveCount < MIN_MOVES || moveCount > MAX_MOVES) continue;
        if (!best || moveCount > best.moveCount) best = { week, level: levels[week], partner, reviewSlots, moveCount, days };
      }
      if (best) return best;
    }
    throw new Error(`${week}주차: 평일 5일의 서로 다른 동작을 ${MIN_MOVES}~${MAX_MOVES}개로 맞출 수 없어요`);
  });
}

/** program.json 본문. 하루가 한 줄, LF, 끝에 줄바꿈 하나. */
export function render(plan) {
  const days = plan.flatMap((w) => w.days);
  const dayLines = days.map(
    (day, i) => `      { ${SLOTS.map((slot) => `"${slot}": ${JSON.stringify(day[slot])}`).join(', ')} }${i < days.length - 1 ? ',' : ''}`,
  );
  return [
    '{',
    '  "contract": "snack-program",',
    '  "version": 1,',
    `  "note": ${JSON.stringify(NOTE)},`,
    '  "program": {',
    `    "id": ${JSON.stringify(PROGRAM.id)},`,
    `    "title": ${JSON.stringify(PROGRAM.title)},`,
    `    "startDate": ${JSON.stringify(PROGRAM.startDate)},`,
    '    "days": [',
    ...dayLines,
    '    ]',
    '  }',
    '}',
    '',
  ].join('\n');
}

/** 주마다 한 줄: 단계, 복습(미리 하기), 평일 동작 수, 그 주에 처음 하는 동작 수. */
export function summary(sessions, plan) {
  const get = lookup(sessions);
  const seen = new Set();
  return plan.map(({ week, level, partner, reviewSlots, days }) => {
    const moves = [...weekdayMoves(get, days)];
    const fresh = moves.filter((id) => !seen.has(id));
    fresh.forEach((id) => seen.add(id));
    const review = reviewSlots.length === 0
      ? '복습 없음'
      : `${partner > week ? '미리 하기' : '복습'} ${partner}주차 ${reviewSlots.map((s) => SLOT_KO[s]).join('·')}`;
    return `${week}주차 단계 ${level} · ${review} · 평일 동작 ${moves.length}개 · 처음 하는 동작 ${fresh.length}개`;
  });
}

function parseArgs(argv) {
  const opts = { check: false, root: DEFAULT_ROOT };
  for (let i = 0; i < argv.length; i++) {
    if (argv[i] === '--check') opts.check = true;
    else if (argv[i] === '--root' && argv[i + 1]) opts.root = path.resolve(argv[++i]);
    else return null;
  }
  return opts;
}

function main(argv) {
  const opts = parseArgs(argv);
  if (!opts) {
    console.error('사용법: node tool/snack/build_program.mjs [--check] [--root <dir>]');
    return 2;
  }
  const sessions = JSON.parse(readFileSync(path.join(opts.root, SESSIONS_FILE), 'utf8')).sessions;
  let plan;
  try {
    plan = planWeeks(sessions);
  } catch (error) {
    console.error(`build_program: ${error.message}`);
    return 1;
  }
  for (const line of summary(sessions, plan)) console.log(line);
  const text = render(plan);
  const file = path.join(opts.root, PROGRAM_FILE);
  if (opts.check) {
    if (readFileSync(file, 'utf8') === text) {
      console.log(`${PROGRAM_FILE}: 생성 결과와 같아요`);
      return 0;
    }
    console.error(`${PROGRAM_FILE}이 생성 결과와 달라요. node tool/snack/build_program.mjs로 다시 만들어요`);
    return 1;
  }
  writeFileSync(file, text);
  console.log(`${PROGRAM_FILE}을 다시 썼어요`);
  return 0;
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) process.exitCode = main(process.argv.slice(2));
