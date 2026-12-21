package kr.co.dfet.coach.feature.account

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import kr.co.dfet.coach.app.alarm.SnackNotifications
import kr.co.dfet.coach.domain.Affiliation
import kr.co.dfet.coach.domain.ConsentDocument
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.MemberProfile
import kr.co.dfet.coach.domain.OnboardingDraft
import kr.co.dfet.coach.domain.OnboardingDraft.Step
import kr.co.dfet.coach.domain.OnboardingRules
import kr.co.dfet.coach.domain.SessionUi
import kr.co.dfet.coach.ui.components.DfIcons
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.InfoChip

/**
 * 회원 #2 기본 정보. 질문 하나씩 넘기고, 넘어갈 때 0.25초 동안 옆으로 민다. iOS `OnboardingView`와 같다.
 * 알림 받기를 골랐으면 시작하기 전에 휴대폰 알림 권한을 묻는다(거절해도 시작한다).
 */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    ui: SessionUi,
    consent: Map<ConsentDocument.Kind, ConsentDocument>,
    /** 마지막 단계의 이메일 인증(이슈 #225). */
    verification: EmailVerificationViewModel,
    /** 동아대 메일을 인증해야 시작할 수 있는지(실제 서버 빌드). 미리보기 데이터 빌드는 막지 않는다. */
    requiresSchoolEmail: Boolean = false,
    onFinish: (MemberProfile) -> Unit,
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val email by verification.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pending by remember { mutableStateOf<MemberProfile?>(null) }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pending?.let(onFinish)
        pending = null
    }
    val start: () -> Unit = {
        draft.profile?.let { profile ->
            if (profile.alarmOptIn && Build.VERSION.SDK_INT >= 33 && !SnackNotifications.canPost(context)) {
                pending = profile
                askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onFinish(profile)
            }
        }
    }
    val next: () -> Unit = { if (draft.isLastStep) start() else viewModel.update { it.next() } }
    BackHandler(enabled = draft.step != Step.NAME) { viewModel.update { it.back() } }

    Column(Modifier.fillMaxSize().background(DfColor.Background).systemBarsPadding().imePadding().padding(20.dp)) {
        Header(draft, onBack = { viewModel.update { it.back() } })
        AnimatedContent(
            targetState = draft.step,
            transitionSpec = {
                val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (slideInHorizontally(tween(250)) { it * direction / 3 } + fadeIn(tween(250))) togetherWith
                    (slideOutHorizontally(tween(250)) { -it * direction / 3 } + fadeOut(tween(250)))
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "onboarding-step",
        ) { step ->
            when (step) {
                Step.NAME -> NameStep(draft.name, onChange = { name -> viewModel.update { it.copy(name = name) } }, onDone = next)
                Step.BIRTH_YEAR -> BirthYearStep(draft.birthYear) { year -> viewModel.update { it.copy(birthYear = year) } }
                Step.AFFILIATION -> AffiliationStep(draft.affiliation) { a -> viewModel.update { it.copy(affiliation = a) } }
                Step.CONSENT -> ConsentStep(draft, consent, viewModel::update)
                Step.EMAIL -> EmailStep(email, verification)
            }
        }
        ui.message?.let {
            Text(it, fontSize = 14.sp, color = ErrorText, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
        }
        PrimaryButton(
            text = if (draft.isLastStep) "시작하기" else "다음",
            onClick = next,
            // 마지막 단계는 동아대 메일을 인증해야 끝난다(앱의 인증 화면 `SchoolAccessGate`와 같다).
            enabled = draft.canContinue && !email.working &&
                !(requiresSchoolEmail && draft.isLastStep && email.verified?.grantsAccess != true),
            working = ui.working,
        )
    }
}

@Composable
private fun Header(draft: OnboardingDraft, onBack: () -> Unit) {
    Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                enabled = draft.step != Step.NAME,
                modifier = Modifier.alpha(if (draft.step == Step.NAME) 0f else 1f),
            ) {
                Icon(DfIcons.ChevronLeft, contentDescription = "이전", tint = DfColor.Text)
            }
            Box(Modifier.weight(1f))
            Text("${draft.stepNumber}/${draft.stepCount}", fontSize = 14.sp, color = DfColor.TextSecondary)
        }
        LinearProgressIndicator(
            progress = { draft.stepNumber / draft.stepCount.toFloat() },
            color = DfColor.Navy,
            trackColor = DfColor.Divider,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StepTitle(title: String, detail: String, optional: Boolean = false) {
    Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
            if (optional) InfoChip("선택")
        }
        Text(detail, fontSize = 14.sp, color = DfColor.TextSecondary)
    }
}

