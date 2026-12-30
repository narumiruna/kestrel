package dev.narumi.kestrel.feature.options

import android.content.Context
import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.narumi.kestrel.R
import dev.narumi.kestrel.ui.components.KestrelActionRow

@Composable
internal fun MapLinksOptionsCard(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    context: Context = LocalContext.current,
    readWebHosts: () -> List<String>? = { context.mapLinkHosts() },
    onOpenSettings: () -> Unit = { context.openMapLinkSettings() },
    onTestLink: () -> Unit = { context.testGeoMapLink() },
) {
    var webHosts by remember { mutableStateOf<List<String>?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { webHosts = readWebHosts() }
    val summary =
        webHosts?.let { hosts ->
            if (hosts.isEmpty()) {
                stringResource(R.string.settings_links_android)
            } else {
                stringResource(R.string.settings_links_hosts, hosts.joinToString())
            }
        } ?: stringResource(R.string.options_map_links_summary)
    OptionsDisclosureCard(
        title = stringResource(OptionsSection.MapLinks.title),
        icon = OptionsIcons.Link,
        subtitle = stringResource(R.string.options_map_links_help),
        summary = if (webHosts.isNullOrEmpty()) stringResource(R.string.options_system_settings) else summary,
        expanded = expanded,
        onExpandedChange = onExpandedChange,
    ) {
        Text(
            text = stringResource(R.string.options_map_links_supported),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.options_map_links_android_notice),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(summary, style = MaterialTheme.typography.labelLarge)
        Text(stringResource(R.string.settings_test_link_effect), style = MaterialTheme.typography.bodyMedium)
        KestrelActionRow {
            Button(onClick = onOpenSettings) {
                Text(stringResource(R.string.options_map_links_settings))
            }
            OutlinedButton(onClick = onTestLink) {
                Text(stringResource(R.string.options_map_links_test))
            }
        }
    }
}

private fun Context.mapLinkHosts(): List<String>? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val state =
        runCatching {
            getSystemService(DomainVerificationManager::class.java)?.getDomainVerificationUserState(packageName)
        }.getOrNull() ?: return null
    if (!state.isLinkHandlingAllowed) return emptyList()
    return state.hostToStateMap
        .filter { (host, status) ->
            host in setOf("google.com", "www.google.com") && status != DomainVerificationUserState.DOMAIN_STATE_NONE
        }.keys
        .sorted()
}

private fun Context.openMapLinkSettings() {
    val uri = Uri.parse("package:$packageName")
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val opened =
            tryStartActivity(
                Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, uri)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
            )
        if (opened) return
    }
    tryStartActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
}

private fun Context.testGeoMapLink() {
    tryStartActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:25.033,121.565")))
}

private fun Context.tryStartActivity(intent: Intent): Boolean =
    runCatching {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
