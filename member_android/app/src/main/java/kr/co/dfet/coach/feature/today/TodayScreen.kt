package kr.co.dfet.coach.feature.today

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.BodyPart
import kr.co.dfet.coach.domain.Difficulty
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.SlotPlan
import kr.co.dfet.coach.domain.SlotState
import kr.co.dfet.coach.domain.SlotStatus
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.domain.TodayPlanner
import kr.co.dfet.coach.ui.theme.DfCard
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape
import kr.co.dfet.coach.ui.theme.DfetTheme
import kr.co.dfet.coach.ui.theme.StatusChip

/** 회원 #3 오늘. 와이어프레임 Main 화면을 따른다. */
@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onStart: (date: String, slot: SnackSlot) -> Unit,
    onAlarmSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TodayContent(state, onStart, onAlarmSettings, onAlarmSettings, modifier)
}

@Composable
private fun TodayContent(
    state: TodayUiState,
    onStart: (String, SnackSlot) -> Unit,
    onAlarmSettings: () -> Unit,
    onTurnOnAlarms: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DfColor.Background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Header(state.dateTitle, onAlarmSettings)
        state.loadError?.let { DfCard { Text(it, color = DfColor.TextSecondary, fontSize = 14.sp) } }
        state.hero?.let { HeroCard(it) { onStart(state.dateKey, it.plan.slot) } }
        if (state.alarmsOn) SlotList(state) else AlarmsOffCard(onTurnOnAlarms)
    }
}

@Composable
private fun Header(dateTitle: String, onAlarmSettings: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(dateTitle, color = DfColor.TextSecondary, fontSize = 13.sp)
            Text(
                "오늘의 스낵 운동",
                color = DfColor.Text,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
        }
        IconButton(
            onClick = onAlarmSettings,
            modifier = Modifier
                .size(44.dp)
                .background(DfColor.Surface, CircleShape)
                .border(1.dp, DfColor.Border, CircleShape),
        ) {
            Icon(Icons.Filled.Notifications, contentDescription = "알림 설정", tint = DfColor.Text)
        }
    }
}

@Composable
private fun HeroCard(state: SlotState, onStart: () -> Unit) {
    val plan = state.plan
    val badge = if (state.status == SlotStatus.NOW) "지금" else "다음"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DfColor.Navy, DfShape.Hero)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "$badge · ${plan.slot.label} ${plan.time.text}",
                    color = DfColor.Navy,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .background(Color.White, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                )
                Text(plan.exercise.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(plan.exercise.summary, color = DfColor.OnNavyMuted, fontSize = 14.sp)
            }
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .background(DfColor.NavySoft, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
        Button(
            onClick = onStart,
            shape = DfShape.Button,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = DfColor.Navy),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp),
        ) {
            Text("시작하기", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SlotList(state: TodayUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DfCard {
            Text(
                "오늘 알림 ${state.states.size}번",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = DfColor.Text,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            state.states.forEach { slot ->
                HorizontalDivider(color = DfColor.Divider)
                SlotRow(slot)
            }
        }
        state.nextAlarm?.let { next ->
            Text(
                "다음 알림은 ${next.slot.label} ${next.time.text}이에요. 알림을 누르면 그 운동 영상이 바로 열려요.",
                color = DfColor.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun SlotRow(state: SlotState) {
    val plan = state.plan
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(vertical = 10.dp),
    ) {
        Column(Modifier.width(44.dp)) {
            Text(plan.slot.label, color = DfColor.TextSecondary, fontSize = 13.sp)
            Text(plan.time.text, color = DfColor.TextSecondary, fontSize = 13.sp)
        }
        Column(Modifier.weight(1f)) {
            Text(plan.exercise.title, color = DfColor.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "${plan.exercise.durationMinutes}분 · ${plan.exercise.difficulty.label}",
                color = DfColor.TextSecondary,
                fontSize = 13.sp,
            )
        }
        StatusChip(state.status)
    }
}

@Composable
private fun AlarmsOffCard(onTurnOn: () -> Unit) {
    DfCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            Text("운동 알림이 꺼져 있어요", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
            Text(
                "정한 시간에 짧은 운동을 알려 드려요. 하루 최대 3번이고, 언제든 끌 수 있어요.",
                fontSize = 14.sp,
                color = DfColor.TextSecondary,
            )
            Spacer(Modifier)
            Button(
                onClick = onTurnOn,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DfColor.Navy),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) { Text("알림 켜기", fontWeight = FontWeight.Bold) }
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun TodayPreview() {
    val ex = { id: String, title: String, sec: Int, part: BodyPart, d: Difficulty ->
        Exercise(id, title, sec, part, d)
    }
    val plans = listOf(
        SlotPlan(SnackSlot.MORNING, ClockTime(9, 0), ex("a", "목·어깨 스트레칭", 180, BodyPart.NECK_SHOULDER, Difficulty.EASY)),
        SlotPlan(SnackSlot.LUNCH, ClockTime(12, 30), ex("b", "의자 스쿼트", 180, BodyPart.LOWER_BODY, Difficulty.NORMAL)),
        SlotPlan(SnackSlot.AFTERNOON, ClockTime(16, 0), ex("c", "제자리 걷기", 240, BodyPart.FULL_BODY, Difficulty.EASY)),
    )
    val now = ClockTime(12, 30)
    val logs = listOf(SnackLog("2027-03-18", SnackSlot.MORNING, "a", true))
    DfetTheme {
        TodayContent(
            state = TodayUiState(
                dateKey = "2027-03-18",
                dateTitle = "3월 18일 목요일",
                now = now,
                states = TodayPlanner.states(plans, logs, now),
                alarmsOn = true,
            ),
            onStart = { _, _ -> },
            onAlarmSettings = {},
            onTurnOnAlarms = {},
        )
    }
}
