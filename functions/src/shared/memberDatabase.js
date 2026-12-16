'use strict';

// Firestore database of the new native member apps (member_ios, member_android).
//
// CHJ decided on 2026-12-16 (decision card "지금 서울로 옮기기") to keep the new apps' data in Seoul
// without deleting the existing US database. A database's location cannot change, so the apps use a
// named database `seoul` in asia-northeast3. The legacy `(default)` database stays in nam5 and keeps
// serving the Flutter app, admin web and every other function; nothing there is moved or deleted.
// This replaces the delete-and-recreate step of DF-942 for Firestore.
//
// The same id is in member_ios (MemberDatabase.id), member_android (MemberDatabase.ID) and
// firebase.json; test/unit/member-database.test.js keeps them equal.

const MEMBER_DATABASE = 'seoul';

module.exports = {MEMBER_DATABASE};
