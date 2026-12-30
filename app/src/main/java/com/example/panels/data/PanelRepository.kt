package com.example.panels.data

import com.example.panels.model.ElectricalPanel
import com.example.panels.model.PanelComponent
import com.example.panels.model.PanelConnection
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Stores panel designs in users/{uid}/panels.
 * The authenticated UID is always taken from FirebaseAuth, never from caller input.
 */
class PanelRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private fun uid(): String = auth.currentUser?.uid
        ?.takeIf { it.isNotBlank() }
        ?: throw IllegalStateException("Debes iniciar sesión para acceder a tus tableros.")

    private fun panels(userId: String) =
        db.collection("users").document(userId).collection("panels")

    private fun components(userId: String, panelId: String) =
        panels(userId).document(panelId).collection("components")

    private fun connections(userId: String, panelId: String) =
        panels(userId).document(panelId).collection("connections")

    fun observePanels(): Flow<List<ElectricalPanel>> {
        val userId = uid()
        return panels(userId).snapshots().map { snapshot ->
            snapshot.toObjects(ElectricalPanel::class.java)
                .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
        }
    }

    fun observePanel(panelId: String): Flow<ElectricalPanel?> {
        require(panelId.isNotBlank())
        val userId = uid()
        return panels(userId).document(panelId).snapshots().map { snapshot ->
            snapshot.toObject(ElectricalPanel::class.java)
        }
    }

    fun observeComponents(panelId: String): Flow<List<PanelComponent>> {
        require(panelId.isNotBlank())
        val userId = uid()
        return components(userId, panelId).snapshots().map { it.toObjects(PanelComponent::class.java) }
    }

    fun observeConnections(panelId: String): Flow<List<PanelConnection>> {
        require(panelId.isNotBlank())
        val userId = uid()
        return connections(userId, panelId).snapshots().map { it.toObjects(PanelConnection::class.java) }
    }

    suspend fun createPanel(
        name: String,
        description: String = "",
        kind: String,
        linkedBlueprintId: String = "",
        widthMm: Double = 600.0,
        heightMm: Double = 800.0,
        depthMm: Double = 250.0
    ): Result<String> = runCatching {
        val userId = uid()
        val cleanName = name.trim().take(100)
        require(cleanName.isNotEmpty()) { "El nombre del tablero es obligatorio." }
        require(kind in setOf("GENERAL", "MOTOR_SINGLE_PHASE", "MOTOR_THREE_PHASE", "STAR_DELTA", "CUSTOM")) {
            "El tipo de tablero no es válido."
        }
        require(widthMm.isFinite() && heightMm.isFinite() && depthMm.isFinite() &&
            widthMm in 100.0..3000.0 && heightMm in 100.0..3000.0 && depthMm in 50.0..1500.0) {
            "Las dimensiones del gabinete están fuera de los límites permitidos."
        }
        val cleanLinkedBlueprintId = linkedBlueprintId.trim().take(128)
        val ref = panels(userId).document()
        ref.set(
            mapOf(
                "userId" to userId,
                "name" to cleanName,
                "description" to description.trim().take(500),
                "kind" to kind,
                "linkedBlueprintId" to cleanLinkedBlueprintId,
                "enclosureWidthMm" to widthMm,
                "enclosureHeightMm" to heightMm,
                "enclosureDepthMm" to depthMm,
                "viewMode" to "CAD",
                "componentCount" to 0L,
                "connectionCount" to 0L,
                "schemaVersion" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        ref.id
    }

    suspend fun saveComponent(panelId: String, component: PanelComponent): Result<String> = runCatching {
        val userId = uid()
        require(panelId.isNotBlank())
        require(component.id.isBlank() || component.id.matches(Regex("^[A-Za-z0-9_-]{1,128}$")))
        require(component.name.isNotBlank() && component.name.length <= 100)
        require(component.xMm.isFinite() && component.yMm.isFinite() && component.zMm.isFinite())
        require(component.rotationXDeg.isFinite() && component.rotationYDeg.isFinite() && component.rotationZDeg.isFinite())
        require(component.widthMm.isFinite() && component.heightMm.isFinite() && component.depthMm.isFinite())
        require(component.xMm in 0.0..3000.0 && component.yMm in 0.0..3000.0 && component.zMm in 0.0..1500.0)
        require(component.widthMm in 1.0..1000.0 && component.heightMm in 1.0..2000.0 && component.depthMm in 1.0..1000.0)
        require(component.terminalIds.size <= 64 && component.terminalIds.all { it.isNotBlank() && it.length <= 64 })
        require(component.datasheetUrl.length <= 500)
        require(component.datasheetUrl.isBlank() ||
            component.datasheetUrl.startsWith("https://www.se.com/") ||
            component.datasheetUrl.startsWith("https://se.com/"))
        val isNew = component.id.isBlank()
        val ref = if (isNew) components(userId, panelId).document()
            else components(userId, panelId).document(component.id)
        val panelRef = panels(userId).document(panelId)
        val batch = db.batch()
        val componentData = component.toMap(userId)
        if (isNew) {
            batch.set(ref, componentData + mapOf(
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ))
        } else {
            batch.update(ref, componentData + ("updatedAt" to FieldValue.serverTimestamp()))
        }
        val panelUpdate = mutableMapOf<String, Any>(
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isNew) panelUpdate["componentCount"] = FieldValue.increment(1L)
        batch.update(panelRef, panelUpdate)
        batch.commit().await()
        ref.id
    }

    suspend fun saveConnection(panelId: String, connection: PanelConnection): Result<String> = runCatching {
        val userId = uid()
        require(panelId.isNotBlank())
        require(connection.id.isBlank() || connection.id.matches(Regex("^[A-Za-z0-9_-]{1,128}$")))
        require(connection.fromComponentId.isNotBlank() && connection.toComponentId.isNotBlank())
        require(connection.fromTerminalId.isNotBlank() && connection.fromTerminalId.length <= 64)
        require(connection.toTerminalId.isNotBlank() && connection.toTerminalId.length <= 64)
        require(connection.fromComponentId != connection.toComponentId ||
            connection.fromTerminalId != connection.toTerminalId)
        require(connection.circuitKind in setOf("POWER", "CONTROL", "PROTECTION", "GROUND", "AUXILIARY"))
        require(connection.conductorColor.matches(Regex("^#[0-9A-Fa-f]{6}$")))
        require(connection.conductorSectionMm2.isFinite() &&
            connection.conductorSectionMm2 > 0.0 && connection.conductorSectionMm2 <= 240.0)
        require(connection.routePoints.size <= 200 && connection.routePoints.all { point ->
            point.isNotEmpty() && point.keys.all { it in setOf("x", "y", "z") } &&
                point.values.all { it.isFinite() }
        })
        val isNew = connection.id.isBlank()
        val ref = if (isNew) connections(userId, panelId).document()
            else connections(userId, panelId).document(connection.id)
        val panelRef = panels(userId).document(panelId)
        val batch = db.batch()
        val connectionData = connection.toMap(userId)
        if (isNew) {
            batch.set(ref, connectionData + mapOf(
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ))
        } else {
            batch.update(ref, connectionData + ("updatedAt" to FieldValue.serverTimestamp()))
        }
        val panelUpdate = mutableMapOf<String, Any>(
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isNew) panelUpdate["connectionCount"] = FieldValue.increment(1L)
        batch.update(panelRef, panelUpdate)
        batch.commit().await()
        ref.id
    }

    suspend fun updateViewMode(panelId: String, mode: String): Result<Unit> = runCatching {
        require(mode == "CAD" || mode == "REALISTIC")
        val userId = uid()
        panels(userId).document(panelId).update(
            mapOf("viewMode" to mode, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
    }

    suspend fun updateEnclosure(
        panelId: String,
        widthMm: Double,
        heightMm: Double,
        depthMm: Double
    ): Result<Unit> = runCatching {
        require(panelId.isNotBlank())
        require(widthMm.isFinite() && widthMm in 100.0..3000.0)
        require(heightMm.isFinite() && heightMm in 100.0..3000.0)
        require(depthMm.isFinite() && depthMm in 50.0..1500.0)
        val userId = uid()
        panels(userId).document(panelId).update(
            mapOf(
                "enclosureWidthMm" to widthMm,
                "enclosureHeightMm" to heightMm,
                "enclosureDepthMm" to depthMm,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deleteConnection(panelId: String, connectionId: String): Result<Unit> = runCatching {
        require(panelId.isNotBlank() && connectionId.isNotBlank())
        val userId = uid()
        val connectionRef = connections(userId, panelId).document(connectionId)
        val panelRef = panels(userId).document(panelId)
        require(connectionRef.get().await().exists()) { "La conexión ya no existe." }

        db.batch().apply {
            delete(connectionRef)
            update(
                panelRef,
                mapOf(
                    "connectionCount" to FieldValue.increment(-1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.commit().await()
    }

    suspend fun deleteComponent(panelId: String, componentId: String): Result<Unit> = runCatching {
        require(panelId.isNotBlank() && componentId.isNotBlank())
        val userId = uid()
        val componentRef = components(userId, panelId).document(componentId)
        val panelRef = panels(userId).document(panelId)
        require(componentRef.get().await().exists()) { "El componente ya no existe." }

        // Remove every connection that references this component so the panel
        // cannot retain dangling terminal links after a device is deleted.
        val connectionCollection = connections(userId, panelId)
        val outgoing = connectionCollection.whereEqualTo("fromComponentId", componentId).get().await()
        val incoming = connectionCollection.whereEqualTo("toComponentId", componentId).get().await()
        val relatedConnections = (outgoing.documents + incoming.documents).distinctBy { it.id }
        require(relatedConnections.size <= 498) {
            "El componente tiene demasiadas conexiones para eliminarlo en una sola operación."
        }

        val batch = db.batch()
        relatedConnections.forEach { batch.delete(it.reference) }
        batch.delete(componentRef)
        batch.update(
            panelRef,
            mapOf(
                "componentCount" to FieldValue.increment(-1L),
                "connectionCount" to FieldValue.increment(-relatedConnections.size.toLong()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    private fun PanelComponent.toMap(userId: String): Map<String, Any> = mapOf(
        "userId" to userId, "catalogId" to catalogId.take(80), "category" to category.take(40),
        "name" to name.trim().take(100), "manufacturer" to manufacturer.take(80),
        "model" to model.take(80), "asset3d" to asset3d.take(300),
        "datasheetUrl" to datasheetUrl.take(500), "dataVerified" to dataVerified,
        "xMm" to xMm, "yMm" to yMm, "zMm" to zMm,
        "rotationXDeg" to rotationXDeg, "rotationYDeg" to rotationYDeg, "rotationZDeg" to rotationZDeg,
        "widthMm" to widthMm, "heightMm" to heightMm, "depthMm" to depthMm,
        "terminalIds" to terminalIds.take(64)
    )

    private fun PanelConnection.toMap(userId: String): Map<String, Any> = mapOf(
        "userId" to userId, "fromComponentId" to fromComponentId.take(128),
        "fromTerminalId" to fromTerminalId.take(64), "toComponentId" to toComponentId.take(128),
        "toTerminalId" to toTerminalId.take(64), "circuitKind" to circuitKind.take(40),
        "conductorColor" to conductorColor.take(16), "conductorSectionMm2" to conductorSectionMm2,
        "routePoints" to routePoints.take(200)
    )
}
