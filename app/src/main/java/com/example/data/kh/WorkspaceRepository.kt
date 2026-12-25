package com.example.data.kh

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.friendlyFirestoreMessage
import com.example.firebase.handleFirestoreError
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class WorkspaceRepository(
    context: Context,
    private val userId: String,
) {
    private val databaseId: String = context.getString(R.string.firestore_database_id)
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)

    private fun userCol(name: String) = db.collection("users").document(userId).collection(name)

    private fun safeDocId(raw: String = ""): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "-").take(120)
        return cleaned.ifBlank { UUID.randomUUID().toString() }
    }

    private fun <T> Flow<T>.guard(op: OperationType, path: String, onError: (String) -> Unit): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (error is CancellationException && fsError == null) throw error
            handleFirestoreError(fsError ?: error, op, path)
            onError(friendlyFirestoreMessage(fsError ?: error))
        }

    // --- Works (Obras) ---
    fun observeWorks(onError: (String) -> Unit): Flow<List<KhWork>> =
        userCol("works")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { s -> s.documents.mapNotNull { it.toObject(KhWork::class.java) } }
            .guard(OperationType.LIST, "users/$userId/works", onError)

    suspend fun saveWork(work: KhWork, isNew: Boolean): Result<String> = runCatching {
        val id = if (isNew || work.id.isBlank()) safeDocId() else safeDocId(work.id)
        val fields = linkedMapOf<String, Any?>(
            "sourceProjectId" to work.sourceProjectId.take(128),
            "name" to work.name.trim().take(140),
            "clientName" to work.clientName.trim().take(140),
            "address" to work.address.trim().take(240),
            "manager" to work.manager.trim().take(120),
            "startDate" to work.startDate.trim().take(20),
            "endDate" to work.endDate.trim().take(20),
            "budget" to work.budget.coerceIn(0.0, 100_000_000.0),
            "tasks" to work.tasks.take(60),
            "logs" to work.logs.take(120),
            "costs" to work.costs.take(150),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value as Any }

        if (isNew || work.id.isBlank()) {
            val createMap = fields.toMutableMap().apply {
                put("userId", userId)
                put("createdAt", FieldValue.serverTimestamp())
            }
            userCol("works").document(id).set(createMap).await()
        } else {
            userCol("works").document(id).update(fields).await()
        }
        id
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, "users/$userId/works")
    }

    suspend fun deleteWork(workId: String): Result<Unit> = runCatching {
        userCol("works").document(safeDocId(workId)).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/works/$workId")
    }

    // --- Proposals (Propostas) ---
    fun observeProposals(onError: (String) -> Unit): Flow<List<KhProposal>> =
        userCol("proposals")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { s -> s.documents.mapNotNull { it.toObject(KhProposal::class.java) } }
            .guard(OperationType.LIST, "users/$userId/proposals", onError)

    suspend fun saveProposal(proposal: KhProposal, isNew: Boolean): Result<String> = runCatching {
        val id = if (isNew || proposal.id.isBlank()) safeDocId() else safeDocId(proposal.id)
        val fields = linkedMapOf<String, Any?>(
            "code" to proposal.code.ifBlank { "PROP-${(System.currentTimeMillis() % 10000).toString().padStart(4, '0')}" }.take(40),
            "title" to proposal.title.trim().take(160),
            "clientName" to proposal.clientName.trim().take(140),
            "clientContact" to proposal.clientContact.trim().take(120),
            "serviceType" to proposal.serviceType.take(80),
            "projectId" to proposal.projectId.take(128),
            "status" to proposal.status.takeIf { it in listOf("rascunho", "enviada", "aprovada", "recusada") }.orEmpty().ifBlank { "rascunho" },
            "bdiPercent" to proposal.bdiPercent.coerceIn(0.0, 200.0),
            "validityDays" to proposal.validityDays.coerceIn(1L, 365L),
            "notes" to proposal.notes.trim().take(2000),
            "items" to proposal.items.take(80),
            "totalAmount" to proposal.totalAmount.coerceIn(0.0, 100_000_000.0),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value as Any }

        if (isNew || proposal.id.isBlank()) {
            val createMap = fields.toMutableMap().apply {
                put("userId", userId)
                put("createdAt", FieldValue.serverTimestamp())
            }
            userCol("proposals").document(id).set(createMap).await()
        } else {
            userCol("proposals").document(id).update(fields).await()
        }
        id
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/proposals")
    }

    suspend fun deleteProposal(id: String): Result<Unit> = runCatching {
        userCol("proposals").document(safeDocId(id)).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/proposals/$id")
    }

    // --- Financeiro (Parcelas) ---
    fun observeInstallments(onError: (String) -> Unit): Flow<List<KhInstallment>> =
        userCol("installments")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { s -> s.documents.mapNotNull { it.toObject(KhInstallment::class.java) } }
            .guard(OperationType.LIST, "users/$userId/installments", onError)

    suspend fun saveInstallment(item: KhInstallment, isNew: Boolean): Result<String> = runCatching {
        val id = if (isNew || item.id.isBlank()) safeDocId() else safeDocId(item.id)
        val fields = linkedMapOf<String, Any?>(
            "title" to item.title.trim().take(160),
            "clientName" to item.clientName.trim().take(140),
            "projectId" to item.projectId.take(128),
            "amount" to item.amount.coerceIn(0.0, 100_000_000.0),
            "dueDate" to item.dueDate.trim().take(20),
            "paidDate" to item.paidDate.trim().take(20),
            "status" to if (item.status == "paga") "paga" else "pendente",
            "notes" to item.notes.trim().take(1000),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value as Any }

        if (isNew || item.id.isBlank()) {
            val createMap = fields.toMutableMap().apply {
                put("userId", userId)
                put("createdAt", FieldValue.serverTimestamp())
            }
            userCol("installments").document(id).set(createMap).await()
        } else {
            userCol("installments").document(id).update(fields).await()
        }
        id
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/installments")
    }

    suspend fun deleteInstallment(id: String): Result<Unit> = runCatching {
        userCol("installments").document(safeDocId(id)).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/installments/$id")
    }

    // --- Agenda ---
    fun observeAgendaEvents(onError: (String) -> Unit): Flow<List<KhAgendaEvent>> =
        userCol("agendaEvents")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { s -> s.documents.mapNotNull { it.toObject(KhAgendaEvent::class.java) } }
            .guard(OperationType.LIST, "users/$userId/agendaEvents", onError)

    suspend fun saveAgendaEvent(event: KhAgendaEvent, isNew: Boolean): Result<String> = runCatching {
        val id = if (isNew || event.id.isBlank()) safeDocId() else safeDocId(event.id)
        val validKind = event.kind.takeIf { it in listOf("visita", "prazo", "entrega", "reuniao") } ?: "visita"
        val fields = linkedMapOf<String, Any?>(
            "title" to event.title.trim().take(160),
            "kind" to validKind,
            "date" to event.date.trim().take(20),
            "time" to event.time.trim().take(16),
            "location" to event.location.trim().take(200),
            "clientName" to event.clientName.trim().take(140),
            "notes" to event.notes.trim().take(1000),
            "done" to event.done,
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value as Any }

        if (isNew || event.id.isBlank()) {
            val createMap = fields.toMutableMap().apply {
                put("userId", userId)
                put("createdAt", FieldValue.serverTimestamp())
            }
            userCol("agendaEvents").document(id).set(createMap).await()
        } else {
            userCol("agendaEvents").document(id).update(fields).await()
        }
        id
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/agendaEvents")
    }

    suspend fun deleteAgendaEvent(id: String): Result<Unit> = runCatching {
        userCol("agendaEvents").document(safeDocId(id)).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/agendaEvents/$id")
    }

    // --- Relatórios de Visita Técnica ---
    fun observeVisitReports(onError: (String) -> Unit): Flow<List<KhVisitReport>> =
        userCol("visitReports")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { s -> s.documents.mapNotNull { it.toObject(KhVisitReport::class.java) } }
            .guard(OperationType.LIST, "users/$userId/visitReports", onError)

    suspend fun saveVisitReport(report: KhVisitReport, isNew: Boolean): Result<String> = runCatching {
        val id = if (isNew || report.id.isBlank()) safeDocId() else safeDocId(report.id)
        val fields = linkedMapOf<String, Any?>(
            "title" to report.title.trim().take(160),
            "clientName" to report.clientName.trim().take(140),
            "address" to report.address.trim().take(240),
            "visitDate" to report.visitDate.trim().take(20),
            "weather" to report.weather.trim().take(60),
            "summary" to report.summary.trim().take(4000),
            "recommendations" to report.recommendations.trim().take(4000),
            "findings" to report.findings.take(60),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value as Any }

        if (isNew || report.id.isBlank()) {
            val createMap = fields.toMutableMap().apply {
                put("userId", userId)
                put("createdAt", FieldValue.serverTimestamp())
            }
            userCol("visitReports").document(id).set(createMap).await()
        } else {
            userCol("visitReports").document(id).update(fields).await()
        }
        id
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/visitReports")
    }

    suspend fun deleteVisitReport(id: String): Result<Unit> = runCatching {
        userCol("visitReports").document(safeDocId(id)).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/visitReports/$id")
    }

    // --- Delivery Checklist (Pacote de Entrega) ---
    fun observeDeliveryItems(onError: (String) -> Unit): Flow<List<KhDeliveryItem>> =
        userCol("deliveryChecklist")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { s -> s.documents.mapNotNull { it.toObject(KhDeliveryItem::class.java) } }
            .guard(OperationType.LIST, "users/$userId/deliveryChecklist", onError)

    suspend fun saveDeliveryItem(item: KhDeliveryItem, isNew: Boolean): Result<String> = runCatching {
        val id = if (isNew || item.id.isBlank()) safeDocId() else safeDocId(item.id)
        val fields = linkedMapOf<String, Any?>(
            "projectTitle" to item.projectTitle.trim().take(160),
            "label" to item.label.trim().take(200),
            "category" to item.category.trim().take(60),
            "done" to item.done,
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { it.value as Any }

        if (isNew || item.id.isBlank()) {
            val createMap = fields.toMutableMap().apply {
                put("userId", userId)
                put("createdAt", FieldValue.serverTimestamp())
            }
            userCol("deliveryChecklist").document(id).set(createMap).await()
        } else {
            userCol("deliveryChecklist").document(id).update(fields).await()
        }
        id
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/deliveryChecklist")
    }

    suspend fun deleteDeliveryItem(id: String): Result<Unit> = runCatching {
        userCol("deliveryChecklist").document(safeDocId(id)).delete().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.DELETE, "users/$userId/deliveryChecklist/$id")
    }

    // --- Cloud metadata sync for KHBuilder 3D Rooms ---
    suspend fun syncRoom3DSummary(
        roomId: String,
        linkedProjectId: String,
        name: String,
        clientName: String,
        widthM: Double,
        depthM: Double,
        heightM: Double,
        floorStyle: String,
        wallStyle: String,
        wallCount: Int,
        itemCount: Int,
        estimatedTotalBrl: Double,
        notes: String,
    ): Result<Unit> = runCatching {
        val docId = safeDocId(roomId)
        val docRef = userCol("rooms3d").document(docId)
        val exists = docRef.get().await().exists()
        val base = linkedMapOf<String, Any>(
            "linkedProjectId" to linkedProjectId.take(128),
            "name" to name.trim().take(140).ifBlank { "Ambiente 3D" },
            "clientName" to clientName.trim().take(140),
            "widthM" to widthM.coerceIn(1.0, 50.0),
            "depthM" to depthM.coerceIn(1.0, 50.0),
            "heightM" to heightM.coerceIn(1.0, 12.0),
            "floorStyle" to floorStyle.take(40),
            "wallStyle" to wallStyle.take(40),
            "wallCount" to wallCount.coerceIn(0, 500),
            "itemCount" to itemCount.coerceIn(0, 500),
            "estimatedTotalBrl" to estimatedTotalBrl.coerceAtLeast(0.0),
            "notes" to notes.trim().take(2000),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!exists) {
            base["userId"] = userId
            base["createdAt"] = FieldValue.serverTimestamp()
            docRef.set(base).await()
        } else {
            docRef.update(base).await()
        }
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/rooms3d/$roomId")
    }
}
