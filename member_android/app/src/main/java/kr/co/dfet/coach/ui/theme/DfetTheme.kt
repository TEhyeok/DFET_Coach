package kr.co.dfet.coach.ui.theme

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kr.co.dfet.coach.ui.components.rememberPhoto

/**
 * GetSet 시안(남색·검정 + 라임)의 색. iOS `DesignSystem/Theme.swift`와 같은 값이다.
 * 화면마다 강조는 하나만: 어두운 화면은 라임 버튼, 밝은 화면은 잉크(거의 검정) 버튼.
 */
object DfColor {
    val Navy = Color(0xFF141F3A)
    val NavySoft = Color(0xFF22345F)

    /** 홈 위쪽이 시작하는 밝은 남색. */
    val NavyTop = Color(0xFF1B2A52)
    val Deep = Color(0xFF0E1730)
    val Black = Color(0xFF05070D)
    val Lime = Color(0xFFC6FF3D)
    val Ink = Color(0xFF0E1424)
    val Mute = Color(0xFF6B7385)
    val Line = Color(0xFFE6E9EF)

    /** 어두운 바탕 위 글자: 보조, 칸 안, 흐린 순. */
    val OnNavyMuted = Color(0xFFAEB8D0)
    val OnDark = Color(0xFFDDE3F0)
    val OnDarkFaint = Color(0xFF8E99B3)
    val TabInactive = Color(0xFF9AA1B0)

    /** 완료 화면(라임 바탕) 위 보조 글자. */
    val OnLime = Color(0xFF2C3550)
    val OnLimeMuted = Color(0xFF3A4560)

    val Background = Color(0xFFF4F5F8)
    val Surface = Color.White
    val Text = Ink
    val TextSecondary = Mute
    val Border = Color(0xFFD9DDE5)
    val Divider = Line
    val ChipMuted = Color(0xFFECEEF2)
    val ChipMutedText = Color(0xFF4A5160)

    /** 동작 영상의 스튜디오 바탕(영상 가장자리와 비슷한 밝은 회색). 영상이 다 덮지 못한 곳을 채운다(이슈 #218). */
    val Studio = Color(0xFFCAC8C3)
}

/** 시안의 그라데이션. 각도는 CSS 값을 옮겼다(크기는 화면에서 넘긴다). */
object DfBrush {
    /** 홈 위쪽(160°). */
    fun homeTop(height: Float) = Brush.linearGradient(
        0f to DfColor.NavyTop, 0.55f to DfColor.Deep, 1f to DfColor.Black,
        start = Offset(0f, 0f), end = Offset(height * 0.36f, height),
    )

    /** 오늘의 스낵 카드(135°). */
    val heroCard = Brush.linearGradient(
        0f to DfColor.NavySoft, 0.5f to Color(0xFF111A33), 1f to DfColor.Black,
        start = Offset(0f, 0f), end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )

    /** 사진·영상 자리 바탕(150°). */
    val darkCard = Brush.linearGradient(
        listOf(DfColor.NavySoft, DfColor.Black),
        start = Offset(0f, 0f), end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY),
    )

    /** 카운트다운 바탕(가운데가 밝다). */
    fun countdown(size: Size, radius: Float) = Brush.radialGradient(
        0f to DfColor.NavySoft, 0.45f to DfColor.Deep, 1f to DfColor.Black,
        center = Offset(size.width * 0.5f, size.height * 0.42f),
        radius = radius,
    )
}

object DfShape {
    val Card = RoundedCornerShape(16.dp)
    val Tile = RoundedCornerShape(20.dp)
    val Hero = RoundedCornerShape(24.dp)
    val Button = RoundedCornerShape(16.dp)
    val Pill = RoundedCornerShape(999.dp)
}

@Composable
fun DfetTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = DfColor.Ink,
            onPrimary = Color.White,
            background = DfColor.Background,
            surface = DfColor.Surface,
            onSurface = DfColor.Text,
            onSurfaceVariant = DfColor.TextSecondary,
            outline = DfColor.Border,
            secondaryContainer = DfColor.ChipMuted,
        ),
    ) {
        Surface(color = DfColor.Background, content = content)
    }
}

/** 어두운 화면에 있는 동안 상태 표시줄 글자를 밝게 한다. 화면을 떠나면 원래대로. */
@Composable
fun LightStatusBarIcons() {
    val activity: Activity? = LocalActivity.current
    DisposableEffect(activity) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val before = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (controller != null && before != null) controller.isAppearanceLightStatusBars = before }
    }
}

/**
 * 1번 로고: DF 심볼과 D-FET 글자. 작은 자리라 위아래 영문 문구는 뺀 파일([LOGO_MARK_FILE], 흰색)을 [color]로 물들인다.
 * 사진처럼 백그라운드에서 읽으므로 자리는 로고 비율로 먼저 잡아 둔다. iOS `DFLogo`와 같다.
 */
@Composable
fun DfLogo(height: Dp = 22.dp, color: Color = Color.White) {
    val logo = rememberPhoto(LOGO_MARK_FILE, 1024)
    Box(Modifier.height(height).aspectRatio(LOGO_MARK_ASPECT).semantics { contentDescription = "D-FET" }) {
        logo?.let {
            Image(it, contentDescription = null, colorFilter = ColorFilter.tint(color), contentScale = ContentScale.Fit, modifier = Modifier.matchParentSize())
        }
    }
}

const val LOGO_MARK_FILE = "logo-mark.png"

/** `logo-mark.png`의 가로/세로(869×220). */
private const val LOGO_MARK_ASPECT = 869f / 220f

/** 정보 칩(시간·난이도·부위·준비물·표시). [strong]은 시간처럼 먼저 볼 것. */
@Composable
fun InfoChip(text: String, strong: Boolean = false) {
    Text(
        text = text,
        color = if (strong) Color.White else DfColor.ChipMutedText,
        fontSize = 13.sp,
        fontWeight = if (strong) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .background(if (strong) DfColor.Ink else DfColor.Background, DfShape.Pill)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

/** 어두운 화면의 큰 라임 버튼(바로 시작, 일시정지). */
@Composable
fun LimeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 54.dp,
    shape: Shape = DfShape.Button,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        shape = shape,
        colors = ButtonDefaults.buttonColors(containerColor = DfColor.Lime, contentColor = DfColor.Ink),
        modifier = modifier.heightIn(min = height),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

/** 밝은 화면의 큰 잉크 버튼. */
@Composable
fun InkButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = DfShape.Button,
        colors = ButtonDefaults.buttonColors(
            containerColor = DfColor.Ink,
            contentColor = Color.White,
            disabledContainerColor = DfColor.Border,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 54.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
