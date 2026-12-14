// 네이티브 회원 앱(스낵 운동) 로그인·기록 저장이 기대는 규칙(PR 4). 규칙은 바꾸지 않고 지금 규칙을 고정한다.
// - 로그인: users/{uid}가 없을 때만 기존 앱과 같은 필드로 만든다. 승인·역할은 스스로 올릴 수 없다.
// - 가입 정보·기록·즐겨찾기: users/{uid} 아래 하위 컬렉션이라 본인만 읽고 쓴다(관리자는 모두).
// 문서 모양은 두 앱이 테스트하는 공유 예시(contracts/snack/fixtures)를 그대로 쓴다. 모든 값은 합성이다.
const fs = require('node:fs');
const path = require('node:path');
const {after, before, beforeEach, describe, test} = require('node:test');
const {assertFails, assertSucceeds} = require('@firebase/rules-unit-testing');
const {
  arrayUnion, collection, doc, getDoc, getDocs, query, serverTimestamp, setDoc, updateDoc, where,
} = require('firebase/firestore');
const h = require('./_harness');

const {member1, member2} = h.IDS;
const FIXTURES = path.join(__dirname, '../../../contracts/snack/fixtures');
const profileFixture = JSON.parse(fs.readFileSync(path.join(FIXTURES, 'profile.json'), 'utf8'));
const [slotLog, libraryLog] = JSON.parse(fs.readFileSync(path.join(FIXTURES, 'logs.json'), 'utf8'));
let env;

// 앱이 처음 로그인할 때 만드는 users/{uid}. 기존 Flutter 앱 UserProfile.toMap의 키에 isAdmin·isTrainer(false)를 더했다.
// 지금 create 규칙은 request.resource.data.isAdmin처럼 필드를 바로 읽어서, 두 필드가 없으면 평가 오류로 거부한다.
function newUserDoc(overrides = {}) {
  const now = Date.now();
  return {
    email: 'member1@example.test',
    displayName: '테스트 회원',
    provider: 'google',
    createdAt: now,
    lastLoginAt: now,
    role: 'user',
    isAdmin: false,
    isTrainer: false,
    isApproved: false,
    isPremium: false,
    ...overrides,
  };
}

before(async () => {
  env = await h.initRulesEnv({projectId: 'dfet-rules-snack-member'});
});

after(async () => {
  await env.cleanup();
});

beforeEach(async () => {
  await env.clearFirestore();
  await h.seed(env, {
    [`users/${member2}`]: newUserDoc({email: 'member2@example.test'}),
    [`users/${member2}/snack/profile`]: profileFixture,
    [`users/${member2}/snackLogs/${slotLog.id}`]: slotLog.data,
  });
});

describe('first sign-in creates users/{uid}', () => {
  test('member creates own users doc with the legacy fields', async () => {
    await assertSucceeds(setDoc(doc(h.memberDb(env, member1), `users/${member1}`), newUserDoc()));
  });

  test('member cannot approve, promote or create someone else', async () => {
    const db = h.memberDb(env, member1);
    await assertFails(setDoc(doc(db, `users/${member1}`), newUserDoc({isApproved: true})));
    await assertFails(setDoc(doc(db, `users/${member1}`), newUserDoc({isPremium: true})));
    await assertFails(setDoc(doc(db, `users/${member1}`), newUserDoc({role: 'admin'})));
    await assertFails(setDoc(doc(db, `users/${member1}`), newUserDoc({isAdmin: true})));
    await assertFails(setDoc(doc(db, 'users/someoneElse'), newUserDoc()));
  });

  test('signing in again may update lastLoginAt but not approval', async () => {
    await h.seed(env, {[`users/${member1}`]: newUserDoc()});
    const db = h.memberDb(env, member1);
    await assertSucceeds(updateDoc(doc(db, `users/${member1}`), {lastLoginAt: Date.now()}));
    await assertFails(updateDoc(doc(db, `users/${member1}`), {isApproved: true}));
  });
});

describe('snack profile users/{uid}/snack/profile', () => {
  test('owner writes and reads the sign-up profile', async () => {
    const db = h.memberDb(env, member1);
    const ref = doc(db, `users/${member1}/snack/profile`);
    await assertSucceeds(setDoc(ref, {...profileFixture, agreedAt: serverTimestamp()}));
    await assertSucceeds(getDoc(ref));
  });

  test('another member and signed-out users cannot read or write it', async () => {
    const other = h.memberDb(env, member1);
    await assertFails(getDoc(doc(other, `users/${member2}/snack/profile`)));
    await assertFails(setDoc(doc(other, `users/${member2}/snack/profile`), profileFixture));
    const anon = env.unauthenticatedContext().firestore();
    await assertFails(getDoc(doc(anon, `users/${member2}/snack/profile`)));
  });

  test('admin can read it (admin web)', async () => {
    await assertSucceeds(getDoc(doc(h.adminDb(env), `users/${member2}/snack/profile`)));
  });
});

describe('snack logs users/{uid}/snackLogs and favorites', () => {
  test('owner saves a slot log by {date}_{slot}, a library log by its app id, and lists a day', async () => {
    const db = h.memberDb(env, member1);
    const logs = collection(db, `users/${member1}/snackLogs`);
    await assertSucceeds(setDoc(doc(logs, slotLog.id), {...slotLog.data, savedAt: serverTimestamp()}));
    await assertSucceeds(setDoc(doc(logs, libraryLog.id), {...libraryLog.data, savedAt: serverTimestamp()}));
    await assertSucceeds(getDocs(query(logs, where('date', '==', slotLog.data.date))));
  });

  test('owner keeps favorites in one document', async () => {
    const ref = doc(h.memberDb(env, member1), `users/${member1}/snack/favorites`);
    await assertSucceeds(setDoc(ref, {exerciseIds: arrayUnion('chair-squat'), updatedAt: serverTimestamp()}, {merge: true}));
    await assertSucceeds(getDoc(ref));
  });

  test('another member cannot list or write logs', async () => {
    const db = h.memberDb(env, member1);
    const logs = collection(db, `users/${member2}/snackLogs`);
    await assertFails(getDocs(query(logs, where('date', '==', slotLog.data.date))));
    await assertFails(setDoc(doc(logs, slotLog.id), slotLog.data));
    await assertFails(setDoc(doc(db, `users/${member2}/snack/favorites`), {exerciseIds: []}));
  });
});
