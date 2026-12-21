package com.example.data

import com.example.model.Blueprint
import com.example.model.BlueprintComponent
import com.example.model.BlueprintRoom
import com.example.model.BlueprintWire
import com.example.model.PhaseConfig
import com.example.model.SheetStyle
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

class BlueprintRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Debes iniciar sesión con Google para guardar o consultar planos.")
        }
        return uid
    }

    private fun blueprintsCol(uid: String) =
        db.collection("users").document(uid).collection("blueprints")

    private fun componentsCol(uid: String, blueprintId: String) =
        blueprintsCol(uid).document(blueprintId).collection("components")

    private fun wiresCol(uid: String, blueprintId: String) =
        blueprintsCol(uid).document(blueprintId).collection("wires")

    private fun roomsCol(uid: String, blueprintId: String) =
        blueprintsCol(uid).document(blueprintId).collection("rooms")

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, operation: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, operation, path)
            }
            throw error
        }

    fun observeBlueprints(userId: String): Flow<List<Blueprint>> = flow {
        require(userId.isNotBlank()) { "userId inválido" }
        val path = "users/$userId/blueprints"
        emitAll(
            blueprintsCol(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Blueprint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeBlueprint(userId: String, blueprintId: String): Flow<Blueprint?> = flow {
        require(userId.isNotBlank() && blueprintId.isNotBlank())
        val path = "users/$userId/blueprints/$blueprintId"
        emitAll(
            blueprintsCol(userId).document(blueprintId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(Blueprint::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .logFirestoreErrors(userId, OperationType.GET, path)
        )
    }

    fun observeComponents(userId: String, blueprintId: String): Flow<List<BlueprintComponent>> = flow {
        require(userId.isNotBlank() && blueprintId.isNotBlank())
        val path = "users/$userId/blueprints/$blueprintId/components"
        emitAll(
            componentsCol(userId, blueprintId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlueprintComponent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeWires(userId: String, blueprintId: String): Flow<List<BlueprintWire>> = flow {
        require(userId.isNotBlank() && blueprintId.isNotBlank())
        val path = "users/$userId/blueprints/$blueprintId/wires"
        emitAll(
            wiresCol(userId, blueprintId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlueprintWire::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeRooms(userId: String, blueprintId: String): Flow<List<BlueprintRoom>> = flow {
        require(userId.isNotBlank() && blueprintId.isNotBlank())
        val path = "users/$userId/blueprints/$blueprintId/rooms"
        emitAll(
            roomsCol(userId, blueprintId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlueprintRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun createBlueprint(
        title: String,
        clientName: String,
        location: String,
        engineerName: String,
        notes: String,
        voltageV: Int,
        phaseConfig: PhaseConfig,
        powerFactor: Double,
        scaleLabel: String,
        widthMeters: Double,
        heightMeters: Double,
        sheetStyle: SheetStyle = SheetStyle.WHITE_CAD
    ): Result<String> {
        var docPath = "users/unauthenticated/blueprints"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "El título del plano es obligatorio." }
            val docRef = blueprintsCol(uid).document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to cleanTitle,
                "clientName" to clientName.trim().take(120),
                "location" to location.trim().take(200),
                "engineerName" to engineerName.trim().take(120),
                "voltageV" to voltageV.coerceIn(12, 1000),
                "phaseConfig" to phaseConfig.code,
                "powerFactor" to powerFactor.coerceIn(0.5, 1.0),
                "scaleLabel" to scaleLabel,
                "widthMeters" to widthMeters.coerceIn(3.0, 200.0),
                "heightMeters" to heightMeters.coerceIn(3.0, 200.0),
                "sheetStyle" to sheetStyle.code,
                "componentCount" to 0,
                "wireCount" to 0,
                "roomCount" to 0,
                "totalWatts" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanNotes = notes.trim().take(1000)
            if (cleanNotes.isNotEmpty()) payload["notes"] = cleanNotes

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBlueprintMetadata(
        blueprintId: String,
        title: String,
        clientName: String,
        location: String,
        engineerName: String,
        notes: String,
        voltageV: Int,
        phaseConfig: PhaseConfig,
        powerFactor: Double,
        scaleLabel: String,
        widthMeters: Double,
        heightMeters: Double,
        sheetStyle: SheetStyle
    ): Result<Unit> {
        var docPath = "users/unauthenticated/blueprints/$blueprintId"
        return try {
            val uid = requireUserId()
            require(blueprintId.isNotBlank())
            val docRef = blueprintsCol(uid).document(blueprintId)
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "title" to title.trim().take(120).ifEmpty { "Plano eléctrico" },
                "clientName" to clientName.trim().take(120),
                "location" to location.trim().take(200),
                "engineerName" to engineerName.trim().take(120),
                "notes" to notes.trim().take(1000),
                "voltageV" to voltageV.coerceIn(12, 1000),
                "phaseConfig" to phaseConfig.code,
                "powerFactor" to powerFactor.coerceIn(0.5, 1.0),
                "scaleLabel" to scaleLabel,
                "widthMeters" to widthMeters.coerceIn(3.0, 200.0),
                "heightMeters" to heightMeters.coerceIn(3.0, 200.0),
                "sheetStyle" to sheetStyle.code,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSheetStyle(blueprintId: String, sheetStyle: SheetStyle): Result<Unit> {
        var docPath = "users/unauthenticated/blueprints/$blueprintId"
        return try {
            val uid = requireUserId()
            val docRef = blueprintsCol(uid).document(blueprintId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "sheetStyle" to sheetStyle.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBlueprint(blueprintId: String): Result<Unit> {
        var docPath = "users/unauthenticated/blueprints/$blueprintId"
        return try {
            val uid = requireUserId()
            val bpRef = blueprintsCol(uid).document(blueprintId)
            docPath = bpRef.path

            val comps = componentsCol(uid, blueprintId).get().await()
            val wires = wiresCol(uid, blueprintId).get().await()
            val rooms = roomsCol(uid, blueprintId).get().await()

            val allRefs = comps.documents.map { it.reference } +
                wires.documents.map { it.reference } +
                rooms.documents.map { it.reference } +
                bpRef

            // Firestore batches allow up to 500 writes each
            allRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveComponent(
        blueprintId: String,
        component: BlueprintComponent,
        summaryUpdate: BlueprintSummaryUpdate
    ): Result<String> {
        var docPath = "users/unauthenticated/blueprints/$blueprintId/components"
        return try {
            val uid = requireUserId()
            val isNew = component.id.isBlank()
            val compRef = if (isNew) componentsCol(uid, blueprintId).document()
            else componentsCol(uid, blueprintId).document(component.id)
            docPath = compRef.path

            val batch = db.batch()
            if (isNew) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "typeKey" to component.typeKey.take(64),
                    "label" to component.label.take(40),
                    "circuitName" to component.circuitName.ifBlank { "C1" }.take(30),
                    "xMeters" to component.xMeters.coerceIn(0.0, 200.0),
                    "yMeters" to component.yMeters.coerceIn(0.0, 200.0),
                    "rotationDeg" to normalizeRotation(component.rotationDeg.toInt()),
                    "powerWatts" to component.powerWatts.coerceIn(0.0, 500000.0),
                    "breakerAmps" to component.breakerAmps.toInt().coerceIn(0, 1000),
                    "wireGauge" to component.wireGauge.take(40),
                    "mountHeightM" to component.mountHeightM.coerceIn(0.0, 20.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val cleanNotes = component.notes.trim().take(300)
                if (cleanNotes.isNotEmpty()) payload["notes"] = cleanNotes
                batch.set(compRef, payload)
            } else {
                val payload = mapOf(
                    "typeKey" to component.typeKey.take(64),
                    "label" to component.label.take(40),
                    "circuitName" to component.circuitName.ifBlank { "C1" }.take(30),
                    "xMeters" to component.xMeters.coerceIn(0.0, 200.0),
                    "yMeters" to component.yMeters.coerceIn(0.0, 200.0),
                    "rotationDeg" to normalizeRotation(component.rotationDeg.toInt()),
                    "powerWatts" to component.powerWatts.coerceIn(0.0, 500000.0),
                    "breakerAmps" to component.breakerAmps.toInt().coerceIn(0, 1000),
                    "wireGauge" to component.wireGauge.take(40),
                    "mountHeightM" to component.mountHeightM.coerceIn(0.0, 20.0),
                    "notes" to component.notes.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.update(compRef, payload)
            }

            applySummaryToBatch(batch, uid, blueprintId, summaryUpdate)
            batch.commit().await()
            Result.success(compRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteComponentAndAttachedWires(
        blueprintId: String,
        componentId: String,
        attachedWireIds: List<String>,
        summaryUpdate: BlueprintSummaryUpdate
    ): Result<Unit> {
        var docPath = "users/unauthenticated/blueprints/$blueprintId/components/$componentId"
        return try {
            val uid = requireUserId()
            val compRef = componentsCol(uid, blueprintId).document(componentId)
            docPath = compRef.path
            val batch = db.batch()
            batch.delete(compRef)
            attachedWireIds.forEach { wireId ->
                batch.delete(wiresCol(uid, blueprintId).document(wireId))
            }
            applySummaryToBatch(batch, uid, blueprintId, summaryUpdate)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveWire(
        blueprintId: String,
        wire: BlueprintWire,
        summaryUpdate: BlueprintSummaryUpdate
    ): Result<String> {
        var docPath = "users/unauthenticated/blueprints/$blueprintId/wires"
        return try {
            val uid = requireUserId()
            require(wire.fromComponentId != wire.toComponentId) { "No puedes conectar un componente consigo mismo." }
            val isNew = wire.id.isBlank()
            val wireRef = if (isNew) wiresCol(uid, blueprintId).document()
            else wiresCol(uid, blueprintId).document(wire.id)
            docPath = wireRef.path

            val batch = db.batch()
            if (isNew) {
                batch.set(
                    wireRef,
                    mapOf(
                        "userId" to uid,
                        "fromComponentId" to wire.fromComponentId,
                        "toComponentId" to wire.toComponentId,
                        "circuitType" to wire.circuitType,
                        "circuitName" to wire.circuitName.ifBlank { "C1" }.take(30),
                        "wireGauge" to wire.wireGauge.take(40),
                        "conduitSpec" to wire.conduitSpec.take(40),
                        "orthogonal" to wire.orthogonal,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    wireRef,
                    mapOf(
                        "fromComponentId" to wire.fromComponentId,
                        "toComponentId" to wire.toComponentId,
                        "circuitType" to wire.circuitType,
                        "circuitName" to wire.circuitName.ifBlank { "C1" }.take(30),
                        "wireGauge" to wire.wireGauge.take(40),
                        "conduitSpec" to wire.conduitSpec.take(40),
                        "orthogonal" to wire.orthogonal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            applySummaryToBatch(batch, uid, blueprintId, summaryUpdate)
            batch.commit().await()
            Result.success(wireRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWire(
        blueprintId: String,
        wireId: String,
        summaryUpdate: BlueprintSummaryUpdate
    ): Result<Unit> {
        var docPath = "users/unauthenticated/blueprints/$blueprintId/wires/$wireId"
        return try {
            val uid = requireUserId()
            val wireRef = wiresCol(uid, blueprintId).document(wireId)
            docPath = wireRef.path
            val batch = db.batch()
            batch.delete(wireRef)
            applySummaryToBatch(batch, uid, blueprintId, summaryUpdate)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveRoom(
        blueprintId: String,
        room: BlueprintRoom,
        summaryUpdate: BlueprintSummaryUpdate
    ): Result<String> {
        var docPath = "users/unauthenticated/blueprints/$blueprintId/rooms"
        return try {
            val uid = requireUserId()
            val isNew = room.id.isBlank()
            val roomRef = if (isNew) roomsCol(uid, blueprintId).document()
            else roomsCol(uid, blueprintId).document(room.id)
            docPath = roomRef.path

            val batch = db.batch()
            val cleanName = room.name.trim().take(60).ifEmpty { "Estancia" }
            if (isNew) {
                batch.set(
                    roomRef,
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "xMeters" to room.xMeters.coerceIn(0.0, 200.0),
                        "yMeters" to room.yMeters.coerceIn(0.0, 200.0),
                        "widthMeters" to room.widthMeters.coerceIn(0.5, 200.0),
                        "heightMeters" to room.heightMeters.coerceIn(0.5, 200.0),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    roomRef,
                    mapOf(
                        "name" to cleanName,
                        "xMeters" to room.xMeters.coerceIn(0.0, 200.0),
                        "yMeters" to room.yMeters.coerceIn(0.0, 200.0),
                        "widthMeters" to room.widthMeters.coerceIn(0.5, 200.0),
                        "heightMeters" to room.heightMeters.coerceIn(0.5, 200.0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            applySummaryToBatch(batch, uid, blueprintId, summaryUpdate)
            batch.commit().await()
            Result.success(roomRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRoom(
        blueprintId: String,
        roomId: String,
        summaryUpdate: BlueprintSummaryUpdate
    ): Result<Unit> {
        var docPath = "users/unauthenticated/blueprints/$blueprintId/rooms/$roomId"
        return try {
            val uid = requireUserId()
            val roomRef = roomsCol(uid, blueprintId).document(roomId)
            docPath = roomRef.path
            val batch = db.batch()
            batch.delete(roomRef)
            applySummaryToBatch(batch, uid, blueprintId, summaryUpdate)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun applySummaryToBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        uid: String,
        blueprintId: String,
        summary: BlueprintSummaryUpdate
    ) {
        batch.update(
            blueprintsCol(uid).document(blueprintId),
            mapOf(
                "componentCount" to summary.componentCount.coerceIn(0, 2000),
                "wireCount" to summary.wireCount.coerceIn(0, 5000),
                "roomCount" to summary.roomCount.coerceIn(0, 500),
                "totalWatts" to summary.totalWatts.coerceIn(0.0, 10_000_000.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
    }

    private fun normalizeRotation(deg: Int): Int {
        val m = ((deg % 360) + 360) % 360
        return when {
            m in 45..134 -> 90
            m in 135..224 -> 180
            m in 225..314 -> 270
            else -> 0
        }
    }
}

data class BlueprintSummaryUpdate(
    val componentCount: Int,
    val wireCount: Int,
    val roomCount: Int,
    val totalWatts: Double
)
