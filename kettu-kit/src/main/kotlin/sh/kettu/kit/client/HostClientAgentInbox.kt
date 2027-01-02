package sh.kettu.kit.client

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import sh.kettu.kit.core.HostRpcException
import sh.kettu.kit.core.int
import sh.kettu.kit.model.AgentInboxAnswer
import sh.kettu.kit.model.AgentInboxItem
import sh.kettu.kit.model.AgentInboxListResponse
import sh.kettu.kit.model.AgentInboxListStatus
import sh.kettu.kit.model.AgentInboxRemoveSenderResult
import sh.kettu.kit.model.AgentInboxSender
import sh.kettu.kit.model.ModelJson

// ============================================================================
// HostClient RPC extensions for non-blocking Agent Inbox (`agentInbox.*`).
// Compatible with older hosts via graceful degradation on `unknown_method`.
// ============================================================================

/**
 * Lists non-blocking Agent messages and muted senders from the host (`agentInbox.list`).
 * Passes `finished: true` by default so newer hosts include automatic turn-completion reports
 * and return `muted` to signal sender-action support. Older hosts degrade to empty items and `muted = null`.
 */
suspend fun HostClient.agentInboxListResponse(
    status: AgentInboxListStatus = AgentInboxListStatus.ALL,
    limit: Int? = null,
    finished: Boolean = true,
): AgentInboxListResponse = try {
    val params = buildJsonObject {
        put("status", status.rawValue)
        if (limit != null) put("limit", limit)
        if (finished) put("finished", true)
    }
    val result = channel.request("agentInbox.list", params) as? JsonObject
    val itemsArr = result?.get("items") as? JsonArray
    val items = itemsArr?.mapNotNull {
        runCatching { ModelJson.decodeFromJsonElement<AgentInboxItem>(it) }.getOrNull()
    }.orEmpty()
    val muted = (result?.get("muted") as? JsonArray)?.mapNotNull {
        runCatching { ModelJson.decodeFromJsonElement<AgentInboxSender>(it) }.getOrNull()
    }
    AgentInboxListResponse(items = items, muted = muted)
} catch (e: HostRpcException) {
    if (e.isMethodUnavailable) AgentInboxListResponse(emptyList(), null) else throw e
}

/**
 * Lists non-blocking Agent inbox items (`agentInbox.list`).
 * Gracefully degrades to an empty list on older hosts that predate `agentInbox.*`.
 */
suspend fun HostClient.agentInboxList(
    status: AgentInboxListStatus = AgentInboxListStatus.ALL,
    limit: Int? = null,
    finished: Boolean = true,
): List<AgentInboxItem> = agentInboxListResponse(status = status, limit = limit, finished = finished).items

/** Mutes or unmutes a sender in the Inbox (`agentInbox.mute`). */
suspend fun HostClient.agentInboxMute(
    sender: AgentInboxSender,
    muted: Boolean,
): List<AgentInboxSender> {
    val params = buildJsonObject {
        put("sender", sender.toJsonObject())
        put("muted", muted)
    }
    val result = channel.request("agentInbox.mute", params) as? JsonObject
        ?: throw HostRpcException.unreadable("Malformed response for agentInbox.mute")
    val arr = result["muted"] as? JsonArray ?: return emptyList()
    return arr.mapNotNull { runCatching { ModelJson.decodeFromJsonElement<AgentInboxSender>(it) }.getOrNull() }
}

/** Removes all messages of a sender from the Inbox (`agentInbox.removeSender`). */
suspend fun HostClient.agentInboxRemoveSender(
    sender: AgentInboxSender,
): AgentInboxRemoveSenderResult {
    val params = buildJsonObject { put("sender", sender.toJsonObject()) }
    val result = channel.request("agentInbox.removeSender", params) as? JsonObject
        ?: throw HostRpcException.unreadable("Malformed response for agentInbox.removeSender")
    return ModelJson.decodeFromJsonElement(result)
}

/** Restores a recently removed sender's messages (`agentInbox.restoreSender`). */
suspend fun HostClient.agentInboxRestoreSender(
    sender: AgentInboxSender,
): List<AgentInboxItem> {
    val params = buildJsonObject { put("sender", sender.toJsonObject()) }
    val result = channel.request("agentInbox.restoreSender", params) as? JsonObject
        ?: throw HostRpcException.unreadable("Malformed response for agentInbox.restoreSender")
    val arr = result["items"] as? JsonArray ?: return emptyList()
    return arr.mapNotNull { runCatching { ModelJson.decodeFromJsonElement<AgentInboxItem>(it) }.getOrNull() }
}

