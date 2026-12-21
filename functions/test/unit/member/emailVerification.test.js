'use strict';

// 이메일 인증(이슈 #225) 단위 테스트. Firestore는 메모리 가짜, 메일은 받은 것만 모은다. 모든 값은 합성이다.

const assert = require('node:assert/strict');
const test = require('node:test');
const {Timestamp} = require('firebase-admin/firestore');
const v = require('../../../src/member/emailVerification');
const {deleteMemberRecords} = require('../../../src/member/deleteMemberRecords');

class FakeDb {
  constructor() { this.docs = new Map(); }
  collection(name) {
    const db = this;
    return {
      doc: (id) => ({path: `${name}/${id}`, delete: async () => db.docs.delete(`${name}/${id}`)}),
      where: (field, _op, value) => ({
        limit: (n) => ({
          get: async () => {
            const docs = [...db.docs.entries()]
              .filter(([path, data]) => path.startsWith(`${name}/`) && data[field] === value)
              .slice(0, n)
              .map(([path]) => ({ref: {path}}));
            return {empty: docs.length === 0, size: docs.length, docs};
          },
        }),
      }),
    };
  }
  batch() {
    const ops = [];
    return {delete: (ref) => ops.push(ref.path), commit: async () => ops.forEach((p) => this.docs.delete(p))};
  }
  async runTransaction(fn) {
    const writes = [];
    const tx = {
      get: async (ref) => {
        const data = this.docs.get(ref.path);
        return {exists: data !== undefined, data: () => data && {...data}};
      },
      set: (ref, data) => writes.push(() => this.docs.set(ref.path, {...data})),
      update: (ref, data) => writes.push(() => this.docs.set(ref.path, {...this.docs.get(ref.path), ...data})),
      delete: (ref) => writes.push(() => this.docs.delete(ref.path)),
    };
    const result = await fn(tx); // 던지면 쓰기를 버린다(실제 트랜잭션과 같다).
    writes.forEach((write) => write());
    return result;
  }
}

const UID = 'synthMember0001';
const ctx = {auth: {uid: UID, token: {}}};
const START = Date.UTC(2027, 2, 2, 1, 0, 0); // 2027-03-02 10:00 KST

function harness() {
  const state = {now: START, code: '123456', sent: []};
  const db = new FakeDb();
  const deps = {
    db,
    nowMillis: () => state.now,
    newCode: () => state.code,
    sendMail: async (mail) => { state.sent.push(mail); },
  };
  return {state, db, deps};
}

async function rejectsWith(promise, code, message) {
  await assert.rejects(promise, (error) => {
    assert.equal(error.code, code);
    if (message) assert.equal(error.message, message);
    return true;
  });
}

test('classifyEmail: 동아대 메일(@dau.ac.kr)은 school, 다른 도메인은 general', () => {
  assert.deepEqual(v.classifyEmail('2312345@dau.ac.kr'), {domain: 'dau.ac.kr', affiliation: 'school'});
  assert.deepEqual(v.classifyEmail('hong.gildong@dau.ac.kr'), {domain: 'dau.ac.kr', affiliation: 'school'});
  assert.deepEqual(v.classifyEmail('2312345@example.test'), {domain: 'example.test', affiliation: 'general'});
  // 하위 도메인·예전 도메인은 학교 메일로 보지 않는다.
  assert.equal(v.classifyEmail('staff@mail.dau.ac.kr').affiliation, 'general');
  assert.equal(v.classifyEmail('staff@donga.ac.kr').affiliation, 'general');
});

test('동아대 메일이 아니면 번호를 보내지 않는다(emailCode.notSchool)', async () => {
  const {state, db, deps} = harness();
  for (const email of ['a@example.test', 'a@mail.dau.ac.kr', 'a@donga.ac.kr']) {
    await rejectsWith(v.sendCore(deps, ctx, {email}), 'failed-precondition', 'emailCode.notSchool');
  }
  assert.equal(state.sent.length, 0);
  assert.equal(db.docs.has(`emailCodes/${UID}`), false);
});

