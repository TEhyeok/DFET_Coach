# contracts/snack/ — 스낵 운동 데이터 형식

네이티브 회원 앱(`member_ios/`, `member_android/`)과 관리자 웹이 같이 쓰는 스낵 운동 데이터 형식이에요.
`tool/contracts/generate.mjs`의 대상이 아니고, 두 앱이 이 JSON을 직접 읽어요.

| 파일 | 내용 |
| --- | --- |
| `exercise.schema.json` | Firestore `snackExercises/{id}` 문서 하나의 형식 |
| `fixtures/exercises.json` | 1차 동작 44개(프로그램 초안의 동작 번호 `code`, 난이도 1·2·3단계 `levels`). 34개는 프로그램 초안에서, 부위별 스트레칭 `S07`~`S16` 10개는 빈 부위를 채우려고 더했어요. 두 앱이 번들로 넣어 써요. 트레이너 검토 전이에요 |
| `session.schema.json` | 스낵 하나(동작 묶음): 동작 순서, 동작마다 몇 초, 동작 사이 쉬는 초 |
| `fixtures/sessions.json` | 스낵 48개: 16주 × 아침·점심·오후(`w01-morning` … `w16-afternoon`). 동작마다 그 주의 난이도 단계(`level`) |
| `program.schema.json` | Firestore `snackPrograms/{id}` 편성 하나의 형식 |
| `fixtures/program.json` | 1학기 16주 편성(112일, 2027-03-01 월요일 시작). 같은 주에는 날마다 같은 스낵, 8주·15~16주는 시험 주간이라 가볍게 넣었어요(학사일정이 나오면 옮겨요) |
| `profile.schema.json` | 가입 정보 `users/{uid}/snack/profile`(이름, 출생 연도, 소속, 동의 버전) |
| `fixtures/profile.json` | 두 앱이 만드는 가입 정보 문서가 이 모양과 같은지 테스트해요 |
| `log.schema.json` | 운동 기록 `users/{uid}/snackLogs/{id}` |
| `fixtures/logs.json` | 시간대 기록 하나(`sessionId`), 운동 목록 기록 하나(`exerciseId`). 두 앱의 기록 문서가 이 모양과 같은지 테스트해요 |
| `consent.schema.json` | 가입 화면에서 펼쳐 보는 동의 문서(이용약관, 개인정보 수집·이용 필수·선택, 운동 알림) |
| `fixtures/consent.json` | 동의 문서 초안. 두 앱이 번들로 넣어 가입 화면에 그대로 보여 줘요 |
| `photos/` | 앱에 넣는 실사 사진(JPEG). 두 앱이 번들 맨 위에 넣어요(아래 '사진') |
| `splash/` | 로딩·로그인 화면의 1번 로고(PNG)와 동작 사진 타일(JPEG). 두 앱이 번들 맨 위에 넣어요(아래 '로딩 화면') |

값 규칙

- 키와 코드 값은 영문 camelCase, 화면 글자는 앱이 코드 값에서 만들어요(`bodyPart: lowerBody` → "하체").
- `videoUrl`이 `null`이면 앱은 자리 표시 화면을 보여 줘요. 실제 영상이 준비되면 주소만 채워요.
- 운동 이름·하는 법·주의·단계는 프로그램 초안을 따른 1차 문구예요. 트레이너 검토 뒤 바꿔요.

사진(`photos/`)

- 동작 사진 `move-<운동 ID>.jpg`: 세로 4:5, 1080×1350. 밝은 회색 스튜디오 바탕에 사람이 높이의 약 80%예요. 카드·상세는 사진 전체를 보이고 글자는 사진 아래에 둬요. 플레이어는 사진 전체를 둥근 카드에 넣고 옆을 흐린 사진으로 채워요. 사진이 없는 운동은 남색 자리 표시가 보여요.
- 원본은 사진 스레드가 Higgsfield(Nano Banana 3)로 만든 PNG이고, 앱에는 JPEG(품질 80)로 줄여 넣어요. 바꿀 때는 같은 이름으로 덮어써요.

로딩 화면(`splash/`)

