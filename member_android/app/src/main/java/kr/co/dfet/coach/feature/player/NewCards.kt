package kr.co.dfet.coach.feature.player

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.feature.library.CollectionCard
import kr.co.dfet.coach.ui.theme.DfColor

/** 첫 카드가 돌기 전 기다림, 뒷면이 옆으로 눕기까지, 앞면이 돌아오기까지, 다음 카드까지(밀리초). iOS `NewCards`와 같다. */
private const val FLIP_DELAY_MS = 500L
private const val FLIP_HALF_MS = 160
private const val FLIP_BACK_MS = 200
private const val FLIP_GAP_MS = 120L

/**
 * 완료 화면 '새 카드 N장'(이슈 #207): 이번 스낵으로 처음 연 동작 카드가 뒷면(코드와 ?)에서 앞면(사진과 이름)으로
 * 한 장씩 뒤집히고, 앞면이 될 때마다 가볍게 톡. 기기에서 애니메이션을 끄면(배율 0) 뒤집지 않고 앞면으로 보인다.
 * iOS `NewCards`와 같다.
 */
@Composable
internal fun NewCards(cards: List<Exercise>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val animationsOn = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val haptic = LocalHapticFeedback.current
    // 앞면으로 바뀐 카드 수(앞에서부터)와 지금 도는 카드, 그 y축 각도. 90도에서 앞면으로 바꾸고 -90도에서 0도로 돌아온다.
    var opened by remember(cards) { mutableIntStateOf(if (animationsOn) 0 else cards.size) }
    var turning by remember(cards) { mutableIntStateOf(-1) }
    val angle = remember(cards) { Animatable(0f) }
    LaunchedEffect(cards) {
        if (!animationsOn) return@LaunchedEffect
        delay(FLIP_DELAY_MS)
        for (index in cards.indices) {
            turning = index
            angle.animateTo(90f, tween(FLIP_HALF_MS, easing = FastOutLinearInEasing))
            opened = index + 1
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            angle.snapTo(-90f)
            angle.animateTo(0f, tween(FLIP_BACK_MS, easing = LinearOutSlowInEasing))
            delay(FLIP_GAP_MS)
        }
        turning = -1
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = "새 카드 ${cards.size}장, " + cards.joinToString(", ") { it.title } },
    ) {
        Text("새 카드 ${cards.size}장", color = DfColor.Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.Top,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        ) {
            cards.forEachIndexed { index, exercise ->
                CollectionCard(
                    exercise,
                    collected = index < opened,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 96.dp)
                        .graphicsLayer {
                            rotationY = if (index == turning) angle.value else 0f
                            cameraDistance = 12f * density
                        },
                )
            }
        }
    }
}