test('normalizeEmail: 소문자·앞뒤 공백 정리, 모양이 틀리면 invalid-argument', () => {
  assert.equal(v.normalizeEmail('  Hong@Dau.AC.kr '), 'hong@dau.ac.kr');
  for (const bad of [undefined, '', 'no-at', 'a@b', 'a b@dau.ac.kr', '<a@dau.ac.kr>', `${'a'.repeat(250)}@x.kr`]) {
    assert.throws(() => v.normalizeEmail(bad), (e) => e.code === 'invalid-argument', String(bad));
  }
});

test('seoulDay는 서울 날짜로 센다', () => {
  assert.equal(v.seoulDay(Date.UTC(2027, 2, 1, 15, 0, 0)), '2027-03-02');
  assert.equal(v.seoulDay(Date.UTC(2027, 2, 1, 14, 59, 59)), '2027-03-01');
});

test('로그인하지 않으면 두 함수 모두 unauthenticated', async () => {
  const {deps} = harness();
  await rejectsWith(v.sendCore(deps, {}, {email: 'a@dau.ac.kr'}), 'unauthenticated');
  await rejectsWith(v.confirmCore(deps, {}, {code: '123456'}), 'unauthenticated');
});

test('번호를 보내고 맞히면 인증 문서가 생기고 번호 문서는 지워진다', async () => {
  const {state, db, deps} = harness();
  const sent = await v.sendCore(deps, ctx, {email: 'Hong.Gildong@dau.ac.kr'});
  assert.deepEqual(sent, {ok: true, expiresInSeconds: 600});
  assert.equal(state.sent.length, 1);
  assert.equal(state.sent[0].to, 'hong.gildong@dau.ac.kr');
  assert.match(state.sent[0].subject, /123456/);
  const pending = db.docs.get(`emailCodes/${UID}`);
  assert.equal(pending.codeHash, v.hashCode(UID, '123456'));
  assert.equal(JSON.stringify(pending).includes('"123456"'), false, '번호를 그대로 저장하지 않는다');

  state.now += 5 * 60 * 1000;
  const confirmed = await v.confirmCore(deps, ctx, {code: ' 123456 '});
  assert.deepEqual(confirmed, {ok: true, email: 'hong.gildong@dau.ac.kr', affiliation: 'school'});
  const verification = db.docs.get(`memberVerifications/${UID}`);
  assert.equal(verification.affiliation, 'school');
  assert.equal(verification.domain, 'dau.ac.kr');
  assert.equal(verification.schemaVersion, 1);
  assert.ok(verification.verifiedAt instanceof Timestamp);
  assert.equal(db.docs.has(`emailCodes/${UID}`), false);
});

test('다시 보내기는 60초 뒤, 하루 5번까지', async () => {
  const {state, deps} = harness();
  await v.sendCore(deps, ctx, {email: 'a@dau.ac.kr'});
  state.now += 59 * 1000;
  await rejectsWith(v.sendCore(deps, ctx, {email: 'a@dau.ac.kr'}), 'resource-exhausted', 'emailCode.tooSoon');
  for (let i = 2; i <= v.DAILY_SEND_LIMIT; i += 1) {
    state.now += v.RESEND_INTERVAL_MS;
    await v.sendCore(deps, ctx, {email: 'a@dau.ac.kr'});
  }
  state.now += v.RESEND_INTERVAL_MS;
  await rejectsWith(v.sendCore(deps, ctx, {email: 'a@dau.ac.kr'}), 'resource-exhausted', 'emailCode.dailyLimit');
  assert.equal(state.sent.length, v.DAILY_SEND_LIMIT);
  // 서울 날짜가 바뀌면 다시 보낼 수 있다.
  state.now = Date.UTC(2027, 2, 2, 15, 0, 0);
  await v.sendCore(deps, ctx, {email: 'a@dau.ac.kr'});
});

