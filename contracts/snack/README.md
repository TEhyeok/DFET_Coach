# contracts/snack/ — 스낵 운동 데이터 형식

네이티브 회원 앱(`member_ios/`, `member_android/`)과 관리자 웹이 같이 쓰는 스낵 운동 데이터 형식이에요.
`tool/contracts/generate.mjs`의 대상이 아니고, 두 앱이 이 JSON을 직접 읽어요.

| 파일 | 내용 |
| --- | --- |
| `exercise.schema.json` | Firestore `snackExercises/{id}` 문서 하나의 형식 |
| `fixtures/exercises.json` | 미리보기·테스트용 운동 6개. 두 앱이 번들로 넣어 가짜 데이터로 써요 |

값 규칙

- 키와 코드 값은 영문 camelCase, 화면 글자는 앱이 코드 값에서 만들어요(`bodyPart: lowerBody` → "하체").
- `videoUrl`이 `null`이면 앱은 자리 표시 화면을 보여 줘요. 실제 영상이 준비되면 주소만 채워요.
- 운동 이름·동작 설명은 자리 표시 값이에요. 실제 문구는 콘텐츠 준비 때 바꿔요.