@Composable
private fun NameStep(name: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    Column {
        StepTitle("이름을 알려 주세요", "운동 기록에 이 이름이 보여요.")
        OutlinedTextField(
            value = name,
            onValueChange = onChange,
            placeholder = { Text("이름") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { onDone() }),
            shape = DfShape.Card,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = DfColor.Navy,
                unfocusedBorderColor = DfColor.Border,
                focusedContainerColor = DfColor.Surface,
                unfocusedContainerColor = DfColor.Surface,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "${name.trim().length}/${OnboardingRules.NAME_MAX_LENGTH}",
            fontSize = 12.sp,
            color = DfColor.TextSecondary,
            modifier = Modifier.align(Alignment.End).padding(top = 6.dp),
        )
    }
}

@Composable
private fun BirthYearStep(selected: Int?, onSelect: (Int?) -> Unit) {
    val years = remember { OnboardingRules.birthYears(DayKey.of(Instant.now()).take(4).toInt()) }
    Column {
        StepTitle("태어난 해를 선택해 주세요", "선택하지 않아도 돼요.", optional = true)
        LazyColumn(
            Modifier.fillMaxWidth().background(DfColor.Surface, DfShape.Card).border(1.dp, DfColor.Border, DfShape.Card),
        ) {
            item { ChoiceRow("고르지 않음", selected == null) { onSelect(null) } }
            items(years, key = { it }) { year -> ChoiceRow("${year}년", selected == year) { onSelect(year) } }
        }
    }
}

@Composable
private fun AffiliationStep(selected: Affiliation?, onSelect: (Affiliation?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StepTitle("소속을 선택해 주세요", "선택하지 않아도 돼요. 다시 누르면 선택이 풀려요.", optional = true)
        Affiliation.entries.forEach { option ->
            val on = selected == option
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .background(DfColor.Surface, DfShape.Card)
                    .border(if (on) 1.5.dp else 1.dp, if (on) DfColor.Navy else DfColor.Border, DfShape.Card)
                    .clickable(role = Role.RadioButton) { onSelect(if (on) null else option) }
                    .padding(horizontal = 16.dp),
            ) {
                Text(option.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = DfColor.Text, modifier = Modifier.weight(1f))
                CheckMark(on)
            }
        }
    }
}

/** 동아대 메일 인증. 인증해야 시작할 수 있다(소유자, 2026-12-21). 동아대 구성원 확인이라 로그인 이메일과는 따로 받는다. */
@Composable
private fun EmailStep(ui: EmailVerificationUi, verification: EmailVerificationViewModel) {
    // 이미 인증해 둔 계정(관리자가 미리 만든 심사용 계정 포함)은 번호 없이 바로 시작할 수 있다.
    LaunchedEffect(Unit) { verification.loadCurrent() }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        StepTitle("동아대 메일로 인증해 주세요", EMAIL_VERIFICATION_DETAIL)
        EmailVerificationForm(ui, verification)
    }
}

