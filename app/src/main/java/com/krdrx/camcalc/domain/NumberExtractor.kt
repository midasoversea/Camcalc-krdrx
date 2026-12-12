package com.krdrx.camcalc.domain

import com.google.mlkit.vision.text.Text

object NumberExtractor {

    private val numberRegex = Regex("""-?\d[\d.,]*""")

    fun extractFromMlKitText(visionText: Text): List<ScannedItem> {
        val allLines = visionText.textBlocks.flatMap { it.lines }
        val sortedLines = allLines.sortedBy { it.boundingBox?.top ?: 0 }
        val results = mutableListOf<ScannedItem>()

        sortedLines.forEachIndexed { index, line ->
            val cleanLine = line.text.trim()
            // Ambil angka paling kanan di baris tersebut agar nomor urut kiri (misal "1.") terabaikan
            val match = numberRegex.findAll(cleanLine).lastOrNull()
            if (match != null) {
                val parsed = normalizeNumber(match.value)
                if (parsed != null) {
                    val labelPart = cleanLine.removeRange(match.range).trim()
                        .trimEnd(':', '-', '=')
                        .trim()
                    results.add(
                        ScannedItem(
                            id = "scan_${index}_${System.nanoTime()}",
                            label = labelPart.ifEmpty { "Item #${index + 1}" },
                            value = parsed
                        )
                    )
                }
            }
        }
        return results
    }

    fun normalizeNumber(raw: String): Double? {
        var str = raw.trim().replace(" ", "")
        if (str.isEmpty()) return null

        if (str.contains(".") && !str.contains(",")) {
            val parts = str.split(".")
            if (parts.last().length == 3 && parts.size > 1) {
                str = str.replace(".", "")
            }
        } else if (str.contains(",") && !str.contains(".")) {
            val parts = str.split(",")
            str = if (parts.last().length == 3 && parts.size > 1) {
                str.replace(",", "")
            } else {
                str.replace(",", ".")
            }
        } else if (str.contains(".") && str.contains(",")) {
            str = str.replace(".", "").replace(",", ".")
        }

        return str.toDoubleOrNull()
    }
}
