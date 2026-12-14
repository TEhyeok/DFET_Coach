package kr.co.dfet.coach.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** `contracts/snack/fixtures/exercises.json`(앱 assets에 복사됨)을 읽는다. */
object ExerciseCatalog {
    @Serializable
    private data class File(val exercises: List<Exercise>)

    private val json = Json { ignoreUnknownKeys = true }

    fun decode(text: String): List<Exercise> = json.decodeFromString<File>(text).exercises

    const val ASSET_NAME = "exercises.json"
}

/** `contracts/snack/fixtures/sessions.json`(앱 assets에 복사됨)을 읽는다. */
object SessionCatalog {
    @Serializable
    private data class File(val sessions: List<SnackSession>)

    private val json = Json { ignoreUnknownKeys = true }

    fun decode(text: String): List<SnackSession> = json.decodeFromString<File>(text).sessions

    const val ASSET_NAME = "sessions.json"
}
