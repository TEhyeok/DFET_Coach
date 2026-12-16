'use strict';

// The native member apps keep their data in the named Firestore database in Seoul (CHJ 2026-12-16).
// The apps, firebase.json (rules deploy) and deleteOwnAccount must name the same database, and the
// legacy (default) database keeps its rules. Values are read from the files under test.

const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');
const {MEMBER_DATABASE} = require('../../src/shared/memberDatabase');

const repoRoot = path.resolve(__dirname, '../../..');

function read(relativePath) {
  return fs.readFileSync(path.join(repoRoot, relativePath), 'utf8');
}

test('member database is a valid named Firestore database id, not (default)', () => {
  assert.match(MEMBER_DATABASE, /^[a-z][a-z0-9-]{2,61}[a-z0-9]$/);
  assert.notEqual(MEMBER_DATABASE, '(default)');
});

test('iOS and Android name the same member database', () => {
  const swift = read('member_ios/DFET/Data/FirestoreStores.swift');
  const swiftId = swift.match(/^\s*static let id = "([^"]+)"$/m);
  assert.ok(swiftId, 'member_ios MemberDatabase.id is missing');
  assert.equal(swiftId[1], MEMBER_DATABASE);
  assert.doesNotMatch(swift, /Firestore\.firestore\(\)/, 'iOS must not use the (default) database');

  const kotlin = read('member_android/app/src/main/java/kr/co/dfet/coach/app/data/FirestoreStores.kt');
  const kotlinId = kotlin.match(/^\s*const val ID = "([^"]+)"$/m);
  assert.ok(kotlinId, 'member_android MemberDatabase.ID is missing');
  assert.equal(kotlinId[1], MEMBER_DATABASE);
  assert.doesNotMatch(kotlin, /FirebaseFirestore\.getInstance\(\)/, 'Android must not use the (default) database');
});

test('firebase.json deploys the same rules to (default) and the member database', () => {
  const {firestore} = JSON.parse(read('firebase.json'));
  assert.ok(Array.isArray(firestore), 'firestore must be the multi-database (array) form');
  const [first] = firestore;
  // firebase deploy only ever creates the first database; it must be the existing (default).
  assert.equal(first.database, '(default)');
  const member = firestore.find((entry) => entry.database === MEMBER_DATABASE);
  assert.ok(member, `firebase.json has no entry for ${MEMBER_DATABASE}`);
  assert.equal(member.location, 'asia-northeast3');
  assert.equal(member.rules, first.rules);
});

test('deleteOwnAccount also clears users/{uid} in the member database', () => {
  const index = read('functions/index.js');
  const start = index.indexOf('exports.deleteOwnAccount');
  assert.ok(start >= 0, 'deleteOwnAccount export is missing');
  const end = index.indexOf('\nexports.', start + 1);
  const body = index.slice(start, end < 0 ? undefined : end);
  assert.match(body, /getFirestore\(MEMBER_DATABASE\)/);
  assert.match(body, /recursiveDelete\(memberDb\.collection\('users'\)\.doc\(uid\)\)/);
  // The member data goes before the auth account, so a failure leaves the account to retry with.
  assert.ok(body.indexOf('memberDb.recursiveDelete') < body.indexOf('deleteUser(uid)'));
});
