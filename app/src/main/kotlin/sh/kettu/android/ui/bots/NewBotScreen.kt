package sh.kettu.android.ui.bots
import sh.kettu.android.app.words
import sh.kettu.android.ui.common.KeptPart
import sh.kettu.android.ui.common.ModelWithOrigin
import sh.kettu.android.ui.common.PlainTextField
import sh.kettu.android.ui.common.rememberKeptLive
import sh.kettu.android.ui.common.rememberKeptOpen
import sh.kettu.android.ui.common.rememberKeptScope
import sh.kettu.android.ui.common.rememberKeptState
import sh.kettu.android.ui.common.topSafeInsetPadding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import sh.kettu.android.ui.common.HorizontalDivider
import sh.kettu.android.ui.common.KettuCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import sh.kettu.android.app.AppModel
import sh.kettu.android.app.HostModel
import sh.kettu.android.app.KettuStrings
import sh.kettu.android.app.ModelLabel
import sh.kettu.android.app.modelLabel
import sh.kettu.android.app.selectableModels
import sh.kettu.android.theme.AgentMark
import sh.kettu.android.theme.HostSystemIcon
import sh.kettu.android.theme.KettuIcon
import sh.kettu.android.theme.KettuIconView
import sh.kettu.android.theme.KettuMonoFont
import sh.kettu.android.theme.KettuType
import sh.kettu.android.theme.LocalLanguageVersion
import sh.kettu.android.theme.Palette
import sh.kettu.android.ui.common.KettuCouiMenuItem
import sh.kettu.android.ui.common.KettuCouiMoreMenu
import com.itos.coui.menu.couiMenuAnchor
import com.itos.coui.menu.rememberCouiMenuAnchor
import sh.kettu.android.ui.common.kettuCouiGlassCapsule
import sh.kettu.android.ui.common.kettuCouiPressMotion
import sh.kettu.android.ui.common.KettuButton
import sh.kettu.android.ui.common.KettuButtonStyle
import sh.kettu.android.ui.common.KettuFormTextField
import sh.kettu.android.ui.common.bottomSafeInsetPadding
import sh.kettu.android.ui.common.collectKeyedHostStates
import sh.kettu.android.ui.common.filterEffectiveOnlineHosts
import sh.kettu.android.ui.session.SessionBackButton
import sh.kettu.kit.client.answerBotChange
import sh.kettu.kit.model.BotAvatar
import sh.kettu.kit.model.BotChangeEntry
import sh.kettu.kit.model.BotDraft
import sh.kettu.kit.model.BotExampleSpec
import sh.kettu.kit.model.BotGrant
import sh.kettu.kit.model.BotGrantLevel
import sh.kettu.kit.model.BotLimits
import sh.kettu.kit.model.menuAgents
import com.itos.coui.scroll.rememberCouiOverscrollEffect

/**
 * Push-style Bot creation wizard matching iOS `NewBotPage.swift`:
 * - Top `Examples` menu with 3 built-in starter templates (`BotExampleSpec.ALL`)
 * - Avatar picker (`BotAvatarPickerSheet`), Home computer picker, name / `@handle` / summary
 * - Agent, model, default chat level, initial resources (`BotAddResourceSheet`), and `ROLE.md`
 * - Supports `bot_change` `"Edit first"` prefill and confirms the card upon creation
 */
