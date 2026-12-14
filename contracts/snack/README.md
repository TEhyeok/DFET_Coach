# contracts/snack/ — 스낵 운동 데이터 형식

네이티브 회원 앱(`member_ios/`, `member_android/`)과 관리자 웹이 같이 쓰는 스낵 운동 데이터 형식이에요.
`tool/contracts/generate.mjs`의 대상이 아니고, 두 앱이 이 JSON을 직접 읽어요.

| 파일 | 내용 |
| --- | --- |
| `exercise.schema.json` | Firestore `snackExercises/{id}` 문서 하나의 형식 |
| `fixtures/exercises.json` | 미리보기·테스트용 운동 6개. 두 앱이 번들로 넣어 가짜 데이터로 써요 |
| `program.schema.json` | Firestore `snackPrograms/{id}` 편성 하나의 형식 |
| `fixtures/program.json` | 미리보기·테스트용 1주 편성 |
| `profile.schema.json` | 가입 정보 `users/{uid}/snack/profile`(이름, 출생 연도, 소속, 동의 버전) |
| `fixtures/profile.json` | 두 앱이 만드는 가입 정보 문서가 이 모양과 같은지 테스트해요 |
| `log.schema.json` | 운동 기록 `users/{uid}/snackLogs/{id}` |
| `fixtures/logs.json` | 시간대 기록 하나, 운동 목록 기록 하나. 두 앱의 기록 문서가 이 모양과 같은지 테스트해요 |

값 규칙

- 키와 코드 값은 영문 camelCase, 화면 글자는 앱이 코드 값에서 만들어요(`bodyPart: lowerBody` → "하체").
- `videoUrl`이 `null`이면 앱은 자리 표시 화면을 보여 줘요. 실제 영상이 준비되면 주소만 채워요.
- 운동 이름·동작 설명은 자리 표시 값이에요. 실제 문구는 콘텐츠 준비 때 바꿔요.

편성 계산

- 그날 운동 = `days[(그날 − startDate 일수) mod days 개수]`. startDate보다 앞선 날도 같은 식으로 돌아요.
- 알림 시각은 편성에 없고, 이용자가 고른 시간대별 시각(기본 09:00 / 12:30 / 16:00)을 써요.
- 시간대를 비워 두면 그날 그 시간대에는 운동도 알림도 없어요.

회원 데이터(로그인 뒤)

- 로그인하면 `users/{uid}`가 없을 때만 기존 앱과 같은 필드로 만들어요(`role: user`, `isAdmin`·`isTrainer`·`isApproved`·`isPremium`은 `false`, `createdAt`·`lastLoginAt`은 밀리초 숫자). 지금 create 규칙은 네 필드가 모두 있어야 통과해요. 다시 로그인하면 `lastLoginAt`만 고쳐요.
- 가입 정보·기록·즐겨찾기는 `users/{uid}` 아래에 있어 기존 보안 규칙(본인 읽기·쓰기, 관리자 전체)을 그대로 따라요. 규칙 테스트: `functions/test/rules/snack_member.rules.test.js`.
- 즐겨찾기는 `users/{uid}/snack/favorites` 문서의 `exerciseIds` 배열이에요.
- 알림 설정은 기기마다 따로 저장해요(휴대폰마다 알림을 따로 예약하므로). 가입 때 고른 값만 `alarmOptIn`으로 남겨요.
- 동의 버전 `draft-1`은 약관·개인정보 문서가 준비되면 바꿔요.
