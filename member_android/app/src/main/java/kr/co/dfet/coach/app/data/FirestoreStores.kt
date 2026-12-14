package kr.co.dfet.coach.app.data

import android.util.Log
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import kr.co.dfet.coach.domain.AlarmSettingsStore
import kr.co.dfet.coach.domain.AuthUser
import kr.co.dfet.coach.domain.Exercise
import kr.co.dfet.coach.domain.FirestoreFields
import kr.co.dfet.coach.domain.MemberProfile
import kr.co.dfet.coach.domain.ProfileStore
import kr.co.dfet.coach.domain.SlotPlan
import kr.co.dfet.coach.domain.SnackLog
import kr.co.dfet.coach.domain.SnackProgram
import kr.co.dfet.coach.domain.SnackRepository
import kr.co.dfet.coach.domain.SnackSchedule
import kr.co.dfet.coach.domain.SnackSession

private const val TAG = "DfetData"

/** 회원 문서 저장소(Firestore). 경로·필드는 `contracts/snack/`, 규칙 테스트는 `functions/test/rules/snack_member.rules.test.js`. */
class FirestoreProfileStore : ProfileStore {
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    override suspend fun profile(uid: String): MemberProfile? =
        db.document("users/$uid/snack/profile").get().await().data?.let(FirestoreFields::profileFrom)

    override suspend fun recordSignIn(user: AuthUser) {
        val ref = db.document("users/${user.uid}")
        val now = System.currentTimeMillis()
        // 서버에서 읽는다: 캐시만 보고 '없음'으로 판단해 새로 만들지 않도록.
        if (ref.get(Source.SERVER).await().exists()) {
            ref.update(FirestoreFields.signIn(now)).await()
        } else {
            ref.set(FirestoreFields.newUser(user, now)).await()
        }
    }

    override suspend fun saveProfile(profile: MemberProfile, uid: String) {
        val fields = FirestoreFields.profile(profile) + ("agreedAt" to FieldValue.serverTimestamp())
        db.document("users/$uid/snack/profile").set(fields).await()
    }
}

/**
 * 로그인한 회원의 기록·즐겨찾기(Firestore `users/{uid}/snackLogs`, `users/{uid}/snack/favorites`).
 * 운동·스낵·편성은 아직 번들 데이터다(관리자 웹에서 올리는 건 PR 7).
 * 쓰기는 서버 응답을 기다리지 않는다: Firestore가 기기에 먼저 남기고 연결되면 올리므로, 인터넷이 없어도 화면이 멈추지 않는다.
 */
class FirestoreSnackRepository(
    private val catalog: List<Exercise>,
    private val sessions: List<SnackSession>,
    private val program: SnackProgram,
    private val settings: AlarmSettingsStore,
    private val currentUid: () -> String?,
) : SnackRepository {
    override suspend fun plans(dateKey: String): List<SlotPlan> =
        SnackSchedule.plans(dateKey, program, settings.load(), catalog, sessions)

    override suspend fun logs(dateKey: String): List<SnackLog> =
        userDocument().collection("snackLogs").whereEqualTo("date", dateKey).get().await()
            .documents.mapNotNull { it.data?.let(FirestoreFields::logFrom) }

    // 한 필드(date) 범위 조회라 복합 색인이 필요 없다.
    override suspend fun logs(from: String, to: String): List<SnackLog> =
        userDocument().collection("snackLogs")
            .whereGreaterThanOrEqualTo("date", from)
            .whereLessThanOrEqualTo("date", to)
            .get().await()
            .documents.mapNotNull { it.data?.let(FirestoreFields::logFrom) }

    override suspend fun exercises(): List<Exercise> = catalog

    override suspend fun save(log: SnackLog) {
        val logs = userDocument().collection("snackLogs")
        val ref = log.documentId?.let(logs::document) ?: logs.document()
        ref.set(FirestoreFields.log(log) + ("savedAt" to FieldValue.serverTimestamp()))
            .addOnFailureListener { Log.w(TAG, "snack log write failed", it) }
    }

    override suspend fun favoriteIds(): Set<String> {
        val ids = userDocument().collection("snack").document("favorites").get().await().get("exerciseIds")
        return (ids as? List<*>).orEmpty().filterIsInstance<String>().toSet()
    }

    override suspend fun setFavorite(exerciseId: String, isFavorite: Boolean) {
        val change = if (isFavorite) FieldValue.arrayUnion(exerciseId) else FieldValue.arrayRemove(exerciseId)
        userDocument().collection("snack").document("favorites")
            .set(mapOf("exerciseIds" to change, "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge())
            .addOnFailureListener { Log.w(TAG, "favorite write failed", it) }
    }

    private fun userDocument(): DocumentReference {
        val uid = currentUid() ?: throw IllegalStateException("signed out")
        return FirebaseFirestore.getInstance().collection("users").document(uid)
    }
}
