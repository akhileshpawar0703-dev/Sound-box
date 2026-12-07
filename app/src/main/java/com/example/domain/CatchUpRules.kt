package com.example.domain

/** What the soundbox saw in one alert from a payment app, for the "why was it not heard" list. */
data class DetectionEntry(
  /** When the alert was posted on the phone. */
  val timeMillis: Long,
  val source: String,
  /** A short piece of the alert text. Kept in memory only and never saved. */
  val snippet: String,
  val outcome: DetectionOutcome,
  val detail: String,
)

enum class DetectionOutcome(val label: String) {
  COUNTED("Counted"),
  CAUGHT_UP("Found late"),
  DUPLICATE("Already counted"),
  SKIPPED("Not counted"),
}

/**
 * Rules for finding payment alerts that arrived while PayChime was asleep. On some phones (OnePlus
 * among them) swiping the app away stops the listener, so an alert can sit unread in the
 * notification shade. When the listener comes back these rules decide which of those alerts are
 * payments the shop has not heard yet.
 */
object CatchUpRules {
  /** How far back an unread alert is still counted. */
  const val WINDOW_MS = 6L * 60L * 60L * 1000L

  /** A late alert is only spoken aloud when it is this fresh; older ones are saved quietly. */
  const val ANNOUNCE_WITHIN_MS = 10L * 60L * 1000L

  /** An alert matches an existing record up to this long before it (the SMS that follows an app alert). */
  const val RECORD_BEFORE_MS = 90_000L

  /** ...and up to this long after it (the moment the record was saved). */
  const val RECORD_AFTER_MS = 120_000L

  const val MAX_LOG = 25
  const val MAX_SNIPPET = 90
  private const val MAX_DELETED = 30

  /** Alerts older than the window, from before the last erase, or from the future are ignored. */
  fun shouldConsider(postTimeMillis: Long, nowMillis: Long, floorMillis: Long): Boolean =
    postTimeMillis >= maxOf(floorMillis, nowMillis - WINDOW_MS) && postTimeMillis <= nowMillis + 60_000L

  fun shouldAnnounce(postTimeMillis: Long, nowMillis: Long): Boolean =
    nowMillis - postTimeMillis in 0..ANNOUNCE_WITHIN_MS

  /** The range of saved payment times that mean "this alert was already recorded". */
  fun recordWindow(postTimeMillis: Long): LongRange =
    (postTimeMillis - RECORD_BEFORE_MS)..(postTimeMillis + RECORD_AFTER_MS)

  /**
   * Adds [entry] to the front of [log], keeping only the newest [MAX_LOG]. The same alert seen
   * again (a second scan of the notification shade) is not added twice, and the first outcome
   * recorded for it is kept.
   */
  fun append(log: List<DetectionEntry>, entry: DetectionEntry): List<DetectionEntry> {
    val seenAlready = log.any { it.timeMillis == entry.timeMillis && it.source == entry.source && it.snippet == entry.snippet }
    return if (seenAlready) log else (listOf(entry) + log).take(MAX_LOG)
  }

  fun snippet(raw: String): String {
    val oneLine = raw.replace(Regex("\\s+"), " ").trim()
    return if (oneLine.length <= MAX_SNIPPET) oneLine else oneLine.take(MAX_SNIPPET - 1).trimEnd() + "…"
  }

  /** The times of payments the merchant deleted, so a late scan does not bring them back. */
  fun parseDeleted(stored: String?): List<Long> =
    stored.orEmpty().split(',').mapNotNull { it.trim().toLongOrNull() }

  fun addDeleted(stored: String?, timestampMillis: Long): String =
    (listOf(timestampMillis) + parseDeleted(stored)).distinct().take(MAX_DELETED).joinToString(",")

  fun wasDeleted(stored: String?, postTimeMillis: Long): Boolean {
    val window = recordWindow(postTimeMillis)
    return parseDeleted(stored).any { it in window }
  }
}
