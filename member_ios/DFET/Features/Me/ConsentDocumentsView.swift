import SwiftUI

/// 내 정보 > 약관과 개인정보. 가입 때 펼쳐 본 동의 문서와, 내가 동의한 버전을 다시 본다.
struct ConsentDocumentsView: View {
    @Environment(SessionModel.self) private var session
    @Environment(\.openURL) private var openURL

    private static let order: [(kind: ConsentDocument.Kind, tag: String)] = [
        (.terms, "필수"), (.privacy, "필수"), (.optionalInfo, "선택"), (.alarm, "선택"),
    ]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                // 처리방침 전문은 웹에 공개한 문서를 연다(아래 동의 문서와 따로).
                Button {
                    openURL(PolicyLinks.privacyPolicy)
                } label: {
                    row(title: "개인정보 처리방침", detail: "웹 페이지로 열려요")
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(.isLink)
                ForEach(Self.order, id: \.kind) { item in
                    if let document = ConsentCatalog.bundled[item.kind] {
                        NavigationLink {
                            ConsentDocumentView(document: document)
                        } label: {
                            row(title: "[\(item.tag)] \(document.title)", detail: status(document))
                        }
                        .buttonStyle(.plain)
                    }
                }
                Text("운동 알림은 휴대폰마다 따로 켜고 꺼요(내 정보 > 운동 알림). 동의 문서는 법률 검토 전 초안이에요.")
                    .font(.system(size: 13))
                    .foregroundStyle(DFColor.mute)
                    .padding(.top, 6)
            }
            .padding(20)
        }
        .background(Color.white)
        .navigationTitle("약관과 개인정보")
        .navigationBarTitleDisplayMode(.inline)
        .hidesTabBar()
    }

    private func row(title: String, detail: String) -> some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(DFColor.ink)
                    .multilineTextAlignment(.leading)
                Text(detail)
                    .font(.system(size: 13))
                    .foregroundStyle(DFColor.mute)
            }
            Spacer(minLength: 0)
            Image(systemName: "chevron.right")
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(DFColor.tabInactive)
                .accessibilityHidden(true)
        }
        .padding(16)
        .frame(maxWidth: .infinity, minHeight: 56, alignment: .leading)
        .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
        .contentShape(Rectangle())
    }

    /// 내가 동의한 버전. 선택 문서에 동의하지 않았으면 그렇게 적는다.
    private func status(_ document: ConsentDocument) -> String {
        let profile = session.profile
        let agreed: String? = switch document.consentType {
        case .terms: profile?.termsVersion
        case .privacy: profile?.privacyVersion
        case .optionalInfo: profile?.optionalInfoVersion
        case .alarm: nil
        }
        if document.consentType == .alarm { return "문서 버전 \(document.version)" }
        guard let agreed else { return "동의하지 않았어요 · 문서 버전 \(document.version)" }
        return agreed == document.version ? "동의함 · 버전 \(agreed)" : "동의함 · 버전 \(agreed) (지금 문서 \(document.version))"
    }
}

/// 동의 문서 한 편을 읽는다.
struct ConsentDocumentView: View {
    let document: ConsentDocument

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text(document.title)
                    .font(.system(size: 22, weight: .black))
                    .foregroundStyle(DFColor.ink)
                    .accessibilityAddTraits(.isHeader)
                ConsentText(document: document)
            }
            .padding(20)
        }
        .background(Color.white)
        .navigationTitle("문서 보기")
        .navigationBarTitleDisplayMode(.inline)
        .hidesTabBar()
    }
}
