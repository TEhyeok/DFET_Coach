package kr.co.dfet.coach.feature.exercise

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.ui.theme.DfBrush
import kr.co.dfet.coach.ui.theme.DfColor
import kr.co.dfet.coach.ui.theme.InfoChip

/** 운동 영상. 주소가 없으면 자리 표시를 보여 준다. 영상이 들어오면 여기서 그대로 재생된다. */
@Composable
fun ExerciseVideo(url: String?, modifier: Modifier = Modifier) {
    if (url == null) {
        Box(
            modifier = modifier.fillMaxWidth().height(220.dp).background(DfBrush.darkCard),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = DfColor.OnNavyMuted, modifier = Modifier.size(36.dp))
                Text("운동 영상 준비 중", color = DfColor.OnNavyMuted, fontSize = 13.sp)
            }
        }
        return
    }
    VideoPlayer(url, modifier.fillMaxWidth().height(220.dp))
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayer(url: String, modifier: Modifier) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView(factory = { PlayerView(it).apply { this.player = player } }, modifier = modifier)
}

/** 시간 + 난이도 + 부위·준비물·표시 칩. */
@Composable
fun ExerciseChips(exercise: Exercise, modifier: Modifier = Modifier) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.horizontalScroll(rememberScrollState()),
    ) {
        InfoChip("${exercise.durationMinutes}분", strong = true)
        InfoChip(exercise.difficulty.label)
        exercise.chips.forEach { InfoChip(it) }
    }
}

/** 동작 순서(1, 2, 3), 난이도 단계, 주의사항. */
@Composable
fun ExerciseInstructions(exercise: Exercise, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                "이렇게 해요", fontSize = 18.sp, fontWeight = FontWeight.Black, color = DfColor.Ink,
                modifier = Modifier.semantics { heading() },
            )
            exercise.steps.forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(24.dp).background(DfColor.Ink, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text("${index + 1}", fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color.White) }
                    Text(step, fontSize = 15.sp, color = DfColor.Ink)
                }
            }
        }
        if (exercise.levels.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "난이도 단계", fontSize = 18.sp, fontWeight = FontWeight.Black, color = DfColor.Ink,
                    modifier = Modifier.semantics { heading() },
                )
                exercise.levels.forEachIndexed { index, level ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.semantics(mergeDescendants = true) {},
                    ) {
                        Text(
                            "${index + 1}단계", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DfColor.Ink,
                            modifier = Modifier
                                .background(DfColor.Background, CircleShape)
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                        Text(level, fontSize = 15.sp, color = DfColor.Ink)
                    }
                }
            }
        }
        exercise.caution?.let { caution ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFFF1E5), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = Color(0xFF7A3B00), modifier = Modifier.size(18.dp))
                Text(caution, fontSize = 14.sp, color = Color(0xFF7A3B00))
            }
        }
    }
}
