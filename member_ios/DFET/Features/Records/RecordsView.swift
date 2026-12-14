import SwiftUI

/// 회원 #7 기록. 달력·주간 기록·느낌 남기기는 PR 6에서 만든다.
struct RecordsView: View {
    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text("기록")
                        .font(.system(size: 30, weight: .black))
                        .kerning(-0.8)
                        .foregroundStyle(DFColor.ink)
                        .padding(.top, 12)
                        .accessibilityAddTraits(.isHeader)
                    VStack(alignment: .leading, spacing: 8) {
                        Image(systemName: "chart.bar")
                            .font(.system(size: 26, weight: .semibold))
                            .foregroundStyle(DFColor.navy)
                            .accessibilityHidden(true)
                        Text("주간 기록과 달력은 다음 단계에서 만들어요.")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundStyle(DFColor.ink)
                        Text("스낵을 마칠 때마다 기록은 계정에 저장되고 있어요. 완료 화면에서 연속 일수와 이번 주 횟수를 볼 수 있어요.")
                            .font(.system(size: 14))
                            .foregroundStyle(DFColor.mute)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(20)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.tile))
                }
                .padding(.horizontal, 20)
            }
            .background(Color.white)
            .toolbar(.hidden, for: .navigationBar)
            .dfTabBar()
        }
    }
}
