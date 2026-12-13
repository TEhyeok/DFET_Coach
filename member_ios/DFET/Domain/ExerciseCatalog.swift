import Foundation

/// `contracts/snack/fixtures/exercises.json`(앱 번들에 복사됨)을 읽는다.
enum ExerciseCatalog {
    struct File: Decodable {
        let exercises: [Exercise]
    }

    static func decode(_ data: Data) throws -> [Exercise] {
        try JSONDecoder().decode(File.self, from: data).exercises
    }

    static let bundled: [Exercise] = {
        guard let url = Bundle.main.url(forResource: "exercises", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let list = try? decode(data) else {
            assertionFailure("exercises.json이 번들에 없거나 형식이 맞지 않아요")
            return []
        }
        return list
    }()
}
