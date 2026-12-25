package ua.stozhar.core.rag

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.stozhar.core.database.dao.GuideDao
import ua.stozhar.core.database.entity.GuideEntity

/**
 * Room-backed [VerifiedGuideLookup] reading emergency guides from [GuideDao]
 * and strictly filtering to `status == source_verified`.
 */
class RoomVerifiedGuideLookup(
    private val guideDao: GuideDao,
) : VerifiedGuideLookup {
    override suspend fun findVerifiedById(guideId: String): VerifiedGuideReference? =
        withContext(Dispatchers.IO) {
            guideDao
                .findById(guideId)
                ?.takeIf { it.status == VerifiedGuideReference.SOURCE_VERIFIED_STATUS }
                ?.toVerifiedReference()
        }

    override suspend fun findVerifiedByIds(guideIds: Collection<String>): List<VerifiedGuideReference> =
        withContext(Dispatchers.IO) {
            guideIds
                .distinct()
                .mapNotNull { id ->
                    guideDao
                        .findById(id)
                        ?.takeIf { it.status == VerifiedGuideReference.SOURCE_VERIFIED_STATUS }
                        ?.toVerifiedReference()
                }
        }
}

private fun GuideEntity.toVerifiedReference(): VerifiedGuideReference =
    VerifiedGuideReference(
        guideId = id,
        title = title,
        domain = domain,
        sourceUrl = sourceUrl,
        sourceDate = sourceDate,
        sourceSha256 = sourceSha256,
        status = status,
    )
