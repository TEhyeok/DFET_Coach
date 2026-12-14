package kr.co.dfet.coach.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 가입 화면에서 펼쳐 보는 동의 문서(`contracts/snack/fixtures/consent.json`). iOS `ConsentCatalogTests`와 같다. */
class ConsentCatalogTest {
    private val documents = ConsentCatalog.decode(File("../../contracts/snack/fixtures/consent.json").readText())

    @Test
    fun everyConsentRowHasADocument() {
        assertEquals(ConsentDocument.Kind.entries.toSet(), documents.keys)
        documents.values.forEach { document ->
            assertTrue(document.title.isNotBlank())
            assertTrue(document.sections.isNotEmpty())
            assertTrue(document.title, document.sections.all { it.body.isNotBlank() })
            assertEquals("${document.title}: 제목이 겹쳐요", document.sections.size, document.sections.map { it.heading }.toSet().size)
        }
    }

    @Test
    fun savedConsentVersionsMatchTheDocumentsShown() {
        assertEquals(ConsentVersion.TERMS, documents.getValue(ConsentDocument.Kind.TERMS).version)
        assertEquals(ConsentVersion.PRIVACY, documents.getValue(ConsentDocument.Kind.PRIVACY).version)
        assertEquals(ConsentVersion.OPTIONAL_INFO, documents.getValue(ConsentDocument.Kind.OPTIONAL_INFO).version)
    }

    /** 개인정보 포털 동의서 예시처럼 안내 문장과 법정 고지 네 가지를 둔다(필수·선택 모두). */
    @Test
    fun privacyDocumentsHaveTheFourRequiredNotices() {
        listOf(ConsentDocument.Kind.PRIVACY, ConsentDocument.Kind.OPTIONAL_INFO).forEach { kind ->
            val document = documents.getValue(kind)
            assertTrue(document.title, !document.intro.isNullOrBlank())
            val headings = document.sections.map { it.heading }
            listOf("수집·이용 목적", "수집 항목", "보유 및 이용 기간", "동의를 거부할 권리").forEach { notice ->
                assertTrue("${document.title}: $notice", notice in headings)
            }
        }
    }
}
