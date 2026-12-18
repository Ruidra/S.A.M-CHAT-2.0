package com.example.data.local

import org.json.JSONArray
import org.json.JSONObject

data class PollOptionData(
    val id: String,
    val label: String,
    val votes: Int,
    val votedByMe: Boolean,
)

data class PollPayload(
    val question: String,
    val options: List<PollOptionData>,
)

data class SharedContactPayload(
    val name: String,
    val phoneE164: String,
)

data class SharedLocationPayload(
    val title: String,
    val latitude: Double,
    val longitude: Double,
)

object MessagePayloadHelper {
    fun encodePoll(question: String, optionLabels: List<String>): String {
        val cleanOpts = optionLabels.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val arr = JSONArray()
        cleanOpts.forEachIndexed { idx, label ->
            arr.put(
                JSONObject()
                    .put("id", "opt_$idx")
                    .put("label", label)
                    .put("votes", 0)
                    .put("votedByMe", false)
            )
        }
        return JSONObject()
            .put("question", question.trim())
            .put("options", arr)
            .toString()
    }

    fun decodePoll(raw: String): PollPayload? {
        return runCatching {
            val obj = JSONObject(raw)
            val question = obj.optString("question")
            val arr = obj.optJSONArray("options") ?: JSONArray()
            val opts = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        PollOptionData(
                            id = o.optString("id", "opt_$i"),
                            label = o.optString("label"),
                            votes = o.optInt("votes", 0),
                            votedByMe = o.optBoolean("votedByMe", false),
                        )
                    )
                }
            }
            PollPayload(question = question, options = opts)
        }.getOrNull()
    }

    fun togglePollVote(raw: String, optionId: String): String {
        val payload = decodePoll(raw) ?: return raw
        val arr = JSONArray()
        payload.options.forEach { opt ->
            val toggled = if (opt.id == optionId) {
                val nextVoted = !opt.votedByMe
                val nextVotes = if (nextVoted) opt.votes + 1 else (opt.votes - 1).coerceAtLeast(0)
                opt.copy(votedByMe = nextVoted, votes = nextVotes)
            } else {
                opt
            }
            arr.put(
                JSONObject()
                    .put("id", toggled.id)
                    .put("label", toggled.label)
                    .put("votes", toggled.votes)
                    .put("votedByMe", toggled.votedByMe)
            )
        }
        return JSONObject()
            .put("question", payload.question)
            .put("options", arr)
            .toString()
    }

    fun encodeContact(name: String, phoneE164: String): String {
        return JSONObject()
            .put("name", name.trim())
            .put("phoneE164", phoneE164.trim())
            .toString()
    }

    fun decodeContact(raw: String): SharedContactPayload? {
        return runCatching {
            val obj = JSONObject(raw)
            SharedContactPayload(
                name = obj.optString("name"),
                phoneE164 = obj.optString("phoneE164"),
            )
        }.getOrNull()
    }

    fun encodeLocation(title: String, latitude: Double, longitude: Double): String {
        return JSONObject()
            .put("title", title.trim())
            .put("lat", latitude)
            .put("lng", longitude)
            .toString()
    }

    fun decodeLocation(raw: String): SharedLocationPayload? {
        return runCatching {
            val obj = JSONObject(raw)
            SharedLocationPayload(
                title = obj.optString("title", "Shared Location"),
                latitude = obj.optDouble("lat", 23.8103),
                longitude = obj.optDouble("lng", 90.4125),
            )
        }.getOrNull()
    }
}
