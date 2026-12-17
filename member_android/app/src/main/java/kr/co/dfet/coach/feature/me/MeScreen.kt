package kr.co.dfet.coach.feature.me

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.ConsentDocument
import kr.co.dfet.coach.domain.CueSettings
import kr.co.dfet.coach.domain.MemberProfile
import kr.co.dfet.coach.domain.SessionUi
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.co.dfet.coach.feature.account.EMAIL_VERIFICATION_DETAIL
import kr.co.dfet.coach.feature.account.EmailVerificationForm
import kr.co.dfet.coach.feature.account.EmailVerificationViewModel
import kr.co.dfet.coach.feature.account.ErrorText
import kr.co.dfet.coach.feature.library.CardBack
import kr.co.dfet.coach.feature.player.CuePrefs
import kr.co.dfet.coach.ui.components.DfIcons
import kr.co.dfet.coach.ui.components.LineIcon
import kr.co.dfet.coach.ui.components.LineIconView
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfLogo
import kr.co.dfet.coach.ui.theme.DfShape

/** 내 정보 안에서 넘겨 보는 화면. */
private enum class MePage { MAIN, EDIT, DOCUMENTS, EMAIL, SOUND }

/**
 * 회원 #9 내 정보(탭 막대 오른쪽 원형 버튼으로 탭 위에 연다). 가입 정보(남색 D-FET 무늬 카드), 정보 고치기, 운동 알림(켠 시간대), 소리와 진동,
 * 약관과 개인정보, 로그아웃, 회원 탈퇴.
 * 검사 신청·결과는 결과 형식이 정해지면 더한다. iOS `MeView`와 같다.
 * [onSaveProfile]은 저장에 성공하면 두 번째 인자를 부른다(정보 고치기 화면을 닫는다).
 */
