package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

@Keep
@IgnoreExtraProperties
data class BenderProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Bender",
    val favoriteElement: String = "FIRE",
    val secondaryElement: String = "WATER",
    val preferredArena: String = "SKY_TEMPLE",
    val fireXp: Long = 0L,
    val earthXp: Long = 0L,
    val waterXp: Long = 0L,
    val airXp: Long = 0L,
    val totalXp: Long = 0L,
    val wins: Long = 0L,
    val losses: Long = 0L,
    val publicProfile: Boolean = true,
    val robeStyle: String = "INDIGO",
    val handGlowStyle: String = "ELEMENTAL",
    val activeTitle: String = "INITIATE",
    val winStreak: Long = 0L,
    val bestStreak: Long = 0L,
    val dailyDate: String = "",
    val dailyWins: Long = 0L,
    val dailyReactions: Long = 0L,
    val dailyReflects: Long = 0L,
    val dailyClaimedMask: Long = 0L,
    val dojoTrialDone: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun xpFor(elementName: String): Long = when (elementName.uppercase()) {
        "FIRE" -> fireXp
        "EARTH" -> earthXp
        "WATER" -> waterXp
        "AIR" -> airXp
        else -> 0L
    }

    val winRatePercent: Int
        get() {
            val total = wins + losses
            return if (total <= 0L) 0 else ((wins * 100L) / total).toInt()
        }
}

@Keep
@IgnoreExtraProperties
data class DuelRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val hostUid: String = "",
    val hostName: String = "Host",
    val hostElement: String = "FIRE",
    val arenaId: String = "SKY_TEMPLE",
    val guestUid: String? = null,
    val guestName: String? = null,
    val guestElement: String? = null,
    val status: String = "WAITING",
    val memberUids: List<String> = emptyList(),
    val hostHp: Long = 100L,
    val guestHp: Long = 100L,
    val winnerUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LiveDuelState(
    @DocumentId val id: String = "",
    val uid: String = "",
    val roomCode: String = "",
    val memberUids: List<String> = emptyList(),
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 10.0,
    val yaw: Double = 0.0,
    val hp: Long = 100L,
    val element: String = "FIRE",
    val stance: String = "IDLE",
    val actionSeq: Long = 0L,
    val actionType: String = "NONE",
    val actionAimX: Double = 0.0,
    val actionAimY: Double = 0.0,
    val actionAimZ: Double = -1.0,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
