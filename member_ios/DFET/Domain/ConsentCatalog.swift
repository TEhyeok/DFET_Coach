import Foundation

/// 가입 화면에서 펼쳐 보는 동의 문서. 형식은 `contracts/snack/consent.schema.json`. Android `ConsentDocument`와 같다.
struct ConsentDocument: Decodable, Sendable, Equatable {
    enum Kind: String, Decodable, Sendable {
        case terms, privacy, optionalInfo, alarm
    }

    struct Section: Decodable, Sendable, Equatable {
        let heading: String
        /// 줄바꿈은 `\n`.
        let body: String
    }

    let consentType: Kind
    let version: String
    let title: String
    /// 본문 위 안내 문장(개인정보 포털 동의서 예시의 표 위 문장). 없을 수 있다.
    let intro: String?
    let sections: [Section]
}

/// `contracts/snack/fixtures/consent.json`(앱 번들에 복사됨)을 읽는다.
/// 법률 검토 전 초안이라 번들에 넣고, 관리자 웹이 생기면 서버에 게시한 문서로 바꾼다(`contracts/snack/README.md`).
enum ConsentCatalog {
    private struct File: Decodable {
        let documents: [ConsentDocument]
    }

    static func decode(_ data: Data) throws -> [ConsentDocument.Kind: ConsentDocument] {
        let documents = try JSONDecoder().decode(File.self, from: data).documents
        return Dictionary(documents.map { ($0.consentType, $0) }, uniquingKeysWith: { first, _ in first })
    }

    static let bundled: [ConsentDocument.Kind: ConsentDocument] = {
        guard let url = Bundle.main.url(forResource: "consent", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let documents = try? decode(data) else {
            assertionFailure("consent.json이 번들에 없거나 형식이 맞지 않아요")
            return [:]
        }
        return documents
    }()
}
