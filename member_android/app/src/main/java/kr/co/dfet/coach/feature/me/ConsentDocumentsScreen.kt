package kr.co.dfet.coach.feature.me

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.ConsentDocument
import kr.co.dfet.coach.domain.MemberProfile
import kr.co.dfet.coach.domain.PolicyLinks
import kr.co.dfet.coach.feature.account.ConsentText
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape

private val order = listOf(
    ConsentDocument.Kind.TERMS to "필수",
    ConsentDocument.Kind.PRIVACY to "필수",
    ConsentDocument.Kind.OPTIONAL_INFO to "선택",
    ConsentDocument.Kind.ALARM to "선택",
)

/** 내 정보 > 약관과 개인정보. 가입 때 펼쳐 본 동의 문서와, 내가 동의한 버전을 다시 본다. iOS `ConsentDocumentsView`와 같다. */
@Composable
internal fun ConsentDocumentsScreen(
    profile: MemberProfile,
    documents: Map<ConsentDocument.Kind, ConsentDocument>,
    onOpen: (ConsentDocument.Kind) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    MePageFrame("약관과 개인정보", onBack, modifier) {
        // 처리방침 전문은 웹에 공개한 문서를 연다(아래 동의 문서와 따로). 열 앱이 없으면 아무 일도 없다.
        DocumentRow("개인정보 처리방침", "웹 페이지로 열려요") { runCatching { uriHandler.openUri(PolicyLinks.PRIVACY_POLICY) } }
        order.forEach { (kind, tag) ->
            val document = documents[kind] ?: return@forEach
            DocumentRow("[$tag] ${document.title}", status(document, profile)) { onOpen(kind) }
        }
        Text(
            "운동 알림은 휴대폰마다 따로 켜고 꺼요(내 정보 > 운동 알림). 동의 문서는 법률 검토 전 초안이에요.",
            color = DfColor.Mute,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Composable
private fun DocumentRow(title: String, detail: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(DfShape.Card)
            .background(DfColor.Background)
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = DfColor.Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = DfColor.Mute, fontSize = 13.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = DfColor.TabInactive)
    }
}

/** 내가 동의한 버전. 선택 문서에 동의하지 않았으면 그렇게 적는다. 운동 알림은 기기마다 따로라 문서 버전만. */
private fun status(document: ConsentDocument, profile: MemberProfile): String {
    val agreed = when (document.consentType) {
        ConsentDocument.Kind.TERMS -> profile.termsVersion
        ConsentDocument.Kind.PRIVACY -> profile.privacyVersion
        ConsentDocument.Kind.OPTIONAL_INFO -> profile.optionalInfoVersion
        ConsentDocument.Kind.ALARM -> return "문서 버전 ${document.version}"
    } ?: return "동의하지 않았어요 · 문서 버전 ${document.version}"
    return if (agreed == document.version) "동의함 · 버전 $agreed" else "동의함 · 버전 $agreed (지금 문서 ${document.version})"
}

/** 동의 문서 한 편을 읽는다. */
@Composable
internal fun ConsentDocumentScreen(document: ConsentDocument, onBack: () -> Unit, modifier: Modifier = Modifier) {
    MePageFrame("문서 보기", onBack, modifier) {
        Text(
            document.title,
            color = DfColor.Ink,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.semantics { heading() },
        )
        ConsentText(document)
    }
}
