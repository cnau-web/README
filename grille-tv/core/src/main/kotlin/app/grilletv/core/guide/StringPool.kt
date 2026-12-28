package app.grilletv.core.guide

/** Table de textes sans doublon, en UTF-8. L'indice 0 est toujours le texte vide. */
class StringPool(expectedBytes: Int = 1 shl 20) {
    private var blob = ByteArray(expectedBytes)
    private var offsets = IntArray(1 shl 14)
    private var hashes = IntArray(1 shl 14)
    private var table = IntArray(1 shl 15) { -1 }
    var size = 0
        private set
    var byteCount = 0
        private set

    init {
        add("")
    }

    fun add(text: String): Int {
        if (text.isEmpty() && size > 0) return 0
        val bytes = text.toByteArray(Charsets.UTF_8)
        var h = 1
        for (b in bytes) h = h * 31 + b
        h = h xor (h ushr 15)
        val mask = table.size - 1
        var slot = h and mask
        while (true) {
            val id = table[slot]
            if (id < 0) break
            if (hashes[id] == h && same(id, bytes)) return id
            slot = (slot + 1) and mask
        }
        if (byteCount + bytes.size > blob.size) blob = blob.copyOf(maxOf(blob.size * 2, byteCount + bytes.size))
        System.arraycopy(bytes, 0, blob, byteCount, bytes.size)
        if (size + 1 >= offsets.size) {
            offsets = offsets.copyOf(offsets.size * 2)
            hashes = hashes.copyOf(hashes.size * 2)
        }
        val id = size++
        offsets[id] = byteCount
        hashes[id] = h
        byteCount += bytes.size
        offsets[size] = byteCount
        table[slot] = id
        if (size * 2 > table.size) grow()
        return id
    }

    private fun same(id: Int, bytes: ByteArray): Boolean {
        val from = offsets[id]
        if (offsets[id + 1] - from != bytes.size) return false
        for (i in bytes.indices) if (blob[from + i] != bytes[i]) return false
        return true
    }

    private fun grow() {
        val bigger = IntArray(table.size * 2) { -1 }
        val mask = bigger.size - 1
        for (id in 0 until size) {
            var slot = hashes[id] and mask
            while (bigger[slot] >= 0) slot = (slot + 1) and mask
            bigger[slot] = id
        }
        table = bigger
    }

    fun text(id: Int): String = String(blob, offsets[id], offsets[id + 1] - offsets[id], Charsets.UTF_8)

    fun length(id: Int): Int = offsets[id + 1] - offsets[id]

    internal fun offsetsArray(): IntArray = offsets
    internal fun bytes(): ByteArray = blob
}
