package tz.sayuu.app.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import tz.sayuu.app.domain.FarmerCardBuilder
import tz.sayuu.app.domain.MilkCalculator
import tz.sayuu.app.domain.SettlementCalculator
import java.io.File
import java.io.FileOutputStream

object DocumentExporter {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun uriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun exportCollectionsCsv(context: Context, entries: List<CollectionStore.Entry>): File {
        val file = File(exportsDir(context), "sayuu_collections_${System.currentTimeMillis()}.csv")
        file.bufferedWriter(Charsets.UTF_8).use { w ->
            w.appendLine("Reference,Date,Session,FarmerName,FarmerCard,Litres,Quality,CollectionPoint,Collector,LocalSavedAt")
            for (e in entries) {
                val safeName = "\"${e.name.replace("\"", "\"\"")}\""
                val safePoint = "\"${e.collectionPoint.replace("\"", "\"\"")}\""
                val safeCollector = "\"${e.collectorName.replace("\"", "\"\"")}\""
                w.appendLine(
                    "${e.referenceUuid},${e.date},${e.session},$safeName,${e.card}," +
                        "${MilkCalculator.formatMillilitresAsLitres(e.millilitres)},${e.quality}," +
                        "$safePoint,$safeCollector,${e.createdAt}"
                )
            }
        }
        return file
    }

    fun exportFarmerCardPdf(
        context: Context,
        cardHeading: String,
        cardPhone: String,
        cardAddress: String,
        farmer: CollectionStore.Customer,
        card: FarmerCardBuilder.FarmerMonthlyCard
    ): File {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#064E3B")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 9.5f
        }
        val linePaint = Paint().apply {
            color = Color.GRAY
            strokeWidth = 0.8f
        }

        var y = 40f
        canvas.drawText(cardHeading.uppercase(), 32f, y, titlePaint)
        y += 16f
        canvas.drawText("KADI YA MFUGAJI  ·  Simu: $cardPhone  ·  $cardAddress", 32f, y, textPaint)
        y += 18f
        canvas.drawText("Mfugaji: ${farmer.name}   |   Kadi Na: ${farmer.card}   |   Mwezi: ${card.yearMonth}", 32f, y, boldPaint)
        y += 14f
        canvas.drawLine(32f, y, 563f, y, linePaint)
        y += 16f

        val labelColW = 68f
        val totalColW = 66f
        val dayAreaW = (563f - 32f) - labelColW - totalColW

        for (group in card.groups) {
            val cols = group.days.size
            val colW = dayAreaW / 7f

            canvas.drawText("Siku ${group.title}", 32f, y, boldPaint)
            for (i in 0 until cols) {
                val x = 32f + labelColW + i * colW
                canvas.drawText(group.days[i].dayOfMonth.toString(), x + 6f, y, boldPaint)
            }
            canvas.drawText("JUMLA", 32f + labelColW + dayAreaW + 6f, y, boldPaint)
            y += 14f

            // ASUBUHI row
            canvas.drawText("ASUBUHI", 32f, y, textPaint)
            for (i in 0 until cols) {
                val x = 32f + labelColW + i * colW
                val ml = group.days[i].morningMl
                val txt = if (ml > 0L) MilkCalculator.formatMillilitresAsLitres(ml) else "-"
                canvas.drawText(txt, x + 6f, y, textPaint)
            }
            canvas.drawText("${MilkCalculator.formatMillilitresAsLitres(group.morningTotalMl)} L", 32f + labelColW + dayAreaW + 6f, y, boldPaint)
            y += 14f

            // JIONI row
            canvas.drawText("JIONI", 32f, y, textPaint)
            for (i in 0 until cols) {
                val x = 32f + labelColW + i * colW
                val ml = group.days[i].eveningMl
                val txt = if (ml > 0L) MilkCalculator.formatMillilitresAsLitres(ml) else "-"
                canvas.drawText(txt, x + 6f, y, textPaint)
            }
            canvas.drawText("${MilkCalculator.formatMillilitresAsLitres(group.eveningTotalMl)} L", 32f + labelColW + dayAreaW + 6f, y, boldPaint)
            y += 14f

            // SAHIHI visual row (not a collection session, no calculation)
            canvas.drawText("SAHIHI", 32f, y, textPaint)
            for (i in 0 until cols) {
                val x = 32f + labelColW + i * colW
                canvas.drawText("____", x + 4f, y, textPaint)
            }
            canvas.drawText("${MilkCalculator.formatMillilitresAsLitres(group.groupTotalMl)} L", 32f + labelColW + dayAreaW + 6f, y, boldPaint)
            y += 10f
            canvas.drawLine(32f, y, 563f, y, linePaint)
            y += 18f
        }

        y += 6f
        canvas.drawText(
            "Jumla Asubuhi: ${MilkCalculator.formatMillilitresAsLitres(card.totalMorningMl)} L   |   " +
                "Jumla Jioni: ${MilkCalculator.formatMillilitresAsLitres(card.totalEveningMl)} L   |   " +
                "JUMLA YA MWEZI: ${MilkCalculator.formatMillilitresAsLitres(card.monthlyTotalMl)} L",
            32f, y, boldPaint
        )

        pdf.finishPage(page)
        val file = File(exportsDir(context), "kadi_${farmer.card}_${card.yearMonth}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun exportMonthlySettlementPdf(
        context: Context,
        businessName: String,
        yearMonth: String,
        pricePerLitreTsh: Long,
        settlements: List<SettlementCalculator.FarmerSettlement>
    ): File {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#064E3B")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 9f
        }
        val linePaint = Paint().apply {
            color = Color.GRAY
            strokeWidth = 0.7f
        }

        var y = 40f
        canvas.drawText("$businessName — Monthly Payment Settlement ($yearMonth)", 28f, y, titlePaint)
        y += 16f
        canvas.drawText("Buying Price: TSh $pricePerLitreTsh / L   |   Local Data Snapshot", 28f, y, textPaint)
        y += 16f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 14f

        canvas.drawText("Farmer", 28f, y, boldPaint)
        canvas.drawText("Litres", 175f, y, boldPaint)
        canvas.drawText("Gross", 230f, y, boldPaint)
        canvas.drawText("Adv/Ded", 300f, y, boldPaint)
        canvas.drawText("Paid", 375f, y, boldPaint)
        canvas.drawText("Balance", 440f, y, boldPaint)
        canvas.drawText("Status", 510f, y, boldPaint)
        y += 8f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 14f

        var pageNum = 1
        for (s in settlements) {
            if (y > 780f) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNum).create())
                canvas = page.canvas
                y = 40f
            }
            val label = "${s.customerName} (${s.cardNumber})".take(24)
            canvas.drawText(label, 28f, y, textPaint)
            canvas.drawText(MilkCalculator.formatMillilitresAsLitres(s.totalMillilitres), 175f, y, textPaint)
            canvas.drawText("${s.grossTsh}", 230f, y, textPaint)
            canvas.drawText("${s.actualAdvancesTsh}/${s.approvedDeductionsTsh}", 300f, y, textPaint)
            canvas.drawText("${s.totalPaidTsh}", 375f, y, textPaint)
            canvas.drawText("${s.remainingDueTsh}", 440f, y, boldPaint)
            canvas.drawText(s.status.name, 510f, y, textPaint)
            y += 15f
        }

        y += 8f
        canvas.drawLine(28f, y, 567f, y, linePaint)
        y += 16f
        val totalLitres = settlements.sumOf { it.totalMillilitres }
        val totalGross = settlements.sumOf { it.grossTsh }
        val totalDue = settlements.sumOf { it.remainingDueTsh }
        canvas.drawText(
            "TOTALS: ${MilkCalculator.formatMillilitresAsLitres(totalLitres)} L   |   Gross: TSh $totalGross   |   Total Still To Pay: TSh $totalDue",
            28f, y, boldPaint
        )

        pdf.finishPage(page)
        val file = File(exportsDir(context), "settlement_${yearMonth}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun exportTextDocumentPdf(context: Context, title: String, body: String): File {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#064E3B")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10f
        }
        var y = 42f
        canvas.drawText(title, 32f, y, titlePaint)
        y += 22f
        for (line in body.lines()) {
            if (y > 800f) break
            canvas.drawText(line.take(90), 32f, y, textPaint)
            y += 15f
        }
        pdf.finishPage(page)
        val file = File(exportsDir(context), "sayuu_report_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }
}
