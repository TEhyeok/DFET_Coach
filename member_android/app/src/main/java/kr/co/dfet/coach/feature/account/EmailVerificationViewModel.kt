package kr.co.dfet.coach.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kr.co.dfet.coach.domain.EmailRules
import kr.co.dfet.coach.domain.EmailVerification
import kr.co.dfet.coach.domain.EmailVerificationException
import kr.co.dfet.coach.domain.EmailVerifier

data class EmailVerificationUi(
    val email: String = "",
    val code: String = "",
    val stage: Stage = Stage.EMAIL,
    val working: Boolean = false,
    /** 실패 안내. */
    val message: String? = null,
    /** 번호를 보낸 주소. */
    val sentTo: String? = null,
    /** 인증을 마쳤거나 전에 해 둔 결과. */
    val verified: EmailVerification? = null,
    /** 이번 화면에서 새로 인증했는지. */
    val justVerified: Boolean = false,
) {
    enum class Stage { EMAIL, CODE }

    val canSend: Boolean get() = EmailRules.normalized(email) != null && !working
    val canConfirm: Boolean get() = EmailRules.isCode(code) && !working
}

/**
 * 이메일 인증(이슈 #225): 주소 넣기 → 6자리 번호 받기 → 번호 넣기. 가입 마지막 단계와 내 정보에서 같이 쓴다.
 * iOS `EmailVerificationModel`과 같다.
 */
class EmailVerificationViewModel(private val verifier: EmailVerifier) : ViewModel() {
    private val _state = MutableStateFlow(EmailVerificationUi())
    val state: StateFlow<EmailVerificationUi> = _state.asStateFlow()

    fun setEmail(text: String) = _state.update { it.copy(email = text) }

    /** 숫자만 6자리까지. */
    fun setCode(text: String) = _state.update { it.copy(code = text.filter { c -> c in '0'..'9' }.take(EmailRules.CODE_LENGTH)) }

    /** 전에 해 둔 인증을 읽는다(내 정보). 못 읽으면 그대로 둔다. */
    suspend fun loadCurrent() {
        val current = try {
            verifier.current()
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            null
        }
        if (current != null) _state.update { it.copy(verified = current) }
    }

    fun send() {
        viewModelScope.launch { sendNow() }
    }

    fun confirm() {
        viewModelScope.launch { confirmNow() }
    }

    suspend fun sendNow() {
        val normalized = EmailRules.normalized(_state.value.email)
            ?: return _state.update { it.copy(message = EmailVerificationException(EmailVerificationException.Reason.INVALID_EMAIL).text) }
        if (!EmailVerification.Affiliation.classify(normalized).isSchool) {
            return _state.update { it.copy(message = EmailVerificationException(EmailVerificationException.Reason.NOT_SCHOOL).text) }
        }
        if (_state.value.working) return
        _state.update { it.copy(working = true, message = null) }
        try {
            verifier.sendCode(normalized)
            _state.update { it.copy(working = false, sentTo = normalized, code = "", stage = EmailVerificationUi.Stage.CODE) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            _state.update { it.copy(working = false, message = textOf(e)) }
        }
    }

    suspend fun confirmNow() {
        val s = _state.value
        if (!s.canConfirm) return
        _state.update { it.copy(working = true, message = null) }
        try {
            val verified = verifier.confirm(s.code)
            _state.update {
                it.copy(
                    working = false, verified = verified, justVerified = true,
                    stage = EmailVerificationUi.Stage.EMAIL, email = "", code = "", sentTo = null,
                )
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            _state.update { it.copy(working = false, message = textOf(e)) }
        }
    }

    /** 번호 화면의 '주소 바꾸기'. */
    fun changeEmail() = _state.update { it.copy(stage = EmailVerificationUi.Stage.EMAIL, code = "", message = null) }

    private fun textOf(e: Exception): String =
        (e as? EmailVerificationException ?: EmailVerificationException(EmailVerificationException.Reason.NETWORK)).text

    companion object {
        fun factory(verifier: EmailVerifier): ViewModelProvider.Factory = viewModelFactory {
            initializer { EmailVerificationViewModel(verifier) }
        }
    }
}
