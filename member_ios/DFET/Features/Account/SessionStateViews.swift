import SwiftUI

/// 로그인 상태를 확인하는 짧은 순간.
struct LaunchView: View {
    var body: some View {
        VStack(spacing: 16) {
            Text("D-FET").font(.system(size: 34, weight: .heavy)).foregroundStyle(DFColor.navy)
            ProgressView()
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(DFColor.background)
    }
}

/// 로그인은 남아 있는데 가입 정보를 읽지 못했다(인터넷 연결).
struct OfflineView: View {
    @Environment(SessionModel.self) private var session

    var body: some View {
        VStack(spacing: 14) {
            Image(systemName: "wifi.exclamationmark").font(.system(size: 40)).foregroundStyle(DFColor.textSecondary)
            Text("정보를 불러오지 못했어요").font(.title3.bold()).foregroundStyle(DFColor.text)
            Text("인터넷 연결을 확인하고 다시 해 주세요.").font(.subheadline).foregroundStyle(DFColor.textSecondary)
            Button("다시 시도") { Task { await session.retry() } }
                .buttonStyle(PrimaryButtonStyle())
                .padding(.top, 8)
            Button("로그아웃") { Task { await session.signOut() } }
                .font(.subheadline)
                .foregroundStyle(DFColor.textSecondary)
        }
        .padding(DFSpace.l)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(DFColor.background)
    }
}

/// 릴리스 빌드에 Firebase 설정 파일이 빠졌다(ADR-019). 미리보기 데이터로 대신하지 않는다.
struct ConfigMissingView: View {
    var body: some View {
        VStack(spacing: 12) {
            Image(systemName: "exclamationmark.triangle").font(.system(size: 40)).foregroundStyle(DFColor.textSecondary)
            Text("앱 설정이 빠져 있어요").font(.title3.bold()).foregroundStyle(DFColor.text)
            Text("이 빌드에는 서버 설정 파일이 없어요. 운영팀에 알려 주세요.")
                .font(.subheadline)
                .foregroundStyle(DFColor.textSecondary)
                .multilineTextAlignment(.center)
        }
        .padding(DFSpace.l)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(DFColor.background)
    }
}

/// 화면 아래 큰 남색 버튼(다음·시작하기·다시 시도).
struct PrimaryButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.body.weight(.semibold))
            .foregroundStyle(.white)
            .frame(maxWidth: .infinity, minHeight: 52)
            .background(isEnabled ? DFColor.navy : DFColor.border, in: RoundedRectangle(cornerRadius: DFRadius.button))
            .opacity(configuration.isPressed ? 0.85 : 1)
            .animation(.easeOut(duration: 0.2), value: configuration.isPressed)
    }
}
