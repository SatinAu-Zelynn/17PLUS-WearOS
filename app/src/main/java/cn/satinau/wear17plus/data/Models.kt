package cn.satinau.wear17plus.data

import kotlinx.serialization.Serializable

@Serializable
data class SatinAuUser(
    val id: Int = 0,
    val nickname: String = "",
    val email: String = "",
    val avatar: String? = null,
    val created_at: String? = null
)

@Serializable
data class QrCreateResponse(
    val sid: String,
    val pollSecret: String,
    val opticalProof: String,
    val expiresAt: Long
)

@Serializable
data class QrScannedUser(
    val nickname: String? = null,
    val avatar: String? = null
)

@Serializable
data class QrStatusResponse(
    val status: String, // pending | scanned | confirmed | cancelled | expired
    val token: String? = null,
    val user: SatinAuUser? = null
)

@Serializable
data class StudentInfo(
    val name: String = "",
    val studentNumber: String? = null,
    val studentNo: Int = 0
)

@Serializable
data class ClassInfo(
    val classId: String = "",
    val className: String = "",
    val students: List<StudentInfo> = emptyList()
)

@Serializable
data class ClassModifyConfig(
    val add: List<String> = emptyList(),
    val del: List<String> = emptyList(),
    val rename: Map<String, String> = emptyMap()
)

@Serializable
data class NextRollCallTarget(
    val classId: String = "",
    val name: String = "",
    val updatedAt: Long = 0L
)

@Serializable
data class Plus17State(
    val changed: Boolean = true,
    val enableCustom: Boolean = false,
    val mode: String = "replace", // "replace" | "modify"
    val customList: List<String> = emptyList(),
    val modifyConfig: Map<String, ClassModifyConfig> = emptyMap(),
    val originalClasses: List<ClassInfo> = emptyList(),
    val nextRollCall: NextRollCallTarget? = null,
    val updatedAt: Long = 0L,
    val source: String = "wearos"
)

@Serializable
data class Plus17PatchRequest(
    val enableCustom: Boolean? = null,
    val mode: String? = null,
    val customList: List<String>? = null,
    val modifyConfig: Map<String, ClassModifyConfig>? = null,
    val nextRollCall: NextRollCallTarget? = null,
    val clearNextRollCall: Boolean? = null,
    val source: String = "wearos"
)

@Serializable
data class Plus17PutResponse(
    val ok: Boolean = false,
    val updatedAt: Long = 0L,
    val state: Plus17State? = null
)
