package ee.local.go3tvplus.domain

/** Only live channel IDs are cached. Zero means absent, MAX_VALUE means no end date. */
data class ChannelPackage(
    val onlyMine: Boolean,
    val checkedAt: Long,
    val until: Map<String, Long>,
) {
    fun isFresh(now: Long) = checkedAt > 0 && now - checkedAt in 0 until 6 * 3600_000L

    fun applyTo(channels: List<Channel>, now: Long): List<Channel> {
        if (!isFresh(now)) return channels
        return channels.map { channel ->
            val end = until[channel.id] ?: return@map channel
            channel.copy(entitled = end > now)
        }
    }

    companion object {
        fun deadlines(ids: Set<String>, rights: Map<String, Long?>): Map<String, Long> =
            ids.associateWith { id -> if (id in rights) rights[id] ?: Long.MAX_VALUE else 0L }
    }
}
