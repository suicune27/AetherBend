package com.example.data

import com.example.game.ElementType
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class AetherRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before continuing.")

    private fun sanitizeName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        return cleaned.ifBlank { "Bender" }.take(40)
    }

    fun observeProfile(userId: String): Flow<BenderProfile?> = flow {
        val path = "benders/$userId"
        emitAll(
            db.collection("benders").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            BenderProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfile(defaultName: String, favoriteElement: ElementType): Result<BenderProfile> {
        var path = "benders"
        return try {
            val uid = requireUserId()
            path = "benders/$uid"
            val docRef = db.collection("benders").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(
                    BenderProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: BenderProfile(userId = uid, displayName = sanitizeName(defaultName))
                Result.success(existing)
            } else {
                val cleanName = sanitizeName(defaultName)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "favoriteElement" to favoriteElement.name,
                    "fireXp" to 0L,
                    "earthXp" to 0L,
                    "waterXp" to 0L,
                    "airXp" to 0L,
                    "totalXp" to 0L,
                    "wins" to 0L,
                    "losses" to 0L,
                    "publicProfile" to true,
                    "robeStyle" to "INDIGO",
                    "handGlowStyle" to "ELEMENTAL",
                    "activeTitle" to "INITIATE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
                Result.success(
                    BenderProfile(
                        id = uid,
                        userId = uid,
                        displayName = cleanName,
                        favoriteElement = favoriteElement.name,
                        robeStyle = "INDIGO",
                        handGlowStyle = "ELEMENTAL",
                        activeTitle = "INITIATE",
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(newName: String): Result<Unit> {
        var path = "benders"
        return try {
            val uid = requireUserId()
            val clean = sanitizeName(newName)
            require(clean.length in 1..40) { "Name must be 1 to 40 characters." }
            path = "benders/$uid"
            db.collection("benders").document(uid).update(
                mapOf(
                    "displayName" to clean,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFavoriteElement(element: ElementType): Result<Unit> {
        var path = "benders"
        return try {
            val uid = requireUserId()
            path = "benders/$uid"
            db.collection("benders").document(uid).update(
                mapOf(
                    "favoriteElement" to element.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLoadout(
        robeStyle: com.example.game.RobeStyle,
        handGlowStyle: com.example.game.HandGlowStyle,
        activeTitle: com.example.game.BenderTitle,
    ): Result<Unit> {
        var path = "benders"
        return try {
            val uid = requireUserId()
            path = "benders/$uid"
            db.collection("benders").document(uid).update(
                mapOf(
                    "robeStyle" to robeStyle.name,
                    "handGlowStyle" to handGlowStyle.name,
                    "activeTitle" to activeTitle.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordMatchResult(
        element: ElementType,
        won: Boolean,
        xpEarned: Long,
    ): Result<Unit> {
        var path = "benders"
        return try {
            val uid = requireUserId()
            val safeXp = xpEarned.coerceIn(0L, 1000L)
            path = "benders/$uid"
            val elementField = when (element) {
                ElementType.FIRE -> "fireXp"
                ElementType.EARTH -> "earthXp"
                ElementType.WATER -> "waterXp"
                ElementType.AIR -> "airXp"
            }
            val updates = mutableMapOf<String, Any>(
                "favoriteElement" to element.name,
                elementField to FieldValue.increment(safeXp),
                "totalXp" to FieldValue.increment(safeXp),
                (if (won) "wins" else "losses") to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("benders").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeLeaderboard(): Flow<List<BenderProfile>> = flow {
        val uid = requireUserId()
        val path = "benders"
        emitAll(
            db.collection("benders")
                .whereEqualTo("publicProfile", true)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        BenderProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<BenderProfile> { it.totalXp }
                            .thenByDescending { it.wins }
                    ).take(25)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private fun generateRoomCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    suspend fun createRoom(hostName: String, hostElement: ElementType): Result<DuelRoom> {
        var path = "rooms"
        return try {
            val uid = requireUserId()
            val code = generateRoomCode()
            path = "rooms/$code"
            val cleanName = sanitizeName(hostName)
            val payload = mapOf(
                "roomCode" to code,
                "hostUid" to uid,
                "hostName" to cleanName,
                "hostElement" to hostElement.name,
                "status" to "WAITING",
                "memberUids" to listOf(uid),
                "hostHp" to 100L,
                "guestHp" to 100L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("rooms").document(code).set(payload).await()
            Result.success(
                DuelRoom(
                    id = code,
                    roomCode = code,
                    hostUid = uid,
                    hostName = cleanName,
                    hostElement = hostElement.name,
                    status = "WAITING",
                    memberUids = listOf(uid),
                    hostHp = 100L,
                    guestHp = 100L,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoom(rawCode: String, guestName: String, guestElement: ElementType): Result<DuelRoom> {
        val code = rawCode.trim().uppercase()
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid 6-character room code."))
        }
        val path = "rooms/$code"
        return try {
            val uid = requireUserId()
            val roomRef = db.collection("rooms").document(code)
            val snap = roomRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Room $code not found."))
            }
            val room = snap.toObject(
                DuelRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Room data invalid."))

            if (room.status != "WAITING") {
                return Result.failure(IllegalStateException("Room $code is no longer waiting."))
            }
            if (room.hostUid == uid) {
                return Result.failure(IllegalStateException("Cannot join your own room."))
            }

            val cleanName = sanitizeName(guestName)
            val members = listOf(room.hostUid, uid)
            roomRef.update(
                mapOf(
                    "guestUid" to uid,
                    "guestName" to cleanName,
                    "guestElement" to guestElement.name,
                    "status" to "ACTIVE",
                    "memberUids" to members,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(
                room.copy(
                    guestUid = uid,
                    guestName = cleanName,
                    guestElement = guestElement.name,
                    status = "ACTIVE",
                    memberUids = members,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeRoom(roomCode: String): Flow<DuelRoom?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomCode"
        emitAll(
            db.collection("rooms").document(roomCode)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            DuelRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun cancelRoom(roomCode: String): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            requireUserId()
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "status" to "FINISHED",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishRoom(
        roomCode: String,
        winnerUid: String,
        hostHp: Int,
        guestHp: Int,
    ): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            requireUserId()
            db.collection("rooms").document(roomCode).update(
                mapOf(
                    "status" to "FINISHED",
                    "winnerUid" to winnerUid,
                    "hostHp" to hostHp.coerceIn(0, 100).toLong(),
                    "guestHp" to guestHp.coerceIn(0, 100).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun initLiveState(
        roomCode: String,
        memberUids: List<String>,
        element: ElementType,
        startX: Float,
        startY: Float,
        startZ: Float,
        startYaw: Float,
    ): Result<Unit> {
        var path = "rooms/$roomCode/states"
        return try {
            val uid = requireUserId()
            path = "rooms/$roomCode/states/$uid"
            val payload = mapOf(
                "uid" to uid,
                "roomCode" to roomCode,
                "memberUids" to memberUids,
                "x" to startX.toDouble().coerceIn(-25.0, 25.0),
                "y" to startY.toDouble().coerceIn(-5.0, 15.0),
                "z" to startZ.toDouble().coerceIn(-25.0, 25.0),
                "yaw" to startYaw.toDouble().coerceIn(-100.0, 100.0),
                "hp" to 100L,
                "element" to element.name,
                "stance" to "IDLE",
                "actionSeq" to 0L,
                "actionType" to "NONE",
                "actionAimX" to 0.0,
                "actionAimY" to 0.0,
                "actionAimZ" to -1.0,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("rooms").document(roomCode)
                .collection("states").document(uid)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun pushLiveState(
        roomCode: String,
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        hp: Int,
        element: ElementType,
        stance: String,
        actionSeq: Long,
        actionType: String,
        aimX: Float,
        aimY: Float,
        aimZ: Float,
    ): Result<Unit> {
        var path = "rooms/$roomCode/states"
        return try {
            val uid = requireUserId()
            path = "rooms/$roomCode/states/$uid"
            val wrappedYaw = ((yaw % (Math.PI * 2)).toDouble()).coerceIn(-100.0, 100.0)
            db.collection("rooms").document(roomCode)
                .collection("states").document(uid)
                .update(
                    mapOf(
                        "x" to x.toDouble().coerceIn(-24.0, 24.0),
                        "y" to y.toDouble().coerceIn(-4.0, 14.0),
                        "z" to z.toDouble().coerceIn(-24.0, 24.0),
                        "yaw" to wrappedYaw,
                        "hp" to hp.coerceIn(0, 100).toLong(),
                        "element" to element.name,
                        "stance" to stance,
                        "actionSeq" to actionSeq.coerceAtLeast(0L),
                        "actionType" to actionType,
                        "actionAimX" to aimX.toDouble().coerceIn(-1.9, 1.9),
                        "actionAimY" to aimY.toDouble().coerceIn(-1.9, 1.9),
                        "actionAimZ" to aimZ.toDouble().coerceIn(-1.9, 1.9),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeRoomStates(roomCode: String): Flow<List<LiveDuelState>> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomCode/states"
        emitAll(
            db.collection("rooms").document(roomCode)
                .collection("states")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        LiveDuelState::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }
}
