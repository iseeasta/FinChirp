package com.finchirp.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.finchirp.app.MainViewModel

private enum class Pending { VerifyOn, VerifyOff, BotOn, BotOff }

/** Platform admin only. Every change needs a reason and is written to the immutable audit log on the server. */
@Composable
fun BadgeAdminScreen(vm: MainViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var q by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var reason by rememberSaveable { mutableStateOf("") }
    var pending by remember { mutableStateOf<Pending?>(null) }
    val u = ui.adminUser

    SettingsPage("Badges and audit", onBack = { vm.back() }) {
        SubHeading("Find an account")
        OutlinedTextField(
            value = q, onValueChange = { q = it.take(40) }, label = { Text("Username or user ID") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = { vm.adminLookup(q) }, enabled = q.isNotBlank()) { Text("Look up") }

        if (u != null) {
            SubHeading("@${u.username}")
            GroupCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(u.displayName, fontWeight = FontWeight.SemiBold)
                    Text("Role: ${u.role}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Verified: " + if (u.verified) "yes" + (u.verifiedCategory?.let { " ($it)" } ?: "") else "no",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Bot: " + if (u.isBot) "yes" + (u.botCategory?.let { " ($it)" } ?: "") else "no",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("User ID: ${u.userId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            SubHeading("Change badges")
            OutlinedTextField(value = category, onValueChange = { category = it.take(40) }, label = { Text("Category (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = description, onValueChange = { description = it.take(200) }, label = { Text("Bot description (optional)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = reason, onValueChange = { reason = it.take(300) }, label = { Text("Reason (required, goes in the audit log)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!u.verified) Button(onClick = { pending = Pending.VerifyOn }, enabled = reason.isNotBlank()) { Text("Grant verified") }
                else OutlinedButton(onClick = { pending = Pending.VerifyOff }, enabled = reason.isNotBlank()) { Text("Revoke verified") }
                if (!u.isBot) OutlinedButton(onClick = { pending = Pending.BotOn }, enabled = reason.isNotBlank()) { Text("Mark as BOT") }
                else OutlinedButton(onClick = { pending = Pending.BotOff }, enabled = reason.isNotBlank()) { Text("Remove BOT") }
            }
        }

        SubHeading("Audit history")
        if (ui.audit.isEmpty()) Footnote("No records.")
        GroupCard {
            ui.audit.forEachIndexed { i, a ->
                if (i > 0) RowDivider()
                Column(Modifier.padding(14.dp)) {
                    Text("${a.action} · @${a.target ?: "?"}", fontWeight = FontWeight.Medium)
                    Text("by @${a.actor ?: "?"} · ${timeAgo(a.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!a.reason.isNullOrBlank()) Text(a.reason, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }

    val p = pending
    if (p != null && u != null) {
        AlertDialog(
            onDismissRequest = { pending = null },
            title = {
                Text(
                    when (p) {
                        Pending.VerifyOn -> "Grant verified to @${u.username}?"
                        Pending.VerifyOff -> "Revoke verified from @${u.username}?"
                        Pending.BotOn -> "Mark @${u.username} as a BOT?"
                        Pending.BotOff -> "Remove BOT status from @${u.username}?"
                    }
                )
            },
            text = { Text("Reason: $reason\n\nThis is recorded in the audit log and can't be edited.") },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    when (p) {
                        Pending.VerifyOn -> vm.adminVerify(u.username, true, category, reason)
                        Pending.VerifyOff -> vm.adminVerify(u.username, false, "", reason)
                        Pending.BotOn -> vm.adminBot(u.username, true, category, description, reason)
                        Pending.BotOff -> vm.adminBot(u.username, false, "", "", reason)
                    }
                    reason = ""
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
        )
    }
}
