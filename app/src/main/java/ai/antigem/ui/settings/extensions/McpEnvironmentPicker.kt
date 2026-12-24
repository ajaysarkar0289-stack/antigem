package ai.antigem.ui.settings

import ai.antigem.data.local.LaunchEnvironment
import ai.antigem.data.local.LaunchEnvironment.Entry
import ai.antigem.data.preferences.AuthPreferences
import ai.antigem.domain.model.AgentKind
import ai.antigem.i18n.L
import ai.antigem.ui.settings.agents.EnvironmentRestartNotice
import ai.antigem.ui.settings.agents.environmentScopes
import ai.antigem.ui.settings.components.SettingsRule
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** The MCP editors all persist literal KEY=value lines. Never resolve a private entry for this path. */
internal fun appendMcpVariable(text: String, entry: Entry): String? {
    val value = entry.publicValue ?: return null
    if (!LaunchEnvironment.validName(entry.name) || !LaunchEnvironment.validValue(value) || value != value.trim()) return null
    if (text.lineSequence().any { it.substringBefore('=').trim() == entry.name }) return null
    val separator = if (text.isEmpty() || text.endsWith('\n')) "" else "\n"
    return "$text$separator${entry.name}=$value"
}

private fun localTarget() = !AuthPreferences.isRemoteEndpoint() && AuthPreferences.pcOverride == null

@Composable
internal fun McpEnvironmentPicker(agent: AgentKind, text: String, modifier: Modifier, update: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Entry?>(null) }
    TextButton(onClick = { open = true }, modifier = modifier) {
        Icon(Icons.Outlined.Add, null)
        Spacer(Modifier.width(6.dp))
        Text(L.settings.environment.pick)
    }
    if (text.isNotBlank() && localTarget()) EnvironmentRestartNotice(mcp = true)
    if (!open) return

    val entries by LaunchEnvironment.entries.collectAsState()
    val scopes = environmentScopes()
    val local = localTarget()
    fun close() { pending = null; open = false }
    fun insert(entry: Entry) {
        if (localTarget() && entry in LaunchEnvironment.entries.value) {
            appendMcpVariable(text, entry)?.let(update)
        }
        close()
    }
    val selected = pending
    if (selected != null) {
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(L.settings.environment.copyTitle) },
            text = {
                Text(L.settings.environment.copyBody(selected.name, scopes.first { it.first == selected.scope }.second,
                    agent.settingsSection.title))
            },
            confirmButton = {
                TextButton(onClick = { insert(selected) }, enabled = local && selected in entries) {
                    Text(L.settings.environment.copyAction)
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(L.common.cancel) } }
        )
        return
    }

    val used = text.lineSequence().map { it.substringBefore('=').trim() }.toSet()
    AlertDialog(
        onDismissRequest = { close() },
        title = { Text(L.settings.environment.pick) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val scheme = MaterialTheme.colorScheme
                when {
                    LaunchEnvironment.unavailable -> Text(L.settings.environment.unavailable, color = scheme.error)
                    entries.isEmpty() -> Text(L.settings.environment.none)
                    else -> {
                        Text(if (local) L.settings.environment.copyHint else L.settings.environment.remoteHint,
                            style = MaterialTheme.typography.bodyMedium)
                        if (entries.any { it.privateValue }) {
                            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Lock, null, Modifier.size(18.dp))
                                Text(L.settings.environment.privateHint, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        val ordered = scopes.sortedBy { (id, _) -> when (id) {
                            agent.name -> 0
                            LaunchEnvironment.GLOBAL -> 1
                            else -> 2
                        } }
                        for ((id, label) in ordered) {
                            val group = entries.filter { it.scope == id }
                            if (group.isEmpty()) continue
                            Text(label, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                                style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                            group.forEachIndexed { index, entry ->
                                if (index > 0) SettingsRule(0.dp)
                                val reason = when {
                                    entry.privateValue -> L.settings.environment.hide
                                    entry.name in used -> L.settings.environment.already
                                    entry.publicValue?.let { it != it.trim() } == true -> L.settings.environment.whitespace
                                    else -> null
                                }
                                val enabled = local && reason == null
                                Row(
                                    Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button) {
                                        if (id == LaunchEnvironment.GLOBAL || id == agent.name) insert(entry)
                                        else pending = entry
                                    }.heightIn(min = 48.dp).padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.name, fontFamily = FontFamily.Monospace,
                                            color = if (enabled) scheme.onSurface else scheme.onSurfaceVariant)
                                        if (reason != null) Text(reason, style = MaterialTheme.typography.bodySmall,
                                            color = scheme.onSurfaceVariant)
                                    }
                                    if (entry.privateValue) Icon(Icons.Outlined.Lock, null, Modifier.size(18.dp))
                                    else if (enabled) Icon(Icons.Outlined.Add, null, tint = scheme.primary)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { close() }) { Text(L.common.close) } }
    )
}
