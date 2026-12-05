package app.keepwell.core

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import java.time.LocalTime

/** Days are stored as ISO dates ("2026-12-04"), readable in the file and stable across zones. */
object DaySerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("Day", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

/** Times of day are stored as "08:30". */
object TimeSerializer : KSerializer<LocalTime> {
    override val descriptor = PrimitiveSerialDescriptor("Time", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalTime) = encoder.encodeString("%02d:%02d".format(value.hour, value.minute))
    override fun deserialize(decoder: Decoder): LocalTime = LocalTime.parse(decoder.decodeString())
}

/**
 * The whole game as one versioned JSON document. A later version that changes a field's meaning
 * bumps [CURRENT] and migrates in [decode]; fields that are only added need no migration because
 * missing keys take their defaults.
 */
object Save {
    const val CURRENT = 6

    /** The first version in which army camps hold the army; older files get camps for their houses. */
    const val CAMPS = 5

    /**
     * The first version with four resources. Older files had eight: their stone becomes timber, lore
     * food, each relic [RELIC_IRON] iron, work embers one for one, and each old ember [OLD_EMBER]
     * new ones, so nothing the owner earned is lost. Habits that yielded stone or lore yield timber or food, and quarries and
     * libraries become lumber camps and farms at the same level and place.
     */
    const val RESOURCES = 6

    /** Iron for one relic of an older file. */
    const val RELIC_IRON = 25

    /** Embers for one ember of an older file: the work the trader charged for one, and work is now embers. */
    const val OLD_EMBER = 3

    private val OLD_RES = mapOf("Stone" to "Timber", "Lore" to "Food")
    private val OLD_KINDS = mapOf("Quarry" to "Lumber", "Library" to "Farm")

    /** How far an older file's tiles move to stay centred: villages were 16 tiles across in version 1 and 24 in versions 2 and 3. */
    private fun shift(version: Int) = (Village.SIZE - if (version < 2) 16 else 24) / 2

    /**
     * Version 3 dropped the Wonder. A Wonder or a Wonder site in an older file is taken away and its
     * whole cost paid back, its two relics as iron, so nothing the owner spent is lost.
     */
    val WONDER_REFUND = Stock(food = 800, timber = 900, iron = 150, embers = 120)

    private fun JsonObject.num(key: String) = this[key]?.jsonPrimitive?.intOrNull ?: 0

    /** An older file's eight-resource amount as four. */
    private fun fourResources(o: JsonObject): JsonObject = JsonObject(
        mapOf(
            "food" to JsonPrimitive(o.num("food") + o.num("lore")),
            "timber" to JsonPrimitive(o.num("timber") + o.num("stone")),
            "iron" to JsonPrimitive(o.num("iron") + o.num("relics") * RELIC_IRON),
            "embers" to JsonPrimitive(o.num("work") + o.num("embers") * OLD_EMBER),
        ),
    )

    /** Renames the old values of [field] in every object of the list at [key]. */
    private fun JsonObject.rename(key: String, field: String, names: Map<String, String>): JsonObject {
        val list = this[key]?.jsonArray ?: return this
        val renamed = list.map { e: JsonElement ->
            val o = e.jsonObject
            val old = o[field]?.jsonPrimitive?.content
            val new = names[old]
            if (new == null) o else JsonObject(o + (field to JsonPrimitive(new)))
        }
        return JsonObject(this + (key to JsonArray(renamed)))
    }

    /** Version [RESOURCES]: the store, habit yields and building kinds of an older file in four resources. */
    private fun migrateResources(state: JsonObject): JsonObject {
        var s = state
        s["store"]?.jsonObject?.let { s = JsonObject(s + ("store" to fourResources(it))) }
        s = s.rename("habits", "yields", OLD_RES).rename("buildings", "kind", OLD_KINDS).rename("sites", "kind", OLD_KINDS)
        return s
    }

    @Serializable
    private data class File(val version: Int, val state: GameState)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(state: GameState): String = json.encodeToString(File.serializer(), File(CURRENT, state))

    /**
     * Throws on a file from a newer app version rather than silently dropping what it cannot read.
     * Older files are migrated as JSON first, because a kind that no longer exists cannot be decoded.
     */
    fun decode(text: String): GameState {
        val root = json.parseToJsonElement(text).jsonObject
        val version = root.getValue("version").jsonPrimitive.int
        require(version <= CURRENT) { "Save file version $version is newer than this app ($CURRENT)" }
        var state = root["state"]?.jsonObject ?: JsonObject(emptyMap())
        var wonders = 0
        if (version < 3) {
            for (key in listOf("buildings", "sites")) {
                val list = state[key]?.jsonArray ?: continue
                val kept = list.filter { it.jsonObject["kind"]?.jsonPrimitive?.content != "Wonder" }
                wonders += list.size - kept.size
                state = JsonObject(state + (key to JsonArray(kept)))
            }
        }
        if (version < RESOURCES) state = migrateResources(state)
        var s = json.decodeFromJsonElement(GameState.serializer(), state)
        if (version < 4) {
            val d = shift(version)
            s = s.copy(
                buildings = s.buildings.map { it.copy(x = it.x + d, z = it.z + d) },
                sites = s.sites.map { it.copy(x = it.x + d, z = it.z + d) },
                walls = s.walls.map { it.copy(x = it.x + d, z = it.z + d) },
            )
        }
        repeat(wonders) { s = s.copy(store = s.store + WONDER_REFUND) }
        if (version < CAMPS) s = Camps.grant(s)
        return s
    }
}
