import SwiftUI

/// 라이브러리 위쪽 큰 제목 탭.
enum LibrarySection: CaseIterable {
    case moves, storage

    var title: String {
        switch self {
        case .moves: "동작"
        case .storage: "보관함"
        }
    }
}

/// 라이브러리 안에서 들어가는 화면.
enum LibraryRoute: Hashable {
    case exercise(Exercise)
    case pack(ExercisePack)
    case records
    case list(StorageList)
}

/// 회원 #5 라이브러리. 큰 제목 탭 '동작 · 보관함'.
/// 동작은 검색 → 운동팩 5개(모은 카드 부채꼴과 막대) → 모은 동작(부위별·상황별·시간별 칩, ㄱ~ㅎ 머리글 목록). 목록·검색은
/// 한 번이라도 해 본 동작만 보여 주고 안 한 동작은 팩의 뒷면 카드로만 남긴다. 검색어를 넣거나 즐겨찾기만 보면 운동팩을 숨긴다.
/// 보관함은 운동 기록 카드(이번 주 월~금, 운동한 횟수)와 '모아 둔 동작' 카드 둘(즐겨찾기, 어려웠던 동작: 개수와 부채꼴 미리보기).
struct LibraryView: View {
    @State var model: LibraryModel
    /// 보관함의 '운동 기록'을 열 때마다 새로 만든다.
    let records: () -> RecordsModel
    @Environment(AppRouter.self) private var router
    @State private var section: LibrarySection = .moves
    @State private var path: [LibraryRoute] = []

    var body: some View {
        NavigationStack(path: $path) {
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    sectionTabs.padding(.top, 12)
                    switch section {
                    case .moves:
                        searchRow.padding(.top, 16)
                        if !model.filter.isSearching, !model.all.isEmpty {
                            packs.padding(.top, 24)
                        }
                        Text(listTitle)
                            .font(.system(size: 20, weight: .heavy))
                            .foregroundStyle(DFColor.ink)
                            .accessibilityAddTraits(.isHeader)
                            .padding(.top, 28)
                        tabs.padding(.top, 10)
                        chips.padding(.top, 14)
                        list.padding(.top, 4)
                    case .storage:
                        storage.padding(.top, 16)
                    }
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
            .navigationDestination(for: LibraryRoute.self) { route in
                switch route {
                case let .exercise(exercise):
                    ExerciseDetailView(
                        exercise: exercise,
                        isFavorite: model.favorites.contains(exercise.id),
                        plannedLevel: model.plannedLevels[exercise.id],
                        record: model.record(for: exercise.id),
                        recordFailed: model.logsError != nil,
                        today: model.dateKey,
                        setFavorite: { on in await model.setFavorite(exercise, on) },
                        onStart: { level in router.startPlayer(date: model.dateKey, exerciseID: exercise.id, level: level) }
                    )
                case let .pack(pack):
                    PackView(pack: pack, exercises: pack.exercises(in: model.all), collected: model.collectedIDs)
                case .records:
                    RecordsView(model: records())
                case let .list(list):
                    StorageListView(list: list, exercises: model.exercises(in: list))
                }
            }
            // 탭에 들어올 때·플레이어가 닫힐 때·들어간 화면에서 돌아올 때(느낌을 바꿨을 수 있다) 다시 읽는다.
            .task(id: router.playerClosed) { await model.load() }
            .refreshable { await model.load() }
            // 완료 화면의 '홈으로': 열어 둔 화면(동작 상세, 팩 상세, 운동 기록, 보관함 목록)을 닫는다.
            .onChange(of: router.homeRequests) { path = [] }
            .dfTabBar()
        }
    }

