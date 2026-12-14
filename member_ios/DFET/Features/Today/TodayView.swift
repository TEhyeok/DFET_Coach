import SwiftUI

/// 회원 #3 홈. GetSet 시안: 어두운 위쪽(인사말·시간대) → 오늘의 스낵 카드(바로 시작) → 나의 즐겨찾기.
struct TodayView: View {
    @State var model: TodayModel
    @Environment(AppRouter.self) private var router

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    greeting
                        .padding(.horizontal, 24)
                        .padding(.top, 6)
                        .padding(.bottom, 26)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(alignment: .top) {
                            // 인사말 아래로 64pt 더 내려와 카드 윗부분이 어두운 면에 걸친다.
                            HomeBackdrop().padding(.bottom, -64)
                        }
                    VStack(alignment: .leading, spacing: 0) {
                        if let error = model.loadError {
                            Text(error).font(.system(size: 14)).foregroundStyle(DFColor.mute)
                                .padding(16)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
                        }
                        if let hero = model.hero { heroCard(hero) }
                        if !model.alarmsOn { alarmsOffRow.padding(.top, 12) }
                        favoritesSection.padding(.top, 30)
                    }
                    .padding(.horizontal, 20)
                }
                .padding(.bottom, 24)
            }
            .scrollIndicators(.hidden)
            // 위로 당겨도 어두운 면이 이어진다.
            .background {
                VStack(spacing: 0) {
                    DFColor.navyTop
                    Color.white
                }
            }
            .toolbar {
                ToolbarItem(placement: .topBarLeading) { DFLogo() }
                ToolbarItem(placement: .topBarTrailing) {
                    NavigationLink {
                        MeView()
                    } label: {
                        Image(systemName: "gearshape")
                            .font(.system(size: 19, weight: .medium))
                            .foregroundStyle(.white)
                    }
                    .accessibilityLabel("내 정보")
                }
            }
            .navigationBarTitleDisplayMode(.inline)
            .toolbarBackground(DFColor.navyTop, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
            .toolbarColorScheme(.dark, for: .navigationBar)
            .navigationDestination(for: Exercise.self) { exercise in
                ExerciseDetailView(
                    exercise: exercise,
                    isFavorite: model.isFavorite(exercise),
                    setFavorite: { on in await model.setFavorite(exercise, on) },
                    onStart: { router.startPlayer(date: model.dateKey, exerciseID: exercise.id) }
                )
            }
            .task(id: [router.playerClosed, router.alarmSettingsClosed]) { await model.load() }
            .refreshable { await model.load() }
            .dfTabBar()
        }
    }

    // MARK: 위쪽

    private var greeting: some View {
        let greeting = model.greeting
        return VStack(alignment: .leading, spacing: 0) {
            Text(model.dateTitle)
                .font(.system(size: 13, weight: .medium))
                .foregroundStyle(DFColor.onNavyMuted)
            (Text(greeting.title + "\n")
                + Text(greeting.highlight).foregroundStyle(DFColor.lime)
                + Text(greeting.rest))
                .font(.system(size: 28, weight: .black))
                .kerning(-0.8)
                .lineSpacing(2)
                .foregroundStyle(.white)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 6)
                .accessibilityAddTraits(.isHeader)
            if !model.states.isEmpty {
                HStack(spacing: 6) {
                    ForEach(model.states) { slotPill($0) }
                }
                .padding(.top, 14)
            }
        }
    }

    private func slotPill(_ state: SlotState) -> some View {
        let now = state.status == .now
        return HStack(spacing: 5) {
            ZStack {
                switch state.status {
                case .done:
                    Circle().fill(DFColor.lime)
                    Image(systemName: "checkmark")
                        .font(.system(size: 8, weight: .black))
                        .foregroundStyle(DFColor.ink)
                case .now:
                    Circle().stroke(DFColor.ink, lineWidth: 1.5)
                    Circle().fill(DFColor.ink).frame(width: 7, height: 7)
                case .upcoming, .missed:
                    Circle().fill(Color.white.opacity(0.13))
                }
            }
            .frame(width: 16, height: 16)
            Text(state.plan.time.text)
                .font(.system(size: 12, weight: .semibold))
                .monospacedDigit()
        }
        .padding(.leading, 6)
        .padding(.trailing, 10)
        .padding(.vertical, 5)
        .foregroundStyle(now ? DFColor.ink : DFColor.onNavyMuted)
        .background(now ? Color.white : Color.white.opacity(0.08), in: Capsule())
        .opacity(state.status == .missed ? 0.55 : 1)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(state.plan.slot.label) \(state.plan.time.text) \(state.status.label)")
    }

    // MARK: 오늘의 스낵 카드

    private func heroCard(_ state: SlotState) -> some View {
        let routine = state.plan.routine
        return VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .top, spacing: 8) {
                VStack(alignment: .leading, spacing: 4) {
                    if let caption = model.heroCaption {
                        Text(caption)
                            .font(.system(size: 12, weight: .bold))
                            .foregroundStyle(DFColor.lime)
                    }
                    Text(routine.title)
                        .font(.system(size: 22, weight: .black))
                        .foregroundStyle(.white)
                }
                Spacer(minLength: 0)
                HStack(alignment: .firstTextBaseline, spacing: 2) {
                    Text("\(routine.minutes)").font(.system(size: 56, weight: .black)).monospacedDigit()
                    Text("분").font(.system(size: 18, weight: .bold))
                }
                .foregroundStyle(DFColor.lime)
                .padding(.top, -8)
                .accessibilityElement(children: .combine)
            }
            HStack(spacing: 8) {
                ForEach(Array(routine.moves.enumerated()), id: \.offset) { _, move in
                    moveTile(move.exercise)
                }
            }
            .padding(.top, 14)
            Button {
                router.startPlayer(date: model.dateKey, slot: state.plan.slot)
            } label: {
                Label("바로 시작", systemImage: "play.fill")
            }
            .buttonStyle(LimeButtonStyle())
            .padding(.top, 14)
        }
        .padding(EdgeInsets(top: 20, leading: 20, bottom: 18, trailing: 20))
        .background(DFGradient.heroCard, in: RoundedRectangle(cornerRadius: DFRadius.hero))
        .shadow(color: DFColor.deep.opacity(0.45), radius: 20, x: 0, y: 14)
    }

    private func moveTile(_ exercise: Exercise) -> some View {
        VStack(spacing: 2) {
            Pictogram(exerciseID: exercise.id, color: DFColor.onDark, lineWidth: 3.6)
                .frame(width: 34, height: 34)
            Text(exercise.title)
                .font(.system(size: 11, weight: .medium))
                .lineLimit(1)
                .minimumScaleFactor(0.8)
        }
        .foregroundStyle(DFColor.onDark)
        .padding(.horizontal, 4)
        .padding(.top, 8)
        .padding(.bottom, 7)
        .frame(maxWidth: .infinity)
        .background(Color.white.opacity(0.06), in: RoundedRectangle(cornerRadius: 14))
    }

    private var alarmsOffRow: some View {
        Button {
            router.alarmSettingsOpen = true
        } label: {
            HStack(spacing: 10) {
                Image(systemName: "bell").font(.system(size: 15, weight: .semibold))
                Text("알림을 켜면 스낵 시간에 알려 드려요")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundStyle(DFColor.mute)
                Spacer(minLength: 0)
                Text("켜기").font(.system(size: 14, weight: .bold))
            }
            .foregroundStyle(DFColor.ink)
            .padding(.horizontal, 16)
            .frame(minHeight: 50)
            .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
        }
        .buttonStyle(.plain)
    }

    // MARK: 나의 즐겨찾기

    private var favoritesSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .firstTextBaseline) {
                Text("나의 즐겨찾기")
                    .font(.system(size: 18, weight: .black))
                    .foregroundStyle(DFColor.ink)
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                Button("전체 보기") { router.showFavorites() }
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(DFColor.mute)
            }
            if model.favorites.isEmpty {
                Text("라이브러리에서 하트를 누른 동작이 여기에 모여요.")
                    .font(.system(size: 14))
                    .foregroundStyle(DFColor.mute)
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
            } else {
                SegmentedPills(selection: $model.favoriteOrder)
                LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                    ForEach(model.sortedFavorites) { exercise in
                        NavigationLink(value: exercise) { favoriteCard(exercise) }
                            .buttonStyle(.plain)
                    }
                }
            }
        }
    }

    private func favoriteCard(_ exercise: Exercise) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Pictogram(exerciseID: exercise.id, color: DFColor.navy, lineWidth: 3.4)
                .frame(width: 40, height: 40)
            Text(exercise.title)
                .font(.system(size: 14, weight: .bold))
                .foregroundStyle(DFColor.ink)
                .lineLimit(1)
                .padding(.top, 2)
            Text("\(exercise.bodyPart.label) · \(exercise.durationMinutes)분")
                .font(.system(size: 12))
                .foregroundStyle(DFColor.mute)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .overlay(alignment: .topTrailing) {
            Image(systemName: "heart.fill")
                .font(.system(size: 14))
                .foregroundStyle(DFColor.ink)
                .padding(12)
                .accessibilityHidden(true)
        }
        .background(Color.white, in: RoundedRectangle(cornerRadius: DFRadius.card))
        .overlay(RoundedRectangle(cornerRadius: DFRadius.card).stroke(DFColor.line))
        .accessibilityElement(children: .combine)
    }
}

