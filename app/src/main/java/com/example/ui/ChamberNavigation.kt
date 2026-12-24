package com.example.ui

/** Chamber history deliberately excludes the transient Field Manual. */
internal object ChamberNavigation {
  private val roots = setOf(AppScreen.THRESHOLD, AppScreen.ARCHIVE, AppScreen.GENESIS, AppScreen.WORKSTATION)

  data class Back(val destination: AppScreen, val remaining: List<AppScreen>)

  fun advance(history: List<AppScreen>, current: AppScreen, target: AppScreen): List<AppScreen> {
    if (target == current || target == AppScreen.FIELD_MANUAL) return history
    if (target in roots) return emptyList()
    val clean = history.filterNot { it == AppScreen.FIELD_MANUAL || it == current }
    val existing = clean.indexOfLast { it == target }
    return if (existing >= 0) clean.take(existing) else
      (clean + current).filterNot { it == AppScreen.FIELD_MANUAL }.takeLast(32)
  }

  fun retreat(history: List<AppScreen>, current: AppScreen, hasProject: Boolean): Back {
    val clean = history.filterNot {
      it == current || it == AppScreen.FIELD_MANUAL || (!hasProject && it == AppScreen.WORKSTATION)
    }
    val fallback = if (hasProject && current != AppScreen.WORKSTATION) AppScreen.WORKSTATION else AppScreen.ARCHIVE
    return Back(clean.lastOrNull() ?: fallback, clean.dropLast(1))
  }
}
