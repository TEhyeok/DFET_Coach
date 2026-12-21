'use strict';

// 회원 이메일 인증(이슈 #225). 앱이 이메일을 보내면 6자리 번호를 메일로 보내고, 번호를 맞히면
// 서울 DB `memberVerifications/{uid}`에 인증한 주소와 소속을 남긴다. 그 문서는 서버만 쓴다(firestore.rules).
//
// 소속 판정(소유자 카드, 2026-12-17): 동아대 학생 메일은 `학번@dau.ac.kr`로 만든다.
// 2026-12-21: 학교 메일 도메인을 donga.ac.kr에서 dau.ac.kr로 바꿨다(소유자 요청). 이미 인증된 문서는 그대로 둔다.
// - @dau.ac.kr이고 아이디가 숫자만 → student
// - 그 밖의 @dau.ac.kr → staff
// - 다른 도메인 → general
// 주소를 그대로 남기므로 규칙이 바뀌면 다시 나눌 수 있다. 판정은 이 파일의 classifyEmail 한 곳에만 둔다.
//
// 번호는 해시로만 `emailCodes/{uid}`에 둔다(클라이언트 접근 없음). 10분 유효, 다시 보내기 60초 간격,
// 하루(서울 날짜) 5번, 틀린 번호 5번이면 새 번호를 받아야 한다.

const {createHash, randomInt} = require('node:crypto');
const {getFirestore, Timestamp} = require('firebase-admin/firestore');
const {defineSecret} = require('firebase-functions/params');
const {requireAuth} = require('../shared/auth');
const {fail, ok} = require('../shared/errors');
const {MEMBER_DATABASE} = require('../shared/memberDatabase');
const {callableV2} = require('../shared/region');

const SCHOOL_DOMAIN = 'dau.ac.kr';
const CODE_TTL_MS = 10 * 60 * 1000;
const RESEND_INTERVAL_MS = 60 * 1000;
const DAILY_SEND_LIMIT = 5;
const MAX_ATTEMPTS = 5;
const EMAIL_MAX_LENGTH = 254;
// 흔한 주소 모양만 받는다(공백·꺾쇠 없이 아이디@도메인.최상위).
const EMAIL_PATTERN = /^[a-z0-9._%+-]{1,64}@[a-z0-9-]+(\.[a-z0-9-]+)*\.[a-z]{2,}$/;

function normalizeEmail(raw) {
  const email = typeof raw === 'string' ? raw.trim().toLowerCase() : '';
  if (email.length === 0 || email.length > EMAIL_MAX_LENGTH || !EMAIL_PATTERN.test(email)) {
    fail('invalid-argument', 'email.invalid', {fields: ['email']});
  }
  return email;
}

function classifyEmail(email) {
  const at = email.lastIndexOf('@');
  const local = email.slice(0, at);
  const domain = email.slice(at + 1);
  if (domain !== SCHOOL_DOMAIN) return {domain, affiliation: 'general'};
  return {domain, affiliation: /^[0-9]+$/.test(local) ? 'student' : 'staff'};
}

function hashCode(uid, code) {
  return createHash('sha256').update(`${uid}:${code}`).digest('hex');
}

// 서울 날짜(YYYY-MM-DD). 하루 보내기 횟수를 센다.
function seoulDay(millis) {
  return new Date(millis + 9 * 60 * 60 * 1000).toISOString().slice(0, 10);
}

function mailContent(code) {
  return {
    subject: `[D-FET] 이메일 인증번호 ${code}`,
    text: [
      `D-FET 앱 이메일 인증번호는 ${code} 입니다.`,
      '10분 안에 앱에 입력해 주세요.',
      '직접 요청하지 않았다면 이 메일은 지워 주세요.',
      '',
      '동아기능성운동트레이닝센터 (051-200-7890)',
    ].join('\n'),
  };
}

