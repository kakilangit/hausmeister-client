package io.github.kakilangit.hausmeister.core

import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.serializer
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

private val objects =
    listOf(
        serializer<Answer>(),
        serializer<Challenge>(),
        serializer<Command>(),
        serializer<Item>(),
        serializer<Items>(),
        serializer<PairAsk>(),
        serializer<Paired>(),
        serializer<Plan>(),
        serializer<PlanDocument>(),
        serializer<PlanRow>(),
        serializer<PlanSection>(),
        serializer<PlanTask>(),
        serializer<Plans>(),
        serializer<Projects>(),
        serializer<Queue>(),
        serializer<QueueRow>(),
    ).map { it.descriptor }.associateBy { it.serialName }

private val words =
    mapOf(
        "CommandAction" to serializer<CommandAction>().descriptor.let { action -> names(action) },
        "ItemKind" to ItemKind.entries.filter { it != ItemKind.Unknown }.map { it.word },
    )

private fun names(descriptor: SerialDescriptor): List<String> =
    (0 until descriptor.elementsCount).map {
        descriptor.getElementName(it)
    }

class SchemaTest {
    private val definitions: JsonObject =
        InterfaceJson
            .parseToJsonElement(File(assertNotNull(System.getProperty("contract.schema"))).readText())
            .jsonObject
            .getValue("components")
            .jsonObject
            .getValue("schemas")
            .jsonObject

    // A type the contract gains must get a Kotlin type, and no type may outlive the contract.
    @Test
    fun everyDefinitionHasAType() {
        assertEquals(definitions.keys, objects.keys + words.keys)
    }

    // Properties, their shapes and which are required equal the schema's.
    @Test
    fun typesMatchTheSchema() {
        objects.forEach { (name, type) ->
            val definition = definitions.getValue(name).jsonObject
            val properties = definition.getValue("properties").jsonObject
            val required = definition.getValue("required").jsonArray.map { it.jsonPrimitive.content }

            assertEquals(properties.mapValues { schemaShape(it.value.jsonObject) }, shapes(type), "properties of $name")
            val notOptional = names(type).filterIndexed { at, _ -> !type.isElementOptional(at) }
            assertEquals(required.toSet(), notOptional.toSet(), "required of $name")
        }
    }

    @Test
    fun wordsMatchTheSchema() {
        words.forEach { (name, known) ->
            val listed =
                definitions
                    .getValue(name)
                    .jsonObject
                    .getValue("enum")
                    .jsonArray
            assertEquals(listed.map { it.jsonPrimitive.content }, known, "words of $name")
        }
    }

    private fun shapes(type: SerialDescriptor): Map<String, String> =
        names(type).withIndex().associate { (at, name) -> name to typeShape(type.getElementDescriptor(at)) }

    private fun schemaShape(property: JsonObject): String {
        property["\$ref"]?.let { return it.jsonPrimitive.content.substringAfterLast('/') }
        return when (val type = property.getValue("type")) {
            is JsonArray -> {
                type.joinToString("|") { it.jsonPrimitive.content }
            }

            is JsonPrimitive -> {
                when (type.content) {
                    "array" -> "array<${schemaShape(property.getValue("items").jsonObject)}>"
                    "integer" -> integerShape(property)
                    else -> type.content
                }
            }

            is JsonObject -> {
                error("a type is a word or a list of words")
            }
        }
    }

    // OpenAPI says an unsigned integer as a signed format with a minimum of zero.
    private fun integerShape(property: JsonObject): String {
        val format = property.getValue("format").jsonPrimitive.content
        return if (property["minimum"]?.jsonPrimitive?.content == "0") "u$format" else format
    }

    private fun typeShape(type: SerialDescriptor): String {
        val name =
            when {
                type.kind == StructureKind.LIST -> "array<${typeShape(type.getElementDescriptor(0))}>"
                type.serialName == "kotlin.UInt" -> "uint32"
                type.serialName == "kotlin.ULong" -> "uint64"
                type.kind == PrimitiveKind.BOOLEAN -> "boolean"
                type.kind == PrimitiveKind.STRING && type.serialName.startsWith("kotlin.String") -> "string"
                type.kind == StructureKind.CLASS || type.kind == SerialKind.ENUM -> type.serialName
                type.kind == PrimitiveKind.STRING -> type.serialName
                else -> "unmapped ${type.serialName}"
            }
        return if (type.isNullable) "$name|null" else name
    }
}
