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

## 구조

| 폴더 | 내용 |
| --- | --- |
| `DFET/App` | 앱 시작, 탭, 딥링크(`dfet://player?...`) |
| `DFET/DesignSystem` | 색·간격·카드·칩. Android `ui/theme`과 같은 값 |
| `DFET/Domain` | 모델, `TodayPlanner`(오늘 상태 규칙), `SnackRepository` |
| `DFET/Features` | 화면별 폴더 |
| `DFETTests` | 규칙·딥링크 테스트 |

- 번들 ID는 기존 Flutter 회원 앱과 같은 `kr.co.dfet.coach`예요.
- 최소 iOS 17, Swift 6.
- 지금은 `PreviewSnackRepository`(가짜 데이터)로 돌아가요. Firebase는 PR 4에서 붙여요.
