import SwiftUI

/// 회원 #5 라이브러리. GetSet 시안: 검색 → 부위별·상황별·시간별 → 칩 → 두 줄 카드.
struct LibraryView: View {
    @State var model: LibraryModel
    @Environment(AppRouter.self) private var router
    @State private var path: [Exercise] = []

    var body: some View {
        NavigationStack(path: $path) {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    Text("라이브러리")
                        .font(.system(size: 30, weight: .black))
                        .kerning(-0.8)
                        .foregroundStyle(DFColor.ink)
                        .padding(.top, 12)
                        .accessibilityAddTraits(.isHeader)
                    searchRow.padding(.top, 16)
                    tabs.padding(.top, 18)
                    chips.padding(.top, 14)
                    grid.padding(.top, 14)
                }
                .padding(.horizontal, 20)
                .padding(.bottom, 24)
            }
            .scrollDismissesKeyboard(.immediately)
            .background(Color.white)
            // 내비게이션 막대가 없어 위로 밀린 카드가 상태 표시줄(시각·배터리) 밑으로 지나간다. 그 자리를 흰색으로 덮는다.
            .overlay(alignment: .top) {
                Color.white
                    .ignoresSafeArea(edges: .top)
                    .frame(height: 0)
            }
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(for: Exercise.self) { exercise in
                ExerciseDetailView(
                    exercise: exercise,
                    isFavorite: model.favorites.contains(exercise.id),
                    setFavorite: { on in await model.setFavorite(exercise, on) },
                    onStart: { router.startPlayer(date: model.dateKey, exerciseID: exercise.id) }
                )
            }
            .task { await model.load() }
            .onChange(of: router.pendingFavoritesOnly, initial: true) { _, pending in
                guard pending else { return }
                model.filter.favoritesOnly = true
                router.pendingFavoritesOnly = false
            }
            // 완료 화면의 '홈으로': 열어 둔 동작 상세를 닫는다.
            .onChange(of: router.homeRequests) { path = [] }
            .dfTabBar()
        }
    }

    private var searchRow: some View {
        HStack(spacing: 8) {
            HStack(spacing: 8) {
                Image(systemName: "magnifyingglass")
                    .foregroundStyle(DFColor.mute)
                    .accessibilityHidden(true)
                TextField("동작 이름으로 찾기", text: $model.filter.query)
                    .font(.system(size: 15))
                    .foregroundStyle(DFColor.ink)
                    .submitLabel(.search)
                    .autocorrectionDisabled()
                if !model.filter.query.isEmpty {
                    Button {
                        model.filter.query = ""
                    } label: {
                        Image(systemName: "xmark.circle.fill").foregroundStyle(DFColor.tabInactive)
                    }
                    .accessibilityLabel("검색어 지우기")
                }
            }
            .padding(.horizontal, 14)
            .frame(height: 46)
            .background(DFColor.background, in: RoundedRectangle(cornerRadius: 14))

            let favoritesOnly = model.filter.favoritesOnly
            Button {
                model.filter.favoritesOnly.toggle()
            } label: {
                Image(systemName: favoritesOnly ? "heart.fill" : "heart")
                    .font(.system(size: 17, weight: .semibold))
                    .foregroundStyle(favoritesOnly ? Color.white : DFColor.ink)
                    .frame(width: 46, height: 46)
                    .background(favoritesOnly ? DFColor.ink : DFColor.background, in: RoundedRectangle(cornerRadius: 14))
            }
            .accessibilityLabel("즐겨찾기만 보기")
            .accessibilityAddTraits(favoritesOnly ? [.isSelected] : [])
        }
    }

    private var tabs: some View {
        HStack(spacing: 22) {
            ForEach(LibraryTab.allCases, id: \.self) { tab in
                let on = model.tab == tab
                Button {
                    model.select(tab)
                } label: {
                    VStack(spacing: 9) {
                        Text(tab.label)
                            .font(.system(size: 16, weight: on ? .bold : .medium))
                            .foregroundStyle(on ? DFColor.ink : DFColor.mute)
                        Rectangle()
                            .fill(on ? DFColor.ink : Color.clear)
                            .frame(height: 2)
                    }
                    .fixedSize()
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? [.isSelected] : [])
            }
            Spacer(minLength: 0)
        }
        .background(alignment: .bottom) {
            Rectangle().fill(DFColor.line).frame(height: 1)
        }
    }

    @ViewBuilder
    private var chips: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                switch model.tab {
                case .bodyPart:
                    chip("전체", on: model.filter.bodyPart == nil) { model.filter.bodyPart = nil }
                    ForEach(BodyPart.allCases, id: \.self) { part in
                        chip(part.label, on: model.filter.bodyPart == part) { model.filter.bodyPart = part }
                    }
                case .situation:
                    chip("전체", on: model.filter.tag == nil) { model.filter.tag = nil }
                    ForEach(ExerciseTag.allCases, id: \.self) { tag in
                        chip(tag.label, on: model.filter.tag == tag) { model.filter.tag = tag }
                    }
                case .duration:
                    chip("전체", on: model.filter.duration == nil) { model.filter.duration = nil }
                    ForEach(DurationRange.allCases, id: \.self) { range in
                        chip(range.label, on: model.filter.duration == range) { model.filter.duration = range }
                    }
                }
            }
            .padding(.vertical, 1)
        }
        .scrollClipDisabled()
    }

    private func chip(_ label: String, on: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label)
                .font(.system(size: 14, weight: on ? .bold : .medium))
                .foregroundStyle(DFColor.ink)
                .padding(.horizontal, 15)
                .frame(height: 36)
                .background(on ? DFColor.lime : Color.white, in: Capsule())
                .overlay(Capsule().stroke(on ? Color.clear : DFColor.line, lineWidth: 1))
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(on ? [.isSelected] : [])
    }

    @ViewBuilder
    private var grid: some View {
        if let error = model.loadError {
            Text(error).font(.system(size: 14)).foregroundStyle(DFColor.mute)
        } else if model.visible.isEmpty, !model.all.isEmpty {
            Text(model.filter.favoritesOnly ? "하트를 누른 동작이 없어요. 동작 상세에서 하트를 눌러 보세요." : "조건에 맞는 동작이 없어요.")
                .font(.system(size: 14))
                .foregroundStyle(DFColor.mute)
                .padding(.top, 8)
        }
        LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
            ForEach(model.visible) { exercise in
                NavigationLink(value: exercise) {
                    LibraryCard(exercise: exercise)
                }
                .buttonStyle(.plain)
            }
        }
    }
}