    /// 큰 제목 탭. 고른 쪽은 잉크색에 라임 점, 다른 쪽은 흐린 글씨.
    private var sectionTabs: some View {
        HStack(alignment: .firstTextBaseline, spacing: 18) {
            ForEach(LibrarySection.allCases, id: \.self) { item in
                let on = section == item
                Button {
                    section = item
                } label: {
                    HStack(alignment: .firstTextBaseline, spacing: 3) {
                        Text(item.title)
                            .font(.system(size: 30, weight: .black))
                            .kerning(-0.8)
                            .foregroundStyle(on ? DFColor.ink : DFColor.tabInactive)
                        Circle()
                            .fill(DFColor.lime)
                            .frame(width: 7, height: 7)
                            .opacity(on ? 1 : 0)
                            .accessibilityHidden(true)
                    }
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? [.isHeader, .isSelected] : [])
            }
            Spacer(minLength: 0)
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
            .sensoryFeedback(.selection, trigger: favoritesOnly)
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
        .sensoryFeedback(.selection, trigger: model.tab)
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
        // 새로 고른 칩에서만 톡(꺼지는 칩은 조용히).
        .sensoryFeedback(.selection, trigger: on) { _, now in now }
    }

    // MARK: 운동팩

    private var packs: some View {
        let collected = model.collectedIDs
        return VStack(alignment: .leading, spacing: 12) {
            Text("운동팩")
                .font(.system(size: 20, weight: .heavy))
                .foregroundStyle(DFColor.ink)
                .accessibilityAddTraits(.isHeader)
            ForEach(ExercisePack.allCases, id: \.self) { pack in
                let moves = pack.exercises(in: model.all)
                NavigationLink(value: LibraryRoute.pack(pack)) {
                    PackCard(pack: pack, total: moves.count, collected: moves.map(\.id).filter { collected.contains($0) })
                }
                .buttonStyle(.plain)
            }
        }
    }

    // MARK: 모은 동작

    /// 거르는 중이면 '찾은 동작 N', 아니면 '모은 동작 N'(목록은 한 번이라도 해 본 동작만 보여 준다).
    private var listTitle: String {
        model.filter.isActive ? "찾은 동작 \(model.visible.count)" : "모은 동작 \(model.collected.count)"
    }

    /// 목록이 비었을 때: 아직 모은 동작이 없는지, 거른 결과가 없는지.
    private var emptyListText: String {
        if model.collected.isEmpty { return "아직 모은 동작이 없어요. 알림이 온 스낵을 하면 그 동작이 여기에 모여요." }
        return model.filter.favoritesOnly ? "하트를 누른 동작이 없어요. 동작 상세에서 하트를 눌러 보세요." : "조건에 맞는 동작이 없어요."
    }

    /// 모은 동작을 거른 뒤 ㄱ~ㅎ 머리글로 묶은 목록. 줄을 누르면 동작 상세, 하트는 바로 즐겨찾기.
    @ViewBuilder
    private var list: some View {
        if let error = model.loadError ?? (model.collected.isEmpty ? model.logsError : nil) {
            Text(error).font(.system(size: 14)).foregroundStyle(DFColor.mute).padding(.top, 14)
        } else if model.visible.isEmpty, model.historyLoaded {
            Text(emptyListText)
                .font(.system(size: 14))
                .foregroundStyle(DFColor.mute)
                .padding(.top, 14)
        }
        LazyVStack(alignment: .leading, spacing: 0) {
            ForEach(model.sections, id: \.initial) { section in
                Text(section.initial)
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(DFColor.mute)
                    .padding(.top, 18)
                    .padding(.bottom, 4)
                    .accessibilityAddTraits(.isHeader)
                ForEach(section.exercises) { exercise in
                    MoveRow(exercise: exercise, isFavorite: model.favorites.contains(exercise.id)) { on in
                        Task { _ = await model.setFavorite(exercise, on) }
                    }
                }
            }
        }
    }

    // MARK: 보관함

    /// 운동 기록 카드(마친 기록 수), 그 아래 '모아 둔 동작' 카드 둘(동작 수).
    private var storage: some View {
        VStack(alignment: .leading, spacing: 12) {
            if let error = model.logsError {
                Text(error)
                    .font(.system(size: 14))
                    .foregroundStyle(DFColor.mute)
                    .padding(.bottom, 4)
            }
            NavigationLink(value: LibraryRoute.records) {
                StorageRecordsCard(days: model.weekdays, doneCount: model.doneCount)
            }
            .buttonStyle(.plain)
            Text("모아 둔 동작")
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(DFColor.mute)
                .padding(.top, 14)
                .accessibilityAddTraits(.isHeader)
            ForEach(StorageList.allCases, id: \.self) { list in
                NavigationLink(value: LibraryRoute.list(list)) {
                    StorageCard(list: list, exercises: model.exercises(in: list))
                }
                .buttonStyle(.plain)
            }
        }
    }
}

/// 모은 동작 목록 한 줄: 사진(4:5), 이름, '1분 · 목·어깨', 하트. 줄을 누르면 동작 상세.
private struct MoveRow: View {
    let exercise: Exercise
    let isFavorite: Bool
    let setFavorite: (Bool) -> Void

