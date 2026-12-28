package com.metrolist.shared.ui

// Retained from the removed token login screen: normalizes a YouTube dataSyncId so the
// account identity comparisons see one stable form ("pairId||delegatedId" -> pairId).
fun sanitizeDataSyncId(dataSyncId: String): String =
    dataSyncId
        .trim()
        .substringBefore("||")
        .ifBlank {
            dataSyncId.trim().substringAfter("||", "").trim()
        }