/// 라이브러리 카드: 동작 사진(4:5, 오른쪽 위에 시간) 아래에 이름과 부위·난이도.
struct LibraryCard: View {
    let exercise: Exercise

    var body: some View {
        // 동작 사진은 밝은 스튜디오 바탕에 사람이 세로 대부분을 차지해, 글자를 사진 위가 아니라 아래에 둔다.
        VStack(alignment: .leading, spacing: 0) {
            PhotoFill(name: DFPhoto.move(exercise.id))
                .aspectRatio(4 / 5, contentMode: .fit)
                .overlay(alignment: .topTrailing) {
                    Text("\(exercise.durationMinutes)분")
                        .font(.system(size: 12, weight: .black))
                        .monospacedDigit()
                        .foregroundStyle(DFColor.ink)
                        .padding(.horizontal, 9)
                        .padding(.vertical, 4)
                        .background(Color.white, in: Capsule())
                        .padding(10)
                }
                .clipShape(RoundedRectangle(cornerRadius: DFRadius.tile))
            Text(exercise.title)
                .font(.system(size: 15, weight: .bold))
                .foregroundStyle(DFColor.ink)
                .lineLimit(1)
                .minimumScaleFactor(0.85)
                .padding(.top, 10)
            Text("\(exercise.bodyPart.label) · \(exercise.difficulty.label)")
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(DFColor.mute)
                .padding(.top, 2)
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }
}

#Preview {
    LibraryView(model: LibraryModel(repository: PreviewSnackRepository()))
        .environment(AppRouter())
}
