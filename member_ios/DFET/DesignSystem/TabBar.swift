import SwiftUI

/// 아래 탭 3개(홈, 라이브러리, 분석)와 오른쪽 끝 내 정보 원형 버튼(이름 첫 글자, 누르면 시트).
/// 고른 탭은 굵은 글씨 + 라임 점. 밝은 화면은 잉크색, 어두운 분석 화면은 흰 글씨(`dark`).
/// 시스템 탭 막대는 숨기고 각 탭 첫 화면 아래에 이 막대를 붙인다(`dfTabBar()`). 들어간 화면에는 붙이지 않는다.
struct DFTabBar: View {
    var dark = false
    @Environment(AppRouter.self) private var router
    /// 미리보기처럼 세션이 없으면 원 안에 사람 모양을 둔다.
    @Environment(SessionModel.self) private var session: SessionModel?

    var body: some View {
        HStack(spacing: 0) {
            item(.today, title: "홈", icon: "house")
            item(.library, title: "라이브러리", icon: "square.grid.2x2")
            item(.analysis, title: "분석", icon: "chart.bar")
            meButton
        }
        .padding(.top, 10)
        .padding(.bottom, 4)
        .background(alignment: .top) {
            Rectangle().fill(dark ? Color.white.opacity(0.1) : DFColor.line).frame(height: 1)
        }
        .background((dark ? DFColor.black : Color.white).ignoresSafeArea(edges: .bottom))
    }

    private func item(_ tab: AppTab, title: String, icon: String) -> some View {
        let on = router.selectedTab == tab
        let color = on ? (dark ? Color.white : DFColor.ink) : (dark ? DFColor.onDarkFaint : DFColor.tabInactive)
        return Button {
            router.selectedTab = tab
        } label: {
            VStack(spacing: 4) {
                Image(systemName: icon)
                    .font(.system(size: 21, weight: on ? .semibold : .regular))
                    .frame(height: 24)
                Text(title).font(.system(size: 11, weight: on ? .bold : .medium))
                Circle()
                    .fill(DFColor.lime)
                    .frame(width: 5, height: 5)
                    .overlay(Circle().stroke(dark ? Color.clear : DFColor.ink, lineWidth: 1.5))
                    .opacity(on ? 1 : 0)
            }
            .foregroundStyle(color)
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .tutorialTarget(tab == .library ? .libraryTab : .analysisTab, active: tab != .today)
        .accessibilityLabel(title)
        .accessibilityAddTraits(on ? [.isSelected] : [])
    }

    /// 내 정보: 이름 첫 글자를 넣은 남색 원. 탭이 아니라 시트를 연다.
    private var meButton: some View {
        Button {
            router.meOpen = true
        } label: {
            ZStack {
                Circle().fill(dark ? DFColor.navySoft : DFColor.navy)
                if let initial = session?.profile?.name.trimmingCharacters(in: .whitespaces).first {
                    Text(String(initial))
                        .font(.system(size: 16, weight: .bold))
                        .foregroundStyle(.white)
                } else {
                    Image(systemName: "person.fill")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(.white)
                }
            }
            .frame(width: 40, height: 40)
            // 기능 안내(이슈 #248)는 원 둘레만 비춘다.
            .tutorialTarget(.meButton)
            .frame(width: 72, height: 50)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("내 정보")
    }
}

extension View {
    /// 탭 첫 화면: 시스템 탭 막대를 숨기고 D-FET 탭 막대를 아래에 붙인다. 어두운 화면은 `dark`.
    func dfTabBar(dark: Bool = false) -> some View {
        toolbar(.hidden, for: .tabBar)
            .safeAreaInset(edge: .bottom, spacing: 0) { DFTabBar(dark: dark) }
    }

    /// 탭 안에서 들어간 화면: 탭 막대 없이 본다.
    func hidesTabBar() -> some View {
        toolbar(.hidden, for: .tabBar)
    }
}
