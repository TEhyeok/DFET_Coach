import Observation
import SwiftUI

/// 내 정보 > 정보 고치기. 규칙은 `ProfileDraft`(이름 필수, 출생 연도·소속은 선택 동의를 켰을 때만).
@MainActor
@Observable
final class ProfileEditModel {
    var draft: ProfileDraft
    let original: MemberProfile
    let birthYears: [Int]

    init(profile: MemberProfile, currentYear: Int = DayKey.calendar.component(.year, from: Date())) {
        original = profile
        draft = ProfileDraft(profile)
        birthYears = OnboardingRules.birthYears(currentYear: currentYear)
    }

    /// 저장할 가입 정보. 이름이 맞지 않거나 바뀐 게 없으면 nil.
    var changedProfile: MemberProfile? {
        guard let profile = draft.profile(from: original), profile != original else { return nil }
        return profile
    }

    var nameIsValid: Bool { OnboardingRules.normalizedName(draft.name) != nil }

    /// 동의했던 선택 정보를 끄려는 중이다(저장하면 출생 연도·소속을 지운다).
    var isWithdrawingOptionalInfo: Bool { original.optionalInfoVersion != nil && !draft.agreedOptionalInfo }
}

struct ProfileEditView: View {
    @State var model: ProfileEditModel
    @Environment(SessionModel.self) private var session
    @Environment(\.dismiss) private var dismiss
    @FocusState private var nameFocused: Bool
    @State private var showDocument = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                nameSection
                optionalSection
                if let message = session.message {
                    Text(message)
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(Color(hex: 0xB42318))
                }
            }
            .padding(20)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(Color.white)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            Button {
                save()
            } label: {
                if session.isWorking { ProgressView().tint(.white) } else { Text("저장하기") }
            }
            .buttonStyle(PrimaryButtonStyle())
            .disabled(model.changedProfile == nil || session.isWorking)
            .padding(.horizontal, 20)
            .padding(.vertical, 12)
            .background(Color.white)
        }
        .navigationTitle("정보 고치기")
        .navigationBarTitleDisplayMode(.inline)
        .hidesTabBar()
        .onAppear { session.message = nil }
    }

    private var nameSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("이름").font(.system(size: 15, weight: .bold)).foregroundStyle(DFColor.ink)
            TextField("이름", text: $model.draft.name)
                .textContentType(.name)
                .submitLabel(.done)
                .focused($nameFocused)
                .font(.system(size: 17))
                .padding(.horizontal, 16)
                .frame(minHeight: 52)
                .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
                .overlay(RoundedRectangle(cornerRadius: DFRadius.card)
                    .stroke(nameFocused ? DFColor.ink : .clear, lineWidth: 1.5))
            HStack {
                if !model.nameIsValid {
                    Text("이름을 1~\(OnboardingRules.nameMaxLength)자로 적어 주세요.")
                        .font(.system(size: 13))
                        .foregroundStyle(Color(hex: 0xB42318))
                }
                Spacer()
                Text("\(model.draft.name.trimmingCharacters(in: .whitespacesAndNewlines).count)/\(OnboardingRules.nameMaxLength)")
                    .font(.system(size: 12).monospacedDigit())
                    .foregroundStyle(DFColor.mute)
            }
        }
    }

    private var optionalSection: some View {
        VStack(alignment: .leading, spacing: 14) {
            Toggle(isOn: $model.draft.agreedOptionalInfo) {
                VStack(alignment: .leading, spacing: 4) {
                    Text("[선택] 출생 연도·소속 수집·이용 동의")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(DFColor.ink)
                    Text("켜면 출생 연도와 소속을 저장해요. 끄고 저장하면 저장해 둔 값을 지워요.")
                        .font(.system(size: 13))
                        .foregroundStyle(DFColor.mute)
                }
            }
            .tint(DFColor.ink)
            if let document = ConsentCatalog.bundled[.optionalInfo] {
                Button {
                    withAnimation(.easeInOut(duration: 0.25)) { showDocument.toggle() }
                } label: {
                    Label(showDocument ? "동의 내용 접기" : "동의 내용 보기", systemImage: showDocument ? "chevron.up" : "chevron.down")
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(DFColor.ink)
                        .frame(minHeight: 44)
                }
                if showDocument { ConsentText(document: document).transition(.opacity) }
            }
            if model.draft.agreedOptionalInfo {
                birthYearPicker
                affiliationPicker
            } else if model.isWithdrawingOptionalInfo {
                Text("저장하면 출생 연도와 소속을 지우고, 선택 동의를 거둬요.")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(DFColor.ink)
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(DFColor.background, in: RoundedRectangle(cornerRadius: 12))
            }
        }
        .padding(16)
        .background(Color.white, in: RoundedRectangle(cornerRadius: DFRadius.card))
        .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(DFColor.line))
    }

    private var birthYearPicker: some View {
        HStack {
            Text("출생 연도").font(.system(size: 15, weight: .semibold)).foregroundStyle(DFColor.ink)
            Spacer()
            Picker("출생 연도", selection: $model.draft.birthYear) {
                Text("고르지 않음").tag(Int?.none)
                ForEach(model.birthYears, id: \.self) { year in
                    Text(verbatim: "\(year)년").tag(Int?.some(year))
                }
            }
            .pickerStyle(.menu)
            .tint(DFColor.ink)
        }
        .frame(minHeight: 44)
    }

    private var affiliationPicker: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("소속").font(.system(size: 15, weight: .semibold)).foregroundStyle(DFColor.ink)
            HStack(spacing: 8) {
                ForEach(Affiliation.allCases) { option in
                    let selected = model.draft.affiliation == option
                    Button {
                        model.draft.affiliation = selected ? nil : option
                    } label: {
                        Text(option.label)
                            .font(.system(size: 15, weight: selected ? .bold : .medium))
                            .foregroundStyle(selected ? .white : DFColor.ink)
                            .frame(maxWidth: .infinity, minHeight: 44)
                            .background(selected ? DFColor.ink : DFColor.background, in: RoundedRectangle(cornerRadius: 12))
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(selected ? .isSelected : [])
                }
            }
            Text("다시 누르면 선택이 풀려요.").font(.system(size: 12)).foregroundStyle(DFColor.mute)
        }
    }

    private func save() {
        guard let profile = model.changedProfile else { return }
        nameFocused = false
        Task {
            if await session.updateProfile(profile) { dismiss() }
        }
    }
}
