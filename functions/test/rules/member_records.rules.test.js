// 서울 DB의 회원 이메일 인증(이슈 #225)과 사용 기록(이슈 #226) 규칙.
// - memberVerifications/{uid}: 본인·관리자만 읽고, 아무도 클라이언트에서 쓰지 못한다(함수만 쓴다).
// - emailCodes/{uid}: 클라이언트 접근 없음.
// - activityEvents: 본인 uid로 만들기만, 형식 검사, 고치기·지우기 없음, 읽기는 관리자만.
// 사용 기록 모양은 두 앱이 테스트하는 공유 예시(contracts/snack/fixtures/activity.json)를 쓴다. 모든 값은 합성이다.
const fs = require('node:fs');
const path = require('node:path');
const {after, before, beforeEach, describe, test} = require('node:test');
const {assertFails, assertSucceeds} = require('@firebase/rules-unit-testing');
const {
  Timestamp, addDoc, collection, deleteDoc, doc, getDoc, getDocs, serverTimestamp, setDoc, updateDoc,
} = require('firebase/firestore');
const h = require('./_harness');

const {member1, member2} = h.IDS;
const events = JSON.parse(fs.readFileSync(
  path.join(__dirname, '../../../contracts/snack/fixtures/activity.json'), 'utf8'));
const verification = {
  email: 'synth.staff@donga.ac.kr', domain: 'donga.ac.kr', affiliation: 'staff',
  verifiedAt: Timestamp.fromMillis(Date.UTC(2027, 2, 2)), schemaVersion: 1,
};
let env;

const event = (overrides = {}) => ({...events[0], at: serverTimestamp(), ...overrides});

before(async () => {
  env = await h.initRulesEnv({projectId: 'dfet-rules-member-records'});
});

after(async () => {
  await env.cleanup();
});

beforeEach(async () => {
  await env.clearFirestore();
  await h.seed(env, {
    [`memberVerifications/${member1}`]: verification,
    [`memberVerifications/${member2}`]: {...verification, email: '2312345@donga.ac.kr', affiliation: 'student'},
    [`emailCodes/${member1}`]: {email: 'synth.staff@donga.ac.kr', codeHash: 'x', attempts: 0},
    'activityEvents/seeded': {...events[0], at: Timestamp.now()},
  });
});

describe('memberVerifications', () => {
  test('member reads own verification', async () => {
    await assertSucceeds(getDoc(doc(h.memberDb(env, member1), `memberVerifications/${member1}`)));
  });

  test('member cannot read another member', async () => {
    await assertFails(getDoc(doc(h.memberDb(env, member1), `memberVerifications/${member2}`)));
  });

  test('admin reads any verification', async () => {
    await assertSucceeds(getDoc(doc(h.adminDb(env), `memberVerifications/${member2}`)));
  });

  test('member cannot create, change or delete own verification', async () => {
    const db = h.memberDb(env, member1);
    await assertFails(setDoc(doc(h.memberDb(env, 'member3'), 'memberVerifications/member3'), verification));
    await assertFails(updateDoc(doc(db, `memberVerifications/${member1}`), {affiliation: 'staff'}));
    await assertFails(deleteDoc(doc(db, `memberVerifications/${member1}`)));
  });

  test('admin cannot write from a client either', async () => {
    await assertFails(setDoc(doc(h.adminDb(env), `memberVerifications/${member2}`), verification));
  });
});

describe('emailCodes', () => {
  test('nobody reads or writes from a client', async () => {
    await assertFails(getDoc(doc(h.memberDb(env, member1), `emailCodes/${member1}`)));
    await assertFails(setDoc(doc(h.memberDb(env, member1), `emailCodes/${member1}`), {codeHash: 'y'}));
    await assertFails(getDoc(doc(h.adminDb(env), `emailCodes/${member1}`)));
  });
});

describe('activityEvents', () => {
  test('member adds each fixture event for self', async () => {
    const db = h.memberDb(env, member1);
    for (const fixture of events) {
      await assertSucceeds(addDoc(collection(db, 'activityEvents'), {...fixture, at: serverTimestamp()}));
    }
  });

  test('member cannot write for someone else', async () => {
    await assertFails(addDoc(collection(h.memberDb(env, member2), 'activityEvents'), event()));
  });

  test('signed-out client cannot write', async () => {
    await assertFails(addDoc(collection(env.unauthenticatedContext().firestore(), 'activityEvents'), event()));
  });

  test('client time, unknown type, extra field or bad values are refused', async () => {
    const db = h.memberDb(env, member1);
    const bad = [
      event({at: Timestamp.fromMillis(Date.now() - 3600 * 1000)}),
      event({type: 'purchase'}),
      event({email: 'x@example.test'}),
      event({platform: 'web'}),
      event({day: '2027-3-2'}),
      event({appVersion: ''}),
      event({sessionId: 'x'.repeat(65)}),
      event({screen: 'settings'}),
      event({targetId: 'x'.repeat(65)}),
      event({seconds: -1}),
      event({seconds: 86401}),
      event({seconds: 1.5}),
    ];
    for (const data of bad) {
      await assertFails(addDoc(collection(db, 'activityEvents'), data));
    }
    const {sessionId, ...missing} = event();
    await assertFails(addDoc(collection(db, 'activityEvents'), missing));
  });

  test('member cannot read, change or delete events', async () => {
    const db = h.memberDb(env, member1);
    await assertFails(getDoc(doc(db, 'activityEvents/seeded')));
    await assertFails(getDocs(collection(db, 'activityEvents')));
    await assertFails(updateDoc(doc(db, 'activityEvents/seeded'), {seconds: 1}));
    await assertFails(deleteDoc(doc(db, 'activityEvents/seeded')));
  });

  test('admin lists events', async () => {
    await assertSucceeds(getDocs(collection(h.adminDb(env), 'activityEvents')));
  });
});