/** Answers a non-blocking Agent inbox item (`agentInbox.answer`) and returns the updated item. */
suspend fun HostClient.agentInboxAnswer(
    id: String,
    answer: AgentInboxAnswer,
    label: String? = null,
): AgentInboxItem {
    val params = buildJsonObject {
        put("id", id)
        put("answer", answer.toJsonElement())
        label?.trim()?.takeIf { it.isNotEmpty() }?.let { put("label", it) }
    }
    val result = channel.request("agentInbox.answer", params) as? JsonObject
        ?: throw HostRpcException.unreadable("Malformed response for agentInbox.answer")
    val itemEl = result["item"]
        ?: throw HostRpcException.unreadable("Missing item in agentInbox.answer response")
    return ModelJson.decodeFromJsonElement(itemEl)
}

/** Marks a single Agent inbox item read or unread (`agentInbox.markRead`). */
suspend fun HostClient.agentInboxMarkRead(
    id: String,
    unread: Boolean = false,
): AgentInboxItem {
    val params = buildJsonObject {
        put("id", id)
        put("unread", unread)
    }
    val result = channel.request("agentInbox.markRead", params) as? JsonObject
        ?: throw HostRpcException.unreadable("Malformed response for agentInbox.markRead")
    val itemEl = result["item"]
        ?: throw HostRpcException.unreadable("Missing item in agentInbox.markRead response")
    return ModelJson.decodeFromJsonElement(itemEl)
}

/**
 * Marks all unread Agent inbox items on this host as read (`agentInbox.markAllRead`).
 * Gracefully degrades to `0` on older hosts.
 */
suspend fun HostClient.agentInboxMarkAllRead(): Int = try {
    val result = channel.request("agentInbox.markAllRead", JsonObject(emptyMap())) as? JsonObject
    result?.int("count") ?: 0
} catch (e: HostRpcException) {
    if (e.isMethodUnavailable) 0 else throw e
}

/** Defers an open Agent inbox item until [untilMs] (or host default 1h when null) (`agentInbox.later`). */
suspend fun HostClient.agentInboxLater(
    id: String,
    untilMs: Long? = null,
): AgentInboxItem {
    val params = buildJsonObject {
        put("id", id)
        if (untilMs != null) put("until", untilMs)
    }
    val result = channel.request("agentInbox.later", params) as? JsonObject
        ?: throw HostRpcException.unreadable("Malformed response for agentInbox.later")
    val itemEl = result["item"]
        ?: throw HostRpcException.unreadable("Missing item in agentInbox.later response")
    return ModelJson.decodeFromJsonElement(itemEl)
}

/** Reopens a completed Agent inbox item back to open status (`agentInbox.reopen`). */
suspend fun HostClient.agentInboxReopen(id: String): AgentInboxItem {
    val result = channel.request(
        "agentInbox.reopen",
        buildJsonObject { put("id", id) },
    ) as? JsonObject ?: throw HostRpcException.unreadable("Malformed response for agentInbox.reopen")
    val itemEl = result["item"]
        ?: throw HostRpcException.unreadable("Missing item in agentInbox.reopen response")
    return ModelJson.decodeFromJsonElement(itemEl)
}

/** Archives an open Agent inbox item silently (`agentInbox.archive`). */
suspend fun HostClient.agentInboxArchive(id: String): AgentInboxItem {
    val result = channel.request(
        "agentInbox.archive",
        buildJsonObject { put("id", id) },
    ) as? JsonObject ?: throw HostRpcException.unreadable("Malformed response for agentInbox.archive")
    val itemEl = result["item"]
        ?: throw HostRpcException.unreadable("Missing item in agentInbox.archive response")
    return ModelJson.decodeFromJsonElement(itemEl)
}

/**
 * Bulk-archives open report notices on this host (`agentInbox.archiveReports`).
 * Gracefully degrades to `0` on older hosts.
 */
suspend fun HostClient.agentInboxArchiveReports(
    autoGeneratedOnly: Boolean = false,
): Int = try {
    val params = if (autoGeneratedOnly) {
        buildJsonObject { put("autoGeneratedOnly", true) }
    } else {
        JsonObject(emptyMap())
    }
    val result = channel.request("agentInbox.archiveReports", params) as? JsonObject
    result?.int("count") ?: 0
} catch (e: HostRpcException) {
    if (e.isMethodUnavailable) 0 else throw e
}
