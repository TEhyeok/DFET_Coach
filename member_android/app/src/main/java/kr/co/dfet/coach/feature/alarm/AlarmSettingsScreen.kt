package kr.co.dfet.coach.feature.alarm

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kr.co.dfet.coach.app.alarm.SnackNotifications
import kr.co.dfet.coach.domain.ClockTime
import kr.co.dfet.coach.domain.SnackSlot
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.DfShape

private val Warn = Color(0xFF7A3B00)
private val WarnBg = Color(0xFFFFF1E5)

/** 회원 #8 운동 알림 설정. 와이어프레임 '운동 알림'을 따른다. */
@Composable
fun AlarmSettingsScreen(viewModel: AlarmSettingsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    BackHandler(onBack = onBack)
    // 휴대폰 설정에서 돌아오면 다시 확인한다.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.setOsBlocked(!SnackNotifications.canPost(context)) }

    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setOsBlocked(!granted)
        viewModel.setEnabled(true)
    }
    val turnOn: (Boolean) -> Unit = { on ->
        if (on && Build.VERSION.SDK_INT >= 33 && !SnackNotifications.canPost(context)) {
            askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.setEnabled(on)
        }
    }
    val settings = state.settings

    Column(Modifier.fillMaxSize().background(DfColor.Background).statusBarsPadding().navigationBarsPadding()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().background(DfColor.Surface).padding(horizontal = 4.dp).height(56.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로", tint = DfColor.Text)
            }
            Text("운동 알림", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
        }
        HorizontalDivider(color = DfColor.Divider)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SwitchCard(
                title = "운동 알림 받기",
                note = "정한 시간에 짧은 운동을 알려 드려요. 하루 최대 3번이에요.",
                checked = settings.enabled,
                onChange = turnOn,
            )
            if (settings.enabled && state.osBlocked) {
                Column(
                    Modifier.fillMaxWidth().background(WarnBg, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("휴대폰 설정에서 D-FET 알림이 꺼져 있어요.", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Warn)
                    Text("여기서 켜도 휴대폰 설정에서 막혀 있으면 알림이 오지 않아요.", fontSize = 13.sp, color = Warn)
                    OutlinedButton(
                        onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                            )
                        },
                        border = BorderStroke(1.dp, Warn),
                        shape = RoundedCornerShape(10.dp),
                    ) { Text("휴대폰 설정 열기", color = Warn, fontWeight = FontWeight.SemiBold) }
                }
            }
            if (settings.enabled) {
                SectionTitle("알림 시간")
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(DfColor.Surface, DfShape.Card)
                        .border(1.dp, DfColor.Border, DfShape.Card)
                        .padding(horizontal = 16.dp),
                ) {
                    SnackSlot.entries.forEachIndexed { index, slot ->
                        if (index > 0) HorizontalDivider(color = DfColor.Divider)
                        SlotRow(
                            slot = slot,
                            time = settings.time(slot),
                            on = slot in settings.slotsOn,
                            onTime = { viewModel.setTime(slot, it) },
                            onToggle = { viewModel.setSlotOn(slot, it) },
                        )
                    }
                }
                SectionTitle("요일")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AlarmSettingsViewModel.WEEKDAYS.forEach { (day, label) ->
                        val on = day in settings.weekdays
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .background(if (on) DfColor.Navy else DfColor.Surface, RoundedCornerShape(12.dp))
                                .border(1.dp, if (on) DfColor.Navy else DfColor.Border, RoundedCornerShape(12.dp))
                                .toggleable(value = on, role = Role.Checkbox, onValueChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    viewModel.toggleWeekday(day)
                                }),
                        ) {
                            Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) Color.White else DfColor.ChipMutedText)
                        }
                    }
                }
                SwitchCard(
                    title = "오늘은 쉬기",
                    note = "오늘 남은 알림만 보내지 않아요. 내일은 다시 와요.",
                    checked = state.restToday,
                    onChange = viewModel::setRestToday,
                )
            } else {
                Text(
                    "알림을 켜면 아침·점심·오후 중에서 시간을 고를 수 있어요.",
                    fontSize = 14.sp,
                    color = DfColor.TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "알림에는 운동 이름과 시간만 보여요. 기록이나 검사 결과 같은 건강 정보는 넣지 않아요. 알림은 언제든 끌 수 있어요.",
                fontSize = 13.sp,
                lineHeight = 20.sp,
                color = DfColor.TextSecondary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) =
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DfColor.ChipMutedText, modifier = Modifier.padding(horizontal = 4.dp))

@Composable
private fun SwitchCard(title: String, note: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(DfColor.Surface, DfShape.Card)
            .border(1.dp, DfColor.Border, DfShape.Card)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = DfColor.Text)
            Text(note, fontSize = 13.sp, color = DfColor.TextSecondary, modifier = Modifier.padding(top = 2.dp))
        }
        Switch(checked = checked, onCheckedChange = null, colors = navySwitch())
    }
}

@Composable
private fun SlotRow(slot: SnackSlot, time: ClockTime, on: Boolean, onTime: (ClockTime) -> Unit, onToggle: (Boolean) -> Unit) {
    val context = LocalContext.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
    ) {
        Text(slot.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = DfColor.Text, modifier = Modifier.weight(1f))
        OutlinedButton(
            onClick = {
                TimePickerDialog(context, { _, h, m -> onTime(ClockTime(h, m)) }, time.hour, time.minute, true).show()
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, DfColor.Border),
        ) { Text(time.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = DfColor.Text) }
        Switch(checked = on, onCheckedChange = onToggle, colors = navySwitch())
    }
}

@Composable
private fun navySwitch() = SwitchDefaults.colors(
    checkedTrackColor = DfColor.Navy,
    checkedThumbColor = Color.White,
    uncheckedTrackColor = Color(0xFF8A909C),
    uncheckedThumbColor = Color.White,
    uncheckedBorderColor = Color(0xFF8A909C),
)
