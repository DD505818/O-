package com.example.data

import android.content.Context
import com.example.R
import com.example.core.AlphaStrategyRecord
import com.example.core.DeskRiskState
import com.example.core.LedgerProfile
import com.example.core.OperationType
import com.example.core.PersistentPositionRecord
import com.example.core.RuntimeAuditRecord
import com.example.core.ShadowDecisionRecord
import com.example.core.TruthCoreLedgerEntry
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DeskRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String): String {
        val current = auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In required before accessing Firestore.")
        check(current == expectedUid) { "Active account changed; refusing cross-user operation." }
        return current
    }

    fun observeDeskState(
        userId: String,
        profile: LedgerProfile = LedgerProfile.MAIN_2000,
    ): Flow<DeskRiskState?> = flow {
        val uid = requireUserId(userId)
        val docId = profile.docId
        val path = "users/$uid/deskState/$docId"
        emitAll(
            db.collection("users").document(uid)
                .collection("deskState").document(docId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(DeskRiskState::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeOpenPositions(userId: String): Flow<List<PersistentPositionRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/openPositions"
        emitAll(
            db.collection("users").document(uid)
                .collection("openPositions")
                .whereEqualTo("status", "OPEN")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PersistentPositionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeShadowDecisions(userId: String): Flow<List<ShadowDecisionRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/shadowDecisions"
        emitAll(
            db.collection("users").document(uid)
                .collection("shadowDecisions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ShadowDecisionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeRuntimeEvents(userId: String): Flow<List<RuntimeAuditRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/runtimeEvents"
        emitAll(
            db.collection("users").document(uid)
                .collection("runtimeEvents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RuntimeAuditRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLedgerEntries(userId: String): Flow<List<TruthCoreLedgerEntry>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/ledgerEntries"
        emitAll(
            db.collection("users").document(uid)
                .collection("ledgerEntries")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(TruthCoreLedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeStrategies(userId: String): Flow<List<AlphaStrategyRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/strategies"
        emitAll(
            db.collection("users").document(uid)
                .collection("strategies")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AlphaStrategyRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureSeeded(
        userId: String,
        defaultStrategies: List<AlphaStrategyRecord>,
    ): Result<Unit> {
        val deskPath = "users/$userId/deskState/${LedgerProfile.MAIN_2000.docId}"
        return try {
            val uid = requireUserId(userId)
            val deskCol = db.collection("users").document(uid).collection("deskState")

            // Seed both isolated PAPER contracts ($2,000 Main and $250 Diagnostic) if absent
            for (profile in LedgerProfile.entries) {
                val ref = deskCol.document(profile.docId)
                val snap = ref.get().await()
                if (!snap.exists()) {
                    val initial = DeskRiskState(
                        id = profile.docId,
                        userId = uid,
                        equityUsd = profile.startingCapitalUsd,
                        peakEquityUsd = profile.startingCapitalUsd,
                        freeCashUsd = profile.startingCapitalUsd,
                    )
                    ref.set(initial.toCreateMap(uid)).await()
                }
            }

            val stratCol = db.collection("users").document(uid).collection("strategies")
            val existingStrats = stratCol.get().await()
            if (existingStrats.isEmpty) {
                for (strategy in defaultStrategies) {
                    val docId = strategy.strategyId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    stratCol.document(docId).set(strategy.toCreateMap(uid)).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, deskPath)
            Result.failure(e)
        }
    }

    suspend fun updateDeskState(
        userId: String,
        updates: Map<String, Any>,
        profile: LedgerProfile = LedgerProfile.MAIN_2000,
    ): Result<Unit> {
        val docId = profile.docId
        val path = "users/$userId/deskState/$docId"
        return try {
            val uid = requireUserId(userId)
            val payload = updates.toMutableMap().apply {
                // Hard safety guard: never write LIVE_ARMED to Firestore
                if (this["executionMode"] == "LIVE_ARMED") {
                    this["executionMode"] = "PAPER"
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            val ref = db.collection("users").document(uid)
                .collection("deskState").document(docId)
            try {
                ref.update(payload).await()
            } catch (notFound: com.google.firebase.firestore.FirebaseFirestoreException) {
                if (notFound.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) {
                    val initial = DeskRiskState(
                        id = profile.docId,
                        userId = uid,
                        equityUsd = profile.startingCapitalUsd,
                        peakEquityUsd = profile.startingCapitalUsd,
                        freeCashUsd = profile.startingCapitalUsd,
                    )
                    ref.set(initial.toCreateMap(uid)).await()
                    ref.update(payload).await()
                } else {
                    throw notFound
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun persistOpenPosition(
        userId: String,
        record: PersistentPositionRecord,
    ): Result<Unit> {
        val safeId = record.positionId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$userId/openPositions/$safeId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("openPositions").document(safeId)
                .set(record.toCreateMap(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePositionStop(
        userId: String,
        positionId: String,
        stopLossPrice: Double,
        trailingHighPrice: Double,
    ): Result<Unit> {
        val safeId = positionId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$userId/openPositions/$safeId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("openPositions").document(safeId)
                .update(
                    mapOf(
                        "stopLossPrice" to stopLossPrice,
                        "trailingHighPrice" to trailingHighPrice,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markPositionClosed(
        userId: String,
        positionId: String,
        closeReason: String,
        realizedNetPnlUsd: Double,
    ): Result<Unit> {
        val safeId = positionId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$userId/openPositions/$safeId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("openPositions").document(safeId)
                .update(
                    mapOf(
                        "status" to "CLOSED",
                        "closeReason" to closeReason.take(120),
                        "realizedNetPnlUsd" to realizedNetPnlUsd,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendShadowDecision(
        userId: String,
        decisionId: String,
        record: ShadowDecisionRecord,
    ): Result<Unit> {
        val safeId = decisionId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$userId/shadowDecisions/$safeId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("shadowDecisions").document(safeId)
                .set(record.toCreateMap(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendRuntimeEvent(
        userId: String,
        eventId: String,
        record: RuntimeAuditRecord,
    ): Result<Unit> {
        val safeId = eventId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$userId/runtimeEvents/$safeId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("runtimeEvents").document(safeId)
                .set(record.toCreateMap(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendLedgerEntry(
        userId: String,
        entryId: String,
        entry: TruthCoreLedgerEntry,
    ): Result<Unit> {
        val safeId = entryId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$userId/ledgerEntries/$safeId"
        return try {
            val uid = requireUserId(userId)
            require(safeId.isNotBlank()) { "Entry ID must not be blank" }
            db.collection("users").document(uid)
                .collection("ledgerEntries").document(safeId)
                .set(entry.toCreateMap(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStrategyCertification(
        userId: String,
        strategyDocId: String,
        newStatus: String,
        trialBudgetUsed: Int,
        oosTrades: Int,
    ): Result<Unit> {
        val path = "users/$userId/strategies/$strategyDocId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("strategies").document(strategyDocId)
                .update(
                    mapOf(
                        "status" to newStatus,
                        "trialBudgetUsed" to trialBudgetUsed,
                        "oosTrades" to oosTrades,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