// deps: {db, sendMail({to, subject, text}), nowMillis(), newCode()}
async function sendCore(deps, context, data) {
  const uid = requireAuth(context);
  const email = normalizeEmail(data && data.email);
  const now = deps.nowMillis();
  const code = deps.newCode();
  const ref = deps.db.collection('emailCodes').doc(uid);

  await deps.db.runTransaction(async (tx) => {
    const snapshot = await tx.get(ref);
    const previous = snapshot.exists ? snapshot.data() : null;
    if (previous && now - previous.sentAt.toMillis() < RESEND_INTERVAL_MS) {
      fail('resource-exhausted', 'emailCode.tooSoon');
    }
    const day = seoulDay(now);
    const sentToday = previous && previous.day === day ? previous.sendCount : 0;
    if (sentToday >= DAILY_SEND_LIMIT) fail('resource-exhausted', 'emailCode.dailyLimit');
    tx.set(ref, {
      email,
      codeHash: hashCode(uid, code),
      expiresAt: Timestamp.fromMillis(now + CODE_TTL_MS),
      attempts: 0,
      sentAt: Timestamp.fromMillis(now),
      day,
      sendCount: sentToday + 1,
    });
  });

  try {
    await deps.sendMail({to: email, ...mailContent(code)});
  } catch (error) {
    // 주소·번호는 기록하지 않는다.
    console.error('email code send failed', error && error.code);
    fail('failed-precondition', 'emailCode.sendFailed');
  }
  return ok({expiresInSeconds: CODE_TTL_MS / 1000});
}

async function confirmCore(deps, context, data) {
  const uid = requireAuth(context);
  const code = typeof data?.code === 'string' ? data.code.trim() : '';
  if (!/^[0-9]{6}$/.test(code)) fail('invalid-argument', 'emailCode.invalid', {fields: ['code']});
  const now = deps.nowMillis();
  const codeRef = deps.db.collection('emailCodes').doc(uid);
  const verificationRef = deps.db.collection('memberVerifications').doc(uid);

  // 틀린 번호는 시도 횟수를 올린 뒤(트랜잭션을 마친 뒤) 알린다. 안에서 던지면 횟수가 되돌아간다.
  const outcome = await deps.db.runTransaction(async (tx) => {
    const snapshot = await tx.get(codeRef);
    if (!snapshot.exists) return {error: 'emailCode.missing'};
    const pending = snapshot.data();
    if (pending.expiresAt.toMillis() <= now) return {error: 'emailCode.expired'};
    if (pending.attempts >= MAX_ATTEMPTS) return {error: 'emailCode.tooManyAttempts'};
    if (pending.codeHash !== hashCode(uid, code)) {
      tx.update(codeRef, {attempts: pending.attempts + 1});
      return {error: 'emailCode.wrong', attemptsLeft: MAX_ATTEMPTS - pending.attempts - 1};
    }
    const {domain, affiliation} = classifyEmail(pending.email);
    const verification = {
      email: pending.email,
      domain,
      affiliation,
      verifiedAt: Timestamp.fromMillis(now),
      schemaVersion: 1,
    };
    tx.set(verificationRef, verification);
    tx.delete(codeRef);
    return {verification};
  });

  if (outcome.error === 'emailCode.wrong') {
    fail('invalid-argument', 'emailCode.wrong', {violations: [{attemptsLeft: outcome.attemptsLeft}]});
  }
  if (outcome.error) fail('failed-precondition', outcome.error);
  const {email, affiliation} = outcome.verification;
  return ok({email, affiliation});
}

// 보내는 계정: smtps://아이디:앱비밀번호@smtp.gmail.com:465 같은 SMTP 주소(비밀). 배포 때 소유자가 정한다.
const mailSmtpUrl = defineSecret('MAIL_SMTP_URL');
const isFunctionsEmulator = process.env.FUNCTIONS_EMULATOR === 'true';

function smtpSender() {
  let transport;
  return async ({to, subject, text}) => {
    const url = process.env.MAIL_SMTP_URL || mailSmtpUrl.value();
    if (!transport) {
      // 배포 묶음을 읽을 때(테스트 포함)는 nodemailer를 불러오지 않는다.
      transport = require('nodemailer').createTransport(url);
    }
    const from = decodeURIComponent(new URL(url).username);
    await transport.sendMail({from: `"D-FET" <${from}>`, to, subject, text});
  };
}

function liveDeps() {
  return {
    db: getFirestore(MEMBER_DATABASE),
    sendMail: smtpSender(),
    nowMillis: () => Date.now(),
    newCode: () => String(randomInt(0, 1000000)).padStart(6, '0'),
  };
}

let deps;
const lazyDeps = () => (deps ||= liveDeps());
const secrets = isFunctionsEmulator ? [] : [mailSmtpUrl];

const sendEmailCode = callableV2((data, context) => sendCore(lazyDeps(), context, data), {secrets});
const confirmEmailCode = callableV2((data, context) => confirmCore(lazyDeps(), context, data));

module.exports = {
  CODE_TTL_MS,
  DAILY_SEND_LIMIT,
  MAX_ATTEMPTS,
  RESEND_INTERVAL_MS,
  classifyEmail,
  confirmCore,
  confirmEmailCode,
  hashCode,
  mailContent,
  normalizeEmail,
  sendCore,
  sendEmailCode,
  seoulDay,
};
