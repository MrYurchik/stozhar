package ua.stozhar.core.llm.benchmark

/**
 * Catalog of pinned Qwen and Gemma GGUF candidates probed in docs/SOURCES.md.
 * Only verified revisions, file sizes, and SHA-256 digests are listed here;
 * gated repositories remain flagged so account-free clients skip them.
 */
object BenchmarkCandidates {
    private const val APACHE_LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0"
    private const val GEMMA_LICENSE_URL = "https://ai.google.dev/gemma/terms"

    private const val QWEN_1_7B_REPO = "Qwen/Qwen3-1.7B-GGUF"
    private const val QWEN_1_7B_REV = "90862c4b9d2787eaed51d12237eafdfe7c5f6077"
    private const val QWEN_1_7B_FILE = "Qwen3-1.7B-Q8_0.gguf"
    private const val QWEN_1_7B_BYTES = 1_834_426_016L
    private const val QWEN_1_7B_SHA256 = "061b54daade076b5d3362dac252678d17da8c68f07560be70818cace6590cb1a"

    private const val QWEN_4B_REPO = "Qwen/Qwen3-4B-GGUF"
    private const val QWEN_4B_REV = "bc640142c66e1fdd12af0bd68f40445458f3869b"
    private const val QWEN_4B_FILE = "Qwen3-4B-Q4_K_M.gguf"
    private const val QWEN_4B_BYTES = 2_497_280_256L
    private const val QWEN_4B_SHA256 = "7485fe6f11af29433bc51cab58009521f205840f5b4ae3a32fa7f92e8534fdf5"

    private const val GEMMA_1B_REPO = "ggml-org/gemma-3-1b-it-GGUF"
    private const val GEMMA_1B_REV = "f9c28bcd85737ffc5aef028638d3341d49869c27"
    private const val GEMMA_1B_FILE = "gemma-3-1b-it-Q4_K_M.gguf"
    private const val GEMMA_1B_BYTES = 806_058_240L
    private const val GEMMA_1B_SHA256 = "8ccc5cd1f1b3602548715ae25a66ed73fd5dc68a210412eea643eb20eb75a135"

    private const val GEMMA_4B_REPO = "google/gemma-3-4b-it-qat-q4_0-gguf"
    private const val GEMMA_4B_REV = "15f73f5eee9c28f53afefef5723e29680c2fc78a"
    private const val GEMMA_4B_FILE = "gemma-3-4b-it-q4_0.gguf"
    private const val GEMMA_4B_BYTES = 3_155_051_328L

    val all: List<BenchmarkModelCandidate> =
        listOf(
            BenchmarkModelCandidate(
                id = "gemma-3-1b-it-q4_k_m",
                displayName = "Gemma 3 1B IT (Q4_K_M)",
                family = ModelFamily.GEMMA,
                sizeClass = ModelSizeClass.CLASS_1B,
                repository = GEMMA_1B_REPO,
                revision = GEMMA_1B_REV,
                fileName = GEMMA_1B_FILE,
                expectedBytes = GEMMA_1B_BYTES,
                expectedSha256 = GEMMA_1B_SHA256,
                license = ModelLicense.GEMMA_TERMS_OF_USE,
                licenseUrl = GEMMA_LICENSE_URL,
                gated = false,
                downloadUrl = resolveUrl(GEMMA_1B_REPO, GEMMA_1B_REV, GEMMA_1B_FILE),
                notes = "Non-gated community GGUF conversion; requires owner decision on Gemma Terms of Use.",
            ),
            BenchmarkModelCandidate(
                id = "qwen3-1.7b-q8_0",
                displayName = "Qwen3 1.7B (Q8_0)",
                family = ModelFamily.QWEN,
                sizeClass = ModelSizeClass.CLASS_2B,
                repository = QWEN_1_7B_REPO,
                revision = QWEN_1_7B_REV,
                fileName = QWEN_1_7B_FILE,
                expectedBytes = QWEN_1_7B_BYTES,
                expectedSha256 = QWEN_1_7B_SHA256,
                license = ModelLicense.APACHE_2_0,
                licenseUrl = APACHE_LICENSE_URL,
                gated = false,
                downloadUrl = resolveUrl(QWEN_1_7B_REPO, QWEN_1_7B_REV, QWEN_1_7B_FILE),
                notes = "Non-gated, Apache-2.0 (GPLv3-compatible).",
            ),
            BenchmarkModelCandidate(
                id = "qwen3-4b-q4_k_m",
                displayName = "Qwen3 4B (Q4_K_M)",
                family = ModelFamily.QWEN,
                sizeClass = ModelSizeClass.CLASS_4B,
                repository = QWEN_4B_REPO,
                revision = QWEN_4B_REV,
                fileName = QWEN_4B_FILE,
                expectedBytes = QWEN_4B_BYTES,
                expectedSha256 = QWEN_4B_SHA256,
                license = ModelLicense.APACHE_2_0,
                licenseUrl = APACHE_LICENSE_URL,
                gated = false,
                downloadUrl = resolveUrl(QWEN_4B_REPO, QWEN_4B_REV, QWEN_4B_FILE),
                notes = "Non-gated, Apache-2.0 (GPLv3-compatible).",
            ),
            BenchmarkModelCandidate(
                id = "gemma-3-4b-it-q4_0",
                displayName = "Gemma 3 4B IT QAT (Q4_0)",
                family = ModelFamily.GEMMA,
                sizeClass = ModelSizeClass.CLASS_4B,
                repository = GEMMA_4B_REPO,
                revision = GEMMA_4B_REV,
                fileName = GEMMA_4B_FILE,
                expectedBytes = GEMMA_4B_BYTES,
                expectedSha256 = null,
                license = ModelLicense.GEMMA_TERMS_OF_USE,
                licenseUrl = GEMMA_LICENSE_URL,
                gated = true,
                downloadUrl = resolveUrl(GEMMA_4B_REPO, GEMMA_4B_REV, GEMMA_4B_FILE),
                notes = "Manually gated (HTTP 401 for anonymous download); excluded from account-free app packs.",
            ),
        )

    /** Candidates that can be downloaded without a Hugging Face account. */
    val anonymousDownloadable: List<BenchmarkModelCandidate> = all.filterNot { it.gated }

    /** Finds a candidate matching a local GGUF file name (case-insensitive). */
    fun findByFileName(fileName: String): BenchmarkModelCandidate? =
        all.firstOrNull { it.fileName.equals(fileName, ignoreCase = true) }

    private fun resolveUrl(
        repository: String,
        revision: String,
        fileName: String,
    ): String = "https://huggingface.co/$repository/resolve/$revision/$fileName"
}
