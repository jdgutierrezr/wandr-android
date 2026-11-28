package com.kotlin.wandr.data.mapper

import com.kotlin.wandr.data.local.CachedPhotoJournal
import com.kotlin.wandr.data.remote.dto.JournalCompletionDto
import com.kotlin.wandr.domain.model.CategoryStat
import com.kotlin.wandr.domain.model.JournalPhoto
import com.kotlin.wandr.domain.model.JournalQuest
import com.kotlin.wandr.domain.model.PhotoJournal

// same rules as iOS: only completed quests, blank paths are not photos, a path counts once
fun List<JournalCompletionDto>.toCachedJournal(userId: String, savedAtMillis: Long): CachedPhotoJournal {
    val seen = mutableSetOf<String>()
    val photos = mutableListOf<JournalPhoto>()
    val quests = map { completion ->
        val category = categoryName(completion.quests?.places?.category)
        val paths = completion.proofs.mapNotNull { proof ->
            proof.proofPhoto?.trim()?.takeIf { it.isNotEmpty() }?.let { it to proof.completedAt }
        }
        paths.forEach { (path, takenAt) ->
            if (seen.add(path)) {
                photos += JournalPhoto(
                    path = path,
                    questId = completion.questId,
                    questTitle = completion.quests?.title ?: "Quest",
                    placeName = completion.quests?.places?.name,
                    category = category,
                    takenAtMillis = (takenAt ?: completion.completedAt)?.toInstant()?.toEpochMilli() ?: 0L,
                )
            }
        }
        JournalQuest(questId = completion.questId, category = category, hasPhoto = paths.isNotEmpty())
    }
    return CachedPhotoJournal(
        userId = userId,
        savedAtMillis = savedAtMillis,
        quests = quests,
        photos = photos.sortedByDescending { it.takenAtMillis },
    )
}

fun CachedPhotoJournal.toJournal(): PhotoJournal {
    val categories = quests.groupBy { it.category }
        .map { (name, items) -> CategoryStat(name, documented = items.count { it.hasPhoto }, completed = items.size) }
        .sortedWith(compareByDescending<CategoryStat> { it.documented }.thenBy { it.name })
    return PhotoJournal(
        completedQuests = quests.size,
        documentedQuests = quests.count { it.hasPhoto },
        photos = photos,
        categories = categories,
        savedAtMillis = savedAtMillis,
    )
}

// "food" and "Food" end up as "Food"; no category is "Other"
internal fun categoryName(raw: String?): String =
    raw?.trim()?.takeIf { it.isNotEmpty() }?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Other"
