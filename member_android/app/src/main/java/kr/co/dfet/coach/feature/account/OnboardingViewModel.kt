package kr.co.dfet.coach.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kr.co.dfet.coach.domain.OnboardingDraft

/** 회원 #2 기본 정보 입력을 화면이 바뀌어도 들고 있는다. 규칙은 [OnboardingDraft]. */
class OnboardingViewModel(displayName: String?) : ViewModel() {
    private val _draft = MutableStateFlow(OnboardingDraft.start(displayName))
    val draft: StateFlow<OnboardingDraft> = _draft.asStateFlow()

    fun update(transform: (OnboardingDraft) -> OnboardingDraft) = _draft.update(transform)

    companion object {
        fun factory(displayName: String?): ViewModelProvider.Factory = viewModelFactory {
            initializer { OnboardingViewModel(displayName) }
        }
    }
}
