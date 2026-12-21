package kr.co.dfet.coach.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.CancellationException
import kr.co.dfet.coach.domain.EmailVerifier
import kr.co.dfet.coach.ui.theme.DfColor

/**
 * 동아대 메일(@dau.ac.kr)을 인증한 회원만 앱을 쓴다(소유자, 2026-12-21). 가입 정보까지 마친 뒤 인증이 없으면
 * 홈 대신 인증 화면을 보여 준다. 예전에 가입한 회원과 다른 메일로 인증한 회원도 여기서 막힌다.
 * 인증하지 못하는 사람도 로그아웃과 회원 탈퇴는 할 수 있다. iOS `SchoolAccessGate`와 같다.
 */
@Composable
fun SchoolAccessGate(
    verifier: EmailVerifier,
    verification: EmailVerificationViewModel,
    message: String?,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    content: @Composable () -> Unit,
) {
    var phase by remember { mutableStateOf(Phase.CHECKING) }
    var attempt by remember { mutableIntStateOf(0) }
    val ui by verification.state.collectAsStateWithLifecycle()

    LaunchedEffect(attempt) {
        phase = Phase.CHECKING
        phase = try {
            if (verifier.current()?.grantsAccess == true) Phase.GRANTED else Phase.NEEDED
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Phase.FAILED
        }
    }
    LaunchedEffect(ui.verified) {
        if (ui.verified?.grantsAccess == true) phase = Phase.GRANTED
    }

    when (phase) {
        Phase.CHECKING -> Box(Modifier.fillMaxSize().background(DfColor.Background), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = DfColor.Ink)
        }
        Phase.GRANTED -> content()
        Phase.FAILED -> FailedScreen(onRetry = { attempt += 1 }, onSignOut = onSignOut)
        Phase.NEEDED -> VerifyScreen(ui, verification, message, onSignOut, onDeleteAccount)
    }
}

private enum class Phase { CHECKING, NEEDED, FAILED, GRANTED }

@Composable
private fun VerifyScreen(
    ui: EmailVerificationUi,
    verification: EmailVerificationViewModel,
    message: String?,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(DfColor.Background).systemBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("동아대 메일로 인증해 주세요", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
        Text(EMAIL_VERIFICATION_DETAIL, fontSize = 14.sp, color = DfColor.TextSecondary)
        EmailVerificationForm(ui, verification)
        Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TextButton(onClick = onSignOut) { Text("로그아웃", color = DfColor.TextSecondary) }
            TextButton(onClick = { confirmDelete = true }) { Text("회원 탈퇴", color = DfColor.TextSecondary) }
        }
        message?.let { Text(it, fontSize = 14.sp, color = ErrorText) }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("정말 탈퇴할까요?") },
            text = { Text("운동 기록, 가입 정보, 즐겨찾기를 지우고 계정을 없애요. 되돌릴 수 없어요.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDeleteAccount()
                }) { Text("탈퇴하기", color = ErrorText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("취소", color = DfColor.Ink) }
            },
        )
    }
}

@Composable
private fun FailedScreen(onRetry: () -> Unit, onSignOut: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(DfColor.Background).systemBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("인증 정보를 불러오지 못했어요", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
        Text("인터넷 연결을 확인하고 다시 해 주세요.", fontSize = 14.sp, color = DfColor.TextSecondary)
        PrimaryButton("다시 시도", onClick = onRetry, modifier = Modifier.padding(top = 8.dp))
        TextButton(onClick = onSignOut) { Text("로그아웃", color = DfColor.TextSecondary) }
    }
}
