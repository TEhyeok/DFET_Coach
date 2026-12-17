# contracts/snack/ — 스낵 운동 데이터 형식

네이티브 회원 앱(`member_ios/`, `member_android/`)과 관리자 웹이 같이 쓰는 스낵 운동 데이터 형식이에요.
`tool/contracts/generate.mjs`의 대상이 아니고, 두 앱이 이 JSON을 직접 읽어요.

| 파일 | 내용 |
| --- | --- |
| `exercise.schema.json` | Firestore `snackExercises/{id}` 문서 하나의 형식 |
| `fixtures/exercises.json` | 1차 동작 44개(프로그램 초안의 동작 번호 `code`, 난이도 1·2·3단계 `levels`). 34개는 프로그램 초안에서, 부위별 스트레칭 `S07`~`S16` 10개는 빈 부위를 채우려고 더했어요. 두 앱이 번들로 넣어 써요. 트레이너 검토 전이에요 |
| `session.schema.json` | 스낵 하나(동작 묶음): 동작 순서, 동작마다 한 세트 몇 초와 세트 수, 세트·동작 사이 쉬는 초 |
| `fixtures/sessions.json` | 스낵 48개: 16주 × 아침·점심·오후(`w01-morning` … `w16-afternoon`). 동작마다 그 주의 난이도 단계(`level`) |
| `program.schema.json` | Firestore `snackPrograms/{id}` 편성 하나의 형식 |
| `fixtures/program.json` | 1학기 16주 편성(112일, 2027-03-01 월요일 시작). `tool/snack/build_program.mjs`가 만드는 파일이라 직접 고치지 않아요(아래 '편성 계산'). 8주·15~16주는 시험 주간이라 가볍게 넣었어요(학사일정이 나오면 옮겨요) |
| `profile.schema.json` | 가입 정보 `users/{uid}/snack/profile`(이름, 출생 연도, 소속, 동의 버전) |
| `fixtures/profile.json` | 두 앱이 만드는 가입 정보 문서가 이 모양과 같은지 테스트해요 |
| `log.schema.json` | 운동 기록 `users/{uid}/snackLogs/{id}` |
| `fixtures/logs.json` | 시간대 기록 하나(`sessionId`), 운동 목록 기록 하나(`exerciseId`). 두 앱의 기록 문서가 이 모양과 같은지 테스트해요 |
| `verification.schema.json` | 이메일 인증 결과 `memberVerifications/{uid}`(서울 DB, 서버만 씀). 아래 '이메일 인증' |
| `activity.schema.json` | 사용 기록 `activityEvents/{id}`(서울 DB). 아래 '사용 기록' |
| `fixtures/activity.json` | 종류마다 기록 하나. 규칙 테스트와 두 앱이 기록 문서가 이 모양과 같은지 확인해요 |
| `consent.schema.json` | 가입 화면에서 펼쳐 보는 동의 문서(이용약관, 개인정보 수집·이용 필수·선택, 운동 알림) |
| `fixtures/consent.json` | 동의 문서 초안. 두 앱이 번들로 넣어 가입 화면에 그대로 보여 줘요 |
| `photos/` | 앱에 넣는 실사 사진(JPEG). 두 앱이 번들 맨 위에 넣어요(아래 '사진') |
| `splash/` | 1번 로고(PNG: 로딩·로그인 화면용, 앱 안 작은 로고용, DF 심볼)와 스포츠 사진 타일(JPEG). 두 앱이 번들 맨 위에 넣어요(아래 '로딩 화면') |

값 규칙

- 키와 코드 값은 영문 camelCase, 화면 글자는 앱이 코드 값에서 만들어요(`bodyPart: lowerBody` → "하체").
- `videoUrl`이 `null`이면 앱은 아래 `videos/`에 넣은 영상을, 그것도 없으면 동작 사진을 보여 줘요. 서버에서 영상을 내려줄 때 주소를 채워요.
- 운동 이름·하는 법·주의·단계는 프로그램 초안을 따른 1차 문구예요. 트레이너 검토 뒤 바꿔요.

사진(`photos/`)

