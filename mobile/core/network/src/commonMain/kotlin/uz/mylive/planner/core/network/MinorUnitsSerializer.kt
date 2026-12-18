package uz.mylive.planner.core.network

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonUnquotedLiteral
import kotlinx.serialization.ExperimentalSerializationApi
import uz.mylive.planner.core.common.MinorUnits

/**
 * Reads a JSON money number (`125000.50`, as the server's BigDecimal writes it) straight into exact
 * minor units, without passing through a Double. Writes it back as a plain decimal number.
 */
object MinorUnitsSerializer : KSerializer<Long> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("MinorUnits", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Long {
        val text = if (decoder is JsonDecoder) {
            (decoder.decodeJsonElement() as? JsonPrimitive)?.content
        } else decoder.decodeString()
        return text?.let { MinorUnits.parse(it) } ?: throw SerializationException("Not a money amount: $text")
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: Long) {
        val text = MinorUnits.toDecimalString(value)
        if (encoder is JsonEncoder) encoder.encodeJsonElement(JsonUnquotedLiteral(text)) else encoder.encodeString(text)
    }
}
