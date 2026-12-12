package com.krdrx.camcalc.ui

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.krdrx.camcalc.data.ReceiptScannerProcessor
import com.krdrx.camcalc.domain.NumberExtractor
import com.krdrx.camcalc.domain.ScannedItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ScannerViewModel : ViewModel() {

    private val processor = ReceiptScannerProcessor()

    private val _items = MutableStateFlow<List<ScannedItem>>(emptyList())
    val items: StateFlow<List<ScannedItem>> = _items

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    val totalAmount: StateFlow<Double> = _items
        .map { list -> list.sumOf { it.value } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    fun processCapturedImage(croppedBitmap: Bitmap) {
        viewModelScope.launch {
            _isScanning.value = true
            try {
                processor.scanBitmap(croppedBitmap)
                    .onSuccess { scannedList ->
                        if (scannedList.isEmpty()) {
                            _statusMessage.value = "Tidak ada angka terdeteksi di dalam kotak"
                        } else {
                            _items.value = _items.value + scannedList
                            _statusMessage.value = "Ditambahkan ${scannedList.size} baris angka"
                        }
                    }
                    .onFailure {
                        _statusMessage.value = "Gagal memindai: ${it.localizedMessage}"
                    }
            } finally {
                if (!croppedBitmap.isRecycled) {
                    croppedBitmap.recycle()
                }
                _isScanning.value = false
            }
        }
    }

    fun addManualEntry(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        val regex = Regex("""-?\d[\d.,]*""")
        val match = regex.find(trimmed) ?: return
        val parsed = NumberExtractor.normalizeNumber(match.value) ?: return
        val note = trimmed.removeRange(match.range).trim().ifEmpty { "Manual" }

        val newItem = ScannedItem(
            id = "man_${System.nanoTime()}",
            label = note,
            value = parsed
        )
        _items.value = _items.value + newItem
    }

    fun updateItemValue(id: String, newValue: Double) {
        _items.value = _items.value.map {
            if (it.id == id) it.copy(value = newValue) else it
        }
    }

    fun removeItem(id: String) {
        _items.value = _items.value.filterNot { it.id == id }
    }

    fun clearAll() {
        _items.value = emptyList()
        _statusMessage.value = "Daftar dikosongkan"
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        processor.close()
    }
}
