package com.example.data.kh

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.friendlyFirestoreMessage
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class PortalRepository(context: Context) {

    private val databaseId: String = context.getString(R.string.portal_firestore_database_id)
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(databaseId)

    private fun currentUid(): String? = Firebase.auth.currentUser?.uid
    private fun currentEmail(): String = Firebase.auth.currentUser?.email.orEmpty()

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "-").take(120).ifBlank { UUID.randomUUID().toString() }

    private fun <T> Flow<T>.guardFirestore(op: OperationType, path: String, onError: (String) -> Unit): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (error is CancellationException && fsError == null) throw error
            handleFirestoreError(fsError ?: error, op, path)
            onError(friendlyFirestoreMessage(fsError ?: error))
        }

    suspend fun checkIsAdmin(uid: String): Boolean {
        return try {
            val snap = db.collection("admins").document(uid).get().await()
            snap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/$uid")
            false
        }
    }

    fun observeClients(onError: (String) -> Unit): Flow<List<KhClientAccount>> =
        db.collection("clients")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(KhClientAccount::class.java) } }
            .guardFirestore(OperationType.LIST, "clients", onError)

    fun observeAccessRequests(onError: (String) -> Unit): Flow<List<KhAccessRequest>> =
        db.collection("accessRequests")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(KhAccessRequest::class.java) } }
            .guardFirestore(OperationType.LIST, "accessRequests", onError)

    fun observeServiceRequests(onError: (String) -> Unit): Flow<List<KhServiceRequest>> =
        db.collection("serviceRequests")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(KhServiceRequest::class.java) } }
            .guardFirestore(OperationType.LIST, "serviceRequests", onError)

    fun observeProjects(onError: (String) -> Unit): Flow<List<KhProject>> =
        db.collection("projects")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(KhProject::class.java) } }
            .guardFirestore(OperationType.LIST, "projects", onError)

    fun observeMilestones(projectId: String, onError: (String) -> Unit): Flow<List<KhMilestone>> =
        db.collection("projects").document(projectId).collection("milestones")
            .orderBy("order", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(KhMilestone::class.java) } }
            .guardFirestore(OperationType.LIST, "projects/$projectId/milestones", onError)

    fun observeDocuments(projectId: String, onError: (String) -> Unit): Flow<List<KhProjectDocument>> =
        db.collection("projects").document(projectId).collection("documents")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(KhProjectDocument::class.java) } }
            .guardFirestore(OperationType.LIST, "projects/$projectId/documents", onError)

    fun observeMessages(projectId: String, onError: (String) -> Unit): Flow<List<KhProjectMessage>> =
        db.collection("projects").document(projectId).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(KhProjectMessage::class.java) } }
            .guardFirestore(OperationType.LIST, "projects/$projectId/messages", onError)

    fun observeContracts(onError: (String) -> Unit): Flow<List<KhServiceContract>> =
        db.collection("contracts")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap -> snap.documents.mapNotNull { it.toObject(KhServiceContract::class.java) } }
            .guardFirestore(OperationType.LIST, "contracts", onError)

    fun observeContractorSettings(onError: (String) -> Unit): Flow<KhContractorSettings> =
        db.collection("settings").document("contractor")
            .snapshots()
            .map { snap ->
                snap.toObject(KhContractorSettings::class.java) ?: KhContractorSettings()
            }
            .guardFirestore(OperationType.GET, "settings/contractor", onError)

    suspend fun approveAccessRequest(request: KhAccessRequest): Result<Unit> = runCatching {
        val uid = currentUid() ?: error("Usuário não autenticado.")
        val emailKey = request.email.trim().lowercase()
        val clientDocId = sanitizeId(request.applicantUid.ifBlank { emailKey.replace("@", "_at_").replace(".", "_") })
        val batch = db.batch()
        val reqRef = db.collection("accessRequests").document(request.id)
        val clientRef = db.collection("clients").document(clientDocId)

        batch.update(
            reqRef,
            mapOf(
                "status" to "aprovada",
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.set(
            clientRef,
            mapOf(
                "uid" to request.applicantUid,
                "email" to emailKey,
                "displayName" to request.displayName.ifBlank { emailKey },
                "phone" to request.phone,
                "city" to request.city,
                "notes" to request.message,
                "authMethod" to "google",
                "status" to "aprovado",
                "approvedBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
        )
        batch.commit().await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "accessRequests/${request.id}")
    }

    suspend fun declineAccessRequest(requestId: String, notes: String = ""): Result<Unit> = runCatching {
        val payload = mapOf(
            "status" to "recusada",
            "adminNotes" to notes.trim(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        db.collection("accessRequests").document(requestId).update(payload).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.UPDATE, "accessRequests/$requestId")
    }

    suspend fun updateServiceRequestStatus(requestId: String, status: String): Result<Unit> = runCatching {
        db.collection("serviceRequests").document(requestId).update(
            mapOf(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.UPDATE, "serviceRequests/$requestId")
    }

    suspend fun convertServiceRequestToProject(request: KhServiceRequest): Result<String> = runCatching {
        val uid = currentUid() ?: error("Usuário não autenticado.")
        val projectId = UUID.randomUUID().toString()
        val code = "KH-${(System.currentTimeMillis() % 10000).toString().padStart(4, '0')}"
        val batch = db.batch()
        val projectRef = db.collection("projects").document(projectId)
        val reqRef = db.collection("serviceRequests").document(request.id)

        batch.set(
            projectRef,
            mapOf(
                "code" to code,
                "title" to "${KhLabels.serviceType(request.serviceType)} — ${request.clientName.ifBlank { request.clientEmail }}",
                "serviceType" to request.serviceType,
                "status" to "em_analise",
                "progress" to 5L,
                "clientEmail" to request.clientEmail.trim().lowercase(),
                "clientUid" to request.clientUid,
                "clientName" to request.clientName,
                "clientPhone" to request.phone,
                "propertyAddress" to request.propertyAddress,
                "city" to request.city,
                "areaSqm" to 0.0,
                "artNumber" to "",
                "protocolNumber" to "",
                "summary" to request.description,
                "nextStep" to "Realizar levantamento técnico e alinhar escopo.",
                "estimatedDelivery" to "",
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.update(
            reqRef,
            mapOf(
                "status" to "convertida",
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
        batch.commit().await()
        projectId
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "serviceRequests/${request.id}")
    }

    suspend fun createProject(
        title: String,
        serviceType: String,
        clientName: String,
        clientEmail: String,
        clientPhone: String,
        propertyAddress: String,
        city: String,
        areaSqm: Double,
        summary: String,
    ): Result<String> = runCatching {
        val uid = currentUid() ?: error("Usuário não autenticado.")
        val projectId = UUID.randomUUID().toString()
        val code = "KH-${(System.currentTimeMillis() % 10000).toString().padStart(4, '0')}"
        db.collection("projects").document(projectId).set(
            mapOf(
                "code" to code,
                "title" to title.trim(),
                "serviceType" to serviceType,
                "status" to "em_analise",
                "progress" to 0L,
                "clientEmail" to clientEmail.trim().lowercase(),
                "clientUid" to "",
                "clientName" to clientName.trim(),
                "clientPhone" to clientPhone.trim(),
                "propertyAddress" to propertyAddress.trim(),
                "city" to city.trim().ifBlank { "Umuarama - PR" },
                "areaSqm" to areaSqm,
                "artNumber" to "",
                "protocolNumber" to "",
                "summary" to summary.trim(),
                "nextStep" to "Alinhamento inicial e visita técnica.",
                "estimatedDelivery" to "",
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        projectId
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.CREATE, "projects")
    }

    suspend fun updateProjectStatusAndProgress(
        projectId: String,
        status: String,
        progress: Long,
        nextStep: String,
    ): Result<Unit> = runCatching {
        db.collection("projects").document(projectId).update(
            mapOf(
                "status" to status,
                "progress" to progress.coerceIn(0L, 100L),
                "nextStep" to nextStep.trim(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.UPDATE, "projects/$projectId")
    }

    suspend fun addMilestone(
        project: KhProject,
        title: String,
        dueDate: String,
        order: Long,
    ): Result<Unit> = runCatching {
        val mId = UUID.randomUUID().toString()
        db.collection("projects").document(project.id).collection("milestones").document(mId).set(
            mapOf(
                "projectId" to project.id,
                "clientEmail" to project.clientEmail,
                "title" to title.trim(),
                "description" to "",
                "order" to order,
                "status" to "pendente",
                "dueDate" to dueDate.trim(),
                "completedDate" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.CREATE, "projects/${project.id}/milestones")
    }

    suspend fun toggleMilestoneStatus(projectId: String, milestone: KhMilestone): Result<Unit> = runCatching {
        val next = if (milestone.status == "concluido") "pendente" else "concluido"
        db.collection("projects").document(projectId).collection("milestones").document(milestone.id).update(
            mapOf(
                "status" to next,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.UPDATE, "projects/$projectId/milestones/${milestone.id}")
    }

    suspend fun sendProjectMessage(project: KhProject, text: String): Result<Unit> = runCatching {
        val uid = currentUid() ?: error("Usuário não autenticado.")
        val msgId = UUID.randomUUID().toString()
        db.collection("projects").document(project.id).collection("messages").document(msgId).set(
            mapOf(
                "projectId" to project.id,
                "clientEmail" to project.clientEmail,
                "senderRole" to "admin",
                "senderName" to (Firebase.auth.currentUser?.displayName ?: "Kaio Henrique"),
                "senderUid" to uid,
                "text" to text.trim(),
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.CREATE, "projects/${project.id}/messages")
    }

    suspend fun saveContract(contract: KhServiceContract): Result<String> = runCatching {
        val docId = contract.id.ifBlank { UUID.randomUUID().toString() }
        val isNew = contract.id.isBlank()
        val payload = mutableMapOf<String, Any>(
            "code" to contract.code.ifBlank { "CT-${(System.currentTimeMillis() % 10000).toString().padStart(4, '0')}" },
            "serviceType" to contract.serviceType,
            "title" to contract.title.trim(),
            "status" to contract.status,
            "projectId" to contract.projectId,
            "clientEmail" to contract.clientEmail.trim().lowercase(),
            "clientName" to contract.clientName.trim(),
            "totalValue" to contract.totalValue,
            "paymentSummary" to contract.paymentSummary.trim(),
            "propertyAddress" to contract.propertyAddress.trim(),
            "renderedText" to contract.renderedText,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (isNew) {
            payload["createdAt"] = FieldValue.serverTimestamp()
            db.collection("contracts").document(docId).set(payload).await()
        } else {
            db.collection("contracts").document(docId).set(payload, SetOptions.merge()).await()
        }
        docId
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "contracts")
    }

    suspend fun updateContractorSettings(settings: KhContractorSettings): Result<Unit> = runCatching {
        db.collection("settings").document("contractor").set(
            mapOf(
                "fullName" to settings.fullName.trim(),
                "companyName" to settings.companyName.trim(),
                "creaNumber" to settings.creaNumber.trim(),
                "cityState" to settings.cityState.trim(),
                "phone" to settings.phone.trim(),
                "email" to settings.email.trim().ifBlank { currentEmail() },
                "cpfCnpj" to settings.cpfCnpj.trim(),
                "address" to settings.address.trim(),
            ),
            SetOptions.merge(),
        ).await()
        Unit
    }.onFailure { e ->
        if (e is CancellationException) throw e
        handleFirestoreError(e, OperationType.WRITE, "settings/contractor")
    }
}
