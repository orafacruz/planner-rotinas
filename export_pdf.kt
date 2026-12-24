
fun exportPdf(
    context: android.content.Context,
    routineName: String,
    periodLabel: String,
    evalDates: List<String>,
    routineCounts: Map<String, Int>,
    routineHistory: Set<String>,
    filteredComments: List<Pair<String, String>>
) {
    val pdfDocument = android.graphics.pdf.PdfDocument()
    val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, 1).create()
    var page = pdfDocument.startPage(pageInfo)
    var canvas = page.canvas
    val paint = android.graphics.Paint().apply {
        textSize = 14f
        color = android.graphics.Color.BLACK
    }
    val titlePaint = android.graphics.Paint().apply {
        textSize = 20f
        color = android.graphics.Color.BLACK
        isFakeBoldText = true
    }
    
    var y = 50f
    
    canvas.drawText("Relatório: $routineName", 50f, y, titlePaint)
    y += 30f
    canvas.drawText("Período: $periodLabel", 50f, y, paint)
    y += 40f
    
    var successes = 0
    val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
    evalDates.forEach { dateStr ->
        val count = if (dateStr == todayStr) {
            routineCounts[routineName] ?: 0
        } else {
            val entry = routineHistory.find { it.startsWith("$dateStr|$routineName|") }
            entry?.split("|")?.getOrNull(2)?.toIntOrNull() ?: 0
        }
        if (count > 0) successes++
    }
    
    canvas.drawText("Dias com sucesso: $successes / ${evalDates.size}", 50f, y, paint)
    y += 40f
    
    canvas.drawText("Anotações do período:", 50f, y, titlePaint)
    y += 30f
    
    var pageNum = 1
    if (filteredComments.isEmpty()) {
        canvas.drawText("Nenhuma anotação encontrada.", 50f, y, paint)
    } else {
        for ((key, comment) in filteredComments) {
            val dateStr = key.substringBefore("|")
            canvas.drawText("Data: $dateStr", 50f, y, paint)
            y += 20f
            val words = comment.split(" ")
            var line = ""
            for (word in words) {
                if (paint.measureText(line + word) < 500f) {
                    line += "$word "
                } else {
                    canvas.drawText(line, 50f, y, paint)
                    y += 20f
                    line = "$word "
                    if (y > 800f) {
                        pdfDocument.finishPage(page)
                        pageNum++
                        val newPageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
                        page = pdfDocument.startPage(newPageInfo)
                        canvas = page.canvas
                        y = 50f
                    }
                }
            }
            if (line.isNotBlank()) {
                canvas.drawText(line, 50f, y, paint)
                y += 30f
            }
            
            if (y > 780f) {
                pdfDocument.finishPage(page)
                pageNum++
                val newPageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
                page = pdfDocument.startPage(newPageInfo)
                canvas = page.canvas
                y = 50f
            }
        }
    }
    
    pdfDocument.finishPage(page)
    
    try {
        val file = java.io.File(context.cacheDir, "relatorio_${routineName.replace(" ", "_")}.pdf")
        val outputStream = java.io.FileOutputStream(file)
        pdfDocument.writeTo(outputStream)
        pdfDocument.close()
        
        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(android.content.Intent.createChooser(intent, "Compartilhar Relatório"))
    } catch (e: Exception) {
        e.printStackTrace()
    }
}