@Composable
fun MeScreen(
    profile: MemberProfile,
    session: SessionUi,
    /** 이메일 인증(이슈 #225). 들어올 때 지금 인증을 읽는다. */
    verification: EmailVerificationViewModel,
    consentDocuments: Map<ConsentDocument.Kind, ConsentDocument>,
    /** 운동 알림 줄 오른쪽의 짧은 상태([kr.co.dfet.coach.domain.AlarmSettings.summary]). */
    alarmSummary: String,
    onBack: () -> Unit,
    onAlarmSettings: () -> Unit,
    onSignOut: () -> Unit,
    onSaveProfile: (MemberProfile, onSaved: () -> Unit) -> Unit,
    onDeleteAccount: () -> Unit,
    onClearMessage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var page by rememberSaveable { mutableStateOf(MePage.MAIN) }
    var document by rememberSaveable { mutableStateOf<ConsentDocument.Kind?>(null) }
    val email by verification.state.collectAsStateWithLifecycle()
    // 소리와 진동(이슈 #236): 이 휴대폰에만 둔다. 플레이어를 열 때 읽는다.
    val context = LocalContext.current
    var cues by remember { mutableStateOf(CuePrefs.load(context)) }
    val setCues: (CueSettings) -> Unit = {
        cues = it
        CuePrefs.save(context, it)
    }
    LaunchedEffect(Unit) { verification.loadCurrent() }
    // 화면을 옮길 때마다 지난 안내(실패)를 지운다.
    LaunchedEffect(page) { onClearMessage() }
    BackHandler(enabled = page != MePage.MAIN || document != null) {
        if (document != null) document = null else page = MePage.MAIN
    }
    val opened = document?.let(consentDocuments::get)
    when {
        opened != null -> ConsentDocumentScreen(opened, onBack = { document = null }, modifier = modifier)
        page == MePage.EDIT -> ProfileEditScreen(
            profile = profile,
            session = session,
            optionalInfoDocument = consentDocuments[ConsentDocument.Kind.OPTIONAL_INFO],
            onBack = { page = MePage.MAIN },
            onSave = { changed -> onSaveProfile(changed) { page = MePage.MAIN } },
            modifier = modifier,
        )
        page == MePage.EMAIL -> MePageFrame("이메일 인증", onBack = { page = MePage.MAIN }, modifier = modifier) {
            Text(EMAIL_VERIFICATION_DETAIL, color = DfColor.TextSecondary, fontSize = 14.sp)
            EmailVerificationForm(email, verification)
        }
        page == MePage.SOUND -> MePageFrame("소리와 진동", onBack = { page = MePage.MAIN }, modifier = modifier) {
            CueSwitchRow("소리", "시작·쉬기·끝과 마지막 3초에 짧은 신호음", cues.sound) { setCues(cues.copy(sound = it)) }
            CueSwitchRow("음성 안내", "동작 이름과 핵심 한마디, 반대쪽·쉬기 안내", cues.voice) { setCues(cues.copy(voice = it)) }
            CueSwitchRow("진동", "동작이 바뀔 때와 마지막 3초", cues.vibration) { setCues(cues.copy(vibration = it)) }
            Text(
                "무음·진동 모드에서는 소리와 음성이 나오지 않아요. 듣던 음악은 음성이 나오는 동안만 작아져요.",
                color = DfColor.Mute,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        page == MePage.DOCUMENTS -> ConsentDocumentsScreen(
            profile = profile,
            documents = consentDocuments,
            onOpen = { document = it },
            onBack = { page = MePage.MAIN },
            modifier = modifier,
        )
        else -> MeMain(
            profile = profile,
            session = session,
            alarmSummary = alarmSummary,
            cueSummary = cues.summary,
            emailStatus = email.verified?.status ?: "하지 않음",
            onBack = onBack,
            onEdit = { page = MePage.EDIT },
            onEmail = { page = MePage.EMAIL },
            onAlarmSettings = onAlarmSettings,
            onSound = { page = MePage.SOUND },
            onDocuments = { page = MePage.DOCUMENTS },
            onSignOut = onSignOut,
            onDeleteAccount = onDeleteAccount,
            modifier = modifier,
        )
    }
}

@Composable
private fun MeMain(
    profile: MemberProfile,
    session: SessionUi,
    alarmSummary: String,
    cueSummary: String,
    emailStatus: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onEmail: () -> Unit,
    onAlarmSettings: () -> Unit,
    onSound: () -> Unit,
    onDocuments: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxSize()) {
        MePageFrame("내 정보", onBack, closeLabel = "닫기") {
            MeMainRows(
                profile,
                session,
                alarmSummary,
                cueSummary,
                emailStatus,
                onEdit,
                onEmail,
                onAlarmSettings,
                onSound,
                onDocuments,
                onSignOut = { confirmSignOut = true },
                onDelete = { confirmDelete = true },
            )
        }
        // 탈퇴하는 동안(다시 로그인 → 지우기) 기다리는 표시.
        if (session.working) {
            Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = DfColor.Ink)
            }
        }
    }
    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("로그아웃할까요?") },
            text = { Text("이 휴대폰의 운동 알림도 꺼져요. 기록은 계정에 남아 있어요.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmSignOut = false
                    onSignOut()
                }) { Text("로그아웃", color = ErrorText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text("취소", color = DfColor.Ink) }
            },
            containerColor = Color.White,
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("회원 탈퇴할까요?") },
            text = { Text("운동 기록, 가입 정보, 즐겨찾기를 지우고 계정을 없애요. 되돌릴 수 없어요. 확인을 위해 한 번 더 로그인해요.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDeleteAccount()
                }) { Text("탈퇴하기", color = ErrorText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("취소", color = DfColor.Ink) }
            },
            containerColor = Color.White,
        )
    }
}