@Composable
fun NewBotScreen(
    app: AppModel,
    initialHostId: String?,
    prefill: NewBotPrefill?,
    onCreated: (hostId: String, botId: String) -> Unit,
    onBack: () -> Unit,
) {
    val _lang = LocalLanguageVersion.current
    val colors = Palette.colors
    val scope = rememberKeptScope()
    val appState by app.state.collectAsState()

    val allHostPairs = collectKeyedHostStates(appState.hosts)
    val onlineHostPairs = remember(allHostPairs) {
        filterEffectiveOnlineHosts(
            hostStates = allHostPairs,
            hostIdOf = HostModel::id,
        )
    }
    val onlineHosts = remember(onlineHostPairs) { onlineHostPairs.map { it.first } }
    var selectedHostId by rememberKeptState("host:${onlineHosts.size}") {
        initialHostId?.takeIf { id -> onlineHosts.any { it.id == id } }
            ?: onlineHosts.firstOrNull()?.id
            ?: initialHostId
            ?: appState.hosts.firstOrNull()?.id
    }
    val host: HostModel? = remember(appState.hosts, onlineHosts, selectedHostId) {
        selectedHostId?.let { app.hostById(it) } ?: onlineHosts.firstOrNull()
    }
    val hostState = host?.let { target ->
        allHostPairs.firstOrNull { it.first.id == target.id }?.second
            ?: key(target.id, target.state) { target.state.collectAsState().value }
    }

    LaunchedEffect(host?.id) {
        if (host != null && host.isOnline) {
            host.refreshAgentOptions()
            host.refreshBotTargets()
            host.refreshSshServers()
        }
    }

    var avatar by rememberKeptState("avatar") { prefill?.avatar ?: BotAvatar.DEFAULT }
    var name by rememberKeptState("name") { prefill?.name.orEmpty() }
    var handle by rememberKeptState("handle") { prefill?.handle.orEmpty() }
    var description by rememberKeptState("description") { prefill?.description.orEmpty() }
    var roleMarkdown by rememberKeptState("role") { prefill?.roleMarkdown.orEmpty() }
    var grants by rememberKeptState("grants") { prefill?.grants.orEmpty() }
    var limits by rememberKeptState("limits") { BotLimits.STANDARD }
    var defaultChatLevel by rememberKeptState("level") { prefill?.defaultChatLevel ?: BotGrantLevel.COMMANDS }

    val availableAgents = remember(hostState?.agents) {
        val raw = hostState?.agents.orEmpty()
        val listed = raw.menuAgents()
        if (listed.isNotEmpty()) listed else raw
    }
    var agentId by rememberKeptState("agent:${availableAgents.size}") {
        prefill?.agentId?.takeIf { it.isNotBlank() }
            ?: availableAgents.firstOrNull()?.id
            ?: "claude-code"
    }
    var model by rememberKeptState("model") { prefill?.model.orEmpty() }
    var effort by rememberKeptState("effort") { prefill?.effort.orEmpty() }

    var examplesMenuOpen by rememberKeptOpen("examples-menu")
    var hostMenuOpen by rememberKeptOpen("host-menu")
    var agentMenuOpen by rememberKeptOpen("agent-menu")
    var modelMenuOpen by rememberKeptOpen("model-menu")
    var levelMenuOpen by rememberKeptOpen("level-menu")
    var avatarPickerOpen by rememberKeptOpen("avatar-picker")
    var addResourceOpen by rememberKeptOpen("add-resource")
    var creating by rememberKeptOpen("creating")
    var error by rememberKeptLive<String?>("failed") { null }

    fun applyExample(spec: BotExampleSpec) {
        avatar = spec.avatar
        name = BotV2Labels.exampleTitle(spec)
        handle = spec.defaultHandle
        description = BotV2Labels.exampleSubtitle(spec)
        roleMarkdown = BotV2Labels.exampleRoleMarkdown(spec)
        defaultChatLevel = spec.defaultChatLevel
        limits = spec.limits
    }

    val agentEntry = remember(hostState?.agentOptions, agentId) {
        hostState?.agentOptions?.firstOrNull { it.agentId == agentId }
    }
    val modelChoices = remember(hostState?.agentOptions, hostState?.providers, hostState?.agentProviders, agentId) {
        hostState?.selectableModels(agentId).orEmpty()
    }

    sh.kettu.android.ui.common.KettuBlurredOverlayScaffold(
        surfaceColor = colors.app,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .topSafeInsetPadding()
                    .height(54.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SessionBackButton(otherWaitingCount = 0, onClick = onBack)
                Text(
                    text = KettuStrings.t("New Bot"),
                    style = KettuType.navTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                val examplesAnchor = com.itos.coui.menu.rememberCouiMenuAnchor()
                Box {
                    Row(
                        modifier = Modifier
                            .couiMenuAnchor(examplesAnchor)
                            .kettuCouiPressMotion()
                            .kettuCouiGlassCapsule(shadowElevation = 4.dp)
                            .clip(com.itos.coui.shape.CouiCapsuleShape)
                            .clickable { examplesMenuOpen = true }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        KettuIconView(icon = KettuIcon.Sparkles, size = 14.dp, tint = colors.control)
                        Text(
                            text = KettuStrings.t("Examples"),
                            style = KettuType.tag.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.ink,
                        )
                    }
                    KettuCouiMoreMenu(
                        expanded = examplesMenuOpen,
                        onDismissRequest = { examplesMenuOpen = false },
                        anchor = examplesAnchor,
                        items = BotExampleSpec.ALL.map { spec ->
                            KettuCouiMenuItem(
                                id = spec.defaultHandle,
                                label = BotV2Labels.exampleTitle(spec),
                                subtitle = "@${spec.defaultHandle}",
                                leadingContent = { size ->
                                    BotAvatarView(
                                        avatar = spec.avatar,
                                        name = BotV2Labels.exampleTitle(spec),
                                        size = size,
                                    )
                                },
                                onClick = { applyExample(spec) },
                            )
                        },
                    )
                }
            }
        },
    ) { topOverlayPadding ->
        LazyColumn(
            overscrollEffect = rememberCouiOverscrollEffect(),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topOverlayPadding + 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Identity header (Avatar + Name + Handle + Summary)
            item(key = "newbot_identity") {
                BotFormSectionCard(title = KettuStrings.t("Identity")) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { avatarPickerOpen = true },
                            ) {
                                BotAvatarView(
                                    avatar = avatar,
                                    name = name.ifBlank { "B" },
                                    size = 58.dp,
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                BotInlineField(
                                    value = name,
                                    onValueChange = { name = it.take(48) },
                                    placeholder = KettuStrings.t("Bot name"),
                                )
                                BotInlineField(
                                    value = handle,
                                    onValueChange = { raw ->
                                        handle = raw.lowercase().filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(24)
                                    },
                                    placeholder = "@handle",
                                    mono = true,
                                )
                            }
                        }
                        BotInlineField(
                            value = description,
                            onValueChange = { description = it.take(200) },
                            placeholder = KettuStrings.t("Short description (optional)"),
                        )
                    }
                }
            }

            // Home computer selector (when 2+ hosts exist)
            if (appState.hosts.size > 1 && host != null) {
                item(key = "newbot_host") {
                    BotFormSectionCard(title = KettuStrings.t("Home computer")) {
                        val hostAnchor = rememberCouiMenuAnchor()
                        Box(modifier = Modifier.couiMenuAnchor(hostAnchor)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { hostMenuOpen = true }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                HostSystemIcon(
                                    system = hostState?.platform ?: "darwin",
                                    size = 17.dp,
                                    tint = colors.ink2,
                                )
                                Text(
                                    text = hostState?.name ?: host.id,
                                    style = KettuType.rowTitle.copy(fontSize = 15.sp),
                                    color = colors.ink,
                                    modifier = Modifier.weight(1f),
                                )
                                KettuIconView(icon = KettuIcon.ChevronDown, size = 14.dp, tint = colors.ink3)
                            }
                            KettuCouiMoreMenu(
                                expanded = hostMenuOpen,
                                onDismissRequest = { hostMenuOpen = false },
                                anchor = hostAnchor,
                                showSelectionCheckmark = true,
                                items = onlineHostPairs.map { (candidate, st) ->
                                    KettuCouiMenuItem(
                                        id = candidate.id,
                                        label = st.name,
                                        selected = candidate.id == host.id,
                                        onClick = { selectedHostId = candidate.id },
                                    )
                                },
                            )
                        }
                    }
                }
            }

            // Agent, Model, Default Chat Level
            item(key = "newbot_engine") {
                BotFormSectionCard(title = KettuStrings.t("Default agent & level")) {
                    // Agent row
                    val agentAnchor = rememberCouiMenuAnchor()
                    Box(modifier = Modifier.couiMenuAnchor(agentAnchor)) {
                        val agentName = availableAgents.firstOrNull { it.id == agentId }?.name ?: agentId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = availableAgents.isNotEmpty()) { agentMenuOpen = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AgentMark(agentId = agentId, size = 18.dp)
                            Text(text = KettuStrings.t("Agent"), style = KettuType.facts, color = colors.ink3)
                            Spacer(Modifier.weight(1f))
                            Text(text = agentName, style = KettuType.facts.copy(fontWeight = FontWeight.Medium), color = colors.ink)
                            KettuIconView(icon = KettuIcon.ChevronDown, size = 14.dp, tint = colors.ink3)
                        }
                        KettuCouiMoreMenu(
                            expanded = agentMenuOpen,
                            onDismissRequest = { agentMenuOpen = false },
                            anchor = agentAnchor,
                            showSelectionCheckmark = true,
                            items = availableAgents.map { a ->
                                KettuCouiMenuItem(
                                    id = a.id,
                                    label = a.name,
                                    selected = a.id == agentId,
                                    onClick = {
                                        agentId = a.id
                                        model = ""
                                        effort = ""
                                    },
                                )
                            },
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle)

                    // Model row
                    val modelAnchor = rememberCouiMenuAnchor()
                    Box(modifier = Modifier.couiMenuAnchor(modelAnchor)) {
                        val modelDisplay = hostState?.modelLabel(agentId, model)
                            ?: ModelLabel(null, model.ifBlank { KettuStrings.t("Agent default") })
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = modelChoices.isNotEmpty()) { modelMenuOpen = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(text = KettuStrings.t("Model"), style = KettuType.facts, color = colors.ink3)
                            Spacer(Modifier.weight(1f))
                            ModelWithOrigin(
                                origin = modelDisplay.origin,
                                name = modelDisplay.name,
                                nameStyle = KettuType.facts.copy(fontWeight = FontWeight.Medium),
                                quietStyle = KettuType.facts,
                                quietColor = colors.ink3,
                            )
                            if (modelChoices.isNotEmpty()) {
                                KettuIconView(icon = KettuIcon.ChevronDown, size = 14.dp, tint = colors.ink3)
                            }
                        }
                        KettuCouiMoreMenu(
                            expanded = modelMenuOpen,
                            onDismissRequest = { modelMenuOpen = false },
                            anchor = modelAnchor,
                            showSelectionCheckmark = true,
                            items = buildList {
                                add(
                                    KettuCouiMenuItem(
                                        id = "__default__",
                                        label = KettuStrings.t("Agent default"),
                                        selected = model.isBlank(),
                                        onClick = { model = "" },
                                    ),
                                )
                                modelChoices.forEach { ch ->
                                    add(
                                        KettuCouiMenuItem(
                                            id = ch.value,
                                            label = ch.name,
                                            subtitle = ch.line.takeIf { it.isNotBlank() },
                                            selected = ch.value == model,
                                            onClick = { model = ch.value },
                                        ),
                                    )
                                }
                            },
                        )
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle)

                    // Default chat level row
                    val levelAnchor = rememberCouiMenuAnchor()
                    Box(modifier = Modifier.couiMenuAnchor(levelAnchor)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { levelMenuOpen = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(text = KettuStrings.t("Default chat level"), style = KettuType.facts, color = colors.ink3)
                            Spacer(Modifier.weight(1f))
                            BotGrantLevelPill(defaultChatLevel)
                            KettuIconView(icon = KettuIcon.ChevronDown, size = 14.dp, tint = colors.ink3)
                        }
                        KettuCouiMoreMenu(
                            expanded = levelMenuOpen,
                            onDismissRequest = { levelMenuOpen = false },
                            anchor = levelAnchor,
                            showSelectionCheckmark = true,
                            items = BotGrantLevel.entries.map { lvl ->
                                KettuCouiMenuItem(
                                    id = lvl.name,
                                    label = BotV2Labels.grantLevelLabel(lvl),
                                    subtitle = BotV2Labels.grantLevelSummary(lvl),
                                    selected = lvl == defaultChatLevel,
                                    isDestructive = lvl == BotGrantLevel.FULL,
                                    onClick = { defaultChatLevel = lvl },
                                )
                            },
                        )
                    }
                }
            }

            // Initial resources
            item(key = "newbot_resources") {
                BotFormSectionCard(
                    title = KettuStrings.t("Resources"),
                    headerTrailing = if (host != null && host.isOnline) {
                        {
                            Text(
                                text = KettuStrings.t("+ Add"),
                                style = KettuType.tag.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.control,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { addResourceOpen = true }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    } else null,
                ) {
                    if (grants.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = host?.isOnline == true) { addResourceOpen = true }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            KettuIconView(icon = KettuIcon.PlusCircle, size = 17.dp, tint = colors.control)
                            Text(
                                text = KettuStrings.t("Add projects, folders, computers, or SSH servers"),
                                style = KettuType.facts,
                                color = colors.ink2,
                            )
                        }
                    } else {
                        grants.forEachIndexed { idx, grant ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                KettuIconView(icon = BotV2Labels.grantKindIcon(grant), size = 16.dp, tint = colors.ink2)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = BotV2Labels.grantTitle(grant),
                                        style = KettuType.facts.copy(fontWeight = FontWeight.Medium),
                                        color = colors.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = BotV2Labels.grantSubtitle(grant, hostState?.name),
                                        style = KettuType.tag,
                                        color = colors.ink3,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                when (grant) {
                                    is BotGrant.Ssh -> BotSshLevelPill(grant.level)
                                    is BotGrant.Project -> BotGrantLevelPill(grant.level)
                                    is BotGrant.Folder -> BotGrantLevelPill(grant.level)
                                    is BotGrant.Computer -> BotGrantLevelPill(grant.level)
                                    is BotGrant.McpTool -> BotMiniTag(
                                        text = KettuStrings.t("Always allow"),
                                        fg = colors.control,
                                        bg = colors.controlTint,
                                    )
                                }
                                KettuIconView(
                                    icon = KettuIcon.Close,
                                    size = 15.dp,
                                    tint = colors.faint,
                                    modifier = Modifier.clickable {
                                        grants = grants.filterNot { it.id == grant.id }
                                    },
                                )
                            }
                            if (idx < grants.lastIndex) {
                                HorizontalDivider(thickness = 0.5.dp, color = colors.lineSubtle)
                            }
                        }
                    }
                }
            }

            // ROLE.md editor
            item(key = "newbot_role") {
                BotFormSectionCard(title = "ROLE.md") {
                    KettuFormTextField(
                        value = roleMarkdown,
                        onValueChange = { roleMarkdown = it },
                        placeholder = KettuStrings.t("Instructions, responsibilities, and delivery rules for this Bot…"),
                        mono = true,
                        singleLine = false,
                        minLines = 5,
                        maxLines = 14,
                        showBorder = false,
                        containerColor = Color.Transparent,
                        contentPadding = PaddingValues(14.dp),
                        textStyle = KettuType.code.copy(fontSize = 13.sp, color = colors.ink),
                    )
                }
            }

            if (!error.isNullOrBlank()) {
                item(key = "newbot_err") {
                    Text(text = error!!, style = KettuType.facts, color = colors.dangerStrong)
                }
            }
        }

        // Bottom Create CTA
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.card)
                .bottomSafeInsetPadding(minBottomWhenNoNavBar = 10.dp),
        ) {
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                KettuButton(
                    text = if (creating) KettuStrings.t("Creating…") else KettuStrings.t("Create Bot"),
                    style = KettuButtonStyle.Primary,
                    enabled = host != null && host.isOnline && name.trim().isNotEmpty() && !creating,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val h = host ?: return@KettuButton
                        creating = true
                        error = null
                        scope.launch {
                            val draft = BotDraft(
                                name = name.trim(),
                                handle = handle.trim().takeIf { it.isNotEmpty() },
                                description = description.trim(),
                                avatar = avatar,
                                agentId = agentId,
                                model = model.trim().takeIf { it.isNotEmpty() },
                                effort = effort.trim().takeIf { it.isNotEmpty() },
                                grants = grants,
                                limits = limits,
                                roleMarkdown = roleMarkdown.trim(),
                                chatLevel = defaultChatLevel,
                            )
                            h.createBot(draft)
                                .onSuccess { created ->
                                    if (!prefill?.changeSessionId.isNullOrBlank() && !prefill?.changeRequestId.isNullOrBlank()) {
                                        runCatching {
                                            h.client.answerBotChange(
                                                sessionId = prefill!!.changeSessionId!!,
                                                entryId = prefill.changeRequestId!!,
                                                decision = BotChangeEntry.Decision.CONFIRM,
                                                createdBotId = created.id,
                                            )
                                        }
                                    }
                                    creating = false
                                    onCreated(h.id, created.id)
                                }
                                .onFailure { err ->
                                    creating = false
                                    error = host.words(err) ?: KettuStrings.t("Failed to create Bot")
                                }
                        }
                    },
                )
            }
        }
    }

    KeptPart("avatar", open = avatarPickerOpen) {
        if (avatarPickerOpen) {
            BotAvatarPickerSheet(
                initialAvatar = avatar,
                botName = name.ifBlank { "B" },
                onPick = { avatar = it },
                onDismiss = { avatarPickerOpen = false },
            )
        }
    }

    KeptPart("resource", open = addResourceOpen) {
        if (addResourceOpen && host != null) {
            BotAddResourceSheet(
                host = host,
                existingGrants = grants,
                onAdd = { added ->
                    grants = BotGrant.merging(grants, listOf(added))
                    addResourceOpen = false
                },
                onDismiss = { addResourceOpen = false },
            )
        }
    }
}

@Composable
internal fun BotInlineField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    mono: Boolean = false,
    modifier: Modifier = Modifier,
) {
    KettuFormTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        mono = mono,
        singleLine = true,
        showBorder = false,
        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 9.dp),
        textStyle = (if (mono) KettuType.code.copy(fontSize = 13.sp) else KettuType.facts).copy(color = Palette.colors.ink),
        modifier = modifier,
    )
}
