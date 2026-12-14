package kr.co.dfet.coach.feature.me

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.Affiliation
import kr.co.dfet.coach.domain.ConsentDocument
import kr.co.dfet.coach.domain.DayKey
import kr.co.dfet.coach.domain.MemberProfile
import kr.co.dfet.coach.domain.OnboardingRules
import kr.co.dfet.coach.domain.ProfileDraft
import kr.co.dfet.coach.domain.SessionUi
import kr.co.dfet.coach.feature.account.ConsentText
import kr.co.dfet.coach.feature.account.ErrorText
import kr.co.dfet.coach.feature.account.PrimaryButton
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import java.time.Instant

/** 화면을 돌려도 고치던 값이 남게 저장한다. */
private val DraftSaver = listSaver<ProfileDraft, Any?>(
    save = { listOf(it.name, it.agreedOptionalInfo, it.birthYear, it.affiliation?.key) },
    restore = { ProfileDraft(it[0] as String, it[1] as Boolean, it[2] as Int?, Affiliation.fromKey(it[3] as String?)) },
)

/** 내 정보 > 정보 고치기. 규칙은 [ProfileDraft](이름 필수, 출생 연도·소속은 선택 동의를 켰을 때만). iOS `ProfileEditView`와 같다. */
@Composable
internal fun ProfileEditScreen(
    profile: MemberProfile,
    session: SessionUi,
    optionalInfoDocument: ConsentDocument?,
    onBack: () -> Unit,
    onSave: (MemberProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(ProfileDraft(profile)) }
    val changed = draft.profile(profile)?.takeIf { it != profile }
    val focus = LocalFocusManager.current
    MePageFrame(
        title = "정보 고치기",
        onBack = onBack,
        modifier = modifier.imePadding(),
        bottom = {
            PrimaryButton(
                text = "저장하기",
                onClick = {
                    focus.clearFocus()
                    changed?.let(onSave)
                },
                enabled = changed != null,
                working = session.working,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        },
    ) {
        NameField(draft.name, onChange = { name -> draft = draft.copy(name = name) }, onDone = { focus.clearFocus() })
        OptionalInfoSection(
            draft = draft,
            withdrawing = profile.optionalInfoVersion != null && !draft.agreedOptionalInfo,
            document = optionalInfoDocument,
            onChange = { draft = it },
        )
        session.message?.let { Text(it, color = ErrorText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun NameField(name: String, onChange: (String) -> Unit, onDone: () -> Unit) {
    val valid = OnboardingRules.normalizedName(name) != null
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("이름", color = DfColor.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = name,
            onValueChange = onChange,
            placeholder = { Text("이름") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            shape = DfShape.Card,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = DfColor.Ink,
                unfocusedBorderColor = DfColor.Border,
                focusedContainerColor = DfColor.Surface,
                unfocusedContainerColor = DfColor.Surface,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!valid) Text("이름을 1~${OnboardingRules.NAME_MAX_LENGTH}자로 적어 주세요.", color = ErrorText, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Text("${name.trim().length}/${OnboardingRules.NAME_MAX_LENGTH}", color = DfColor.Mute, fontSize = 12.sp)
        }
    }
}

@Composable
private fun OptionalInfoSection(
    draft: ProfileDraft,
    withdrawing: Boolean,
    document: ConsentDocument?,
    onChange: (ProfileDraft) -> Unit,
) {
    var showDocument by rememberSaveable { mutableStateOf(false) }
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White, DfShape.Card)
            .border(1.dp, DfColor.Line, DfShape.Card)
            .padding(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.toggleable(
                value = draft.agreedOptionalInfo,
                role = Role.Switch,
                onValueChange = { onChange(draft.copy(agreedOptionalInfo = it)) },
            ),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("[선택] 출생 연도·소속 수집·이용 동의", color = DfColor.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("켜면 출생 연도와 소속을 저장해요. 끄고 저장하면 저장해 둔 값을 지워요.", color = DfColor.Mute, fontSize = 13.sp)
            }
            Switch(
                checked = draft.agreedOptionalInfo,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(checkedTrackColor = DfColor.Ink, checkedThumbColor = Color.White),
            )
        }
        if (document != null) {
            TextButton(onClick = { showDocument = !showDocument }, modifier = Modifier.heightIn(min = 44.dp)) {
                Text(if (showDocument) "동의 내용 접기" else "동의 내용 보기", color = DfColor.Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = DfColor.Ink,
                    modifier = Modifier.rotate(if (showDocument) 180f else 0f),
                )
            }
            AnimatedVisibility(
                visible = showDocument,
                enter = expandVertically(tween(250)) + fadeIn(tween(250)),
                exit = shrinkVertically(tween(250)) + fadeOut(tween(250)),
            ) {
                ConsentText(document)
            }
        }
        if (draft.agreedOptionalInfo) {
            BirthYearPicker(draft.birthYear) { onChange(draft.copy(birthYear = it)) }
            AffiliationPicker(draft.affiliation) { onChange(draft.copy(affiliation = it)) }
        } else if (withdrawing) {
            Text(
                "저장하면 출생 연도와 소속을 지우고, 선택 동의를 거둬요.",
                color = DfColor.Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().background(DfColor.Background, RoundedCornerShape(12.dp)).padding(14.dp),
            )
        }
    }
}

@Composable
private fun BirthYearPicker(selected: Int?, onSelect: (Int?) -> Unit) {
    val years = remember { OnboardingRules.birthYears(DayKey.of(Instant.now()).take(4).toInt()) }
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 44.dp)) {
        Text("출생 연도", color = DfColor.Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Box {
            TextButton(onClick = { open = true }, modifier = Modifier.heightIn(min = 44.dp)) {
                Text(selected?.let { "${it}년" } ?: "고르지 않음", color = DfColor.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, tint = DfColor.Ink)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Color.White) {
                DropdownMenuItem(text = { Text("고르지 않음") }, onClick = {
                    onSelect(null)
                    open = false
                })
                years.forEach { year ->
                    DropdownMenuItem(text = { Text("${year}년") }, onClick = {
                        onSelect(year)
                        open = false
                    })
                }
            }
        }
    }
}

@Composable
private fun AffiliationPicker(selected: Affiliation?, onSelect: (Affiliation?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("소속", color = DfColor.Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Affiliation.entries.forEach { option ->
                val on = selected == option
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .background(if (on) DfColor.Ink else DfColor.Background, RoundedCornerShape(12.dp))
                        .selectable(selected = on, role = Role.RadioButton) { onSelect(if (on) null else option) },
                ) {
                    Text(
                        option.label,
                        color = if (on) Color.White else DfColor.Ink,
                        fontSize = 15.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
        Text("다시 누르면 선택이 풀려요.", color = DfColor.Mute, fontSize = 12.sp)
    }
}
