# D-FET 회원 앱 (iOS, SwiftUI)

학교 스낵 운동 1차 버전의 iPhone 앱이에요. Android 앱은 `../member_android/`에 같은 구조로 있어요.

## 처음 실행하기 (맥)

```bash
brew install xcodegen          # 한 번만
cd member_ios
xcodegen generate              # project.yml → DFET.xcodeproj
open DFET.xcodeproj            # Xcode에서 DFET 스킴, iPhone 시뮬레이터로 실행
```

`DFET.xcodeproj`는 커밋하지 않아요. `project.yml`이나 파일 구성을 바꾸면 `xcodegen generate`를 다시 실행해요.

테스트: `xcodebuild test -project DFET.xcodeproj -scheme DFET -destination 'platform=iOS Simulator,name=iPhone 16'`

알림 딥링크 확인: 시뮬레이터를 켠 채로 `xcrun simctl openurl booted "dfet://player?date=2027-03-18&slot=lunch"`

## Firebase 연결 (ADR-019)

설정 파일 `GoogleService-Info.plist`은 커밋하지 않아요. 파일이 있느냐에 따라 앱이 이렇게 돌아요.

| 빌드 | `Config/GoogleService-Info.plist` 있음 | 없음 |
| --- | --- | --- |
| Debug | 실제 Firebase(로그인·기록 저장) | 미리보기: 어떤 로그인 버튼이든 가짜 회원으로 들어가요 |
| Release | 실제 Firebase | '앱 설정이 빠져 있어요' 화면 |

```bash
# 저장소 루트에서. 기존 Flutter 앱의 iOS 설정 파일을 그대로 써요(번들 ID가 같아요). 내용은 열어 보지 않아도 돼요.
cp ios/Runner/GoogleService-Info.plist member_ios/Config/
```

- 빌드 스크립트(`project.yml`의 Copy Firebase config if present)가 파일을 번들에 넣고, Google 로그인용 URL 스킴(`REVERSED_CLIENT_ID`)을 Info.plist에 더해요.
- 디버그 빌드는 App Check 디버그 토큰을 써요. App Check를 강제하기 전(DF-386)에는 등록하지 않아도 돼요.
- Apple 로그인은 Firebase 콘솔에서 Apple 제공업체가 켜져 있어야 하고, 번들 ID가 Firebase에 등록된 iOS 앱(`kr.co.dfet.coach`)과 같아야 해요. 다른 번들 ID로 따로 설치한 테스트 앱에서는 Apple 로그인이 실패해요.
- 카카오·네이버 로그인은 PR 5에서 붙여요.

## 구조

| 폴더 | 내용 |
| --- | --- |
| `DFET/App` | 앱 시작, 로그인 상태(`SessionModel`), 탭, 딥링크(`dfet://player?...`) |
| `DFET/Data` | Firebase 시작, 로그인(Google·Apple), Firestore 저장소, 미리보기용 가짜 로그인 |
| `DFET/DesignSystem` | 색·간격·카드·칩. Android `ui/theme`과 같은 값 |
| `DFET/Domain` | 모델, `TodayPlanner`(오늘 상태 규칙), `SnackRepository`, 회원 문서 변환(`FirestoreFields`) |
| `DFET/Features` | 화면별 폴더 |
| `DFETTests` | 규칙·딥링크·로그인 흐름·문서 모양 테스트 |

- 번들 ID는 기존 Flutter 회원 앱과 같은 `kr.co.dfet.coach`예요.
- 최소 iOS 17, Swift 6.
- 기록·즐겨찾기는 Firestore `users/{uid}` 아래에 저장해요. 운동·편성은 아직 번들 데이터예요(관리자 웹은 PR 7).
- 탭은 홈·라이브러리·기록 3개예요. 내 정보(정보 고치기, 운동 알림, 약관과 개인정보, 로그아웃, 회원 탈퇴)는 홈 오른쪽 위 톱니바퀴로 들어가요.
- 회원 탈퇴는 확인 창 하나로 끝나요. 계정은 서버 함수 `deleteOwnAccount`가 지우므로 다시 로그인하지 않아요. Apple 계정만 Apple 확인 창을 한 번 띄워 받은 코드로 Apple 토큰을 철회해요(철회가 실패해도 탈퇴는 이어가요).
