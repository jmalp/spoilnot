package com.parcha.spoilnot.core.designsystem.component

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.parcha.spoilnot.R

/** The microphone at the end of an empty search or add field (DESIGN 20.20): the phone's own speech input. */
@Composable
internal fun VoiceButton(onSpoken: (String) -> Unit) {
    val context = LocalContext.current
    val unavailable = stringResource(R.string.voice_not_supported)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
            if (!spoken.isNullOrEmpty()) onSpoken(spoken)
        }
    }
    IconButton(
        onClick = {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            runCatching { launcher.launch(intent) }.onFailure {
                Toast.makeText(context, unavailable, Toast.LENGTH_SHORT).show()
            }
        },
        modifier = Modifier.testTag("voice_input"),
    ) {
        Icon(
            Icons.Rounded.Mic,
            contentDescription = stringResource(R.string.voice_quick_add),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
