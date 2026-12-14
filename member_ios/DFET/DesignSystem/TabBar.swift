import SwiftUI

/// 아래 탭 3개(홈, 라이브러리, 기록). 고른 탭은 잉크색 굵은 글씨 + 라임 점.
/// 시스템 탭 막대는 숨기고 각 탭 첫 화면 아래에 이 막대를 붙인다(`dfTabBar()`). 들어간 화면에는 붙이지 않는다.
struct DFTabBar: View {
    @Environment(AppRouter.self) private var router

    var body: some View {
        HStack(spacing: 0) {
            item(.today, title: "홈", icon: "house")
            item(.library, title: "라이브러리", icon: "square.grid.2x2")
            item(.records, title: "기록", icon: "chart.bar")
        }
        .padding(.top, 10)
        .padding(.bottom, 4)
        .background(alignment: .top) {
            Rectangle().fill(DFColor.line).frame(height: 1)
        }
        .background(Color.white.ignoresSafeArea(edges: .bottom))
    }

    private func item(_ tab: AppTab, title: String, icon: String) -> some View {
        let on = router.selectedTab == tab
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
                    .overlay(Circle().stroke(DFColor.ink, lineWidth: 1.5))
                    .opacity(on ? 1 : 0)
            }
            .foregroundStyle(on ? DFColor.ink : DFColor.tabInactive)
            .frame(maxWidth: .infinity)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(title)
        .accessibilityAddTraits(on ? [.isSelected] : [])
    }
}

extension View {
    /// 탭 첫 화면: 시스템 탭 막대를 숨기고 D-FET 탭 막대를 아래에 붙인다.
    func dfTabBar() -> some View {
        toolbar(.hidden, for: .tabBar)
            .safeAreaInset(edge: .bottom, spacing: 0) { DFTabBar() }
    }

    /// 탭 안에서 들어간 화면: 탭 막대 없이 본다.
    func hidesTabBar() -> some View {
        toolbar(.hidden, for: .tabBar)
    }
}
