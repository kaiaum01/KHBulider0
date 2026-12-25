package com.example.data.kh

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlin.math.roundToLong

@Keep
@IgnoreExtraProperties
data class KhWorkTask(
    val id: String = "",
    val name: String = "",
    val start: String = "",
    val end: String = "",
    val budget: Double = 0.0,
    val progress: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class KhWorkLog(
    val id: String = "",
    val date: String = "",
    val author: String = "Kaio Henrique",
    val weather: String = "Ensolarado",
    val team: String = "",
    val notes: String = "",
    val shared: String = "Interno",
)

@Keep
@IgnoreExtraProperties
data class KhWorkCost(
    val id: String = "",
    val taskId: String = "",
    val name: String = "",
    val vendor: String = "",
    val category: String = "Materiais",
    val date: String = "",
    val dueDate: String = "",
    val paidDate: String = "",
    val qty: Double = 1.0,
    val unit: String = "un",
    val price: Double = 0.0,
    val orderStage: Long = 0L, // 0 = Cotação, 1 = Pedido, 2 = Recebido
) {
    val totalValue: Double get() = ((price * qty) * 100.0).roundToLong() / 100.0
}

@Keep
@IgnoreExtraProperties
data class KhWork(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sourceProjectId: String = "",
    val name: String = "",
    val clientName: String = "",
    val address: String = "",
    val manager: String = "Kaio Henrique",
    val startDate: String = "",
    val endDate: String = "",
    val budget: Double = 0.0,
    val tasks: List<Map<String, Any>> = emptyList(),
    val logs: List<Map<String, Any>> = emptyList(),
    val costs: List<Map<String, Any>> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun parsedTasks(): List<KhWorkTask> = tasks.map { m ->
        KhWorkTask(
            id = m["id"] as? String ?: "",
            name = m["name"] as? String ?: "",
            start = m["start"] as? String ?: "",
            end = m["end"] as? String ?: "",
            budget = (m["budget"] as? Number)?.toDouble() ?: 0.0,
            progress = (m["progress"] as? Number)?.toLong() ?: 0L,
        )
    }

    fun parsedLogs(): List<KhWorkLog> = logs.map { m ->
        KhWorkLog(
            id = m["id"] as? String ?: "",
            date = m["date"] as? String ?: "",
            author = m["author"] as? String ?: "Kaio Henrique",
            weather = m["weather"] as? String ?: "",
            team = m["team"] as? String ?: "",
            notes = m["notes"] as? String ?: "",
            shared = m["shared"] as? String ?: "Interno",
        )
    }

    fun parsedCosts(): List<KhWorkCost> = costs.map { m ->
        KhWorkCost(
            id = m["id"] as? String ?: "",
            taskId = m["taskId"] as? String ?: "",
            name = m["name"] as? String ?: "",
            vendor = m["vendor"] as? String ?: "",
            category = m["category"] as? String ?: "Materiais",
            date = m["date"] as? String ?: "",
            dueDate = m["dueDate"] as? String ?: "",
            paidDate = m["paidDate"] as? String ?: "",
            qty = (m["qty"] as? Number)?.toDouble() ?: 1.0,
            unit = m["unit"] as? String ?: "un",
            price = (m["price"] as? Number)?.toDouble() ?: 0.0,
            orderStage = (m["orderStage"] as? Number)?.toLong() ?: 0L,
        )
    }
}

data class KhWorkTotals(
    val allocated: Double,
    val earned: Double,
    val progressPct: Double,
    val paid: Double,
    val committed: Double,
    val open: Double,
    val balance: Double,
)

fun computeWorkTotals(work: KhWork): KhWorkTotals {
    val taskList = work.parsedTasks()
    val costList = work.parsedCosts().filter { it.orderStage > 0L }
    val allocated = taskList.sumOf { it.budget }
    val earned = taskList.sumOf { it.budget * (it.progress.coerceIn(0, 100) / 100.0) }
    val pct = if (allocated > 0.0) (earned / allocated) * 100.0 else 0.0
    val paid = costList.filter { it.paidDate.isNotBlank() }.sumOf { it.totalValue }
    val open = costList.filter { it.paidDate.isBlank() }.sumOf { it.totalValue }
    val committed = paid + open
    val baseBudget = if (work.budget > 0.0) work.budget else allocated
    return KhWorkTotals(
        allocated = allocated,
        earned = earned,
        progressPct = pct,
        paid = paid,
        committed = committed,
        open = open,
        balance = baseBudget - committed,
    )
}

@Keep
@IgnoreExtraProperties
data class KhProposalLine(
    val name: String = "",
    val unit: String = "vb",
    val qty: Double = 1.0,
    val unitPrice: Double = 0.0,
) {
    val subtotal: Double get() = ((qty * unitPrice) * 100.0).roundToLong() / 100.0
}

@Keep
@IgnoreExtraProperties
data class KhProposal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val code: String = "",
    val title: String = "",
    val clientName: String = "",
    val clientContact: String = "",
    val serviceType: String = "arquitetonico",
    val projectId: String = "",
    val status: String = "rascunho",
    val bdiPercent: Double = 15.0,
    val validityDays: Long = 15L,
    val notes: String = "",
    val items: List<Map<String, Any>> = emptyList(),
    val totalAmount: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun parsedItems(): List<KhProposalLine> = items.map { m ->
        KhProposalLine(
            name = m["name"] as? String ?: "",
            unit = m["unit"] as? String ?: "vb",
            qty = (m["qty"] as? Number)?.toDouble() ?: 1.0,
            unitPrice = (m["unitPrice"] as? Number)?.toDouble() ?: 0.0,
        )
    }
}

@Keep
@IgnoreExtraProperties
data class KhInstallment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val clientName: String = "",
    val projectId: String = "",
    val amount: Double = 0.0,
    val dueDate: String = "",
    val paidDate: String = "",
    val status: String = "pendente",
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KhAgendaEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val kind: String = "visita",
    val date: String = "",
    val time: String = "",
    val location: String = "",
    val clientName: String = "",
    val notes: String = "",
    val done: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class KhVisitFinding(
    val title: String = "",
    val severity: String = "media", // baixa, media, alta, critica
    val description: String = "",
    val recommendation: String = "",
)

@Keep
@IgnoreExtraProperties
data class KhVisitReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val clientName: String = "",
    val address: String = "",
    val visitDate: String = "",
    val weather: String = "Ensolarado",
    val summary: String = "",
    val recommendations: String = "",
    val findings: List<Map<String, Any>> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun parsedFindings(): List<KhVisitFinding> = findings.map { m ->
        KhVisitFinding(
            title = m["title"] as? String ?: "",
            severity = m["severity"] as? String ?: "media",
            description = m["description"] as? String ?: "",
            recommendation = m["recommendation"] as? String ?: "",
        )
    }
}

@Keep
@IgnoreExtraProperties
data class KhDeliveryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectTitle: String = "",
    val label: String = "",
    val category: String = "Documentação",
    val done: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)
