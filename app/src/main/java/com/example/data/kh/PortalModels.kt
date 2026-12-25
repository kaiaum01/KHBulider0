package com.example.data.kh

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

object KhLabels {
    fun serviceType(raw: String): String = when (raw) {
        "regularizacao" -> "Regularização de Imóvel"
        "arquitetonico" -> "Projeto Arquitetônico"
        "laudo_vistoria" -> "Laudo Técnico & Vistoria"
        "complementares" -> "Projetos Complementares"
        "acompanhamento" -> "Acompanhamento de Obra"
        else -> raw.ifBlank { "Serviço" }
    }

    fun projectStatus(raw: String): String = when (raw) {
        "em_analise" -> "Em análise"
        "em_andamento" -> "Em andamento"
        "aguardando_cliente" -> "Aguardando cliente"
        "aguardando_prefeitura" -> "Aguardando prefeitura"
        "concluido" -> "Concluído"
        else -> raw.ifBlank { "Em análise" }
    }

    fun milestoneStatus(raw: String): String = when (raw) {
        "pendente" -> "Pendente"
        "em_andamento" -> "Em andamento"
        "concluido" -> "Concluído"
        else -> raw.ifBlank { "Pendente" }
    }

    fun requestStatus(raw: String): String = when (raw) {
        "recebida" -> "Recebida"
        "em_analise" -> "Em análise"
        "convertida" -> "Convertida"
        "arquivada" -> "Arquivada"
        else -> raw.ifBlank { "Recebida" }
    }

    fun accessStatus(raw: String): String = when (raw) {
        "pendente" -> "Pendente"
        "aprovada" -> "Aprovada"
        "recusada" -> "Recusada"
        else -> raw.ifBlank { "Pendente" }
    }

    fun documentCategory(raw: String): String = when (raw) {
        "planta" -> "Planta"
        "art" -> "ART"
        "memorial" -> "Memorial"
        "laudo" -> "Laudo"
        "prefeitura" -> "Prefeitura"
        "documento_cliente" -> "Doc. Cliente"
        else -> raw.ifBlank { "Documento" }
    }

    fun contractStatus(raw: String): String = when (raw) {
        "rascunho" -> "Rascunho"
        "aguardando_assinatura" -> "Aguard. assinatura"
        "assinado" -> "Assinado"
        "encerrado" -> "Encerrado"
        "cancelado" -> "Cancelado"
        else -> raw.ifBlank { "Rascunho" }
    }

    val allServiceTypes = listOf(
        "regularizacao",
        "arquitetonico",
        "laudo_vistoria",
        "complementares",
        "acompanhamento",
    )

    val allProjectStatuses = listOf(
        "em_analise",
        "em_andamento",
        "aguardando_cliente",
        "aguardando_prefeitura",
        "concluido",
    )
}

@Keep
@IgnoreExtraProperties
data class KhClientAccount(
    @DocumentId val id: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val phone: String = "",
    val city: String = "",
    val notes: String = "",
    val authMethod: String = "google",
    val status: String = "aprovado",
    val approvedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KhAccessRequest(
    @DocumentId val id: String = "",
    val applicantUid: String = "",
    val email: String = "",
    val displayName: String = "",
    val phone: String = "",
    val city: String = "",
    val serviceInterest: String = "arquitetonico",
    val message: String = "",
    val status: String = "pendente",
    val adminNotes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KhServiceRequest(
    @DocumentId val id: String = "",
    val clientUid: String = "",
    val clientEmail: String = "",
    val clientName: String = "",
    val phone: String = "",
    val city: String = "",
    val serviceType: String = "arquitetonico",
    val propertyAddress: String = "",
    val description: String = "",
    val status: String = "recebida",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KhProject(
    @DocumentId val id: String = "",
    val code: String = "",
    val title: String = "",
    val serviceType: String = "arquitetonico",
    val status: String = "em_analise",
    val progress: Long = 0L,
    val clientEmail: String = "",
    val clientUid: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val propertyAddress: String = "",
    val city: String = "",
    val areaSqm: Double = 0.0,
    val artNumber: String = "",
    val protocolNumber: String = "",
    val summary: String = "",
    val nextStep: String = "",
    val estimatedDelivery: String = "",
    val createdBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KhMilestone(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val clientEmail: String = "",
    val title: String = "",
    val description: String = "",
    val order: Long = 0L,
    val status: String = "pendente",
    val dueDate: String = "",
    val completedDate: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KhProjectDocument(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val clientEmail: String = "",
    val title: String = "",
    val category: String = "planta",
    val status: String = "disponivel",
    val fileUrl: String = "",
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KhProjectMessage(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val clientEmail: String = "",
    val senderRole: String = "admin",
    val senderName: String = "",
    val senderUid: String = "",
    val text: String = "",
    val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KhServiceContract(
    @DocumentId val id: String = "",
    val code: String = "",
    val serviceType: String = "arquitetonico",
    val title: String = "",
    val status: String = "rascunho",
    val projectId: String = "",
    val clientEmail: String = "",
    val clientName: String = "",
    val totalValue: Double = 0.0,
    val paymentSummary: String = "",
    val propertyAddress: String = "",
    val renderedText: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KhContractorSettings(
    @DocumentId val id: String = "",
    val fullName: String = "Kaio Henrique",
    val companyName: String = "KH Engenharia",
    val creaNumber: String = "CREA-PR PR-232385/D",
    val cityState: String = "Umuarama - PR",
    val phone: String = "",
    val email: String = "kaiolegal0@gmail.com",
    val cpfCnpj: String = "",
    val address: String = "",
)
