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
- Android 로그인 화면에는 Apple 버튼이 없어요(이슈 #254). Android의 Apple 로그인은 웹 로그인 창이라 Firebase 콘솔의 Apple 제공업체에 진짜 서비스 ID가 있어야 하는데, 지금 그 칸에는 iOS 탈퇴(Apple 토큰 철회)에 쓰는 번들 ID가 들어 있어요. 서비스 ID를 따로 만들면 `LoginScreen.kt`에 버튼만 되살리면 돼요(로그인·탈퇴 코드는 `FirebaseAuthService`에 남아 있어요).
- 디버그 빌드는 App Check 디버그 토큰을 Logcat에 찍어요. App Check를 강제하기 전(DF-386)에는 등록하지 않아도 돼요.
- 카카오·네이버 로그인은 PR 5에서 붙여요.

## 플레이 출시 빌드 (이슈 #230)

플레이에는 **업로드 키**로 서명한 AAB를 올려요. 사용자에게 보낼 때는 플레이가 보관하는 앱 서명 키로 다시 서명해요(Play 앱 서명).

1. 업로드 키를 한 번 만들어요(주인). 키 파일과 비밀번호는 저장소 밖에 두고 따로 백업해요. 잃어버리면 플레이 고객센터에 업로드 키 재설정을 요청해야 해요.
   ```bash
   mkdir -p ~/dfet-keys
   keytool -genkeypair -v -keystore ~/dfet-keys/dfet-upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
   ```
2. `member_android/keystore.properties`를 만들어요. 커밋하지 않아요(`.gitignore`에 있어요). 키 저장소가 PKCS12(기본)라 두 비밀번호는 같아요.
   ```properties
   storeFile=/Users/<사용자>/dfet-keys/dfet-upload.jks
   storePassword=<만들 때 정한 비밀번호>
   keyAlias=upload
   keyPassword=<같은 비밀번호>
   ```
3. `app/google-services.json`을 넣고 빌드해요. 이 파일이 없으면 release는 '앱 설정이 빠져 있어요' 화면만 보여요.
   ```bash
   ./gradlew bundleRelease   # → app/build/outputs/bundle/release/app-release.aab
   ```
4. 플레이에 새로 올릴 때마다 `app/build.gradle.kts`의 `versionCode`를 올려요. 한 번 올린 번호는 다시 못 써요.

- `keystore.properties`가 없으면 release는 서명 없이 빌드돼요(CI 기본). 플레이는 서명 없는 AAB를 받지 않아요.
- 첫 업로드 뒤 플레이 콘솔 '앱 무결성 > 앱 서명'에 나오는 앱 서명 키와 업로드 키의 SHA-1·SHA-256을 Firebase의 Android 앱(`kr.co.dfet.coach`)에 추가하고 `google-services.json`을 다시 받아요. 빠지면 플레이에서 받은 앱의 Google 로그인이 실패해요. 업로드 키 값은 `keytool -list -v -keystore ~/dfet-keys/dfet-upload.jks -alias upload`로 봐요.
- release의 App Check는 Play Integrity예요. 플레이 콘솔 '앱 무결성'에서 Firebase와 같은 Google Cloud 프로젝트를 연결해요. App Check를 강제하기 전(DF-386)에는 연결하지 않아도 앱이 돌아요.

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
- 회원 탈퇴는 확인 창 하나로 끝나고 Google 계정은 다시 로그인하지 않아요. Apple 계정만 Apple 확인 창에서 받은 토큰을 `revokeAccessToken`으로 철회한 뒤(실패해도 이어가요), 기존 앱과 같은 서버 함수 `deleteOwnAccount`(asia-northeast3)로 `users/{uid}` 문서·기존 앱 기록·로그인 계정을 지워요.
- 디버그(`src/debug`)와 릴리스(`src/release`) 빌드에서 다른 것은 `BuildVariant` 한 곳에 모았어요(미리보기 허용, App Check 방식).
