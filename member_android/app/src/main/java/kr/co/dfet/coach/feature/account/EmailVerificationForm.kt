package kr.co.dfet.coach.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kr.co.dfet.coach.domain.EmailVerification
import kr.co.dfet.coach.ui.components.DfIcons
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape

/** 이메일 인증 화면 위의 안내. iOS `EmailVerificationCopy`와 같다. */
const val EMAIL_VERIFICATION_DETAIL =
    "동아대학교 메일(donga.ac.kr)로 인증하면 학생·교직원 인증이 돼요. 학번 메일은 학생, 그 밖의 동아대 메일은 교직원이에요. 다른 메일로도 인증할 수 있어요."

/**
 * 이메일 인증 입력부(이슈 #225). 가입 마지막 단계와 내 정보 > 이메일 인증이 같이 쓴다. iOS `EmailVerificationForm`과 같다.
 */
@Composable
fun EmailVerificationForm(ui: EmailVerificationUi, viewModel: EmailVerificationViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ui.verified?.let { VerifiedCard(it) }
        when (ui.stage) {
            EmailVerificationUi.Stage.EMAIL -> {
                InputField(
                    value = ui.email,
                    onChange = viewModel::setEmail,
                    placeholder = if (ui.verified == null) "이메일 주소" else "다른 이메일 주소",
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send, autoCorrectEnabled = false),
                    onDone = { if (ui.canSend) viewModel.send() },
                )
                PrimaryButton("인증번호 받기", onClick = viewModel::send, enabled = ui.canSend, working = ui.working)
            }
            EmailVerificationUi.Stage.CODE -> {
                Text(
                    "${ui.sentTo.orEmpty()}로 6자리 인증번호를 보냈어요. 10분 안에 넣어 주세요. 메일이 안 보이면 스팸함도 확인해 주세요.",
                    fontSize = 14.sp,
                    color = DfColor.TextSecondary,
                )
                InputField(
                    value = ui.code,
                    onChange = viewModel::setCode,
                    placeholder = "인증번호 6자리",
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    onDone = { if (ui.canConfirm) viewModel.confirm() },
                )
                PrimaryButton("확인", onClick = viewModel::confirm, enabled = ui.canConfirm, working = ui.working)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = viewModel::changeEmail) {
                        Text("주소 바꾸기", color = DfColor.Navy, fontWeight = FontWeight.SemiBold)
                    }
                    // 보낸 주소는 입력 칸에 그대로 남아 있어 같은 주소로 다시 보낸다.
                    TextButton(onClick = viewModel::send, enabled = !ui.working) {
                        Text("다시 보내기", color = DfColor.Navy, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        ui.message?.let { Text(it, fontSize = 14.sp, color = ErrorText) }
    }
}

@Composable
private fun InputField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    keyboard: KeyboardOptions,
    onDone: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text(placeholder) },
        singleLine = true,
        keyboardOptions = keyboard,
        keyboardActions = KeyboardActions(onAny = { onDone() }),
        shape = DfShape.Card,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = DfColor.Navy,
            unfocusedBorderColor = DfColor.Border,
            focusedContainerColor = DfColor.Surface,
            unfocusedContainerColor = DfColor.Surface,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** 인증한 주소와 소속. */
@Composable
private fun VerifiedCard(verification: EmailVerification) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .background(DfColor.Surface, DfShape.Card)
            .border(1.dp, DfColor.Navy, DfShape.Card)
            .padding(16.dp)
            .clearAndSetSemantics { contentDescription = "${verification.status}, ${verification.email}" },
    ) {
        Icon(DfIcons.Check, contentDescription = null, tint = DfColor.Navy, modifier = Modifier.size(26.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(verification.status, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
            Text(verification.email, fontSize = 14.sp, color = DfColor.TextSecondary)
        }
    }
}
