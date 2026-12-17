import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// ADR-019: google-services.json은 커밋하지 않는다. 주인이 app/에 두면 플러그인이 Firebase 설정을 만든다.
// 없으면(CI 기본) Firebase 없이 빌드되고, 앱은 디버그에서 미리보기 모드, 릴리스에서 설정 오류 화면을 보여 준다.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// 플레이 업로드 키(이슈 #230): 키 파일과 비밀번호는 커밋하지 않는다. 주인이 member_android/keystore.properties에
// storeFile·storePassword·keyAlias·keyPassword를 두면 release를 그 키로 서명한다. 없으면(CI 기본) 서명 없는 release.
val uploadKey: Map<String, String>? = rootProject.file("keystore.properties").takeIf { it.exists() }?.let { file ->
    val props = Properties().apply { file.reader().use { load(it) } }
    listOf("storeFile", "storePassword", "keyAlias", "keyPassword").associateWith {
        props.getProperty(it) ?: error("member_android/keystore.properties에 $it 값이 없어요")
    }
}

android {
    // 기존 Flutter 회원 앱과 같은 패키지: 스토어에서 같은 앱의 새 버전으로 교체한다.
    namespace = "kr.co.dfet.coach"
    compileSdk = 36

    defaultConfig {
        applicationId = "kr.co.dfet.coach"
        minSdk = 26
        targetSdk = 36
        versionCode = 200
        versionName = "2.0.0"
    }

    signingConfigs {
        uploadKey?.let { key ->
            create("release") {
                storeFile = rootProject.file(key.getValue("storeFile"))
                storePassword = key.getValue("storePassword")
                keyAlias = key.getValue("keyAlias")
                keyPassword = key.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            if (uploadKey != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    // 미리보기 운동 데이터: iOS와 같은 파일(contracts/snack/fixtures/exercises.json)을 assets로 넣는다.
    sourceSets["main"].assets.srcDir("../../contracts/snack/fixtures")
    // 동작·로그인 실사 사진: iOS와 같은 파일(contracts/snack/photos)을 assets 맨 위에 넣는다.
    sourceSets["main"].assets.srcDir("../../contracts/snack/photos")
    // 로딩 화면의 1번 로고와 스포츠 사진 타일: iOS와 같은 파일(contracts/snack/splash)을 assets 맨 위에 넣는다.
    sourceSets["main"].assets.srcDir("../../contracts/snack/splash")
    // 동작 영상(16:9, 소리 없음): iOS와 같은 파일(contracts/snack/videos)을 assets 맨 위에 넣는다(이슈 #218).
    sourceSets["main"].assets.srcDir("../../contracts/snack/videos")
    // 플레이어 신호음(beep-<이름>.wav)과 음성 안내(common-*.mp3, move-<운동 ID>-name/cue.mp3): iOS와 같은 파일(이슈 #236).
    sourceSets["main"].assets.srcDir("../../contracts/snack/sounds")
    sourceSets["main"].assets.srcDir("../../contracts/snack/voice")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.functions)
    // App Check: 디버그는 디버그 토큰, 릴리스는 Play Integrity(src/debug, src/release의 AppCheckProviders).
    implementation(libs.firebase.appcheck)
    debugImplementation(libs.firebase.appcheck.debug)
    releaseImplementation(libs.firebase.appcheck.playintegrity)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)
    implementation(libs.kotlinx.coroutines.play.services)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
