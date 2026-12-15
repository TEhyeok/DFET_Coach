import SwiftUI

/// 분석(어두운 화면). 작은 이름표 아래 큰 숫자: 이번 주 스낵(평일 목표 15)과 모은 카드(라임, 화면의 강조 하나).
/// 학기 진행, 움직인 시간, 최근 14일, 시간대별 완료율, 부위 균형은 다음 단계에서 더한다.
struct AnalysisView: View {
    @State var model: AnalysisModel
    @Environment(AppRouter.self) private var router

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    Text("분석")
                        .font(.system(size: 30, weight: .black))
                        .kerning(-0.8)
                        .foregroundStyle(.white)
                        .padding(.top, 12)
                        .accessibilityAddTraits(.isHeader)
                    if let error = model.loadError {
                        Text(error)
                            .font(.system(size: 14))
                            .foregroundStyle(DFColor.onNavyMuted)
                            .padding(.top, 12)
                    }
                    HStack(spacing: 12) {
                        tile("이번 주 스낵", value: model.weekSnacks, total: SnackInsights.weeklyTarget, unit: "번", highlight: false)
                        tile("모은 카드", value: model.collectedCount, total: model.catalog.count, unit: "장", highlight: true)
                    }
                    .padding(.top, 20)
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 24)
            }
            .scrollIndicators(.hidden)
            .background(DFColor.black)
            // 내비게이션 막대가 없어 위로 밀린 내용이 상태 표시줄 밑으로 지나간다. 그 자리를 바탕색으로 덮는다.
            .overlay(alignment: .top) {
                DFColor.black
                    .ignoresSafeArea(edges: .top)
                    .frame(height: 0)
            }
            .toolbar(.hidden, for: .navigationBar)
            .task(id: router.playerClosed) { await model.load() }
            .refreshable { await model.load() }
            .dfTabBar(dark: true)
        }
    }

    /// 남색 칸: 작은 이름표, 그 아래 큰 숫자와 '/목표'.
    private func tile(_ label: String, value: Int, total: Int, unit: String, highlight: Bool) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(label)
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(DFColor.onNavyMuted)
            (Text("\(value)").foregroundStyle(highlight ? DFColor.lime : Color.white)
                + Text("/\(total)")
                .font(.system(size: 18, weight: .bold))
                .foregroundStyle(DFColor.onDarkFaint))
                .font(.system(size: 36, weight: .black))
                .monospacedDigit()
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(DFColor.navy, in: RoundedRectangle(cornerRadius: DFRadius.tile))
        .overlay(RoundedRectangle(cornerRadius: DFRadius.tile).stroke(Color.white.opacity(0.08)))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(label) \(total)\(unit) 중 \(value)\(unit)")
    }
}

#Preview {
    AnalysisView(model: AnalysisModel(repository: PreviewSnackRepository()))
        .environment(AppRouter())
}