- 동작 사진 `move-<운동 ID>.jpg`: 세로 4:5, 1080×1350. 밝은 회색 스튜디오 바탕에 사람이 높이의 약 80%예요. 카드·상세는 사진 전체를 보이고 글자는 사진 아래에 둬요. 플레이어는 사진 전체를 둥근 카드에 넣고 옆을 흐린 사진으로 채워요. 사진이 없는 운동은 남색 자리 표시가 보여요.
- 원본은 사진 스레드가 Higgsfield(Nano Banana 3)로 만든 PNG이고, 앱에는 JPEG(품질 80)로 줄여 넣어요. 바꿀 때는 같은 이름으로 덮어써요.

영상(`videos/`)

- 동작 영상 `move-<운동 ID>.mp4`: 가로 16:9(1280×720, 24fps), H.264 High(CRF 23, 원본 14~17 MB를 2 MB 아래로 줄임), 소리 없음, 앞쪽에 색인(faststart). iOS는 앱 번들, Android는 assets에 들어가요. 플레이어와 동작 상세에서 저절로, 소리 없이 되풀이하고 재생 버튼은 없어요. 영상 전체가 보이게 넣고 남는 곳은 영상 가장자리와 비슷한 밝은 회색 스튜디오 색(#CDCBC7)으로 채워요. 플레이어를 일시정지하면 영상도 멈춰요.
- 영상을 찾는 순서는 운동 목록의 `videoUrl`, 이 폴더의 영상, 동작 사진이에요. 영상이 없는 동작은 사진이 보여요.
- 단계마다 자세가 다른 동작(이슈 #234): 기본 영상 `move-<운동 ID>.mp4`는 프로그램이 처음 쓰는 단계의 자세로 찍고, 운동 목록의 `videoLevels`에 그 영상이 맞는 단계를 적어요(지금 13개: M01 M03 M04 M06 S01 S04 S05 S06 L04 L07 U03 C03은 1단계, L03은 2단계). 다른 자세의 단계는 `move-<운동 ID>-l<단계>.mp4`로 따로 넣어요. 플레이어와 동작 상세는 그 단계 영상을 먼저 찾고, 없으면 기본 영상이 그 단계에 맞을 때만 쓰고, 아니면 사진을 보여요. 영상이 글과 다른 자세를 보여 주지 않게 하려는 것이에요. `videoLevels`가 없는 동작은 기본 영상이 모든 단계에 맞아요.
- 원본은 영상 스레드가 Higgsfield로 만든 720p 20초 영상이고(작업 ID는 아래 표), 소유자가 하나씩 보고 통과한 것만 넣어요(이슈 #218). 다시 만든 영상이 통과하면 같은 이름 규칙으로 넣고, 아래 표와 두 앱 테스트(`MoveVideoTest`, `MoveVideoTests`)의 목록을 함께 고쳐요.

| 파일 | 동작 | 원본 작업 | 길이 | 크기 |
|---|---|---|---|---|
| `move-neck-shoulder-stretch.mp4` | M01 목 옆 늘리기 | `926cb43e` | 20초 | 1.6 MB |
| `move-shoulder-roll.mp4` | M02 어깨 으쓱·뒤로 돌리기 | `5277db9f` | 20초 | 1.7 MB |
| `move-ankle-circle.mp4` | M07 발목 돌리기 | `0e43901d` | 20초 | 1.9 MB |
| `move-seated-knee-raise.mp4` | C01 앉아서 무릎 들기 | `4079f1d0` | 20초 | 1.6 MB |
| `move-chair-squat.mp4` | L01 의자 스쿼트 | `c230deeb` | 20초 | 1.6 MB |
| `move-seated-back-twist.mp4` | M04 앉아서 몸통 돌리기 | `48757648` | 9.3초 | 0.7 MB |
| `move-seated-cat-cow.mp4` | M05 앉아서 등 둥글게·펴기 | `5290d016` | 20초 | 1.5 MB |
| `move-wrist-stretch.mp4` | S05 손목·아래팔 늘리기 | `5617e388` | 20초 | 1.7 MB |
| `move-side-stretch.mp4` | S06 옆구리 늘리기 | `727a1e4e` | 20초 | 1.5 MB |
| `move-overhead-reach.mp4` | S16 기지개 켜기 | `48fec1da` | 20초 | 1.5 MB |
| `move-calf-raise.mp4` | L04 발뒤꿈치 들기 | `b62e2b50` | 20초 | 1.6 MB |
| `move-wall-push-up.mp4` | U01 벽 짚고 팔굽혀펴기 | `65c5e8c6` | 8.9초 | 0.7 MB |
| `move-w-raise.mp4` | U03 날개뼈 모으기 (W 동작) | `a8fd56f1` | 20초 | 1.8 MB |
| `move-seated-hamstring-stretch-l2.mp4` | S04 의자에서 뒷허벅지 늘리기 (2단계 자세, 2단계에서만) | `26a1aa84` | 20초 | 1.7 MB |

소리와 음성 안내(`sounds/`, `voice/`, 이슈 #236)

- 영상은 계속 소리 없이 돌고, 플레이어가 신호음과 음성을 따로 내요. 배경 음악은 없어요. 무엇을 언제 낼지는 두 앱의 `PlayerCues`(같은 규칙)가 정해요: 카운트다운에 "아침 스낵을 시작하겠습니다." + 첫 동작 이름("의자 스쿼트입니다."), 동작 시작에 신호음 + "시작하세요." + 핵심 한마디, 좌우를 따로 하는 동작(`sides: 2`)은 세트 절반에 "반대쪽으로 바꿔 주세요.", 마지막 3초는 초마다 신호음(동작이면 "삼 초 남았습니다.", 쉬는 중이면 "셋, 둘, 하나."), 쉬기에 "좋습니다. 잠시 쉬세요. 다음 동작입니다." + 이름(같은 동작 다음 세트면 "한 세트 더 하겠습니다."), 끝에 "수고하셨습니다. 이번 스낵을 모두 마쳤습니다." 안내는 안내 방송식 존댓말이에요.
- `sounds/beep-<tick|start|side|rest|done>.wav`: 앱이 만든 짧은 신호음(22.05 kHz 모노, 0.07~0.54초). 사인파로 직접 합성해 저작권 걱정이 없어요.
- `voice/`: 음성 파일. 공통 12개(`common-<이름>.mp3`)와 동작마다 2개(`move-<운동 ID>-name.mp3`, `move-<운동 ID>-cue.mp3`), 모두 96개. 대본과 파일별 상태는 영상·음성 스레드의 `음성_대본.md`, `manifest.json`이에요. 목소리 ElevenLabs v4 Turbo(Hana), mp3 모노 44.1 kHz 96 kbps, 모두 -16 LUFS(최고점 -1.5 dBTP 이하)로 맞춰서 앱은 파일마다 음량을 바꾸지 않아요. 96개 모두 들어 있어요. 파일이 빠지면 음성만 건너뛰어요(신호음은 나요). Android 테스트가 넣은 파일이 대본의 이름인지 봐요.
- 설정: 내 정보 → 소리와 진동에서 소리, 음성 안내, 진동을 따로 꺼요(이 휴대폰에만 저장, 처음엔 모두 켬). iOS는 오디오 세션 `.ambient`라 무음 스위치를 따르고 듣던 음악과 섞여요. Android는 벨소리 모드가 무음·진동이면 소리를 내지 않고, 음성이 나오는 동안만 듣던 음악을 줄여요.

로딩 화면(`splash/`)

- `splash-logo.png`: 1번 로고(흰색 D-FET, "Dong-A Functional Exercise Training / All about the movement"), 투명 바탕, 869×220. 예전 앱(`dfet_final`)의 `assets/image/dfet_logo.png`에서 빈 테두리만 잘랐어요.
- `logo-mark.png`: 같은 로고에서 위아래 영문 문구만 지운 것(DF 심볼 + D-FET 글자), 869×220. 작은 자리에서 문구가 뭉개지지 않게 앱 안 로고(홈 맨 위, 내 정보 카드)에 써요. 흰색이라 앱이 글자색으로 물들여요.
- `logo-symbol.png`: DF 심볼만, 197×220. 아직 모으지 않은 카드 뒷면(남색)에 7%로 엇갈려 깔아요.
- `tile-<종목>.jpg`: 실제 스포츠 사진 36장(종목마다 하나)을 사람 둘레로 정사각형으로 잘라 남색으로 물들인 타일(어두운 #0A1228부터 밝은 #4A62A0까지, 밝기를 늘려 펴고 원래 색 12%를 남김), 384×384, JPEG 품질 80. 앱을 켤 때마다 36장에서 겹치지 않게 24장을 골라 섞어 깔아요(휴대폰 한 화면은 3칸 × 7줄 = 21칸). 로딩·로그인 화면은 같은 차례를 써요.
- 사진은 모두 Unsplash 무료 라이선스(상업 이용 가능, 출처 표시 의무 없음, Unsplash+ 아님)예요. 얼굴이 잘 안 보이는 컷만 골랐고, 상표·글씨(신발·옷 로고, 골프공 글씨, 간판, 출구 표시, 샌드백 라벨, 바 라벨, 뒤 진열장)는 지웠어요. AI로 만든 사진은 쓰지 않아요(2026-12-16 CHJ: "실제 사진으로 36장"). 사진을 바꾸면 같은 이름으로 덮어쓰고 아래 표를 고쳐요.

| 파일 | 종목 | Unsplash 사진 |
|---|---|---|
| `tile-sprint.jpg` | 단거리 달리기 | [6PujGXV5kyc](https://unsplash.com/photos/6PujGXV5kyc) |
| `tile-basketball.jpg` | 농구 | [CREqtqgBFcU](https://unsplash.com/photos/CREqtqgBFcU) |
| `tile-boxing.jpg` | 복싱 | [xH_TvMt3dSU](https://unsplash.com/photos/xH_TvMt3dSU) |
| `tile-surfing.jpg` | 서핑 | [stj-A6E6II8](https://unsplash.com/photos/stj-A6E6II8) |
| `tile-skateboard.jpg` | 스케이트보드 | [OS2WODdxy1A](https://unsplash.com/photos/OS2WODdxy1A) |
| `tile-climbing.jpg` | 암벽 등반 | [1WsT-wxnaMY](https://unsplash.com/photos/1WsT-wxnaMY) |
| `tile-cycling.jpg` | 도로 사이클 | [yUMQH4tZ5Os](https://unsplash.com/photos/yUMQH4tZ5Os) |
| `tile-mtb.jpg` | 산악자전거 | [W2vKVr4C3Xc](https://unsplash.com/photos/W2vKVr4C3Xc) |
| `tile-soccer.jpg` | 축구 | [Z0KjmjxUsKs](https://unsplash.com/photos/Z0KjmjxUsKs) |
| `tile-tennis.jpg` | 테니스 | [n9RZ0dCunpY](https://unsplash.com/photos/n9RZ0dCunpY) |
| `tile-volleyball.jpg` | 배구 | [kJqoqKDQhwM](https://unsplash.com/photos/kJqoqKDQhwM) |
| `tile-beach-volleyball.jpg` | 비치발리볼 | [WNMfEYSlyUY](https://unsplash.com/photos/WNMfEYSlyUY) |
| `tile-baseball.jpg` | 야구 | [q1RtTApCZxY](https://unsplash.com/photos/q1RtTApCZxY) |
| `tile-hurdles.jpg` | 허들 | [uMDNR3rW5lM](https://unsplash.com/photos/uMDNR3rW5lM) |
| `tile-high-jump.jpg` | 높이뛰기 | [icPQQ0r5CYU](https://unsplash.com/photos/icPQQ0r5CYU) |
| `tile-pole-vault.jpg` | 장대높이뛰기 | [5o368Mx9SCY](https://unsplash.com/photos/5o368Mx9SCY) |
| `tile-swimming.jpg` | 수영 | [0KD7pKSK268](https://unsplash.com/photos/0KD7pKSK268) |
| `tile-rhythmic.jpg` | 리듬체조 | [qLGhEt8sVWQ](https://unsplash.com/photos/qLGhEt8sVWQ) |
| `tile-kettlebell.jpg` | 케틀벨 | [10FlDY7YBWo](https://unsplash.com/photos/10FlDY7YBWo) |
| `tile-diving.jpg` | 다이빙 | [Me3s2RsyWQY](https://unsplash.com/photos/Me3s2RsyWQY) |
| `tile-rowing.jpg` | 조정 | [Ev1XqeVL2wI](https://unsplash.com/photos/Ev1XqeVL2wI) |
| `tile-kayak.jpg` | 카약 | [slpIoEoL47E](https://unsplash.com/photos/slpIoEoL47E) |
| `tile-ski.jpg` | 스키 | [8Gy3yCFgwi0](https://unsplash.com/photos/8Gy3yCFgwi0) |
| `tile-snowboard.jpg` | 스노보드 | [bpz-MQJDJuA](https://unsplash.com/photos/bpz-MQJDJuA) |
| `tile-figure-skating.jpg` | 피겨스케이팅 | [jlKu5qub8dw](https://unsplash.com/photos/jlKu5qub8dw) |
| `tile-speed-skating.jpg` | 스피드스케이팅 | [QckdmETcdXs](https://unsplash.com/photos/QckdmETcdXs) |
| `tile-martial-arts.jpg` | 무술 발차기 | [HN_4K2diUWs](https://unsplash.com/photos/HN_4K2diUWs) |
| `tile-judo.jpg` | 유도 | [cKPNZuKi-wo](https://unsplash.com/photos/cKPNZuKi-wo) |
| `tile-fencing.jpg` | 펜싱 | [CD6bvMhjC7A](https://unsplash.com/photos/CD6bvMhjC7A) |
| `tile-badminton.jpg` | 배드민턴 | [rjWfNR_AC5g](https://unsplash.com/photos/rjWfNR_AC5g) |
| `tile-golf.jpg` | 골프 | [C5B3AMsBep8](https://unsplash.com/photos/C5B3AMsBep8) |
| `tile-breakdance.jpg` | 브레이킹 | [z8Tul255kGg](https://unsplash.com/photos/z8Tul255kGg) |
| `tile-trail-running.jpg` | 트레일 러닝 | [I1EWTM5mFEM](https://unsplash.com/photos/I1EWTM5mFEM) |
| `tile-jump-rope.jpg` | 줄넘기 | [fR_8hVkCUDs](https://unsplash.com/photos/fR_8hVkCUDs) |
| `tile-parkour.jpg` | 파쿠르 | [N8NIxjFR4q8](https://unsplash.com/photos/N8NIxjFR4q8) |
| `tile-rugby.jpg` | 럭비 | [ft7vJxwl2RY](https://unsplash.com/photos/ft7vJxwl2RY) |

- 로딩 화면은 남색 바탕 가운데에 로고를 두고, 타일이 맨 아랫줄부터 칸 가운데에서 작게 생겨 커지며 1.7초쯤에 화면을 채워요(GetSet 로딩처럼). 로고 뒤는 둥글게 어둡게 깔아 글씨가 보이게 해요.
- 로그인 화면도 같은 무대를 깔고 로고만 위쪽 빈 곳 가운데로 올리고, 글·버튼 뒤는 짙은 남색으로 깔아요(사람 사진을 따로 쓰지 않아요).
- 로딩 화면에 쓰는 사진 목록(36장)과 한 번에 쓰는 장수(24장)는 두 앱의 `LaunchMosaic`에 있어요.

스낵(동작 묶음)

- 시간대 스낵 하나는 동작 1~6개(1차 편성은 3~4개)를 차례로 해요. 동작마다 한 세트 10~120초를 `sets`번(없으면 1번) 하고, 세트나 동작이 끝나면 쉬는 시간(`restSeconds`, 0~30초) 뒤 저절로 다음 세트나 동작으로 넘어가요. 1차 편성은 근력 동작(코드 L·U·C)을 점심에만 2세트로 해요. 세트·시간은 2026-12-16 확정안(논문 근거, 트레이너 검토 전)을 따라요: 근력 동작은 점심 2세트(동작 3개면 25초, 4개면 20초), 아침 30초 1세트, 몸 깨우기(M)·스트레칭(S)은 양쪽을 한 번에 하면 30초, 좌우를 따로 하면 40초(한쪽 20초), 호흡(B)은 60초, 걷기·유산소(A)는 1세트. 라이브러리에서 근력 동작 하나를 하면 30초 × 2세트예요.
- 플레이어는 동작마다 "25초 × 2세트 · 휴식 15초"처럼 한 세트 시간, 세트 수, 쉬는 시간을 보여 주고, 지금 몇 번째 세트인지("세트 1/2")와 쉬는 시간("휴식")을 따로 표시해요. 라이브러리에서 동작 하나를 할 때는 운동의 `sets`(없으면 1)로 `durationSeconds`를 나눠 하고 세트 사이에 15초 쉬어요.
- 스낵의 동작에 `level`(1~3)이 있으면 플레이어가 "2단계"와 그 단계에서 바꾸는 점(운동 `levels`의 그 순서 문장)을 보여 줘요. 라이브러리 상세는 세 단계를 모두 보여 주고, 라이브러리에서 연 동작 하나는 단계 없이 운동의 난이도(쉬움·보통·어려움)를 보여 줘요.
- 스낵 길이 = (한 세트 초 × 세트 수)의 합 + 쉬는 초 × (전체 세트 수 − 1). 홈 스낵 카드는 그대로 보여 주고(170초 → 2분 50초), 알림·기록·플레이어 제목은 분으로 반올림해요(170초 → 3분).
- 스낵에 없는 운동 ID는 앱이 빼고, 남는 동작이 없으면 그 시간대는 비어요.
- 라이브러리에서 고른 동작 하나는 스낵 없이 그 운동의 `durationSeconds`만큼 한 번 해요.

편성 계산

- 그날 스낵 = `days[(그날 − startDate 일수) mod days 개수]`의 시간대별 스낵 ID. startDate보다 앞선 날도 같은 식으로 돌아요.
- 주 안에서 섞어요(이슈 #208): 시간대마다 월·수·금과 주말은 그 주 스낵, 화·목은 복습 스낵이에요. 복습 스낵은 그 주보다 단계가 높지 않은 가장 가까운 지난 주의 같은 시간대 스낵이에요(8주차 → 4주차, 15주차 → 8주차). 평일 5일에 하는 서로 다른 동작이 12~20개가 되도록 복습하는 시간대 수를 3부터 줄여 정하고, 1주차는 화·목 점심에 2주차 점심을 미리 해요.
- `fixtures/program.json`은 `node tool/snack/build_program.mjs`의 출력이에요. 스낵(`fixtures/sessions.json`)이나 규칙을 바꾸면 다시 만들고, CI(`member-apps`)가 `--check`로 어긋남을 잡아요. 실행하면 주마다 단계, 복습, 평일 동작 수, 처음 하는 동작 수를 찍어요.
- 알림 시각은 편성에 없고, 이용자가 고른 시간대별 시각(기본 09:00 / 12:30 / 16:00)을 써요.
- 시간대를 비워 두면 그날 그 시간대에는 운동도 알림도 없어요.

회원 데이터(로그인 뒤)

- 회원 앱 데이터는 Firestore의 이름 있는 데이터베이스 `seoul`(서울, asia-northeast3)에 있어요(두 앱의 `MemberDatabase`, 함수의 `MEMBER_DATABASE`). 기존 미국(nam5) `(default)` DB는 그대로 두고, 보안 규칙은 `firebase.json`에 적힌 두 DB에 같이 올려요. `deleteOwnAccount`는 두 DB에서 모두 지워요. 로그인(Firebase Auth)은 지역을 고를 수 없는 전역 서비스예요.
- 로그인하면 `users/{uid}`가 없을 때만 기존 앱과 같은 필드로 만들어요(`role: user`, `isAdmin`·`isTrainer`·`isApproved`·`isPremium`은 `false`, `createdAt`·`lastLoginAt`은 밀리초 숫자). 지금 create 규칙은 네 필드가 모두 있어야 통과해요. 다시 로그인하면 `lastLoginAt`만 고쳐요.
- 가입 정보·기록·즐겨찾기는 `users/{uid}` 아래에 있어 기존 보안 규칙(본인 읽기·쓰기, 관리자 전체)을 그대로 따라요. 규칙 테스트: `functions/test/rules/snack_member.rules.test.js`.
- 즐겨찾기는 `users/{uid}/snack/favorites` 문서의 `exerciseIds` 배열이에요.
- 시간대 기록은 한 스낵을 다 했을 때(마지막 동작까지, 넘기기로 끝나도) `sessionId`로 한 번 남겨요. 중간에 그만두면 남기지 않아요. 라이브러리에서 한 동작은 `exerciseId`로 남겨요(시간대 없음). 기록 형식 버전(`schemaVersion`)은 1 그대로예요.
- 시간대 기록의 `onTime`은 그 기록이 동작 카드를 여는지예요(이슈 #216). 그 시간대 알림 시각(회원이 고른 시각)부터 30분 안에 시작해 끝까지 하면 `true`, 늦게 시작하면 `false`(기록만 남고 카드는 열리지 않아요). 알림을 눌렀는지, 앱에서 시작했는지, 알림을 껐는지는 따지지 않아요. 그날 제시간에 끝낸 시간대를 늦게 다시 해도 `true`로 남아요. 필드가 없는 기록(이 규칙 전 기록과 라이브러리 기록)은 연 것으로 봐요. 모은 카드(동작 목록·운동팩·분석)는 카드를 연 기록만 세고, 동작 기록(횟수·느낌)과 마친 수는 늦은 기록도 세요.
- 완료 화면의 '새 카드 N장'은 이번 스낵으로 처음 연 카드예요(이슈 #207). 제시간에 끝낸 시간대 스낵의 동작 가운데, 저장하기 전 기록에서 카드를 연 기록에 없던 동작만 뒷면에서 앞면으로 한 장씩 뒤집어요. 늦게 했거나, 같은 날 같은 시간대를 다시 했거나, 라이브러리에서 한 동작이면 새 카드가 없어요. 계산은 두 앱의 `SnackInsights.newCards`예요.
- 알림 설정은 기기마다 따로 저장해요(휴대폰마다 알림을 따로 예약하므로). 가입 때 고른 값만 `alarmOptIn`으로 남겨요.
- 동의 버전(`termsVersion`, `privacyVersion`, `optionalInfoVersion`)은 `fixtures/consent.json`의 문서 버전이에요.
- 출생 연도·소속은 [선택] 출생 연도·소속 수집·이용에 동의했을 때만 저장하고, 그때 `optionalInfoVersion`을 남겨요. 동의하지 않으면 세 필드 모두 없어요.
- 기록 탭은 고른 달과 최근 4주의 기록을 날짜(`date`) 범위로 읽어요(한 필드 조회라 복합 색인이 필요 없어요). 느낌(`feeling`)은 다 한 기록에만 남기고, 같은 문서의 `feeling` 필드만 고쳐요. 라이브러리 기록은 읽어 온 문서 ID로 찾아요.
- 내 정보 > 정보 고치기는 이름과 [선택] 출생 연도·소속을 고쳐요. `agreedAt`은 그대로 두고 `updatedAt`(서버 시각)을 남겨요. 선택 동의를 끄면 출생 연도·소속·`optionalInfoVersion` 필드를 지우고(동의 철회), 새로 동의하면 지금 문서 버전을 남겨요.
- 회원 탈퇴는 한 번 더 로그인한 뒤 `snackLogs` 전부, `snack/profile`, `snack/favorites`를 지우고, `users/{uid}`의 `email`·`displayName`·`photoURL`·`provider` 필드를 지워요(Apple 로그인이면 Apple 토큰도 철회해요). 그다음 기존 앱과 같은 서버 함수 `deleteOwnAccount`(asia-northeast3)를 불러 `users/{uid}` 문서와 그 아래 기존 앱 기록, 올린 파일, 로그인 계정까지 지워요. `users/{uid}` 문서는 규칙상 본인이 지울 수 없어서 서버가 지워요.

이메일 인증(이슈 #225)

- 가입 마지막 단계와 내 정보에서 이메일을 넣으면 서버 함수 `sendEmailCode`(asia-northeast3)가 6자리 번호를 메일로 보내요. 10분 유효, 다시 보내기 60초 간격, 하루(서울 날짜) 5번까지예요. 번호는 해시로만 `emailCodes/{uid}`에 두고, 앱은 그 문서에 손댈 수 없어요.
- `confirmEmailCode`로 번호가 맞으면 `memberVerifications/{uid}`에 인증한 주소와 소속을 남겨요(다시 인증하면 덮어써요). 틀린 번호 5번이면 새 번호를 받아야 해요. 이 문서는 서버만 쓰고 본인·관리자가 읽어서, 앱에서 교직원으로 꾸밀 수 없어요.
- 소속: `@donga.ac.kr`이고 아이디가 숫자만이면 학생(동아대 학생 메일은 `학번@donga.ac.kr`), 그 밖의 `@donga.ac.kr`은 교직원, 다른 도메인은 일반이에요(소유자 카드, 2026-12-17). `mail.donga.ac.kr` 같은 하위 도메인은 학교 메일로 보지 않아요.
- 가입 단계는 건너뛸 수 있어요(Apple 로그인 직후 이메일을 꼭 받게 하면 앱 심사에서 거절될 수 있어요).
- 메일은 SMTP로 보내요. 보내는 계정 주소는 비밀 `MAIL_SMTP_URL`(`smtps://아이디:앱비밀번호@smtp.gmail.com:465` 꼴)에 넣어요.

사용 기록(이슈 #226)

- 회원 앱이 서울 DB 최상위 `activityEvents`에 한 줄씩 덧붙여요: 로그인, 앱을 앞으로 가져옴·뒤로 보냄(앞에 있던 초), 탭·내 정보 열기, 스낵 시작·완료·중단(플레이어에 있던 초). 사람별(`uid`)·날짜별(`day`)로 묶어 관리자 대시보드에서 읽어요.
- 규칙: 본인 uid로 만들기만 되고(필드·값 검사, `at`은 서버 시각), 고치거나 지울 수 없고, 관리자만 읽어요. 탈퇴하면 `deleteOwnAccount`가 그 회원 기록을 지워요.
- 쓰기는 기다리지 않아요(인터넷이 없으면 기기에 두었다가 올려요). 기록을 못 남겨도 앱 동작은 그대로예요.

동의 문서(`fixtures/consent.json`)

- 법률 검토 전 초안이에요. 운영 기관은 동아기능성운동트레이닝센터예요. 보유 기간은 '탈퇴할 때까지, 탈퇴하면 지체 없이 지움'으로 정했어요. 문의처는 동아기능성운동트레이닝센터(051-200-7890)예요(이용약관 draft-4: 서비스 이름을 'D-FET 앱'으로).
- 개인정보 문서는 [개인정보 포털](https://www.privacy.go.kr)의 동의서 예시 형식을 따라요: 안내 문장(`intro`) 다음에 수집·이용 목적, 수집 항목, 보유 및 이용 기간, 동의를 거부할 권리. 서비스에 꼭 필요한 정보는 [필수] `privacy`, 없어도 되는 출생 연도·소속은 [선택] `optionalInfo`로 나눠 받아요.
- 문구를 바꾸면 그 문서의 `version`을 올리고, 두 앱의 `ConsentVersion`도 같은 값으로 바꿔요(두 앱 테스트가 같은지 확인해요).
- 두 개인정보 문서에는 법이 정한 네 가지 고지(위 네 제목, 거부 권리 문단에 불이익 포함)가 제목 그대로 있어야 해요(두 앱 테스트가 확인해요).
- 위탁, 국외 이전, 파기, 권리 행사, 보호책임자 같은 내용은 동의서가 아니라 따로 만드는 개인정보 처리방침에 들어가요.
- 개인정보 처리방침 전문은 [웹에 공개](https://special-trade-ee1.notion.site/D-FET-3-4382598f9d7881ef9995d831e04bc7e1)했고, 두 앱의 내 정보 > 약관과 개인정보 맨 위 줄이 이 주소를 열어요(iOS·Android `PolicyLinks`). 주소를 바꾸면 두 앱을 같이 고쳐요.
- 운동·편성처럼 관리자 웹이 생기면(PR 7) 서버에 게시한 문서를 읽도록 바꿔요(`consentDocumentVersions`, docs/v1/12 §4.8).
