package com.kotlin.wandr.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class JournalPhoto(
    val path: String,
    val questId: String,
    val questTitle: String,
    val placeName: String? = null,
    val category: String,
    val takenAtMillis: Long,
)

@Serializable
data class JournalQuest(
    val questId: String,
    val category: String,
    val hasPhoto: Boolean,
)

data class CategoryStat(
    val name: String,
    val documented: Int,
    val completed: Int,
)

data class PhotoJournal(
    val completedQuests: Int,
    val documentedQuests: Int,
    val photos: List<JournalPhoto>,
    val categories: List<CategoryStat>,
    val savedAtMillis: Long,
) {
    val percent: Int get() = if (completedQuests == 0) 0 else documentedQuests * 100 / completedQuests
    val topCategory: CategoryStat? get() = categories.firstOrNull { it.documented > 0 }
}
