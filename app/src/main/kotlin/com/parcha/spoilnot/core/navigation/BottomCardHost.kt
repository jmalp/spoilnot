package com.parcha.spoilnot.core.navigation

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.PillField
import com.parcha.spoilnot.core.designsystem.component.coachMark
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotSurfaces

/**
 * Configuration a top-level tab contributes to the unified compact bottom card (search / quick-add pill + circular
 * primary `+` button seated directly above the five navigation tabs).
 */
data class BottomCardConfig(
    val query: String,
    val onQueryChange: (String) -> Unit,
    val placeholder: String,
    val clearLabel: String,
    val actionLabel: String,
    val onActionClick: () -> Unit,
    val onSubmit: (() -> Unit)? = null,
    val isQuickAdd: Boolean = false,
    val actionEnabled: Boolean = true,
    val fieldTestTag: String? = null,
    val actionTestTag: String? = null,
    val fieldCoachMark: String? = null,
    val actionCoachMark: String? = null,
    val focusRequester: FocusRequester? = null,
    val onFocusChange: (Boolean) -> Unit = {},
    val suggestions: List<String> = emptyList(),
    val onSuggestionClick: (String) -> Unit = {},
    val hidden: Boolean = false,
    /** Replaces the entire compact bottom card with a floating pill toolbar (multi-select or In-Store Mode). */
    val replaceDock: (@Composable () -> Unit)? = null,
)

/** Holds each tab's current [BottomCardConfig] so switching tabs immediately displays the active tab's bar. */
@Stable
class BottomCardController {
    private val configs = mutableStateMapOf<TopLevelDestination, BottomCardConfig>()

    fun set(tab: TopLevelDestination, config: BottomCardConfig) {
        configs[tab] = config
    }

    fun clear(tab: TopLevelDestination) {
        configs.remove(tab)
    }

    fun configFor(tab: TopLevelDestination): BottomCardConfig? = configs[tab]
}

/** Provided by [AppShell]; null in standalone tests or expanded tablet/desktop layouts. */
val LocalBottomCardHost = compositionLocalOf<BottomCardController?> { null }

/**
 * Registers [config] for [tab] in the unified compact bottom card when [LocalBottomCardHost] is provided. Returns true
 * when the shell's bottom card is handling the search/quick-add bar so the screen can omit its duplicate top field.
 */
@Composable
fun rememberUsingBottomCard(tab: TopLevelDestination, config: BottomCardConfig?): Boolean {
    val host = LocalBottomCardHost.current ?: return false
    SideEffect {
        if (config != null) {
            host.set(tab, config)
        } else {
            host.clear(tab)
        }
    }
    DisposableEffect(host, tab) {
        onDispose { host.clear(tab) }
    }
    return config != null
}

/** Integrated Search / Quick-Add pill and circular `+` button inside the unified compact bottom card. */
@Composable
internal fun BottomCardSearchRow(config: BottomCardConfig, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val voiceUnavailable = stringResource(R.string.voice_not_supported)
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
            if (!spoken.isNullOrEmpty()) config.onQueryChange(spoken)
        }
    }
    Column(modifier.fillMaxWidth()) {
        if (config.suggestions.isNotEmpty() && config.query.isNotBlank()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                config.suggestions.forEach { name ->
                    SuggestionChip(
                        onClick = { config.onSuggestionClick(name) },
                        label = { Text(name) },
                        shape = CircleShape,
                    )
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            var fieldMod: Modifier = Modifier.weight(1f)
            config.focusRequester?.let { fieldMod = fieldMod.focusRequester(it) }
            fieldMod = fieldMod.onFocusChanged { config.onFocusChange(it.hasFocus) }
            config.fieldTestTag?.let { fieldMod = fieldMod.testTag(it) }
            config.fieldCoachMark?.let { fieldMod = fieldMod.coachMark(it) }

            PillField(
                value = config.query,
                onValueChange = config.onQueryChange,
                placeholder = config.placeholder,
                leadingIcon = if (config.isQuickAdd) Icons.Rounded.Bolt else Icons.Rounded.Search,
                containerColor = SpoilNotSurfaces.current.row,
                keyboardOptions = KeyboardOptions(
                    capitalization = if (config.isQuickAdd) {
                        KeyboardCapitalization.Words
                    } else {
                        KeyboardCapitalization.None
                    },
                    imeAction = if (config.isQuickAdd) ImeAction.Done else ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { config.onSubmit?.invoke() },
                    onSearch = { config.onSubmit?.invoke() },
                ),
                modifier = fieldMod,
            ) {
                if (config.query.isNotEmpty()) {
                    IconButton(onClick = { config.onQueryChange("") }) {
                        Icon(
                            Icons.Rounded.Clear,
                            contentDescription = config.clearLabel,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    IconButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                )
                            }
                            runCatching { voiceLauncher.launch(intent) }.onFailure {
                                Toast.makeText(context, voiceUnavailable, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("bottom_card_mic"),
                    ) {
                        Icon(
                            Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.voice_quick_add),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            var actionMod: Modifier = Modifier.size(48.dp)
            config.actionTestTag?.let { actionMod = actionMod.testTag(it) }
            config.actionCoachMark?.let { actionMod = actionMod.coachMark(it) }
            FilledIconButton(
                onClick = config.onActionClick,
                enabled = config.actionEnabled,
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = actionMod,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = config.actionLabel)
            }
        }
    }
}