/// 홈 위쪽 어두운 면: 그라데이션 + 옅은 동작 그림 무늬, 아래 변은 비스듬하다.
struct HomeBackdrop: View {
    var body: some View {
        // 무늬는 overlay로 얹어 크기에 영향을 주지 않게 한다.
        DFGradient.homeTop
            .overlay(alignment: .topLeading) {
                PictogramPattern().offset(x: -24, y: -8)
            }
            .clipShape(SlantedBottom(slant: 46))
            .accessibilityHidden(true)
    }
}

/// 둥근 바탕 위 세 칸 고르기(부위·상황·시간). 고른 칸은 잉크색.
struct SegmentedPills: View {
    @Binding var selection: LibraryTab

    var body: some View {
        HStack(spacing: 0) {
            ForEach(LibraryTab.allCases, id: \.self) { tab in
                let on = selection == tab
                Button {
                    selection = tab
                } label: {
                    Text(tab.shortLabel)
                        .font(.system(size: 14, weight: on ? .bold : .medium))
                        .foregroundStyle(on ? Color.white : DFColor.mute)
                        .frame(maxWidth: .infinity, minHeight: 36)
                        .background(on ? DFColor.ink : Color.clear, in: Capsule())
                        .contentShape(Capsule())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? [.isSelected] : [])
            }
        }
        .padding(4)
        .background(DFColor.background, in: Capsule())
    }
}

#Preview {
    TodayView(model: TodayModel(repository: PreviewSnackRepository(),
                                alarmSettings: InMemoryAlarmSettingsStore(AlarmSettings(enabled: true))))
        .environment(AppRouter())
        .environment(SessionModel(auth: PreviewAuthService(signedIn: true), profiles: InMemoryProfileStore()))
}
