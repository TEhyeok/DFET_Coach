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
import kr.co.dfet.coach.domain.Feeling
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

/**
 * 새 앱 회원 데이터가 있는 Firestore 데이터베이스: 서울(asia-northeast3)의 이름 있는 DB `seoul`.
 * 기존 앱의 `(default)`(미국 nam5)는 지우지 않고 그대로 둔다(CHJ 2026-12-16). `firebase.json`, 서버 `deleteOwnAccount`,
 * iOS `MemberDatabase`도 같은 이름을 쓴다(`functions/test/unit/member-database.test.js`가 확인한다).
 */
object MemberDatabase {
    const val ID = "seoul"
    val firestore: FirebaseFirestore get() = FirebaseFirestore.getInstance(ID)
}

/** 회원 문서 저장소(Firestore). 경로·필드는 `contracts/snack/`, 규칙 테스트는 `functions/test/rules/snack_member.rules.test.js`. */
class FirestoreProfileStore : ProfileStore {
    private val db: FirebaseFirestore get() = MemberDatabase.firestore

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

    /** 가입 때 남긴 동의 시각(`agreedAt`)은 그대로 둔다. 뺀 선택 정보(출생 연도·소속·선택 동의 버전)는 필드를 지운다. */
    override suspend fun updateProfile(profile: MemberProfile, uid: String) {
        val fields = FirestoreFields.profile(profile).toMutableMap<String, Any>()
        for (key in listOf("birthYear", "affiliation", "optionalInfoVersion")) {
            if (key !in fields) fields[key] = FieldValue.delete()
        }
        fields["updatedAt"] = FieldValue.serverTimestamp()
        db.document("users/$uid/snack/profile").set(fields, SetOptions.merge()).await()
    }

    /**
     * 기록은 많을 수 있어 400개씩 나눠 지운다(한 번에 묶어 쓸 수 있는 문서는 500개까지).
     * `users/{uid}`는 규칙상 본인이 지울 수 없어서, 고칠 수 있는 이메일·이름·사진·로그인 수단 필드만 지운다.
     */
    override suspend fun deleteMemberData(uid: String) {
        val user = db.document("users/$uid")
        val logs = user.collection("snackLogs").get(Source.SERVER).await().documents
        for (chunk in logs.chunked(400)) {
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
        val batch = db.batch()
        batch.delete(user.collection("snack").document("profile"))
        batch.delete(user.collection("snack").document("favorites"))
        batch.update(
            user,
            mapOf(
                "email" to FieldValue.delete(),
                "displayName" to FieldValue.delete(),
                "photoURL" to FieldValue.delete(),
                "provider" to FieldValue.delete(),
            ),
        )
        batch.commit().await()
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
            .documents.mapNotNull { doc -> doc.data?.let { FirestoreFields.logFrom(it, doc.id) } }

    // 한 필드(date) 범위 조회라 복합 색인이 필요 없다.
    override suspend fun logs(from: String, to: String): List<SnackLog> =
        userDocument().collection("snackLogs")
            .whereGreaterThanOrEqualTo("date", from)
            .whereLessThanOrEqualTo("date", to)
            .get().await()
            .documents.mapNotNull { doc -> doc.data?.let { FirestoreFields.logFrom(it, doc.id) } }

    override suspend fun exercises(): List<Exercise> = catalog

    override suspend fun sessions(): List<SnackSession> = sessions

    override suspend fun save(log: SnackLog) {
        val logs = userDocument().collection("snackLogs")
        val ref = log.documentId?.let(logs::document) ?: logs.document()
        ref.set(FirestoreFields.log(log) + ("savedAt" to FieldValue.serverTimestamp()))
            .addOnFailureListener { Log.w(TAG, "snack log write failed", it) }
    }

    /** `feeling` 필드만 고친다(`savedAt` 등 나머지는 그대로). */
    override suspend fun setFeeling(feeling: Feeling, log: SnackLog) {
        val id = log.documentId ?: return
        userDocument().collection("snackLogs").document(id).update("feeling", feeling.key)
            .addOnFailureListener { Log.w(TAG, "feeling write failed", it) }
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
        return MemberDatabase.firestore.collection("users").document(uid)
    }
}
