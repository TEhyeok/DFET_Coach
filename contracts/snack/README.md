# contracts/snack/ — 스낵 운동 데이터 형식

네이티브 회원 앱(`member_ios/`, `member_android/`)과 관리자 웹이 같이 쓰는 스낵 운동 데이터 형식이에요.
`tool/contracts/generate.mjs`의 대상이 아니고, 두 앱이 이 JSON을 직접 읽어요.

| 파일 | 내용 |
| --- | --- |
| `exercise.schema.json` | Firestore `snackExercises/{id}` 문서 하나의 형식 |
| `fixtures/exercises.json` | 미리보기·테스트용 운동 7개. 두 앱이 번들로 넣어 가짜 데이터로 써요 |
| `session.schema.json` | 스낵 하나(동작 묶음): 동작 순서, 동작마다 몇 초, 동작 사이 쉬는 초 |
| `fixtures/sessions.json` | 미리보기·테스트용 스낵 4개(몸 깨우기, 하체 깨우기, 상체 깨우기, 앉은 몸 풀기) |
| `program.schema.json` | Firestore `snackPrograms/{id}` 편성 하나의 형식 |
| `fixtures/program.json` | 미리보기·테스트용 1주 편성. 시간대마다 스낵 ID를 넣어요 |
| `profile.schema.json` | 가입 정보 `users/{uid}/snack/profile`(이름, 출생 연도, 소속, 동의 버전) |
| `fixtures/profile.json` | 두 앱이 만드는 가입 정보 문서가 이 모양과 같은지 테스트해요 |
| `log.schema.json` | 운동 기록 `users/{uid}/snackLogs/{id}` |
| `fixtures/logs.json` | 시간대 기록 하나(`sessionId`), 운동 목록 기록 하나(`exerciseId`). 두 앱의 기록 문서가 이 모양과 같은지 테스트해요 |
| `consent.schema.json` | 가입 화면에서 펼쳐 보는 동의 문서(이용약관, 개인정보 수집·이용 필수·선택, 운동 알림) |
| `fixtures/consent.json` | 동의 문서 초안. 두 앱이 번들로 넣어 가입 화면에 그대로 보여 줘요 |
| `photos/` | 앱에 넣는 실사 사진(JPEG). 두 앱이 번들 맨 위에 넣어요(아래 '사진') |

값 규칙

- 키와 코드 값은 영문 camelCase, 화면 글자는 앱이 코드 값에서 만들어요(`bodyPart: lowerBody` → "하체").
- `videoUrl`이 `null`이면 앱은 자리 표시 화면을 보여 줘요. 실제 영상이 준비되면 주소만 채워요.
- 운동 이름·동작 설명은 자리 표시 값이에요. 실제 문구는 콘텐츠 준비 때 바꿔요.

사진(`photos/`)

- 동작 사진 `move-<운동 ID>.jpg`: 세로 4:5, 1080×1350. 밝은 회색 스튜디오 바탕에 사람이 높이의 약 80%예요. 카드·상세는 사진 전체를 보이고 글자는 사진 아래에 둬요. 플레이어는 사진 전체를 둥근 카드에 넣고 옆을 흐린 사진으로 채워요. 사진이 없는 운동은 남색 자리 표시가 보여요.
- 홈 위쪽 `hero-home-<시간대>.jpg`(`morning`·`lunch`·`afternoon`): 가로 2:1, 1600×800. 지금 시각으로 골라요(11시 전 아침, 15시 전 점심, 그 뒤 오후). 왼쪽은 인사말 자리라서, 원본(5:4)을 사진마다 잘라 얼굴이 가로 75~82%, 세로 40% 안팎에 오게 넣어요.
- 로그인 바탕 `hero-login.jpg`: 세로 9:16, 1440×2560. 인물은 위쪽, 아래쪽은 로고·버튼 자리예요.
- 원본은 사진 스레드가 Higgsfield(Nano Banana 3)로 만든 PNG이고, 앱에는 JPEG(품질 80)로 줄여 넣어요. 바꿀 때는 같은 이름으로 덮어써요.

스낵(동작 묶음)

