'use strict';

// 탈퇴할 때 서울 DB에서 회원 앱이 지울 수 없는 문서를 지운다(deleteOwnAccount가 부른다).
// - memberVerifications/{uid}, emailCodes/{uid}: 이메일 인증(이슈 #225)
// - activityEvents(uid == 회원): 사용 기록(이슈 #226). 많을 수 있어 400개씩 나눠 지운다.

const BATCH_SIZE = 400;

async function deleteMemberRecords(db, uid) {
  await Promise.all([
    db.collection('memberVerifications').doc(uid).delete(),
    db.collection('emailCodes').doc(uid).delete(),
  ]);
  const events = db.collection('activityEvents').where('uid', '==', uid).limit(BATCH_SIZE);
  for (;;) {
    const snapshot = await events.get();
    if (snapshot.empty) return;
    const batch = db.batch();
    snapshot.docs.forEach((document) => batch.delete(document.ref));
    await batch.commit();
    if (snapshot.size < BATCH_SIZE) return;
  }
}

module.exports = {BATCH_SIZE, deleteMemberRecords};
