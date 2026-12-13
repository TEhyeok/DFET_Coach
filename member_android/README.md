# D-FET 회원 앱 (Android, Jetpack Compose)

학교 스낵 운동 1차 버전의 Android 앱이에요. iOS 앱은 `../member_ios/`에 같은 구조로 있어요.

## 처음 실행하기

1. Android Studio(최신 안정판)에서 `member_android` 폴더를 열어요. 저장소 최상위가 아니라 이 폴더예요.
2. Gradle 동기화가 끝나면 `app` 구성을 에뮬레이터나 휴대폰에서 실행해요.

명령줄: `./gradlew testDebugUnitTest assembleDebug` (Windows는 `gradlew.bat`)

알림 딥링크 확인: `adb shell am start -a android.intent.action.VIEW -d "dfet://player?date=2027-03-18\&slot=lunch"`

## 구조

| 패키지 (`kr.co.dfet.coach`) | 내용 |
| --- | --- |
| `app` | `MainActivity`, 탭, `AppRouter`(딥링크), `AppContainer`(의존성) |
| `ui.theme` | 색·모양·카드·칩. iOS `DesignSystem`과 같은 값 |
| `domain` | 모델, `TodayPlanner`(오늘 상태 규칙), `SnackRepository` |
| `feature.*` | 화면별 패키지 |

- 패키지 이름은 기존 Flutter 회원 앱과 같은 `kr.co.dfet.coach`예요.
- 최소 Android 8.0(API 26), Kotlin 2.2, Compose BOM 2025.08.
- 지금은 `PreviewSnackRepository`(가짜 데이터)로 돌아가요. Firebase는 PR 4에서 붙여요.
- 맥과 Windows에서 같이 개발하면, PR 4부터 각 컴퓨터의 디버그 키 SHA-1을 Firebase에 등록해야 Google 로그인이 돼요.
