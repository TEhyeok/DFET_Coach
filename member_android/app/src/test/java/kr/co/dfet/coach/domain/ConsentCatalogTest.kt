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
    }

    @Test
    fun privacyDocumentHasTheFourRequiredNotices() {
        val headings = documents.getValue(ConsentDocument.Kind.PRIVACY).sections.map { it.heading }
        listOf("수집·이용 목적", "수집 항목", "보유·이용 기간", "동의하지 않을 권리").forEach { notice ->
            assertTrue(notice, notice in headings)
        }
    }
}