- `splash-logo.png`: 1번 로고(흰색 D-FET, "Dong-A Functional Exercise Training / All about the movement"), 투명 바탕, 869×220. 예전 앱(`dfet_final`)의 `assets/image/dfet_logo.png`에서 빈 테두리만 잘랐어요.
- `tile-<운동 ID>.jpg`: 동작 사진을 사람 둘레로 정사각형으로 잘라 남색으로 물들인 타일(어두운 #0A1228부터 밝은 #4A62A0까지, 원래 색 12%를 남김), 384×384, JPEG 품질 80. 21개라 휴대폰 화면(3칸 × 7줄)에서 같은 사진이 두 번 나오지 않아요.
- 로딩 화면은 남색 바탕 가운데에 로고를 두고, 타일이 맨 아랫줄부터 칸 가운데에서 작게 생겨 커지며 1.7초쯤에 화면을 채워요(GetSet 로딩처럼). 로고 뒤는 둥글게 어둡게 깔아 글씨가 보이게 해요.
- 로그인 화면도 같은 무대를 깔고 로고만 위쪽 빈 곳 가운데로 올리고, 글·버튼 뒤는 짙은 남색으로 깔아요(사람 사진을 따로 쓰지 않아요).
- 동작 사진을 바꾸면 타일도 다시 만들어요. 로딩 화면에 쓰는 동작과 차례는 두 앱의 `LaunchMosaic`에 있어요.

스낵(동작 묶음)

- 시간대 스낵 하나는 동작 1~6개(1차 편성은 3~4개)를 차례로 해요. 동작마다 10~120초, 동작이 끝나면 쉬는 시간(`restSeconds`, 0~30초) 뒤 저절로 다음 동작으로 넘어가요.
- 스낵의 동작에 `level`(1~3)이 있으면 플레이어가 "2단계"와 그 단계에서 바꾸는 점(운동 `levels`의 그 순서 문장)을 보여 줘요. 라이브러리 상세는 세 단계를 모두 보여 주고, 라이브러리에서 연 동작 하나는 단계 없이 운동의 난이도(쉬움·보통·어려움)를 보여 줘요.
- 스낵 길이 = 동작 초의 합 + 쉬는 초 × (동작 수 − 1). 홈 스낵 카드는 그대로 보여 주고(170초 → 2분 50초), 알림·기록·플레이어 제목은 분으로 반올림해요(170초 → 3분).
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
- 기록 탭은 고른 달과 최근 4주의 기록을 날짜(`date`) 범위로 읽어요(한 필드 조회라 복합 색인이 필요 없어요). 느낌(`feeling`)은 다 한 기록에만 남기고, 같은 문서의 `feeling` 필드만 고쳐요. 라이브러리 기록은 읽어 온 문서 ID로 찾아요.
- 내 정보 > 정보 고치기는 이름과 [선택] 출생 연도·소속을 고쳐요. `agreedAt`은 그대로 두고 `updatedAt`(서버 시각)을 남겨요. 선택 동의를 끄면 출생 연도·소속·`optionalInfoVersion` 필드를 지우고(동의 철회), 새로 동의하면 지금 문서 버전을 남겨요.
- 회원 탈퇴는 한 번 더 로그인한 뒤 `snackLogs` 전부, `snack/profile`, `snack/favorites`를 지우고, `users/{uid}`의 `email`·`displayName`·`photoURL`·`provider` 필드를 지워요(Apple 로그인이면 Apple 토큰도 철회해요). 그다음 기존 앱과 같은 서버 함수 `deleteOwnAccount`(asia-northeast3)를 불러 `users/{uid}` 문서와 그 아래 기존 앱 기록, 올린 파일, 로그인 계정까지 지워요. `users/{uid}` 문서는 규칙상 본인이 지울 수 없어서 서버가 지워요.

동의 문서(`fixtures/consent.json`)

- 법률 검토 전 초안이에요. 운영 기관은 동아기능성운동트레이닝센터예요. 보유 기간은 '탈퇴할 때까지, 탈퇴하면 지체 없이 지움'으로 정했어요. `[문의처]` 자리는 정해지면 채워요.
- 개인정보 문서는 [개인정보 포털](https://www.privacy.go.kr)의 동의서 예시 형식을 따라요: 안내 문장(`intro`) 다음에 수집·이용 목적, 수집 항목, 보유 및 이용 기간, 동의를 거부할 권리. 서비스에 꼭 필요한 정보는 [필수] `privacy`, 없어도 되는 출생 연도·소속은 [선택] `optionalInfo`로 나눠 받아요.
- 문구를 바꾸면 그 문서의 `version`을 올리고, 두 앱의 `ConsentVersion`도 같은 값으로 바꿔요(두 앱 테스트가 같은지 확인해요).
- 두 개인정보 문서에는 법이 정한 네 가지 고지(위 네 제목, 거부 권리 문단에 불이익 포함)가 제목 그대로 있어야 해요(두 앱 테스트가 확인해요).
- 위탁, 국외 이전, 파기, 권리 행사, 보호책임자 같은 내용은 동의서가 아니라 따로 만드는 개인정보 처리방침에 들어가요.
- 운동·편성처럼 관리자 웹이 생기면(PR 7) 서버에 게시한 문서를 읽도록 바꿔요(`consentDocumentVersions`, docs/v1/12 §4.8).
