package com.example.hoicainay.ui.assistant

import androidx.annotation.StringRes
import com.example.hoicainay.R
import com.example.hoicainay.device.SettingsDestination
import java.text.Normalizer
import java.util.Locale

internal enum class GuideTopic(
    val id: String,
    @get:StringRes val title: Int,
    private vararg val keywords: String
) {
    MOBILE_DATA("mobile_data", R.string.topic_mobile_data, "du lieu di dong", "mang di dong", "4g", "5g"),
    WIFI("wifi", R.string.topic_wifi, "wifi", "wi fi", "internet", "vao mang", "mat mang", "ket noi mang"),
    BLUETOOTH("bluetooth", R.string.topic_bluetooth, "bluetooth", "ghep noi", "tai nghe khong day"),
    NOTIFICATIONS("notifications", R.string.topic_notifications, "thong bao", "khong bao tin nhan"),
    SOUND(
        "sound", R.string.topic_sound, "am thanh", "khong co tieng", "mat tieng", "tieng nho",
        "loa", "chuong", "am luong", "khong nghe"
    ),
    BRIGHTNESS(
        "brightness", R.string.topic_brightness, "do sang", "man hinh toi", "man hinh sang qua",
        "man hinh qua sang", "man hinh mo", "giam sang", "tang sang"
    ),
    DISPLAY(
        "text_size", R.string.topic_display, "co chu", "chu nho", "chu to", "chu tren dien thoai",
        "kich thuoc chu", "tang chu", "doc khong ro"
    ),
    STORAGE("storage", R.string.topic_storage, "bo nho", "dung luong", "day may", "het cho"),
    LOCATION("location", R.string.topic_location, "vi tri", "dinh vi", "gps"),
    LANGUAGE("language", R.string.topic_language, "ngon ngu", "doi sang tieng viet", "chuyen sang tieng viet"),
    ACCESSIBILITY("accessibility", R.string.topic_accessibility, "tro nang", "doc man hinh", "talkback", "tuong phan");

    companion object {
        private val marks = Regex("\\p{M}+")
        private val punctuation = Regex("[^a-z0-9]+")

        fun fromQuestion(question: String): GuideTopic? {
            val normalized = Normalizer.normalize(question.lowercase(Locale.ROOT), Normalizer.Form.NFD)
                .replace(marks, "")
                .replace('đ', 'd')
                .replace(punctuation, " ")
                .trim()
            val words = " $normalized "
            return entries.firstOrNull { topic ->
                topic.keywords.any { keyword -> " $keyword " in words }
            }
        }
    }
}

internal enum class GuideChoice(@get:StringRes val label: Int) {
    WORKED(R.string.worked),
    NOT_WORKED(R.string.did_not_work),
    ONLY_CALLS(R.string.guide_only_calls),
    ONLY_MEDIA(R.string.guide_only_media),
    OTHER_DEVICE_ONLINE(R.string.guide_other_device_online),
    OTHER_DEVICE_OFFLINE(R.string.guide_other_device_offline),
    UNSURE(R.string.guide_unsure),
    PHOTOS(R.string.guide_photos),
    APPS(R.string.guide_apps)
}

internal sealed interface GuideNode {
    val id: String
}

internal data class GuideOption(val choice: GuideChoice, val targetId: String)

internal data class GuideStep(
    override val id: String,
    @get:StringRes val instruction: Int,
    @get:StringRes val question: Int,
    val destination: SettingsDestination?,
    val options: List<GuideOption>
) : GuideNode

internal enum class GuideEnd(override val id: String) : GuideNode {
    RESOLVED("resolved"),
    NEEDS_HELP("needs_help")
}

internal class OfflineGuide(
    val topic: GuideTopic,
    private val startId: String,
    nodes: List<GuideNode>
) {
    private val nodesById = nodes.associateBy(GuideNode::id)

    init {
        require(nodes.all { it.id.isNotBlank() } && nodesById.size == nodes.size) {
            "${topic.id} has a blank or duplicate node ID"
        }
        require(nodesById[startId] is GuideStep) { "${topic.id} must start at an instruction" }

        for (step in nodes.filterIsInstance<GuideStep>()) {
            require(step.options.isNotEmpty() && step.options.distinctBy(GuideOption::choice).size == step.options.size) {
                "${topic.id}/${step.id} needs non-duplicate choices"
            }
            require(step.options.all { it.targetId in nodesById }) {
                "${topic.id}/${step.id} points to a missing node"
            }
        }

        val visiting = mutableSetOf<String>()
        val visited = mutableSetOf<String>()
        fun visit(id: String) {
            if (id in visited) return
            require(visiting.add(id)) { "${topic.id} has a cycle at $id" }
            val node = nodesById.getValue(id)
            if (node is GuideStep) node.options.forEach { visit(it.targetId) }
            visiting.remove(id)
            visited.add(id)
        }
        visit(startId)
        require(visited.size == nodes.size) { "${topic.id} has unreachable nodes" }
    }

    fun start(): GuideSession = checkNotNull(resume(startId))

    fun resume(stepId: String?): GuideSession? =
        (nodesById[stepId] as? GuideStep)?.let { GuideSession(this, it) }

    internal fun answer(step: GuideStep, choice: GuideChoice): GuideNode? =
        step.options.firstOrNull { it.choice == choice }?.let { nodesById.getValue(it.targetId) }
}

internal data class GuideSession(val guide: OfflineGuide, val step: GuideStep) {
    fun answer(choice: GuideChoice): GuideNode? = guide.answer(step, choice)
}
