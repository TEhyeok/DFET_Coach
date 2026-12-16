# D-FET 회원 앱 (Android, Jetpack Compose)

학교 스낵 운동 1차 버전의 Android 앱이에요. iOS 앱은 `../member_ios/`에 같은 구조로 있어요.

## 처음 실행하기

1. Android Studio(최신 안정판)에서 `member_android` 폴더를 열어요. 저장소 최상위가 아니라 이 폴더예요.
2. Gradle 동기화가 끝나면 `app` 구성을 에뮬레이터나 휴대폰에서 실행해요.

명령줄: `./gradlew testDebugUnitTest assembleDebug` (Windows는 `gradlew.bat`)

알림 딥링크 확인: `adb shell am start -a android.intent.action.VIEW -d "dfet://player?date=2027-03-18\&slot=lunch"`

## Firebase 연결 (ADR-019)

설정 파일 `google-services.json`은 커밋하지 않아요. 파일이 있느냐에 따라 앱이 이렇게 돌아요.

| 빌드 | `app/google-services.json` 있음 | 없음 |
| --- | --- | --- |
| debug | 실제 Firebase(로그인·기록 저장) | 미리보기: 어떤 로그인 버튼이든 가짜 회원으로 들어가요 |
| release | 실제 Firebase | '앱 설정이 빠져 있어요' 화면 |

```bash
# 저장소 루트에서. 기존 Flutter 앱의 Android 설정 파일을 그대로 써요(패키지 이름이 같아요). 내용은 열어 보지 않아도 돼요.
cp android/app/google-services.json member_android/app/
```

- 파일이 있을 때만 google-services 플러그인이 켜져요(`app/build.gradle.kts`). 파일을 넣은 뒤 Gradle 동기화를 다시 해요.
- Google 로그인은 빌드하는 컴퓨터의 디버그 키 SHA-1이 Firebase의 Android 앱(`kr.co.dfet.coach`)에 등록돼 있어야 해요. 맥과 Windows에서 같이 개발하면 둘 다 등록해요. SHA-1은 `./gradlew signingReport`로 봐요.
- Apple 로그인은 Android에서 웹 로그인 창으로 열려요. Firebase 콘솔의 Apple 제공업체에 서비스 ID·팀 ID·키가 들어 있어야 해요.
- 디버그 빌드는 App Check 디버그 토큰을 Logcat에 찍어요. App Check를 강제하기 전(DF-386)에는 등록하지 않아도 돼요.
- 카카오·네이버 로그인은 PR 5에서 붙여요.

## 구조

| 패키지 (`kr.co.dfet.coach`) | 내용 |
| --- | --- |
| `app` | `MainActivity`, 탭, `AppRouter`(딥링크), `AppContainer`(의존성) |
| `app.data` | Firebase 로그인·Firestore 저장소, 미리보기용 가짜 로그인 |
| `ui.theme` | 색·모양·카드·칩. iOS `DesignSystem`과 같은 값 |
| `domain` | 모델, `TodayPlanner`(오늘 상태 규칙), `SessionController`(로그인 → 기본 정보 → 앱), `SnackRepository` |
| `feature.*` | 화면별 패키지(`feature.account`: 로그인·기본 정보) |

- 패키지 이름은 기존 Flutter 회원 앱과 같은 `kr.co.dfet.coach`예요.
- 최소 Android 8.0(API 26), Kotlin 2.2, Compose BOM 2025.08.
- 운동 목록·프로그램은 아직 앱에 넣어 둔 파일(`contracts/snack/fixtures`)을 써요. 관리자 웹에서 고치는 건 PR 7이에요.
- 탭은 홈·라이브러리·기록 3개예요. 내 정보(정보 고치기, 운동 알림, 약관과 개인정보, 로그아웃, 회원 탈퇴)는 홈 오른쪽 위 톱니바퀴로 들어가요.
- 회원 탈퇴는 같은 로그인 수단으로 한 번 더 로그인해요(Firebase의 최근 로그인 조건). Apple 로그인이면 다시 로그인할 때 받은 토큰을 `revokeAccessToken`으로 철회한 뒤, 기존 앱과 같은 서버 함수 `deleteOwnAccount`(asia-northeast3)로 `users/{uid}` 문서·기존 앱 기록·로그인 계정을 지워요.
- 디버그(`src/debug`)와 릴리스(`src/release`) 빌드에서 다른 것은 `BuildVariant` 한 곳에 모았어요(미리보기 허용, App Check 방식).
