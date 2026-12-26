package com.example.export

import com.example.settings.formatBdi

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.kh.KhContractorSettings
import com.example.data.kh.KhInstallment
import com.example.data.kh.KhLabels
import com.example.data.kh.KhProposal
import com.example.data.kh.KhVisitReport
import com.example.data.kh.KhWork
import com.example.data.kh.computeWorkTotals
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DocumentExportEngine {

    private val brl = NumberFormat.getCurrencyInstance(Locale("pt", "BR"))
    private val datePt = SimpleDateFormat("dd/MM/yyyy", Locale("pt", "BR"))

    fun formatBrl(value: Double): String = brl.format(value)
    fun todayBr(): String = datePt.format(Date())

    fun buildContractText(
        serviceType: String,
        contractor: KhContractorSettings,
        clientName: String,
        clientCpfCnpj: String,
        clientAddress: String,
        propertyAddress: String,
        totalValue: Double,
        paymentSummary: String,
        deadlineDays: Int = 30,
        areaSqm: Double = 0.0,
    ): String {
        val scope = when (serviceType) {
            "regularizacao" -> """
                CLÁUSULA 1ª — DO OBJETO
                O presente contrato tem por objeto a prestação de serviços técnicos de engenharia civil para REGULARIZAÇÃO DE IMÓVEL junto à Prefeitura Municipal e demais órgãos competentes, incluindo levantamento métrico, elaboração de projeto arquitetônico as-built, memorial descritivo, recolhimento de ART (${contractor.creaNumber}) e acompanhamento de protocolo.
            """.trimIndent()
            "arquitetonico" -> """
                CLÁUSULA 1ª — DO OBJETO
                O presente contrato tem por objeto a elaboração de PROJETO ARQUITETÔNICO completo (estudo preliminar, anteprojeto, projeto legal para aprovação na Prefeitura e projeto executivo), com plantas baixas, cortes, fachadas, quadro de áreas, especificações técnicas e emissão de ART (${contractor.creaNumber}).
            """.trimIndent()
            "laudo_vistoria" -> """
                CLÁUSULA 1ª — DO OBJETO
                O presente contrato tem por objeto a realização de VISTORIA TÉCNICA e emissão de LAUDO DE ENGENHARIA com registro fotográfico, diagnóstico de manifestações patológicas/estruturais, recomendações técnicas corretivas e emissão de ART (${contractor.creaNumber}), observadas as normas da ABNT.
            """.trimIndent()
            "complementares" -> """
                CLÁUSULA 1ª — DO OBJETO
                O presente contrato tem por objeto o desenvolvimento de PROJETOS COMPLEMENTARES DE ENGENHARIA (estrutural, hidrossanitário e/ou elétrico conforme escopo alinhado), incluindo dimensionamento técnico, pranchas executivas, quantitativo de materiais e emissão de ART (${contractor.creaNumber}).
            """.trimIndent()
            else -> """
                CLÁUSULA 1ª — DO OBJETO
                O presente contrato tem por objeto o ACOMPANHAMENTO E FISCALIZAÇÃO TÉCNICA DE OBRA, com visitas periódicas, emissão de registros em diário de obra, conferência de etapas construtivas, alinhamento com equipe de execução e responsabilidade técnica vinculada à ART (${contractor.creaNumber}).
            """.trimIndent()
        }

        val areaLine = if (areaSqm > 0.0) "Área aproximada de referência: ${String.format(Locale("pt", "BR"), "%.2f", areaSqm)} m²." else ""

        return """
            CONTRATO DE PRESTAÇÃO DE SERVIÇOS DE ENGENHARIA
            ${contractor.companyName.uppercase(Locale("pt", "BR"))} · ${KhLabels.serviceType(serviceType).uppercase(Locale("pt", "BR"))}

            CONTRATADA: ${contractor.fullName} — ${contractor.companyName}, inscrito no ${contractor.creaNumber}, sediado em ${contractor.cityState}${if (contractor.cpfCnpj.isNotBlank()) ", CPF/CNPJ: ${contractor.cpfCnpj}" else ""}${if (contractor.email.isNotBlank()) ", e-mail: ${contractor.email}" else ""}.

            CONTRATANTE: ${clientName.ifBlank { "___________________________" }}${if (clientCpfCnpj.isNotBlank()) ", CPF/CNPJ: $clientCpfCnpj" else ""}${if (clientAddress.isNotBlank()) ", residente em $clientAddress" else ""}.

            IMÓVEL / LOCAL DOS SERVIÇOS: ${propertyAddress.ifBlank { "___________________________" }}.
            $areaLine

            $scope

            CLÁUSULA 2ª — DO PRAZO
            Os serviços técnicos serão executados no prazo estimado de $deadlineDays dias corridos a contar do fornecimento da documentação necessária pelo CONTRATANTE e confirmação da parcela inicial. Prazos de análise de órgãos públicos não integram a contagem.

            CLÁUSULA 3ª — DO VALOR E FORMA DE PAGAMENTO
            Pelos serviços ora contratados, o CONTRATANTE pagará à CONTRATADA o valor total de ${formatBrl(totalValue)}.
            Condições de pagamento: ${paymentSummary.ifBlank { "50% na assinatura e 50% na entrega técnica." }}.

            CLÁUSULA 4ª — DAS OBRIGAÇÕES
            Compete à CONTRATADA executar os serviços com rigor técnico e observância às normas NBR/ABNT e código de obras local. Compete ao CONTRATANTE fornecer acesso ao imóvel, documentos atualizados (matrícula, IPTU, RG/CPF) e efetuar os pagamentos nas datas ajustadas.

            CLÁUSULA 5ª — DO FORO
            Fica eleito o foro da Comarca de ${contractor.cityState.ifBlank { "Umuarama - PR" }} para dirimir quaisquer dúvidas oriundas deste contrato.

            ${contractor.cityState}, ${todayBr()}.

            ____________________________________          ____________________________________
            ${contractor.fullName}                        ${clientName.ifBlank { "CONTRATANTE" }}
            ${contractor.creaNumber}                      Contratante
        """.trimIndent().replace(Regex("\n{3,}"), "\n\n")
    }

    fun buildProposalText(proposal: KhProposal, contractor: KhContractorSettings): String {
        val items = proposal.parsedItems()
        val subtotal = items.sumOf { it.subtotal }
        val bdiVal = subtotal * (proposal.bdiPercent / 100.0)
        val total = subtotal + bdiVal
        val sb = StringBuilder()
        sb.appendLine("${contractor.companyName.uppercase(Locale("pt", "BR"))} — PROPOSTA COMERCIAL")
        sb.appendLine("${contractor.fullName} · ${contractor.creaNumber} · ${contractor.cityState}")
        sb.appendLine("Código: ${proposal.code.ifBlank { "PROP" }} | Data: ${todayBr()} | Validade: ${proposal.validityDays} dias")
        sb.appendLine()
        sb.appendLine("PROPOSTA: ${proposal.title}")
        sb.appendLine("Cliente: ${proposal.clientName.ifBlank { "-" }} ${if (proposal.clientContact.isNotBlank()) "(${proposal.clientContact})" else ""}")
        sb.appendLine("Serviço: ${KhLabels.serviceType(proposal.serviceType)}")
        sb.appendLine()
        sb.appendLine("ITENS E ESCOPO TÉCNICO")
        sb.appendLine("------------------------------------------------------------")
        items.forEachIndexed { idx, line ->
            sb.appendLine("${idx + 1}. ${line.name} — ${String.format(Locale("pt", "BR"), "%.2f", line.qty)} ${line.unit} x ${formatBrl(line.unitPrice)} = ${formatBrl(line.subtotal)}")
        }
        sb.appendLine("------------------------------------------------------------")
        sb.appendLine("Subtotal direto: ${formatBrl(subtotal)}")
        sb.appendLine("BDI (${formatBdi(proposal.bdiPercent)}%): ${formatBrl(bdiVal)}")
        sb.appendLine("INVESTIMENTO TOTAL: ${formatBrl(total)}")
        if (proposal.notes.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("OBSERVAÇÕES & CONDIÇÕES")
            sb.appendLine(proposal.notes)
        }
        return sb.toString()
    }

    fun buildReceiptText(installment: KhInstallment, contractor: KhContractorSettings): String = """
        RECIBO DE PAGAMENTO — ${contractor.companyName.uppercase(Locale("pt", "BR"))}
        ${contractor.fullName} · ${contractor.creaNumber} · ${contractor.cityState}

        Recebi(emos) de: ${installment.clientName.ifBlank { "___________________________" }}
        A importância de: ${formatBrl(installment.amount)}
        Referente a: ${installment.title}
        Vencimento: ${installment.dueDate.ifBlank { "-" }}
        Data do pagamento: ${installment.paidDate.ifBlank { todayBr() }}
        Status: ${if (installment.status == "paga") "QUITADO" else "PENDENTE"}
        ${if (installment.notes.isNotBlank()) "Observações: ${installment.notes}\n" else ""}

        Para maior clareza, firmamos o presente recibo.

        ${contractor.cityState}, ${todayBr()}.

        ____________________________________
        ${contractor.fullName}
        ${contractor.creaNumber}
    """.trimIndent()

    fun buildVisitReportText(report: KhVisitReport, contractor: KhContractorSettings): String {
        val sb = StringBuilder()
        sb.appendLine("RELATÓRIO DE VISITA TÉCNICA — ${contractor.companyName.uppercase(Locale("pt", "BR"))}")
        sb.appendLine("${contractor.fullName} · ${contractor.creaNumber} · ${contractor.cityState}")
        sb.appendLine()
        sb.appendLine("Título: ${report.title}")
        sb.appendLine("Cliente: ${report.clientName.ifBlank { "-" }}")
        sb.appendLine("Endereço: ${report.address.ifBlank { "-" }}")
        sb.appendLine("Data da visita: ${report.visitDate.ifBlank { todayBr() }} | Clima: ${report.weather.ifBlank { "-" }}")
        sb.appendLine()
        if (report.summary.isNotBlank()) {
            sb.appendLine("SÍNTESE TÉCNICA")
            sb.appendLine(report.summary)
            sb.appendLine()
        }
        val findings = report.parsedFindings()
        if (findings.isNotEmpty()) {
            sb.appendLine("CONSTATAÇÕES E PATOLOGIAS (${findings.size})")
            sb.appendLine("------------------------------------------------------------")
            findings.forEachIndexed { idx, f ->
                sb.appendLine("${idx + 1}. [${f.severity.uppercase(Locale("pt", "BR"))}] ${f.title}")
                if (f.description.isNotBlank()) sb.appendLine("   Descrição: ${f.description}")
                if (f.recommendation.isNotBlank()) sb.appendLine("   Recomendação: ${f.recommendation}")
            }
            sb.appendLine()
        }
        if (report.recommendations.isNotBlank()) {
            sb.appendLine("RECOMENDAÇÕES FINAIS")
            sb.appendLine(report.recommendations)
            sb.appendLine()
        }
        sb.appendLine("Responsável Técnico: ${contractor.fullName} — ${contractor.creaNumber}")
        return sb.toString()
    }

    fun buildWorkReportText(work: KhWork, contractor: KhContractorSettings): String {
        val t = computeWorkTotals(work)
        val sb = StringBuilder()
        sb.appendLine("RELATÓRIO DE ACOMPANHAMENTO DE OBRA — ${contractor.companyName.uppercase(Locale("pt", "BR"))}")
        sb.appendLine("${contractor.fullName} · ${contractor.creaNumber} · ${contractor.cityState}")
        sb.appendLine("Data do relatório: ${todayBr()}")
        sb.appendLine()
        sb.appendLine("Obra: ${work.name}")
        sb.appendLine("Cliente: ${work.clientName.ifBlank { "-" }}")
        sb.appendLine("Endereço: ${work.address.ifBlank { "-" }}")
        sb.appendLine("Período: ${work.startDate.ifBlank { "-" }} a ${work.endDate.ifBlank { "-" }}")
        sb.appendLine()
        sb.appendLine("RESUMO FINANCEIRO E FÍSICO")
        sb.appendLine("Avanço físico ponderado: ${String.format(Locale("pt", "BR"), "%.1f", t.progressPct)}%")
        sb.appendLine("Orçamento planejado: ${formatBrl(if (work.budget > 0) work.budget else t.allocated)}")
        sb.appendLine("Comprometido (pedidos + recebidos): ${formatBrl(t.committed)}")
        sb.appendLine("Pago: ${formatBrl(t.paid)} | Em aberto: ${formatBrl(t.open)}")
        sb.appendLine("Saldo previsto: ${formatBrl(t.balance)}")
        sb.appendLine()
        val tasks = work.parsedTasks()
        if (tasks.isNotEmpty()) {
            sb.appendLine("CRONOGRAMA (${tasks.size} etapas)")
            tasks.forEach { task ->
                sb.appendLine("• ${task.name}: ${task.progress}% | Orçado: ${formatBrl(task.budget)} (${task.start} - ${task.end})")
            }
            sb.appendLine()
        }
        val logs = work.parsedLogs()
        if (logs.isNotEmpty()) {
            sb.appendLine("DIÁRIO DE OBRA (${logs.size} registros)")
            logs.take(15).forEach { log ->
                sb.appendLine("• [${log.date}] ${log.weather} | Equipe: ${log.team.ifBlank { "-" }} — ${log.notes}")
            }
        }
        return sb.toString()
    }

    fun exportAndSharePdf(
        context: Context,
        fileBaseName: String,
        title: String,
        subtitle: String,
        body: String,
    ): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = fileBaseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(60).ifBlank { "documento_kh" }
        val outFile = File(dir, "$safeName.pdf")

        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 44f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val pdf = PdfDocument()
        val headerBg = Paint().apply { color = Color.parseColor("#0B0C0C") }
        val accentLine = Paint().apply { color = Color.parseColor("#8FA485"); strokeWidth = 2f }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C0D0B8")
            textSize = 9.5f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1A1F1B")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#667067")
            textSize = 8.5f
        }

        val fullLayout = StaticLayout.Builder.obtain(body, 0, body.length, bodyPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2.5f, 1.15f)
            .build()

        var currentLine = 0
        var pageNum = 1
        while (currentLine < fullLayout.lineCount || pageNum == 1) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            // Header bar
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 84f, headerBg)
            canvas.drawLine(0f, 84f, pageWidth.toFloat(), 84f, accentLine)
            canvas.drawText(title.take(64), margin, 40f, titlePaint)
            canvas.drawText(subtitle.take(90), margin, 60f, subPaint)

            val startY = 108f
            val availableHeight = pageHeight - startY - 56f
            val startTop = if (currentLine < fullLayout.lineCount) fullLayout.getLineTop(currentLine) else 0
            var endLine = currentLine
            while (endLine < fullLayout.lineCount) {
                val lineBottom = fullLayout.getLineBottom(endLine)
                if (lineBottom - startTop > availableHeight && endLine > currentLine) break
                endLine++
            }

            canvas.save()
            canvas.translate(margin, startY)
            canvas.clipRect(0f, 0f, contentWidth.toFloat(), availableHeight)
            canvas.translate(0f, -startTop.toFloat())
            fullLayout.draw(canvas)
            canvas.restore()

            canvas.drawText(
                "KH Engenharia · CREA-PR PR-232385/D · Umuarama - PR   |   Página $pageNum",
                margin,
                pageHeight - 24f,
                footerPaint,
            )
            pdf.finishPage(page)

            currentLine = endLine
            pageNum++
            if (currentLine >= fullLayout.lineCount) break
        }

        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()

        shareFile(context, outFile, "application/pdf", "Compartilhar PDF — $title")
    }

    /**
     * Generates a genuine OOXML .docx ZIP document without heavy Apache POI dependencies.
     */
    fun exportAndShareDocx(
        context: Context,
        fileBaseName: String,
        title: String,
        body: String,
    ): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = fileBaseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(60).ifBlank { "documento_kh" }
        val outFile = File(dir, "$safeName.docx")

        fun xmlEsc(s: String): String = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

        val paragraphs = buildString {
            append("""<w:p><w:r><w:rPr><w:b/><w:sz w:val="28"/><w:color w:val="121613"/></w:rPr><w:t>${xmlEsc(title)}</w:t></w:r></w:p>""")
            append("""<w:p><w:r><w:rPr><w:sz w:val="18"/><w:color w:val="5E6E58"/></w:rPr><w:t>KH Engenharia · CREA-PR PR-232385/D · Umuarama - PR</w:t></w:r></w:p>""")
            body.split("\n").forEach { line ->
                if (line.isBlank()) {
                    append("""<w:p/>""")
                } else {
                    val isHeading = line == line.uppercase(Locale("pt", "BR")) && line.length > 6 && !line.startsWith("_")
                    val rPr = if (isHeading) """<w:rPr><w:b/><w:sz w:val="22"/></w:rPr>""" else """<w:rPr><w:sz w:val="21"/></w:rPr>"""
                    append("""<w:p><w:r>$rPr<w:t xml:space="preserve">${xmlEsc(line)}</w:t></w:r></w:p>""")
                }
            }
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $paragraphs
    <w:sectPr>
      <w:pgSz w:w="11906" w:h="16838"/>
      <w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134"/>
    </w:sectPr>
  </w:body>
</w:document>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun add(entryName: String, content: String) {
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            add("[Content_Types].xml", contentTypes)
            add("_rels/.rels", rels)
            add("word/document.xml", documentXml)
        }

        shareFile(
            context,
            outFile,
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "Compartilhar DOCX — $title",
        )
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