/** 내 정보 첫 화면의 줄들(남색 DF 심볼 무늬 가입 정보 카드, 메뉴, 안내, 가운데 회원 탈퇴). */
@Composable
private fun MeMainRows(
    profile: MemberProfile,
    session: SessionUi,
    alarmSummary: String,
    cueSummary: String,
    emailStatus: String,
    onEdit: () -> Unit,
    onEmail: () -> Unit,
    onAlarmSettings: () -> Unit,
    onSound: () -> Unit,
    onDocuments: () -> Unit,
    onSignOut: () -> Unit,
    onDelete: () -> Unit,
) {
    Box(Modifier.fillMaxWidth().heightIn(min = 104.dp).clip(DfShape.Tile)) {
        CardBack(Modifier.matchParentSize(), sparse = true)
        Box(Modifier.align(Alignment.TopEnd).padding(16.dp).clearAndSetSemantics {}) { DfLogo(height = 20.dp) }
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.align(Alignment.BottomStart).padding(20.dp),
        ) {
            Text(profile.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black)
            profile.summary?.let { Text(it, color = DfColor.OnNavyMuted, fontSize = 14.sp) }
        }
    }
    MeRow({ Icon(DfIcons.Person, contentDescription = null, tint = DfColor.Ink, modifier = Modifier.size(22.dp)) }, "정보 고치기", onEdit)
    MeRow(
        { Icon(DfIcons.Check, contentDescription = null, tint = DfColor.Ink, modifier = Modifier.size(22.dp)) },
        "이메일 인증",
        onEmail,
        detail = emailStatus,
    )
    MeRow({ LineIconView(LineIcon.BELL, 20.dp, DfColor.Ink) }, "운동 알림", onAlarmSettings, detail = alarmSummary)
    MeRow(
        { Icon(DfIcons.Speaker, contentDescription = null, tint = DfColor.Ink, modifier = Modifier.size(22.dp)) },
        "소리와 진동",
        onSound,
        detail = cueSummary,
    )
    MeRow({ Icon(DfIcons.Document, contentDescription = null, tint = DfColor.Ink, modifier = Modifier.size(22.dp)) }, "약관과 개인정보", onDocuments)
    MeRow(
        { Icon(DfIcons.SignOut, contentDescription = null, tint = DfColor.Ink, modifier = Modifier.size(22.dp)) },
        "로그아웃",
        onSignOut,
    )
    session.message?.let {
        Text(it, color = ErrorText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
    }
    Box(Modifier.fillMaxWidth().padding(top = 20.dp), contentAlignment = Alignment.Center) {
        TextButton(onClick = onDelete, enabled = !session.working, modifier = Modifier.heightIn(min = 44.dp)) {
            Text("회원 탈퇴", color = DfColor.Mute, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * 내 정보 화면들의 틀: 위에 뒤로 버튼과 제목, 아래는 스크롤. [bottom]은 스크롤 밖 아래에 붙는 버튼 자리.
 * [closeLabel]이 있으면 뒤로 화살표 대신 그 글자의 흰 알약 버튼(시트 첫 화면의 '닫기', iOS와 같다).
 */
@Composable
internal fun MePageFrame(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    closeLabel: String? = null,
    bottom: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().background(Color.White).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
            if (closeLabel != null) {
                Text(
                    closeLabel,
                    color = DfColor.Ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 16.dp)
                        .shadow(8.dp, DfShape.Pill, ambientColor = Color.Black.copy(alpha = 0.20f), spotColor = Color.Black.copy(alpha = 0.22f))
                        .background(Color.White, DfShape.Pill)
                        .clip(DfShape.Pill)
                        .clickable(role = Role.Button, onClick = onBack)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
            } else {
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart).padding(start = 4.dp)) {
                    Icon(DfIcons.ChevronLeft, contentDescription = "뒤로", tint = DfColor.Ink)
                }
            }
            Text(title, color = DfColor.Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp),
            content = content,
        )
        bottom?.invoke()
    }
}

/** 내 정보의 한 줄(아이콘, 제목, 오른쪽에 짧은 상태 [detail]과 화살표). */
@Composable
internal fun MeRow(icon: @Composable () -> Unit, title: String, onClick: () -> Unit, detail: String? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(DfShape.Card)
            .background(DfColor.Background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Text(title, color = DfColor.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        if (!detail.isNullOrEmpty()) {
            Text(detail, color = DfColor.Mute, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        Icon(DfIcons.ChevronRight, contentDescription = null, tint = DfColor.TabInactive)
    }
}

/** 소리와 진동의 한 줄: 제목, 설명, 오른쪽 스위치. 줄 어디를 눌러도 바뀐다. */
@Composable
private fun CueSwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(DfShape.Card)
            .background(DfColor.Background)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = DfColor.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = DfColor.Mute, fontSize = 13.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = DfColor.Ink, checkedThumbColor = Color.White),
        )
    }
}
