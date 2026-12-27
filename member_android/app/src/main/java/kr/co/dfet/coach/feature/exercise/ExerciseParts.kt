package kr.co.dfet.coach.feature.exercise

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.MoveVideo
import kr.co.dfet.coach.ui.components.DfIcons
import kr.co.dfet.coach.ui.components.keepWords
import kr.co.dfet.coach.ui.theme.DfColor

/** 앱에 넣은 영상 파일 이름(assets 맨 위). 처음 한 번만 읽는다. */
private var bundledVideos: Set<String>? = null

/** 그 운동의 영상 주소([MoveVideo.uri]). 없으면 null이고 화면은 사진을 보인다. */
@Composable
fun rememberMoveVideo(exercise: Exercise): String? {
    val context = LocalContext.current
    return remember(exercise.id, exercise.videoUrl) {
        val names = bundledVideos
            ?: context.assets.list("").orEmpty().filter { it.endsWith(".mp4") }.toSet().also { bundledVideos = it }
        MoveVideo.uri(exercise, names)
    }
}

/**
 * 동작 영상(이슈 #218): 소리 없이 저절로 되풀이하고 재생 버튼·막대는 없다. 휴대폰마다 다른 자리에 저절로 맞추고([VideoFit])
 * 남는 곳은 스튜디오 바탕색으로 채운다. [playing]이 false면 멈추고(플레이어 일시정지), 앱이 뒤로 가면 멈췄다가 돌아오면 이어 간다.
 */
@OptIn(UnstableApi::class)
@Composable
fun ExerciseVideo(uri: String, modifier: Modifier = Modifier, playing: Boolean = true) {
    val context = LocalContext.current
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            prepare()
        }
    }
    var started by remember { mutableStateOf(true) }
    LifecycleStartEffect(Unit) {
        started = true
        onStopOrDispose { started = false }
    }
    LaunchedEffect(player, playing, started) { player.playWhenReady = playing && started }
    var videoSize by remember(player) { mutableStateOf(VideoFit.Standard) }
    DisposableEffect(player) {
        player.addListener(object : Player.Listener {
            override fun onVideoSizeChanged(size: VideoSize) {
                // 영상을 비울 때 오는 0×0은 쓰지 않는다.
                if (size.height > 0) videoSize = Size(size.width.toFloat(), size.height.toFloat())
            }
        })
        onDispose { player.release() }
    }
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = modifier.clipToBounds().background(DfColor.Studio).clearAndSetSemantics {},
    ) {
        val size = VideoFit.size(videoSize, Size(maxWidth.value, maxHeight.value))
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(DfColor.Studio.toArgb())
                    setBackgroundColor(DfColor.Studio.toArgb())
                }
            },
            update = { it.player = player },
            modifier = Modifier.requiredSize(size.width.dp, size.height.dp),
        )
    }
}

/** 동작 순서(1, 2, 3)와 주의사항. 난이도 단계는 동작 상세의 단계 탭에서 보여 준다. */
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
                        Modifier.size(24.dp).background(DfColor.Background, RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Text("${index + 1}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = DfColor.Ink) }
                    Text(step.keepWords(), fontSize = 15.sp, color = DfColor.Ink)
                }
            }
        }
        exercise.caution?.let { caution ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFFFF1E5), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFFF7D4B5), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Icon(DfIcons.Warning, contentDescription = null, tint = Color(0xFF7A3B00), modifier = Modifier.size(18.dp))
                Text(caution.keepWords(), fontSize = 14.sp, color = Color(0xFF7A3B00))
            }
        }
    }
}
