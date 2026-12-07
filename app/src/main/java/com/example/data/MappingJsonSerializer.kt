package com.example.data

import com.example.model.ControllerMappingProfile
import com.example.model.DeckTarget
import com.example.model.MidiMappingEntry
import com.example.model.MidiMessageType
import com.example.model.VdjAction
import org.json.JSONArray
import org.json.JSONObject

object MappingJsonSerializer {

    fun toJson(profile: ControllerMappingProfile): String {
        val root = JSONObject().apply {
            put("id", profile.id)
            put("name", profile.name)
            put("devicePattern", profile.devicePattern)
            profile.vendorId?.let { put("vendorId", it) }
            profile.productId?.let { put("productId", it) }
            put("description", profile.description)
            put("isBuiltIn", profile.isBuiltIn)
            val arr = JSONArray()
            profile.entries.forEach { entry ->
                arr.put(
                    JSONObject().apply {
                        put("id", entry.id)
                        put("messageType", entry.messageType.name)
                        put("channel", entry.channel)
                        put("data1", entry.data1)
                        put("action", entry.action.name)
                        put("deckTarget", entry.deckTarget.name)
                        put("isRelative", entry.isRelative)
                    }
                )
            }
            put("mappings", arr)
        }
        return root.toString(2)
    }

    fun fromJson(jsonText: String, forceCustom: Boolean = false): Result<ControllerMappingProfile> {
        return runCatching {
            val root = JSONObject(jsonText.trim())
            val name = root.optString("name").trim()
            require(name.isNotEmpty()) { "Mapping JSON is missing a valid 'name' field." }

            val rawId = root.optString("id").trim()
            val id = if (rawId.isNotEmpty() && !forceCustom) {
                rawId
            } else {
                "custom_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${System.currentTimeMillis()}"
            }

            val devicePattern = root.optString("devicePattern", name)
            val vendorId = if (root.has("vendorId") && !root.isNull("vendorId")) root.getInt("vendorId") else null
            val productId = if (root.has("productId") && !root.isNull("productId")) root.getInt("productId") else null
            val description = root.optString("description", "")
            val isBuiltIn = if (forceCustom) false else root.optBoolean("isBuiltIn", false)

            val mappingsArray = root.optJSONArray("mappings")
                ?: throw IllegalArgumentException("Mapping JSON must include a 'mappings' array.")

            val entries = buildList {
                for (i in 0 until mappingsArray.length()) {
                    val obj = mappingsArray.getJSONObject(i)
                    val msgType = MidiMessageType.valueOf(obj.getString("messageType").uppercase())
                    val channel = obj.optInt("channel", 0).coerceIn(0, 15)
                    val data1 = obj.getInt("data1").coerceIn(0, 127)
                    val action = VdjAction.valueOf(obj.getString("action").uppercase())
                    val deckTarget = DeckTarget.valueOf(obj.getString("deckTarget").uppercase())
                    val isRelative = obj.optBoolean("isRelative", false)
                    val entryId = obj.optString("id", "m_${i}_${msgType.name}_${channel}_$data1")
                    add(
                        MidiMappingEntry(
                            id = entryId,
                            messageType = msgType,
                            channel = channel,
                            data1 = data1,
                            action = action,
                            deckTarget = deckTarget,
                            isRelative = isRelative
                        )
                    )
                }
            }

            ControllerMappingProfile(
                id = id,
                name = name,
                devicePattern = devicePattern,
                vendorId = vendorId,
                productId = productId,
                description = description,
                isBuiltIn = isBuiltIn,
                entries = entries
            )
        }
    }
}
