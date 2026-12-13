package kr.co.dfet.coach.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.Feeling
import kr.co.dfet.coach.feature.exercise.ExerciseChips
import kr.co.dfet.coach.feature.exercise.ExerciseInstructions
import kr.co.dfet.coach.feature.exercise.ExerciseVideo
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape

private val OutlineGray = Color(0xFFA9AFBA)

/** 회원 #4 운동 플레이어. 와이어프레임 Player·Done 화면을 따른다. 완료 뒤에는 같은 자리에 완료 화면을 보여 준다. */
@Composable
fun PlayerScreen(viewModel: PlayerViewModel, onClose: () -> Unit, onRecords: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize().background(DfColor.Surface).statusBarsPadding().navigationBarsPadding()) {
        if (state.phase == PlayerPhase.DONE) {
            DoneContent(state, onChoose = { scope.launch { viewModel.choose(it) } }, onConfirm = onClose, onRecords = onRecords)
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "닫기", tint = DfColor.Text) }
            Text(
                state.headerTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = DfColor.Text,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(48.dp))
        }
        when (state.phase) {
            PlayerPhase.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = DfColor.Navy)
            }
            PlayerPhase.NOT_FOUND -> Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                Text(
                    "이 운동을 찾지 못했어요. 오늘 화면에서 다시 열어 주세요.",
                    fontSize = 14.sp,
                    color = DfColor.TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            else -> state.exercise?.let { exercise ->
                Body(exercise, Modifier.weight(1f))
                Footer(
                    saveError = state.saveError,
                    onSkip = { scope.launch { if (viewModel.skip()) onClose() } },
                    onComplete = { scope.launch { viewModel.complete() } },
                )
            }
        }
    }
}

@Composable
private fun Body(exercise: Exercise, modifier: Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ExerciseVideo(exercise.videoUrl)
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(exercise.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
                ExerciseChips(exercise)
            }
            ExerciseInstructions(exercise)
        }
        Spacer(Modifier.size(8.dp))
    }
}

@Composable
private fun Footer(saveError: String?, onSkip: () -> Unit, onComplete: () -> Unit) {
    HorizontalDivider(color = DfColor.Divider)
    Column(
        Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        saveError?.let { Text(it, fontSize = 13.sp, color = Color(0xFFB42318)) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onSkip,
                shape = DfShape.Button,
                border = androidx.compose.foundation.BorderStroke(1.dp, OutlineGray),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) { Text("건너뛰기", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DfColor.Text) }
            Button(
                onClick = onComplete,
                shape = DfShape.Button,
                colors = ButtonDefaults.buttonColors(containerColor = DfColor.Navy),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) { Text("완료했어요", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }
        Text("영상을 끝까지 보지 않아도 직접 완료를 누를 수 있어요.", fontSize = 13.sp, color = DfColor.TextSecondary)
    }
}

/** 완료 화면: 오늘 몇 번째인지, 느낌 고르기, 다음 알림. */
@Composable
private fun DoneContent(state: PlayerUiState, onChoose: (Feeling) -> Unit, onConfirm: () -> Unit, onRecords: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.padding(top = 48.dp).size(56.dp).background(DfColor.Navy, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White) }
        Text(state.doneTitle, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = DfColor.Text, modifier = Modifier.padding(top = 12.dp))
        Text(
            "오늘 ${state.completedToday}번째 운동이에요. 기록에 저장했어요.",
            fontSize = 14.sp,
            color = DfColor.TextSecondary,
            modifier = Modifier.padding(top = 4.dp),
        )

        Column(Modifier.fillMaxWidth().padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("운동은 어땠나요?", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Feeling.entries.forEach { option ->
                    val on = state.feeling == option
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .background(if (on) DfColor.Navy else DfColor.Surface, RoundedCornerShape(12.dp))
                            .border(1.5.dp, if (on) DfColor.Navy else OutlineGray, RoundedCornerShape(12.dp))
                            .selectable(selected = on, role = Role.RadioButton, onClick = { onChoose(option) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(option.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else DfColor.Text)
                    }
                }
            }
            Text("남긴 느낌은 기록에 함께 저장돼요. 안 골라도 괜찮아요.", fontSize = 13.sp, color = DfColor.TextSecondary)
        }

        state.nextAlarm?.let { next ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .padding(top = 18.dp)
                    .fillMaxWidth()
                    .background(DfColor.Background, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Icon(Icons.Filled.Notifications, contentDescription = null, tint = DfColor.Navy)
                Text(
                    "다음 알림 ${next.slot.label} ${next.time.text} · ${next.exercise.title} ${next.exercise.durationMinutes}분",
                    fontSize = 14.sp,
                    color = DfColor.Text,
                )
            }
        }

        Button(
            onClick = onConfirm,
            shape = DfShape.Button,
            colors = ButtonDefaults.buttonColors(containerColor = DfColor.Navy),
            modifier = Modifier.padding(top = 18.dp).fillMaxWidth().heightIn(min = 52.dp),
        ) { Text("확인", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        TextButton(onClick = onRecords, modifier = Modifier.heightIn(min = 44.dp)) {
            Text("기록 보기", fontSize = 14.sp, color = DfColor.Navy)
        }
    }
}