    var body: some View {
        HStack(spacing: 4) {
            NavigationLink(value: LibraryRoute.exercise(exercise)) {
                HStack(spacing: 12) {
                    PhotoFill(name: DFPhoto.move(exercise.id), alignment: .top)
                        .frame(width: 48, height: 60)
                        .clipShape(RoundedRectangle(cornerRadius: 10))
                    VStack(alignment: .leading, spacing: 3) {
                        Text(exercise.title)
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundStyle(DFColor.ink)
                            .lineLimit(1)
                            .minimumScaleFactor(0.85)
                        Text("\(exercise.durationMinutes)분 · \(exercise.bodyPart.label)")
                            .font(.system(size: 13))
                            .foregroundStyle(DFColor.mute)
                    }
                    Spacer(minLength: 0)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityElement(children: .combine)
            Button {
                setFavorite(!isFavorite)
            } label: {
                Image(systemName: isFavorite ? "heart.fill" : "heart")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(isFavorite ? DFColor.ink : DFColor.tabInactive)
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(isFavorite ? "즐겨찾기에서 빼기" : "즐겨찾기에 넣기")
            .sensoryFeedback(.impact(weight: .light), trigger: isFavorite)
        }
        .padding(.vertical, 6)
    }
}

/// 라이브러리 카드: 동작 사진(4:5, 오른쪽 위에 시간) 아래에 이름과 부위·난이도. 보관함 목록에서 쓴다.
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

/// 보관함 '운동 기록' 카드: 이번 주 월~금 칸(운동한 날은 진하게, 오늘은 테두리), 지금까지 운동한 횟수. Android `StorageRecordsCard`와 같다.
struct StorageRecordsCard: View {
    let days: [SnackStats.Day]
    let doneCount: Int

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Text("운동 기록")
                    .font(.system(size: 19, weight: .heavy))
                    .foregroundStyle(DFColor.ink)
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(DFColor.tabInactive)
            }
            HStack(spacing: 8) {
                ForEach(days, id: \.key) { day in
                    Text(day.label)
                        .font(.system(size: 14, weight: day.done ? .heavy : .semibold))
                        .foregroundStyle(day.done ? Color.white : DFColor.ink)
                        .frame(maxWidth: .infinity, minHeight: 40)
                        .background(day.done ? DFColor.ink : Color.white, in: RoundedRectangle(cornerRadius: 12))
                        .overlay {
                            if !day.done {
                                RoundedRectangle(cornerRadius: 12)
                                    .stroke(day.isToday ? DFColor.ink : DFColor.line, lineWidth: day.isToday ? 1.5 : 1)
                            }
                        }
                }
            }
            Text("지금까지 \(doneCount)번 운동했어요")
                .font(.system(size: 13, weight: .medium))
                .monospacedDigit()
                .foregroundStyle(DFColor.mute)
        }
        .padding(18)
        .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.tile))
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(accessibilityText)
        .accessibilityAddTraits(.isButton)
    }

    private var accessibilityText: String {
        let done = days.filter(\.done).map(\.label)
        let week = done.isEmpty ? "이번 주 평일에는 아직 안 했어요" : "이번 주 \(done.joined(separator: ", "))요일에 했어요"
        return "운동 기록, \(week), 지금까지 \(doneCount)번"
    }
}

/// 보관함 '모아 둔 동작' 카드: 이름과 개수, 한 줄 설명, 오른쪽에 앞의 세 동작 사진 부채꼴.
/// 목록이 비면 부채꼴 없이 둔다. Android `StorageCard`와 같다.
struct StorageCard: View {
    let list: StorageList
    /// 이 목록의 동작(동작 목록 순서).
    let exercises: [Exercise]

    var body: some View {
        HStack(alignment: .center, spacing: 10) {
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 8) {
                    Text(list.title)
                        .font(.system(size: 19, weight: .heavy))
                        .foregroundStyle(DFColor.ink)
                    Text("\(exercises.count)개")
                        .font(.system(size: 12, weight: .semibold))
                        .monospacedDigit()
                        .foregroundStyle(DFColor.mute)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .overlay(Capsule().stroke(DFColor.border, lineWidth: 1))
                }
                Text(list.summary)
                    .font(.system(size: 13.5))
                    .foregroundStyle(DFColor.mute)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if exercises.isEmpty {
                Color.clear.frame(width: 104, height: 100)
            } else {
                FannedCards(exerciseIDs: exercises.prefix(3).map(\.id))
            }
            Image(systemName: "chevron.right")
                .font(.system(size: 13, weight: .semibold))
                .foregroundStyle(DFColor.tabInactive)
        }
        .padding(18)
        .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.tile))
        .contentShape(Rectangle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(list.title) \(exercises.count)개, \(list.summary)")
        .accessibilityAddTraits(.isButton)
    }
}

/// 보관함 목록(즐겨찾기, 어려웠던 동작): 라이브러리와 같은 두 줄 카드. 누르면 동작 상세.
struct StorageListView: View {
    let list: StorageList
    let exercises: [Exercise]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                if exercises.isEmpty {
                    Text(list.emptyText)
                        .font(.system(size: 15))
                        .foregroundStyle(DFColor.mute)
                        .padding(16)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(DFColor.background, in: RoundedRectangle(cornerRadius: DFRadius.card))
                }
                LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
                    ForEach(exercises) { exercise in
                        NavigationLink(value: LibraryRoute.exercise(exercise)) {
                            LibraryCard(exercise: exercise)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 16)
        }
        .background(Color.white)
        .navigationTitle("\(list.title) \(exercises.count)")
        .navigationBarTitleDisplayMode(.inline)
        .hidesTabBar()
    }
}

#Preview {
    let repository = PreviewSnackRepository()
    return LibraryView(model: LibraryModel(repository: repository), records: { RecordsModel(repository: repository) })
        .environment(AppRouter())
}
