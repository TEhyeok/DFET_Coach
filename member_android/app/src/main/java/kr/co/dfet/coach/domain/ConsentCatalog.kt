package kr.co.dfet.coach.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** 가입 화면에서 펼쳐 보는 동의 문서. 형식은 `contracts/snack/consent.schema.json`. iOS `ConsentDocument`와 같다. */
@Serializable
data class ConsentDocument(
    val consentType: Kind,
    val version: String,
    val title: String,
    /** 본문 위 안내 문장(개인정보 포털 동의서 예시의 표 위 문장). 없을 수 있다. */
    val intro: String? = null,
    val sections: List<Section>,
) {
    @Serializable
    enum class Kind {
        @SerialName("terms") TERMS,
        @SerialName("privacy") PRIVACY,
        @SerialName("optionalInfo") OPTIONAL_INFO,
        @SerialName("alarm") ALARM,
    }

    /** [body]의 줄바꿈은 `\n`. */
    @Serializable
    data class Section(val heading: String, val body: String)
}

/**
 * `contracts/snack/fixtures/consent.json`(앱 assets에 복사됨)을 읽는다.
 * 법률 검토 전 초안이라 앱에 넣고, 관리자 웹이 생기면 서버에 게시한 문서로 바꾼다(`contracts/snack/README.md`).
 */
object ConsentCatalog {
    @Serializable
    private data class File(val documents: List<ConsentDocument>)

    private val json = Json { ignoreUnknownKeys = true }

    /** 종류마다 문서 하나. 같은 종류가 또 있으면 앞의 것을 쓴다(iOS와 같다). */
    fun decode(text: String): Map<ConsentDocument.Kind, ConsentDocument> =
        json.decodeFromString<File>(text).documents.distinctBy { it.consentType }.associateBy { it.consentType }

    const val ASSET_NAME = "consent.json"
}
