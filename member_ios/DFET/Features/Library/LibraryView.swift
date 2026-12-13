import SwiftUI

/// 회원 #5 운동 목록. 와이어프레임 Library 화면을 따른다.
struct LibraryView: View {
    @State var model: LibraryModel
    @Environment(AppRouter.self) private var router

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 12) {
                    bodyPartChips
                    filterMenus
                    if model.filter == LibraryFilter(), !model.thisWeek.isEmpty { thisWeek }
                    Text("전체 운동").font(.headline).padding(.top, 4)
                    if let error = model.loadError {
                        Text(error).font(.subheadline).foregroundStyle(DFColor.textSecondary)
                    } else if model.visible.isEmpty {
                        Text("조건에 맞는 운동이 없어요.").font(.subheadline).foregroundStyle(DFColor.textSecondary)
                    }
                    ForEach(model.visible) { exercise in row(exercise) }
                }
                .padding(.horizontal, DFSpace.l)
                .padding(.bottom, DFSpace.l)
            }
            .background(DFColor.background)
            .navigationTitle("운동")
            .searchable(text: $model.filter.query, prompt: "운동 이름 검색")
            .navigationDestination(for: Exercise.self) { exercise in
                ExerciseDetailView(exercise: exercise) {
                    router.startPlayer(date: model.dateKey, exerciseID: exercise.id)
                }
            }
            .task { await model.load() }
        }
    }

    private var bodyPartChips: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                chip("전체", on: model.filter.bodyPart == nil) { model.filter.bodyPart = nil }
                ForEach(BodyPart.allCases, id: \.self) { part in
                    chip(part.label, on: model.filter.bodyPart == part) { model.filter.bodyPart = part }
                }
            }
        }
        .accessibilityLabel("부위")
    }

    private func chip(_ label: String, on: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label)
                .font(.subheadline.weight(.semibold))
                .padding(.horizontal, 14)
                .frame(height: 38)
                .foregroundStyle(on ? .white : DFColor.text)
                .background(on ? DFColor.navy : DFColor.surface, in: Capsule())
                .overlay(Capsule().stroke(on ? DFColor.navy : DFColor.border))
        }
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    private var filterMenus: some View {
        HStack(spacing: 8) {
            menu("시간", selection: $model.filter.duration, options: DurationRange.allCases, label: \.label)
            menu("난이도", selection: $model.filter.difficulty, options: Difficulty.allCases, label: \.label)
            menu("장소", selection: $model.filter.tag, options: ExerciseTag.allCases, label: \.label)
            Spacer(minLength: 0)
            Toggle(isOn: $model.filter.favoritesOnly) { Text("즐겨찾기").font(.footnote) }
                .toggleStyle(.button)
                .tint(DFColor.navy)
        }
    }

    private func menu<T: Hashable>(_ title: String, selection: Binding<T?>, options: [T], label: KeyPath<T, String>) -> some View {
        Menu {
            Button("전체") { selection.wrappedValue = nil }
            ForEach(options, id: \.self) { option in
                Button(option[keyPath: label]) { selection.wrappedValue = option }
            }
        } label: {
            Text((selection.wrappedValue.map { $0[keyPath: label] } ?? title) + " ▾")
                .font(.footnote)
                .padding(.horizontal, 10)
                .frame(height: 36)
                .foregroundStyle(DFColor.text)
                .background(DFColor.surface, in: RoundedRectangle(cornerRadius: 10))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(DFColor.border))
        }
    }

    private var thisWeek: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("이번 주 운동").font(.headline)
            HStack(spacing: 8) {
                ForEach(model.thisWeek) { plan in
                    NavigationLink(value: plan.exercise) {
                        VStack(alignment: .leading, spacing: 0) {
                            Rectangle().fill(DFColor.chipMuted).frame(height: 60)
                            VStack(alignment: .leading) {
                                Text(plan.slot.label).font(.caption).foregroundStyle(DFColor.textSecondary)
                                Text(plan.exercise.title).font(.footnote.weight(.semibold)).lineLimit(2)
                            }
                            .padding(.horizontal, 10).padding(.vertical, 8)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(DFColor.surface)
                        .clipShape(RoundedRectangle(cornerRadius: 12))
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(DFColor.border))
                    }
                    .foregroundStyle(DFColor.text)
                }
            }
        }
    }

    private func row(_ exercise: Exercise) -> some View {
        let isFavorite = model.favorites.contains(exercise.id)
        return HStack(spacing: 12) {
            NavigationLink(value: exercise) {
                HStack(spacing: 12) {
                    RoundedRectangle(cornerRadius: 10).fill(DFColor.chipMuted)
                        .frame(width: 64, height: 64)
                        .overlay(Image(systemName: "play.fill").foregroundStyle(DFColor.textSecondary))
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(exercise.title).font(.subheadline.weight(.semibold))
                        Text(exercise.summary).font(.footnote).foregroundStyle(DFColor.textSecondary)
                    }
                    Spacer(minLength: 0)
                }
            }
            .foregroundStyle(DFColor.text)
            Button {
                Task { await model.toggleFavorite(exercise) }
            } label: {
                Image(systemName: isFavorite ? "heart.fill" : "heart")
                    .frame(width: 44, height: 44)
                    .foregroundStyle(isFavorite ? DFColor.navy : DFColor.textSecondary)
            }
            .accessibilityLabel(isFavorite ? "즐겨찾기에서 빼기" : "즐겨찾기에 추가")
        }
        .padding(10)
        .background(DFColor.surface, in: RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(DFColor.border))
    }
}
