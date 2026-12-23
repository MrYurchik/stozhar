package ua.stozhar.core.sources

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import ua.stozhar.core.model.DataSource
import ua.stozhar.core.model.PackType
import ua.stozhar.core.model.SourceType
import ua.stozhar.core.model.UpdateSignal
import ua.stozhar.core.sources.SourceRegistryParser.SourceDto

/**
 * Converts decoded registry DTOs into typed [SourceEntry] instances and
 * enforces the fields required and forbidden by each source type.
 */
internal object SourceEntryFactory {
    private const val HUGGING_FACE_BASE_URL = "https://huggingface.co/"

    fun toEntry(dto: SourceDto): SourceEntry =
        try {
            val sourceId = requireText(dto.id, dto.id, "id")
            requireText(dto.packId, sourceId, "packId")
            val type = SourceRegistryParser.parseEnum<SourceType>(dto.type, "type", sourceId)
            val signal = SourceRegistryParser.parseEnum<UpdateSignal>(dto.updateSignal, "updateSignal", sourceId)
            val packType = SourceRegistryParser.parseEnum<PackType>(dto.packType, "packType", sourceId)
            requireText(dto.license, sourceId, "license")
            requireText(dto.attribution, sourceId, "attribution")
            require(dto.expectedSizeBytes == null || dto.expectedSizeBytes >= 0) {
                "Source '$sourceId' has a negative expectedSizeBytes"
            }
            when (type) {
                SourceType.HTTP_FILE -> httpFileEntry(dto, packType, signal)
                SourceType.KIWIX_CATALOG -> kiwixEntry(dto, packType, signal)
                SourceType.HUGGING_FACE -> huggingFaceEntry(dto, packType, signal)
                SourceType.OVERPASS -> overpassEntry(dto, packType, signal)
                SourceType.BUNDLED -> bundledEntry(dto, packType, signal)
            }
        } catch (e: IllegalArgumentException) {
            throw SourceRegistryException("Source '${dto.id}' is invalid: ${e.message}", e)
        }

    private fun httpFileEntry(
        dto: SourceDto,
        packType: PackType,
        signal: UpdateSignal,
    ): HttpFileEntry {
        val url = requireHttpUrl(dto.url, dto.id, "url")
        require(signal == UpdateSignal.HTTP_ETAG || signal == UpdateSignal.HTTP_LAST_MODIFIED) {
            "Source '${dto.id}' of type HTTP_FILE requires HTTP_ETAG or HTTP_LAST_MODIFIED, got $signal"
        }
        require(dto.typeFieldsAbsent()) {
            "Source '${dto.id}' of type HTTP_FILE defines fields of another source type"
        }
        val mirrors = dto.mirrors.map { requireHttpUrl(it, dto.id, "mirrors") }
        val dataSource =
            DataSource(
                id = dto.id,
                type = SourceType.HTTP_FILE,
                updateSignal = signal,
                url = url,
                license = dto.license,
                attribution = dto.attribution,
            )
        return HttpFileEntry(
            id = dto.id,
            packId = dto.packId,
            packType = packType,
            dataSource = dataSource,
            fileName = optionalText(dto.fileName),
            expectedSizeBytes = dto.expectedSizeBytes,
            mirrors = mirrors,
        )
    }

    private fun kiwixEntry(
        dto: SourceDto,
        packType: PackType,
        signal: UpdateSignal,
    ): KiwixEntry {
        val url = requireHttpUrl(dto.url, dto.id, "url")
        require(signal == UpdateSignal.CATALOG_DATE) {
            "Source '${dto.id}' of type KIWIX_CATALOG requires CATALOG_DATE, got $signal"
        }
        require(dto.mirrors.isEmpty() && dto.fileName == null && dto.expectedSizeBytes == null) {
            "Source '${dto.id}' of type KIWIX_CATALOG must not define HTTP_FILE fields"
        }
        require(dto.endpoints.isEmpty() && dto.repoId == null && dto.revision == null && dto.probeQuery == null) {
            "Source '${dto.id}' of type KIWIX_CATALOG defines fields of another source type"
        }
        val dataSource =
            DataSource(
                id = dto.id,
                type = SourceType.KIWIX_CATALOG,
                updateSignal = signal,
                url = url,
                license = dto.license,
                attribution = dto.attribution,
            )
        return KiwixEntry(
            id = dto.id,
            packId = dto.packId,
            packType = packType,
            dataSource = dataSource,
            catalogName = requireText(dto.catalogName, dto.id, "catalogName"),
            flavour = optionalText(dto.flavour),
            checksumSidecar = dto.checksumSidecar,
        )
    }