test('새 번호를 받으면 앞 번호는 쓸 수 없다', async () => {
  const {state, deps} = harness();
  await v.sendCore(deps, ctx, {email: 'a@dau.ac.kr'});
  state.now += v.RESEND_INTERVAL_MS;
  state.code = '654321';
  await v.sendCore(deps, ctx, {email: 'b@dau.ac.kr'});
  await rejectsWith(v.confirmCore(deps, ctx, {code: '123456'}), 'invalid-argument', 'emailCode.wrong');
  const confirmed = await v.confirmCore(deps, ctx, {code: '654321'});
  assert.equal(confirmed.email, 'b@dau.ac.kr');
  assert.equal(confirmed.affiliation, 'school');
});

test('틀린 번호 5번이면 새 번호를 받아야 하고, 10분이 지나면 만료된다', async () => {
  const {state, db, deps} = harness();
  await v.sendCore(deps, ctx, {email: 'a@dau.ac.kr'});
  for (let i = 1; i <= v.MAX_ATTEMPTS; i += 1) {
    await assert.rejects(v.confirmCore(deps, ctx, {code: '000000'}), (e) =>
      e.message === 'emailCode.wrong' && e.details.violations[0].attemptsLeft === v.MAX_ATTEMPTS - i);
  }
  await rejectsWith(v.confirmCore(deps, ctx, {code: '123456'}), 'failed-precondition', 'emailCode.tooManyAttempts');
  assert.equal(db.docs.has(`memberVerifications/${UID}`), false);

  state.now += v.RESEND_INTERVAL_MS;
  await v.sendCore(deps, ctx, {email: 'a@dau.ac.kr'});
  state.now += v.CODE_TTL_MS;
  await rejectsWith(v.confirmCore(deps, ctx, {code: '123456'}), 'failed-precondition', 'emailCode.expired');
});

test('번호 없이 확인하거나 모양이 틀린 번호는 거부한다', async () => {
  const {deps} = harness();
  await rejectsWith(v.confirmCore(deps, ctx, {code: '123456'}), 'failed-precondition', 'emailCode.missing');
  for (const code of [undefined, '12345', '1234567', 'abcdef', 123456]) {
    await rejectsWith(v.confirmCore(deps, ctx, {code}), 'invalid-argument', 'emailCode.invalid');
  }
});

test('메일을 못 보내면 failed-precondition(주소·번호는 오류에 넣지 않는다)', async () => {
  const {deps} = harness();
  deps.sendMail = async () => { throw Object.assign(new Error('smtp down'), {code: 'ECONNECTION'}); };
  const original = console.error;
  console.error = () => {};
  try {
    await assert.rejects(v.sendCore(deps, ctx, {email: 'a@dau.ac.kr'}), (e) =>
      e.code === 'failed-precondition' && e.message === 'emailCode.sendFailed' &&
      !JSON.stringify(e.details).includes('dau.ac.kr'));
  } finally {
    console.error = original;
  }
});

test('두 함수는 v2 callable로 서울에 등록되고, 보내기만 SMTP 비밀을 쓴다', () => {
  for (const fn of [v.sendEmailCode, v.confirmEmailCode]) {
    assert.equal(fn.__endpoint.platform, 'gcfv2');
    assert.deepEqual(fn.__endpoint.region, ['asia-northeast3']);
    assert.ok(fn.__endpoint.callableTrigger);
  }
  assert.deepEqual(v.sendEmailCode.__endpoint.secretEnvironmentVariables.map((s) => s.key), ['MAIL_SMTP_URL']);
});

test('탈퇴 정리: 인증·번호 문서와 그 회원의 사용 기록만 지운다', async () => {
  const db = new FakeDb();
  db.docs.set(`memberVerifications/${UID}`, {email: 'a@dau.ac.kr'});
  db.docs.set(`emailCodes/${UID}`, {email: 'a@dau.ac.kr'});
  for (let i = 0; i < 450; i += 1) db.docs.set(`activityEvents/e${i}`, {uid: UID, type: 'screen_view'});
  db.docs.set('activityEvents/other', {uid: 'synthMember0002', type: 'login'});
  db.docs.set('memberVerifications/synthMember0002', {email: 'b@example.test'});
  await deleteMemberRecords(db, UID);
  assert.deepEqual([...db.docs.keys()].sort(), ['activityEvents/other', 'memberVerifications/synthMember0002']);
});
