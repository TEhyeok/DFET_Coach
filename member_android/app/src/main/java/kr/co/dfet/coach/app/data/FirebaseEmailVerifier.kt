package kr.co.dfet.coach.app.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kr.co.dfet.coach.domain.EmailVerification
import kr.co.dfet.coach.domain.EmailVerificationException
import kr.co.dfet.coach.domain.EmailVerifier

/**
 * 이메일 인증(이슈 #225): 서버 함수 `sendEmailCode`·`confirmEmailCode`(asia-northeast3)와
 * 서울 DB `memberVerifications/{uid}`(본인 읽기만). iOS `FirebaseEmailVerifier`와 같다.
 */
class FirebaseEmailVerifier : EmailVerifier {
    private val functions get() = FirebaseFunctions.getInstance(REGION)

    override suspend fun sendCode(email: String) {
        call("sendEmailCode", mapOf("email" to email))
    }

    override suspend fun confirm(code: String): EmailVerification {
        val body = call("confirmEmailCode", mapOf("code" to code))
        return EmailVerification.fromFields(body)
            ?: throw EmailVerificationException(EmailVerificationException.Reason.NETWORK)
    }

    override suspend fun current(): EmailVerification? {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return null
        val snapshot = MemberDatabase.firestore.document("memberVerifications/$uid").get().await()
        return EmailVerification.fromFields(snapshot.data)
    }

    private suspend fun call(name: String, data: Map<String, String>): Map<String, Any?>? = try {
        @Suppress("UNCHECKED_CAST")
        functions.getHttpsCallable(name).call(data).await().data as? Map<String, Any?>
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        throw mapped(e)
    }

    /** 서버 오류(HttpsError)의 메시지 키를 앱 오류로. 모르는 오류는 인터넷 연결 안내. */
    private fun mapped(e: Exception): EmailVerificationException {
        val error = e as? FirebaseFunctionsException
            ?: return EmailVerificationException(EmailVerificationException.Reason.NETWORK)
        val details = error.details as? Map<*, *>
        val left = ((details?.get("violations") as? List<*>)?.firstOrNull() as? Map<*, *>)?.get("attemptsLeft") as? Number
        return EmailVerificationException.fromMessageKey(error.message, left?.toInt())
            ?: EmailVerificationException(EmailVerificationException.Reason.NETWORK)
    }

    private companion object {
        const val REGION = "asia-northeast3"
    }
}

/** 사용 기록을 서울 DB `activityEvents`에 덧붙인다. 서버 응답을 기다리지 않는다. */
object FirestoreActivityWriter {
    fun write(fields: Map<String, Any>) {
        MemberDatabase.firestore.collection("activityEvents")
            .add(fields + ("at" to FieldValue.serverTimestamp()))
            .addOnFailureListener { Log.w("DfetActivity", "activity write failed: ${it.message}") }
    }
}
