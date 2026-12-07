package app.discair.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Serializable
data class MaqamTuningSystem(
    val id: String = "",
    val name: String = "",
    @SerialName("name_ar") val nameAr: String? = null,
)

@Serializable
data class MaqamJins(
    val id: String = "",
    val name: String = "",
    @SerialName("name_ar") val nameAr: String? = null,
    val degree: JsonPrimitive? = null,
) {
    val degreeText: String? get() = degree?.contentOrNull?.takeIf { it.isNotBlank() }
}

@Serializable
data class MaqamCitation(
    @SerialName("source_id") val sourceId: String? = null,
    val page: String? = null,
    val url: String? = null,
)

@Serializable
data class MaqamModulationNeighbor(
    val id: String = "",
    val name: String = "",
    @SerialName("name_ar") val nameAr: String? = null,
) {
    val genreTag: String
        get() {
            val trimmed = name.trim()
            for (prefix in listOf("maqām ", "maqam ", "Maqām ", "Maqam ")) {
                if (trimmed.startsWith(prefix)) return trimmed.removePrefix(prefix)
            }
            return trimmed
        }
}

@Serializable
data class MaqamInfo(
    val id: String = "",
    val name: String = "",
    @SerialName("name_ar") val nameAr: String? = null,
    val source: String = "diarmaqar",
    val url: String? = null,
    @SerialName("tuning_system") val tuningSystem: MaqamTuningSystem? = null,
    @SerialName("starting_note") val startingNote: String? = null,
    @SerialName("ascending_ajnas") val ascendingAjnas: List<MaqamJins> = emptyList(),
    @SerialName("descending_ajnas") val descendingAjnas: List<MaqamJins> = emptyList(),
    val citations: List<MaqamCitation> = emptyList(),
    @SerialName("modulation_neighbors") val modulationNeighbors: List<MaqamModulationNeighbor> = emptyList(),
)

@Serializable
data class WorkPoem(
    val source: String = "ar_wikisource",
    val title: String = "",
    val url: String? = null,
    val author: String? = null,
    val categories: List<String> = emptyList(),
    val excerpt: String = "",
    val rights: String? = null,
    @SerialName("rights_url") val rightsUrl: String? = null,
)

@Serializable
data class WorkEntity(
    val id: Int? = null,
    val mbid: String = "",
    @SerialName("canonical_name") val canonicalName: String = "",
    val type: String? = null,
)

@Serializable
data class WorkAlias(
    val alias: String = "",
    val kind: String? = null,
)

@Serializable
data class WorkSummary(
    val recordings: Int = 0,
    @SerialName("in_library") val inLibrary: Int = 0,
    val covers: Int = 0,
)

@Serializable
data class WorkRelation(
    val role: String? = null,
    val type: String? = null,
)

@Serializable
data class WorkContributor(
    val entity: WorkEntity = WorkEntity(),
    val relations: List<WorkRelation> = emptyList(),
)

@Serializable
data class WorkVersion(
    val recording: WorkEntity = WorkEntity(),
    val owned: Boolean = false,
    val attributes: List<String> = emptyList(),
)

@Serializable
data class WorkPage(
    val work: WorkEntity = WorkEntity(),
    val poem: WorkPoem? = null,
    @SerialName("maqam_info") val maqamInfo: MaqamInfo? = null,
    val aliases: List<WorkAlias> = emptyList(),
    val summary: WorkSummary = WorkSummary(),
    @SerialName("written_by") val writtenBy: List<WorkContributor> = emptyList(),
    val versions: List<WorkVersion> = emptyList(),
)
