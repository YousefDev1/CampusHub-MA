package com.sgu.app.core.network

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Shared lenient [Json] instance configured for the live Campus Hub backend.
 */
val sguApiJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

/**
 * Decodes either a JSON string (ULID) or a JSON number (internal auto-increment ID) as a [String].
 */
object FlexibleIdSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleId", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }

    override fun deserialize(decoder: Decoder): String {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return ""
        return (element as? JsonPrimitive)?.contentOrNull ?: ""
    }
}

/**
 * Decodes either a JSON number (`3`, `3.0`) or a Laravel decimal cast string (`"3.00"`) as [Double].
 */
object FlexibleDoubleSerializer : KSerializer<Double> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleDouble", PrimitiveKind.DOUBLE)

    override fun serialize(encoder: Encoder, value: Double) {
        encoder.encodeDouble(value)
    }

    override fun deserialize(decoder: Decoder): Double {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeDouble()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return 0.0
        val primitive = element as? JsonPrimitive ?: return 0.0
        return primitive.doubleOrNull ?: primitive.contentOrNull?.toDoubleOrNull() ?: 0.0
    }
}

/**
 * Decodes a JSON int, decimal, or numeric string as [Int].
 */
object FlexibleIntSerializer : KSerializer<Int> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleInt", PrimitiveKind.INT)

    override fun serialize(encoder: Encoder, value: Int) {
        encoder.encodeInt(value)
    }

    override fun deserialize(decoder: Decoder): Int {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeInt()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return 0
        val primitive = element as? JsonPrimitive ?: return 0
        return primitive.intOrNull
            ?: primitive.doubleOrNull?.toInt()
            ?: primitive.contentOrNull?.toDoubleOrNull()?.toInt()
            ?: 0
    }
}

/**
 * Decodes a nullable JSON number or decimal string as [Double?], returning `null` for `null`/blank/invalid.
 */
object NullableFlexibleDoubleSerializer : KSerializer<Double?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("NullableFlexibleDouble", PrimitiveKind.DOUBLE)

    override fun serialize(encoder: Encoder, value: Double?) {
        if (value == null) encoder.encodeNull() else encoder.encodeDouble(value)
    }

    override fun deserialize(decoder: Decoder): Double? {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeDouble()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return null
        val primitive = element as? JsonPrimitive ?: return null
        return primitive.doubleOrNull ?: primitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.toDoubleOrNull()
    }
}

/**
 * Decodes a nullable JSON int, decimal, or numeric string as [Int?], returning `null` for `null`/blank/invalid.
 */
object NullableFlexibleIntSerializer : KSerializer<Int?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("NullableFlexibleInt", PrimitiveKind.INT)

    override fun serialize(encoder: Encoder, value: Int?) {
        if (value == null) encoder.encodeNull() else encoder.encodeInt(value)
    }

    override fun deserialize(decoder: Decoder): Int? {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeInt()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return null
        val primitive = element as? JsonPrimitive ?: return null
        return primitive.intOrNull
            ?: primitive.doubleOrNull?.toInt()
            ?: primitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.toInt()
    }
}

/**
 * Handles Laravel/PHP payloads that serialize an empty associative array as `[]` instead of `{}` or `null`.
 */
open class PhpNullableObjectSerializer<T : Any>(
    private val delegate: KSerializer<T>,
) : KSerializer<T?> {
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: T?) {
        if (value == null) encoder.encodeNull() else encoder.encodeSerializableValue(delegate, value)
    }

    override fun deserialize(decoder: Decoder): T? {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeSerializableValue(delegate)
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull || element is JsonArray) return null
        return jsonDecoder.json.decodeFromJsonElement(delegate, element)
    }
}

object PhpNullableJsonObjectSerializer : KSerializer<JsonObject?> {
    override val descriptor: SerialDescriptor = JsonObject.serializer().descriptor

    override fun serialize(encoder: Encoder, value: JsonObject?) {
        if (value == null) {
            encoder.encodeNull()
        } else if (encoder is JsonEncoder) {
            encoder.encodeJsonElement(value)
        } else {
            encoder.encodeSerializableValue(JsonObject.serializer(), value)
        }
    }

    override fun deserialize(decoder: Decoder): JsonObject? {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeSerializableValue(JsonObject.serializer())
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull || element is JsonArray) return null
        return element as? JsonObject
    }
}

object PhpApiLinksSerializer : PhpNullableObjectSerializer<ApiLinks>(ApiLinks.serializer())
object PhpApiMetaSerializer : PhpNullableObjectSerializer<ApiMeta>(ApiMeta.serializer())

typealias FlexibleId = @Serializable(with = FlexibleIdSerializer::class) String
typealias FlexibleDouble = @Serializable(with = FlexibleDoubleSerializer::class) Double
typealias FlexibleInt = @Serializable(with = FlexibleIntSerializer::class) Int
typealias NullableFlexibleDouble = @Serializable(with = NullableFlexibleDoubleSerializer::class) Double?
typealias NullableFlexibleInt = @Serializable(with = NullableFlexibleIntSerializer::class) Int?

// ---------------------------------------------------------------------------
// Envelopes, Pagination & Errors
// ---------------------------------------------------------------------------

@Serializable
data class ApiResponse<T>(
    val data: T,
    val meta: ApiMeta? = null,
)

@Serializable
data class PaginatedApiResponse<T>(
    val data: List<T> = emptyList(),
    @Serializable(with = PhpApiLinksSerializer::class)
    val links: ApiLinks? = null,
    @Serializable(with = PhpApiMetaSerializer::class)
    val meta: ApiMeta? = null,
) {
    /**
     * Normalizes both custom `meta.pagination` and Laravel default `meta.{current_page, ...}`.
     */
    fun effectivePagination(): ApiPagination {
        meta?.pagination?.let { return it }
        return ApiPagination(
            current_page = meta?.current_page ?: 1,
            per_page = meta?.per_page ?: data.size.coerceAtLeast(1),
            total = meta?.total ?: data.size,
            last_page = meta?.last_page ?: 1,
        )
    }
}

@Serializable
data class ApiLinks(
    val first: String? = null,
    val last: String? = null,
    val prev: String? = null,
    val next: String? = null,
)

@Serializable
data class LaravelMetaLink(
    val url: String? = null,
    val label: String? = null,
    val active: Boolean = false,
)

@Serializable
data class ApiMeta(
    val request_id: String? = null,
    val timestamp: String? = null,
    val pagination: ApiPagination? = null,
    // Laravel default pagination meta fields (Variant C)
    val current_page: Int? = null,
    val from: Int? = null,
    val last_page: Int? = null,
    val links: List<LaravelMetaLink> = emptyList(),
    val path: String? = null,
    val per_page: Int? = null,
    val to: Int? = null,
    val total: Int? = null,
    // Cursor pagination (Variant D)
    val next_cursor: String? = null,
    val has_more: Boolean? = null,
)

@Serializable
data class ApiPagination(
    val current_page: Int = 1,
    val per_page: Int = 20,
    val total: Int = 0,
    val last_page: Int = 1,
)

@Serializable
data class ApiErrorResponse(
    val error: ApiErrorDetail? = null,
    val message: String? = null,
    @Serializable(with = PhpNullableJsonObjectSerializer::class)
    val errors: JsonObject? = null,
)

@Serializable
data class ApiErrorDetail(
    val code: String = "UNKNOWN_ERROR",
    val message: String = "An unexpected error occurred.",
    @Serializable(with = PhpNullableJsonObjectSerializer::class)
    val details: JsonObject? = null,
    val request_id: String? = null,
)