/** 문서를 펼치면 길어져서 이 단계만 스크롤한다. */
@Composable
private fun ConsentStep(
    draft: OnboardingDraft,
    consent: Map<ConsentDocument.Kind, ConsentDocument>,
    update: ((OnboardingDraft) -> OnboardingDraft) -> Unit,
) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        StepTitle("약관에 동의해 주세요", "필수 항목에 동의해야 시작할 수 있어요.")
        Column(
            Modifier
                .fillMaxWidth()
                .background(DfColor.Surface, DfShape.Card)
                .border(1.dp, DfColor.Border, DfShape.Card)
                .padding(horizontal = 16.dp),
        ) {
            CheckRow("모두 동의해요", draft.allAgreed, bold = true) { update { it.withAllAgreed(!it.allAgreed) } }
            HorizontalDivider(color = DfColor.Divider)
            CheckRow("이용약관 동의", draft.agreedTerms, tag = "필수", document = consent[ConsentDocument.Kind.TERMS]) {
                update { it.copy(agreedTerms = !it.agreedTerms) }
            }
            CheckRow("개인정보 수집·이용 동의", draft.agreedPrivacy, tag = "필수", document = consent[ConsentDocument.Kind.PRIVACY]) {
                update { it.copy(agreedPrivacy = !it.agreedPrivacy) }
            }
            CheckRow(
                "출생 연도·소속 수집·이용 동의",
                draft.agreedOptionalInfo,
                tag = "선택",
                detail = "동의하지 않으면 고른 출생 연도·소속은 저장하지 않아요.",
                document = consent[ConsentDocument.Kind.OPTIONAL_INFO],
            ) { update { it.copy(agreedOptionalInfo = !it.agreedOptionalInfo) } }
            CheckRow(
                "운동 알림 받기",
                draft.alarmOptIn,
                tag = "선택",
                detail = "처음에는 꺼져 있어요. 켜면 정한 시간에 알림이 와요.",
                document = consent[ConsentDocument.Kind.ALARM],
            ) { update { it.copy(alarmOptIn = !it.alarmOptIn) } }
        }
        Text(
            "혈액·장 검사에 필요한 건강 정보는 지금 받지 않아요. 검사를 신청할 때 따로 동의를 받아요.",
            fontSize = 13.sp,
            color = DfColor.TextSecondary,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun ChoiceRow(label: String, on: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        Text(
            label,
            fontSize = 16.sp,
            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
            color = if (on) DfColor.Navy else DfColor.Text,
            modifier = Modifier.weight(1f),
        )
        if (on) CheckMark(true)
    }
}

/** 동의 한 줄. 줄을 누르면 동의가 바뀌고, 문서가 있으면 오른쪽 화살표로 내용을 펼친다. iOS `CheckRow`와 같다. */
@Composable
private fun CheckRow(
    title: String,
    on: Boolean,
    tag: String? = null,
    detail: String? = null,
    bold: Boolean = false,
    document: ConsentDocument? = null,
    onClick: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, tween(250), label = "consent-arrow")
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable(role = Role.Checkbox, onClick = onClick)
                    .padding(vertical = 14.dp),
            ) {
                CheckMark(on)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tag?.let {
                            Text("[$it]", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (it == "필수") DfColor.Navy else DfColor.TextSecondary)
                        }
                        Text(title, fontSize = if (bold) 16.sp else 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = DfColor.Text)
                    }
                    detail?.let { Text(it, fontSize = 12.sp, color = DfColor.TextSecondary) }
                }
            }
            if (document != null) {
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        DfIcons.ChevronDown,
                        contentDescription = "$title 내용 ${if (expanded) "접기" else "보기"}",
                        tint = DfColor.TextSecondary,
                        modifier = Modifier.rotate(arrow),
                    )
                }
            }
        }
        if (document != null) {
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(250)) + fadeIn(tween(250)),
                exit = shrinkVertically(tween(250)) + fadeOut(tween(250)),
            ) {
                ConsentText(document, Modifier.padding(bottom = 14.dp))
            }
        }
    }
}

/** 펼친 동의 문서: 안내 문장, 제목과 본문을 차례로 보여 준다. 내 정보의 약관 보기에서도 쓴다. */
@Composable
internal fun ConsentText(document: ConsentDocument, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().background(DfColor.Background, RoundedCornerShape(12.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        document.intro?.let { Text(it, fontSize = 13.sp, color = DfColor.Text) }
        document.sections.forEach { section ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(section.heading, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = DfColor.Text)
                Text(section.body, fontSize = 13.sp, color = DfColor.TextSecondary)
            }
        }
        Text("문서 버전 ${document.version}", fontSize = 11.sp, color = DfColor.TextSecondary)
    }
}

/** 선택 표시: 켜지면 남색 체크, 꺼지면 빈 원. */
@Composable
private fun CheckMark(on: Boolean) {
    if (on) {
        Box(Modifier.size(24.dp).background(DfColor.Navy, CircleShape), contentAlignment = Alignment.Center) {
            Icon(DfIcons.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    } else {
        Box(Modifier.size(24.dp).padding(2.dp).border(2.dp, DfColor.Border, CircleShape))
    }
}