- 시간대 스낵 하나는 동작 1~6개(예시는 3개)를 차례로 해요. 동작마다 10~120초, 동작이 끝나면 쉬는 시간(`restSeconds`, 0~30초) 뒤 저절로 다음 동작으로 넘어가요.
- 스낵 길이 = 동작 초의 합 + 쉬는 초 × (동작 수 − 1). 화면에는 분으로 반올림해 보여 줘요(170초 → 3분).
- 스낵에 없는 운동 ID는 앱이 빼고, 남는 동작이 없으면 그 시간대는 비어요.
- 라이브러리에서 고른 동작 하나는 스낵 없이 그 운동의 `durationSeconds`만큼 한 번 해요.

편성 계산

- 그날 스낵 = `days[(그날 − startDate 일수) mod days 개수]`의 시간대별 스낵 ID. startDate보다 앞선 날도 같은 식으로 돌아요.
- 알림 시각은 편성에 없고, 이용자가 고른 시간대별 시각(기본 09:00 / 12:30 / 16:00)을 써요.
- 시간대를 비워 두면 그날 그 시간대에는 운동도 알림도 없어요.

회원 데이터(로그인 뒤)

- 로그인하면 `users/{uid}`가 없을 때만 기존 앱과 같은 필드로 만들어요(`role: user`, `isAdmin`·`isTrainer`·`isApproved`·`isPremium`은 `false`, `createdAt`·`lastLoginAt`은 밀리초 숫자). 지금 create 규칙은 네 필드가 모두 있어야 통과해요. 다시 로그인하면 `lastLoginAt`만 고쳐요.
- 가입 정보·기록·즐겨찾기는 `users/{uid}` 아래에 있어 기존 보안 규칙(본인 읽기·쓰기, 관리자 전체)을 그대로 따라요. 규칙 테스트: `functions/test/rules/snack_member.rules.test.js`.
- 즐겨찾기는 `users/{uid}/snack/favorites` 문서의 `exerciseIds` 배열이에요.
- 시간대 기록은 한 스낵을 다 했을 때(마지막 동작까지, 넘기기로 끝나도) `sessionId`로 한 번 남겨요. 중간에 그만두면 남기지 않아요. 라이브러리에서 한 동작은 `exerciseId`로 남겨요(시간대 없음). 기록 형식 버전(`schemaVersion`)은 1 그대로예요.
- 알림 설정은 기기마다 따로 저장해요(휴대폰마다 알림을 따로 예약하므로). 가입 때 고른 값만 `alarmOptIn`으로 남겨요.
- 동의 버전(`termsVersion`, `privacyVersion`, `optionalInfoVersion`)은 `fixtures/consent.json`의 문서 버전이에요.
- 출생 연도·소속은 [선택] 출생 연도·소속 수집·이용에 동의했을 때만 저장하고, 그때 `optionalInfoVersion`을 남겨요. 동의하지 않으면 세 필드 모두 없어요.

동의 문서(`fixtures/consent.json`)

- 법률 검토 전 초안이에요. 운영 기관은 동아기능성운동트레이닝센터예요. 보유 기간은 '탈퇴할 때까지, 탈퇴하면 지체 없이 지움'으로 정했어요. `[문의처]` 자리는 정해지면 채워요.
- 개인정보 문서는 [개인정보 포털](https://www.privacy.go.kr)의 동의서 예시 형식을 따라요: 안내 문장(`intro`) 다음에 수집·이용 목적, 수집 항목, 보유 및 이용 기간, 동의를 거부할 권리. 서비스에 꼭 필요한 정보는 [필수] `privacy`, 없어도 되는 출생 연도·소속은 [선택] `optionalInfo`로 나눠 받아요.
- 문구를 바꾸면 그 문서의 `version`을 올리고, 두 앱의 `ConsentVersion`도 같은 값으로 바꿔요(두 앱 테스트가 같은지 확인해요).
- 두 개인정보 문서에는 법이 정한 네 가지 고지(위 네 제목, 거부 권리 문단에 불이익 포함)가 제목 그대로 있어야 해요(두 앱 테스트가 확인해요).
- 위탁, 국외 이전, 파기, 권리 행사, 보호책임자 같은 내용은 동의서가 아니라 따로 만드는 개인정보 처리방침에 들어가요.
- 운동·편성처럼 관리자 웹이 생기면(PR 7) 서버에 게시한 문서를 읽도록 바꿔요(`consentDocumentVersions`, docs/v1/12 §4.8).
