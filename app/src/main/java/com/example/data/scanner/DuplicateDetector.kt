package com.example.data.scanner

import com.example.core.domain.model.MediaItemModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DuplicateGroup(
    val signature: String,
    val label: String,
    val reclaimableBytes: Long,
    val items: List<MediaItemModel>
)

/**
 * Off-main-thread duplicate media detector matching normalized title/artist, duration bucket,
 * and file size without ever blocking UI or touching raw filesystem paths.
 */
object DuplicateDetector {
    suspend fun detect(items: List<MediaItemModel>): List<DuplicateGroup> = withContext(Dispatchers.Default) {
        if (items.size < 2) return@withContext emptyList()
        val bySignature = items.groupBy { item ->
            val normTitle = item.title.lowercase().replace(Regex("""[^a-z0-9]"""), "")
            val normArtist = item.artist.lowercase().replace(Regex("""[^a-z0-9]"""), "")
            val durBucket = item.durationMs / 1500L // tolerance +/- 1.5s
            "${item.kind.name}|$normTitle|$normArtist|$durBucket"
        }

        val bySizeDur = items.filter { it.sizeBytes > 0L && it.durationMs > 0L }
            .groupBy { "${it.kind.name}|${it.sizeBytes}|${it.durationMs / 1000L}" }

        val merged = linkedMapOf<String, List<MediaItemModel>>()
        bySignature.filterValues { it.size > 1 }.forEach { (k, v) -> merged[k] = v }
        bySizeDur.filterValues { it.size > 1 }.forEach { (k, v) ->
            val ids = v.map { it.id }.toSet()
            if (merged.values.none { existing -> existing.map { it.id }.toSet() == ids }) {
                merged[k] = v
            }
        }

        merged.map { (sig, group) ->
            val reclaimable = group.sortedByDescending { it.sizeBytes }
                .drop(1)
                .sumOf { it.sizeBytes }
            val first = group.first()
            DuplicateGroup(
                signature = sig,
                label = "${first.title} · ${first.artist}",
                reclaimableBytes = reclaimable,
                items = group.sortedBy { it.dateAddedSec }
            )
        }.sortedByDescending { it.reclaimableBytes }
    }
}
