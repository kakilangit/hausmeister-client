package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** What an item is. A newer server may say a word this client does not know: that is [Unknown]. */
@Serializable(with = ItemKindSerializer::class)
public enum class ItemKind(
    /** The word on the wire. */
    public val word: String,
) {
    MergeRelease("merge-release"),
    MergeBuild("merge-build"),
    ApproveDeployment("approve-deployment"),
    Blocked("blocked"),
    Failed("failed"),
    ReviewPlan("review-plan"),
    ReviewEpic("review-epic"),
    StartBuild("start-build"),
    Broken("broken"),
    Working("working"),
    Notice("notice"),
    Merged("merged"),
    PullOpened("pull-opened"),
    Built("built"),
    Deployed("deployed"),

    /** Not in the contract: show the item from its `what` and `title`. */
    Unknown("unknown"),
}

internal object ItemKindSerializer : KSerializer<ItemKind> {
    private val byWord = ItemKind.entries.associateBy { it.word }

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("ItemKind", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): ItemKind = byWord[decoder.decodeString()] ?: ItemKind.Unknown

    override fun serialize(
        encoder: Encoder,
        value: ItemKind,
    ) {
        encoder.encodeString(value.word)
    }
}
