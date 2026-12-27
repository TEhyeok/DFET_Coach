// 이슈 #208 수용 기준 1~3을 디스크의 program.json으로 검사하고, 섞는 규칙을 합성 스낵으로 검사한다.
//   node --test tool/snack/test/build_program.test.mjs
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { copyFileSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';

import {
  DEFAULT_ROOT, MAX_MOVES, MIN_MOVES, PROGRAM_FILE, SESSIONS_FILE, SLOTS, WEEKS,
  planWeeks, render, reviewWeek, sessionId,
} from '../build_program.mjs';

const SCRIPT = path.join(DEFAULT_ROOT, 'tool/snack/build_program.mjs');
const sessions = JSON.parse(readFileSync(path.join(DEFAULT_ROOT, SESSIONS_FILE), 'utf8')).sessions;
const program = JSON.parse(readFileSync(path.join(DEFAULT_ROOT, PROGRAM_FILE), 'utf8')).program;
const byId = new Map(sessions.map((s) => [s.id, s]));
const level = (id) => Math.max(...byId.get(id).moves.map((m) => m.level ?? 1));
const weekOf = (n) => program.days.slice((n - 1) * 7, n * 7); // 월~일
const run = (...args) => spawnSync(process.execPath, [SCRIPT, ...args], { encoding: 'utf8' });

test('112일이고 2027-03-01 월요일이 days[0]이다', () => {
  assert.equal(program.days.length, WEEKS * 7);
  assert.equal(program.startDate, '2027-03-01');
  assert.equal(new Date(`${program.startDate}T00:00:00Z`).getUTCDay(), 1);
});

test('모든 날의 스낵이 sessions.json에 있고 스낵 48개를 모두 쓴다', () => {
  const used = new Set(program.days.flatMap((day) => SLOTS.map((slot) => day[slot])));
  for (const id of used) assert.ok(byId.has(id), id);
  assert.equal(used.size, sessions.length);
});

test('수용 기준 1: 16주 모두 평일 5일에 하는 서로 다른 동작이 12~20개다', () => {
  for (let n = 1; n <= WEEKS; n++) {
    const moves = new Set(
      weekOf(n).slice(0, 5).flatMap((day) => SLOTS.flatMap((slot) => byId.get(day[slot]).moves.map((m) => m.exerciseId))),
    );
    assert.ok(moves.size >= MIN_MOVES && moves.size <= MAX_MOVES, `${n}주차 ${moves.size}개`);
  }
});

test('수용 기준 2: 어느 날도 그 주보다 높은 단계의 스낵이 없다', () => {
  for (let n = 1; n <= WEEKS; n++) {
    const weekLevel = Math.max(...SLOTS.map((slot) => level(sessionId(n, slot))));
    for (const day of weekOf(n)) {
      for (const slot of SLOTS) assert.ok(level(day[slot]) <= weekLevel, `${n}주차 ${day[slot]}`);
    }
  }
});

test('월·수·금과 주말은 그 주 스낵이고, 화·목은 같은 시간대의 그 주 또는 한 복습 주 스낵이다', () => {
  for (let n = 1; n <= WEEKS; n++) {
    const days = weekOf(n);
    for (const d of [0, 2, 4, 5, 6]) {
      for (const slot of SLOTS) assert.equal(days[d][slot], sessionId(n, slot), `${n}주차 days[${d}] ${slot}`);
    }
    for (const slot of SLOTS) {
      assert.equal(days[1][slot], days[3][slot], `${n}주차 화·목 ${slot}`);
      assert.ok(days[1][slot].endsWith(`-${slot}`), `${n}주차 화 ${slot}`);
    }
    const weekPart = (id) => id.split('-')[0];
    const partners = new Set(SLOTS.map((slot) => weekPart(days[1][slot])).filter((w) => w !== weekPart(sessionId(n, 'lunch'))));
    assert.ok(partners.size <= 1, `${n}주차 복습 주: ${[...partners]}`);
  }
});

// 앱 사진과 통과한 영상에서 앉아 있는 동작. 기지개 켜기는 1단계만 앉아서 한다.
const SEATED = new Set([
  'neck-shoulder-stretch', 'seated-back-twist', 'seated-cat-cow', 'ankle-circle', 'seated-hip-stretch', 'seated-hamstring-stretch',
  'neck-back-stretch', 'upper-back-stretch', 'seated-lower-back-stretch', 'seated-groin-stretch', 'seated-knee-raise',
]);
const isSeated = (m) => SEATED.has(m.exerciseId) || (m.exerciseId === 'overhead-reach' && (m.level ?? 1) === 1);

test('한 스낵 안에서 앉아서 하는 동작과 서서 하는 동작을 섞지 않는다', () => {
  for (const s of sessions) assert.equal(new Set(s.moves.map(isSeated)).size, 1, s.id);
});

test('처음 하는 동작은 1단계이고, 주마다 처음 하는 동작이 하나 이상 있다', () => {
  const seen = new Set();
  for (let n = 1; n <= WEEKS; n++) {
    let fresh = 0;
    for (const day of weekOf(n)) {
      for (const m of SLOTS.flatMap((slot) => byId.get(day[slot]).moves)) {
        if (seen.has(m.exerciseId)) continue;
        seen.add(m.exerciseId);
        fresh += 1;
        assert.equal(m.level ?? 1, 1, `${n}주차 ${m.exerciseId}`);
      }
    }
    assert.ok(fresh >= 1, `${n}주차에 처음 하는 동작이 없어요`);
  }
});

test('단계는 하나씩만 오른다: 1단계를 한 뒤에 2단계, 2단계를 한 뒤에 3단계가 나온다', () => {
  const top = new Map();
  for (let n = 1; n <= WEEKS; n++) {
    for (const day of weekOf(n)) {
      for (const m of SLOTS.flatMap((slot) => byId.get(day[slot]).moves)) {
        const level = m.level ?? 1;
        assert.ok(level <= (top.get(m.exerciseId) ?? 0) + 1, `${n}주차 ${m.exerciseId} ${level}단계`);
        top.set(m.exerciseId, Math.max(level, top.get(m.exerciseId) ?? 0));
      }
    }
  }
});

test('1주차는 화·목 점심에만 2주차 점심을 미리 한다', () => {
  const days = weekOf(1);
  assert.deepEqual(days.map((d) => d.lunch), ['w01-lunch', 'w02-lunch', 'w01-lunch', 'w02-lunch', 'w01-lunch', 'w01-lunch', 'w01-lunch']);
  for (const day of days) {
    assert.equal(day.morning, 'w01-morning');
    assert.equal(day.afternoon, 'w01-afternoon');
  }
});

test('수용 기준 3: program.json은 생성 결과와 같고 --check가 통과한다', () => {
  assert.equal(readFileSync(path.join(DEFAULT_ROOT, PROGRAM_FILE), 'utf8'), render(planWeeks(sessions)));
  const result = run('--check');
  assert.equal(result.status, 0, result.stderr);
});

test('수용 기준 3: --check는 손으로 고친 program.json을 잡고, 다시 만들면 통과한다', () => {
  const root = mkdtempSync(path.join(tmpdir(), 'snack-program-'));
  try {
    mkdirSync(path.join(root, path.dirname(PROGRAM_FILE)), { recursive: true });
    copyFileSync(path.join(DEFAULT_ROOT, SESSIONS_FILE), path.join(root, SESSIONS_FILE));
    const original = readFileSync(path.join(DEFAULT_ROOT, PROGRAM_FILE), 'utf8');
    const edited = original.replace('"lunch": "w02-lunch"', '"lunch": "w01-lunch"');
    assert.notEqual(edited, original);
    writeFileSync(path.join(root, PROGRAM_FILE), edited);
    assert.equal(run('--check', '--root', root).status, 1);
    assert.equal(run('--root', root).status, 0);
    assert.equal(run('--check', '--root', root).status, 0);
    assert.equal(readFileSync(path.join(root, PROGRAM_FILE), 'utf8'), original);
  } finally {
    rmSync(root, { recursive: true, force: true });
  }
});

test('복습 주는 단계가 이번 주보다 높지 않은 가장 가까운 지난 주다', () => {
  const levels = [undefined, 1, 1, 2, 1, 3]; // levels[w]
  assert.equal(reviewWeek(levels, 1), null);
  assert.equal(reviewWeek(levels, 2), 1);
  assert.equal(reviewWeek(levels, 4), 2); // 3주차(2단계)를 건너뛴다
  assert.equal(reviewWeek(levels, 5), 4);
});

// 스낵마다 처음 보는 동작 4개인 합성 3주: 한 주 12개, 세 시간대를 다 복습하면 24개라 두 시간대(20개)로 줄인다.
function synthetic(weeks, movesPerSnack) {
  let next = 0;
  return Array.from({ length: weeks }, (_, w) => SLOTS.map((slot) => ({
    id: sessionId(w + 1, slot),
    moves: Array.from({ length: movesPerSnack }, () => ({ exerciseId: `m${next++}`, seconds: 30, level: 1 })),
  }))).flat();
}

test('20개를 넘으면 복습하는 시간대를 줄이고, 같으면 아침·점심·오후 순서로 앞선 조합을 쓴다', () => {
  const plan = planWeeks(synthetic(3, 4), 3);
  assert.deepEqual(plan.map((w) => w.moveCount), [16, 20, 20]);
  assert.deepEqual(plan.map((w) => w.reviewSlots), [['lunch'], ['morning', 'lunch'], ['morning', 'lunch']]);
  assert.deepEqual(plan.map((w) => w.partner), [2, 1, 2]);
});

test('12~20개를 맞출 수 없으면 만들지 않는다', () => {
  assert.throws(() => planWeeks(synthetic(2, 1), 2), /1주차/);
});