    private fun huggingFaceEntry(
        dto: SourceDto,
        packType: PackType,
        signal: UpdateSignal,
    ): HuggingFaceEntry {
        require(signal == UpdateSignal.REVISION_SHA256) {
            "Source '${dto.id}' of type HUGGING_FACE requires REVISION_SHA256, got $signal"
        }
        require(
            dto.mirrors.isEmpty() &&
                dto.endpoints.isEmpty() &&
                dto.catalogName == null &&
                dto.flavour == null &&
                !dto.checksumSidecar &&
                dto.probeQuery == null,
        ) {
            "Source '${dto.id}' of type HUGGING_FACE defines fields of another source type"
        }
        val repoId = requireText(dto.repoId, dto.id, "repoId")
        val revision = requireText(dto.revision, dto.id, "revision")
        val fileName = requireText(dto.fileName, dto.id, "fileName")
        val resolvedUrl = "$HUGGING_FACE_BASE_URL$repoId/resolve/$revision/$fileName"
        require(dto.url == null || dto.url == resolvedUrl) {
            "Source '${dto.id}' url must equal the derived Hugging Face resolve URL or be omitted"
        }
        val dataSource =
            DataSource(
                id = dto.id,
                type = SourceType.HUGGING_FACE,
                updateSignal = signal,
                url = resolvedUrl,
                license = dto.license,
                attribution = dto.attribution,
            )
        return HuggingFaceEntry(
            id = dto.id,
            packId = dto.packId,
            packType = packType,
            dataSource = dataSource,
            repoId = repoId,
            revision = revision,
            fileName = fileName,
            expectedSizeBytes = dto.expectedSizeBytes,
        )
    }

    private fun overpassEntry(
        dto: SourceDto,
        packType: PackType,
        signal: UpdateSignal,
    ): OverpassEntry {
        require(signal == UpdateSignal.QUERY_DATE) {
            "Source '${dto.id}' of type OVERPASS requires QUERY_DATE, got $signal"
        }
        require(dto.endpoints.isNotEmpty()) {
            "Source '${dto.id}' of type OVERPASS requires at least one endpoint"
        }
        val endpoints = dto.endpoints.map { requireHttpUrl(it, dto.id, "endpoints") }
        val url = dto.url?.let { requireHttpUrl(dto.url, dto.id, "url") } ?: endpoints.first()
        require(url == endpoints.first()) {
            "Source '${dto.id}' url must equal the first Overpass endpoint"
        }
        require(
            dto.mirrors.isEmpty() &&
                dto.fileName == null &&
                dto.expectedSizeBytes == null &&
                dto.catalogName == null &&
                dto.flavour == null &&
                !dto.checksumSidecar &&
                dto.repoId == null &&
                dto.revision == null,
        ) {
            "Source '${dto.id}' of type OVERPASS defines fields of another source type"
        }
        val dataSource =
            DataSource(
                id = dto.id,
                type = SourceType.OVERPASS,
                updateSignal = signal,
                url = url,
                license = dto.license,
                attribution = dto.attribution,
            )
        return OverpassEntry(
            id = dto.id,
            packId = dto.packId,
            packType = packType,
            dataSource = dataSource,
            endpoints = endpoints,
            probeQuery = requireText(dto.probeQuery, dto.id, "probeQuery"),
        )
    }

    private fun bundledEntry(
        dto: SourceDto,
        packType: PackType,
        signal: UpdateSignal,
    ): BundledEntry {
        require(signal == UpdateSignal.APP_VERSION) {
            "Source '${dto.id}' of type BUNDLED requires APP_VERSION, got $signal"
        }
        require(dto.url == null) {
            "Source '${dto.id}' of type BUNDLED must not define a URL"
        }
        require(
            dto.mirrors.isEmpty() &&
                dto.endpoints.isEmpty() &&
                dto.fileName == null &&
                dto.expectedSizeBytes == null &&
                dto.catalogName == null &&
                dto.flavour == null &&
                !dto.checksumSidecar &&
                dto.repoId == null &&
                dto.revision == null &&
                dto.probeQuery == null,
        ) {
            "Source '${dto.id}' of type BUNDLED defines fields of another source type"
        }
        val dataSource =
            DataSource(
                id = dto.id,
                type = SourceType.BUNDLED,
                updateSignal = signal,
                license = dto.license,
                attribution = dto.attribution,
            )
        return BundledEntry(
            id = dto.id,
            packId = dto.packId,
            packType = packType,
            dataSource = dataSource,
        )
    }

    private fun requireText(
        value: String?,
        sourceId: String,
        field: String,
    ): String {
        require(!value.isNullOrBlank()) { "Source '$sourceId' requires non-blank '$field'" }
        return value.trim()
    }

    private fun optionalText(value: String?): String? = value?.trim()?.takeIf { it.isNotEmpty() }

    private fun requireHttpUrl(
        value: String?,
        sourceId: String,
        field: String,
    ): String {
        val text = requireText(value, sourceId, field)
        require(text.toHttpUrlOrNull() != null) {
            "Source '$sourceId' field '$field' is not an HTTP(S) URL: $text"
        }
        return text
    }

    /** True when the DTO carries no fields that belong to the Kiwix, Overpass or Hugging Face types. */
    private fun SourceDto.typeFieldsAbsent(): Boolean =
        endpoints.isEmpty() &&
            catalogName == null &&
            flavour == null &&
            !checksumSidecar &&
            repoId == null &&
            revision == null &&
            probeQuery == null
}
