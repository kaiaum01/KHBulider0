package com.example.ui.kh

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.data.ProjectTakeoff
import com.example.data.kh.KhAccessRequest
import com.example.data.kh.KhAgendaEvent
import com.example.data.kh.KhClientAccount
import com.example.data.kh.KhContractorSettings
import com.example.data.kh.KhDeliveryItem
import com.example.data.kh.KhInstallment
import com.example.data.kh.KhMilestone
import com.example.data.kh.KhProject
import com.example.data.kh.KhProjectDocument
import com.example.data.kh.KhProjectMessage
import com.example.data.kh.KhProposal
import com.example.data.kh.KhProposalLine
import com.example.data.kh.KhServiceContract
import com.example.data.kh.KhServiceRequest
import com.example.data.kh.KhVisitReport
import com.example.data.kh.KhWork
import com.example.data.kh.PortalRepository
import com.example.data.kh.WorkspaceRepository
import com.example.data.model.RoomProject
import com.example.firebase.NetworkMonitor
import com.example.firebase.friendlyFirestoreMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

class KhWorkspaceViewModel(
    application: Application,
    val userId: String,
) : ViewModel() {

    private val appContext = application.applicationContext
    private val portalRepo = PortalRepository(application)
    private val workspaceRepo = WorkspaceRepository(application, userId)

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _portalError = MutableStateFlow<String?>(null)
    val portalError: StateFlow<String?> = _portalError.asStateFlow()

    private val _isAdminVerified = MutableStateFlow<Boolean?>(null)
    val isAdminVerified: StateFlow<Boolean?> = _isAdminVerified.asStateFlow()

    val isOnline: StateFlow<Boolean> = NetworkMonitor.observeIsOnline(application)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    // Portal (site) real-time streams
    val clients: StateFlow<List<KhClientAccount>> = portalRepo
        .observeClients { _portalError.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val accessRequests: StateFlow<List<KhAccessRequest>> = portalRepo
        .observeAccessRequests { _portalError.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val serviceRequests: StateFlow<List<KhServiceRequest>> = portalRepo
        .observeServiceRequests { _portalError.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val projects: StateFlow<List<KhProject>> = portalRepo
        .observeProjects { _portalError.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val contracts: StateFlow<List<KhServiceContract>> = portalRepo
        .observeContracts { _portalError.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val contractorSettings: StateFlow<KhContractorSettings> = portalRepo
        .observeContractorSettings { /* ignore subtle permission issues for settings fallback */ }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), KhContractorSettings())

    // Workspace (Android app) real-time streams
    val works: StateFlow<List<KhWork>> = workspaceRepo
        .observeWorks { _toastMessage.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val proposals: StateFlow<List<KhProposal>> = workspaceRepo
        .observeProposals { _toastMessage.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val installments: StateFlow<List<KhInstallment>> = workspaceRepo
        .observeInstallments { _toastMessage.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val agendaEvents: StateFlow<List<KhAgendaEvent>> = workspaceRepo
        .observeAgendaEvents { _toastMessage.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val visitReports: StateFlow<List<KhVisitReport>> = workspaceRepo
        .observeVisitReports { _toastMessage.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val deliveryItems: StateFlow<List<KhDeliveryItem>> = workspaceRepo
        .observeDeliveryItems { _toastMessage.value = it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Selected project subcollections
    private val _selectedMilestones = MutableStateFlow<List<KhMilestone>>(emptyList())
    val selectedMilestones: StateFlow<List<KhMilestone>> = _selectedMilestones.asStateFlow()

    private val _selectedDocuments = MutableStateFlow<List<KhProjectDocument>>(emptyList())
    val selectedDocuments: StateFlow<List<KhProjectDocument>> = _selectedDocuments.asStateFlow()

    private val _selectedMessages = MutableStateFlow<List<KhProjectMessage>>(emptyList())
    val selectedMessages: StateFlow<List<KhProjectMessage>> = _selectedMessages.asStateFlow()

    private var projectSubJobs: List<Job> = emptyList()

    init {
        viewModelScope.launch {
            _isAdminVerified.value = portalRepo.checkIsAdmin(userId)
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearPortalError() {
        _portalError.value = null
    }

    fun watchProjectDetails(projectId: String?) {
        projectSubJobs.forEach { it.cancel() }
        projectSubJobs = emptyList()
        if (projectId.isNullOrBlank()) {
            _selectedMilestones.value = emptyList()
            _selectedDocuments.value = emptyList()
            _selectedMessages.value = emptyList()
            return
        }
        val j1 = viewModelScope.launch {
            portalRepo.observeMilestones(projectId) { _toastMessage.value = it }
                .collect { _selectedMilestones.value = it }
        }
        val j2 = viewModelScope.launch {
            portalRepo.observeDocuments(projectId) { _toastMessage.value = it }
                .collect { _selectedDocuments.value = it }
        }
        val j3 = viewModelScope.launch {
            portalRepo.observeMessages(projectId) { _toastMessage.value = it }
                .collect { _selectedMessages.value = it }
        }
        projectSubJobs = listOf(j1, j2, j3)
    }

    // --- Portal mutations ---
    fun approveAccessRequest(req: KhAccessRequest) = viewModelScope.launch {
        portalRepo.approveAccessRequest(req)
            .onSuccess { _toastMessage.value = "Cliente ${req.displayName} aprovado." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun declineAccessRequest(reqId: String, notes: String = "") = viewModelScope.launch {
        portalRepo.declineAccessRequest(reqId, notes)
            .onSuccess { _toastMessage.value = "Solicitação recusada." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun convertServiceRequestToProject(req: KhServiceRequest) = viewModelScope.launch {
        portalRepo.convertServiceRequestToProject(req)
            .onSuccess { _toastMessage.value = "Solicitação convertida em projeto!" }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun archiveServiceRequest(reqId: String) = viewModelScope.launch {
        portalRepo.updateServiceRequestStatus(reqId, "arquivada")
            .onSuccess { _toastMessage.value = "Solicitação arquivada." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun createPortalProject(
        title: String,
        serviceType: String,
        clientName: String,
        clientEmail: String,
        clientPhone: String,
        propertyAddress: String,
        city: String,
        areaSqm: Double,
        summary: String,
    ) = viewModelScope.launch {
        portalRepo.createProject(title, serviceType, clientName, clientEmail, clientPhone, propertyAddress, city, areaSqm, summary)
            .onSuccess { _toastMessage.value = "Projeto criado e sincronizado com o site!" }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun updateProjectStatus(projectId: String, status: String, progress: Long, nextStep: String) = viewModelScope.launch {
        portalRepo.updateProjectStatusAndProgress(projectId, status, progress, nextStep)
            .onSuccess { _toastMessage.value = "Status do projeto atualizado." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun addMilestone(project: KhProject, title: String, dueDate: String) = viewModelScope.launch {
        val nextOrder = (_selectedMilestones.value.maxOfOrNull { it.order } ?: 0L) + 1L
        portalRepo.addMilestone(project, title, dueDate, nextOrder)
            .onSuccess { _toastMessage.value = "Etapa adicionada." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun toggleMilestone(projectId: String, milestone: KhMilestone) = viewModelScope.launch {
        portalRepo.toggleMilestoneStatus(projectId, milestone)
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun sendProjectMessage(project: KhProject, text: String) = viewModelScope.launch {
        if (text.isBlank()) return@launch
        portalRepo.sendProjectMessage(project, text)
            .onSuccess { _toastMessage.value = "Mensagem enviada ao cliente." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun saveContract(contract: KhServiceContract) = viewModelScope.launch {
        portalRepo.saveContract(contract)
            .onSuccess { _toastMessage.value = "Contrato salvo no portal." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun saveContractorSettings(settings: KhContractorSettings) = viewModelScope.launch {
        portalRepo.updateContractorSettings(settings)
            .onSuccess { _toastMessage.value = "Dados profissionais atualizados." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    // --- Workspace mutations ---
    fun saveWork(work: KhWork, isNew: Boolean) = viewModelScope.launch {
        workspaceRepo.saveWork(work, isNew)
            .onSuccess { _toastMessage.value = if (isNew) "Obra criada!" else "Obra atualizada." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun deleteWork(id: String) = viewModelScope.launch {
        workspaceRepo.deleteWork(id)
            .onSuccess { _toastMessage.value = "Obra excluída." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun saveProposal(proposal: KhProposal, isNew: Boolean) = viewModelScope.launch {
        workspaceRepo.saveProposal(proposal, isNew)
            .onSuccess { _toastMessage.value = if (isNew) "Proposta salva!" else "Proposta atualizada." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun deleteProposal(id: String) = viewModelScope.launch {
        workspaceRepo.deleteProposal(id)
            .onSuccess { _toastMessage.value = "Proposta excluída." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun saveInstallment(item: KhInstallment, isNew: Boolean) = viewModelScope.launch {
        workspaceRepo.saveInstallment(item, isNew)
            .onSuccess { _toastMessage.value = if (isNew) "Parcela registrada!" else "Parcela atualizada." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun deleteInstallment(id: String) = viewModelScope.launch {
        workspaceRepo.deleteInstallment(id)
            .onSuccess { _toastMessage.value = "Parcela removida." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun saveAgendaEvent(event: KhAgendaEvent, isNew: Boolean) = viewModelScope.launch {
        workspaceRepo.saveAgendaEvent(event, isNew)
            .onSuccess { _toastMessage.value = if (isNew) "Compromisso agendado!" else "Agenda atualizada." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun deleteAgendaEvent(id: String) = viewModelScope.launch {
        workspaceRepo.deleteAgendaEvent(id)
            .onSuccess { _toastMessage.value = "Compromisso removido." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun saveVisitReport(report: KhVisitReport, isNew: Boolean) = viewModelScope.launch {
        workspaceRepo.saveVisitReport(report, isNew)
            .onSuccess { _toastMessage.value = if (isNew) "Relatório salvo!" else "Relatório atualizado." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun deleteVisitReport(id: String) = viewModelScope.launch {
        workspaceRepo.deleteVisitReport(id)
            .onSuccess { _toastMessage.value = "Relatório excluído." }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun saveDeliveryItem(item: KhDeliveryItem, isNew: Boolean) = viewModelScope.launch {
        workspaceRepo.saveDeliveryItem(item, isNew)
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun deleteDeliveryItem(id: String) = viewModelScope.launch {
        workspaceRepo.deleteDeliveryItem(id)
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun seedDefaultDeliveryChecklist(projectTitle: String) = viewModelScope.launch {
        val defaults = listOf(
            "Documentação" to "ART registrada e quitada",
            "Documentação" to "Memorial descritivo assinado",
            "Pranchas" to "Plantas baixas, cortes e fachadas em PDF",
            "Pranchas" to "Arquivo editável DWG / 3D revisado",
            "Prefeitura" to "Protocolo de aprovação / alvará anexado",
            "Entrega" to "Recibo e termo de entrega ao cliente",
        )
        defaults.forEach { (cat, label) ->
            workspaceRepo.saveDeliveryItem(
                KhDeliveryItem(projectTitle = projectTitle, label = label, category = cat, done = false),
                isNew = true,
            )
        }
        _toastMessage.value = "Checklist padrão criado!"
    }

    /**
     * Integration Bridge: converts a KHBuilder 3D Room Takeoff directly into a cloud Proposal.
     */
    fun createProposalFromTakeoff(room: RoomProject, takeoff: ProjectTakeoff) = viewModelScope.launch {
        val items = mutableListOf<KhProposalLine>()
        if (takeoff.floorCost > 0f) {
            items += KhProposalLine(
                name = "Piso / Revestimento (${room.floorStyle.labelPt})",
                unit = "m²",
                qty = takeoff.floorAreaWithWasteSqM.toDouble(),
                unitPrice = room.budget.floorPricePerSqM.toDouble(),
            )
        }
        if (takeoff.wallPaintCost > 0f) {
            items += KhProposalLine(
                name = "Pintura interna (${room.wallStyle.labelPt} · ${takeoff.paintCans36L} galões)",
                unit = "m²",
                qty = takeoff.netWallAreaSqM.toDouble(),
                unitPrice = room.budget.wallPaintPricePerSqM.toDouble(),
            )
        }
        takeoff.openingLines.forEach { op ->
            items += KhProposalLine(
                name = "Esquadria — ${op.type.labelPt}",
                unit = "un",
                qty = op.quantity.toDouble(),
                unitPrice = op.unitPrice.toDouble(),
            )
        }
        takeoff.furnitureLines.filter { it.unitPrice > 0f }.forEach { f ->
            items += KhProposalLine(
                name = f.namePt,
                unit = "un",
                qty = f.quantity.toDouble(),
                unitPrice = f.unitPrice.toDouble(),
            )
        }
        if (items.isEmpty()) {
            items += KhProposalLine(
                name = "Projeto arquitetônico & modelagem 3D (${room.name})",
                unit = "vb",
                qty = 1.0,
                unitPrice = 0.0,
            )
        }
        val prefs = com.example.settings.AppPreferences.get(appContext)
        val bdi = prefs.defaultBdiPercent
        val subtotal = items.sumOf { it.subtotal }
        val total = subtotal * (1.0 + bdi / 100.0)
        val rawItems = items.map {
            mapOf<String, Any>(
                "name" to it.name,
                "unit" to it.unit,
                "qty" to it.qty,
                "unitPrice" to it.unitPrice,
            )
        }
        val proposal = KhProposal(
            title = "Proposta — ${room.name}",
            clientName = room.clientName,
            serviceType = "arquitetonico",
            status = "rascunho",
            bdiPercent = bdi,
            validityDays = prefs.defaultProposalValidityDays.toLong(),
            notes = "Gerada automaticamente a partir do quantitativo 3D KHBuilder (${String.format("%.1f", takeoff.floorAreaSqM)} m²).",
            items = rawItems,
            totalAmount = total,
        )
        workspaceRepo.saveProposal(proposal, isNew = true)
            .onSuccess { _toastMessage.value = "Proposta gerada em Ferramentas → Propostas!" }
            .onFailure { _toastMessage.value = friendlyFirestoreMessage(it) }
    }

    fun syncRoomToCloud(room: RoomProject, takeoff: ProjectTakeoff?, linkedProjectId: String = "") = viewModelScope.launch {
        val levels = room.resolvedLevels()
        workspaceRepo.syncRoom3DSummary(
            roomId = room.id.ifBlank { UUID.randomUUID().toString() },
            linkedProjectId = linkedProjectId,
            name = room.name,
            clientName = room.clientName,
            widthM = room.widthM.toDouble(),
            depthM = room.depthM.toDouble(),
            heightM = room.heightM.toDouble(),
            floorStyle = room.floorStyle.name,
            wallStyle = room.wallStyle.name,
            wallCount = levels.sumOf { it.walls.size },
            itemCount = levels.sumOf { it.items.size },
            estimatedTotalBrl = takeoff?.grandTotal?.toDouble() ?: 0.0,
            notes = room.notes,
        ).onSuccess {
            _toastMessage.value = "Resumo 3D salvo na nuvem."
        }.onFailure {
            _toastMessage.value = friendlyFirestoreMessage(it)
        }
    }

    companion object {
        fun factory(application: Application, userId: String): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                    return KhWorkspaceViewModel(application, userId) as T
                }
            }
    }
}
