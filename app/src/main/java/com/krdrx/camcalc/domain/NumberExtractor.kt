package com.krdrx.camcalc.domain

import com.google.mlkit.vision.text.Text

object NumberExtractor {

    // Menangkap kandidat deretan angka atau huruf yang sering tertukar dengan angka (seperti O, S, I, B, Z)
    private val candidateRegex = Regex("""-?[0-9OoSsIl|BbZzGg][0-9OoSsIl|BbZzGg.,]*""")

    fun extractFromMlKitText(visionText: Text): List<ScannedItem> {
        val allLines = visionText.textBlocks.flatMap { it.lines }
        val sortedLines = allLines.sortedBy { it.boundingBox?.top ?: 0 }
        val results = mutableListOf<ScannedItem>()

        sortedLines.forEachIndexed { index, line ->
            // Bersihkan karakter kurung/simbol nyasar yang sering muncul dari goresan tulisan tangan
            val cleanLine = line.text.trim()
                .replace("(", "")
                .replace(")", "")
                .replace("[", "")
                .replace("]", "")

            val match = candidateRegex.findAll(cleanLine).lastOrNull()
            if (match != null) {
                val repairedToken = repairOcrDigits(match.value)
                val parsed = normalizeNumber(repairedToken)
                if (parsed != null) {
                    val labelPart = cleanLine.removeRange(match.range).trim()
                        .trimEnd(':', '-', '=', '.')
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

    /**
     * Memperbaiki karakter huruf yang sering salah dikenali ML Kit pada tulisan tangan
     * (contoh: "SO00" -> "5000", "12OOO" -> "12000").
     */
    private fun repairOcrDigits(token: String): String {
        val sb = StringBuilder()
        for (ch in token) {
            when (ch) {
                'O', 'o', 'D' -> sb.append('0')
                'I', 'l', '|' -> sb.append('1')
                'Z', 'z' -> sb.append('2')
                'S', 's' -> sb.append('5')
                'G' -> sb.append('6')
                'B' -> sb.append('8')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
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
