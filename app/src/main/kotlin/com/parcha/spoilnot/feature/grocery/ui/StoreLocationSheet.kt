package com.parcha.spoilnot.feature.grocery.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.component.ConnectedButtonGroup
import com.parcha.spoilnot.core.designsystem.component.ControlLabel
import com.parcha.spoilnot.core.designsystem.component.ErrorText
import com.parcha.spoilnot.core.designsystem.component.FormTextField
import com.parcha.spoilnot.core.designsystem.component.ListGroupGap
import com.parcha.spoilnot.core.designsystem.component.PrimaryButton
import com.parcha.spoilnot.core.designsystem.component.SegmentPosition
import com.parcha.spoilnot.core.designsystem.component.SheetMargin
import com.parcha.spoilnot.core.designsystem.component.SheetTitle
import com.parcha.spoilnot.core.designsystem.component.SpoilNotChoiceChip
import com.parcha.spoilnot.core.designsystem.component.SpoilNotSheet
import com.parcha.spoilnot.core.designsystem.component.SwitchRow
import com.parcha.spoilnot.core.designsystem.component.TonalButton
import com.parcha.spoilnot.core.designsystem.component.rememberFormSheet
import com.parcha.spoilnot.core.designsystem.theme.SpoilNotText
import com.parcha.spoilnot.core.write.capTo
import com.parcha.spoilnot.feature.grocery.domain.StoreLocation
import kotlinx.coroutines.launch

/**
 * The store of a list (DESIGN 20.15): its name and place, how near counts as being there, and whether store mode starts
 * there by itself and leaving offers to unpack.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreLocationSheet(
    listName: String,
    existing: StoreLocation?,
    onCaptureCurrentLocation: suspend () -> Triple<Double, Double, String?>?,
    onGeocodeAddress: suspend (String) -> Pair<Double, Double>?,
    hasLocationPermission: () -> Boolean,
    onSave: (StoreLocation) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberFormSheet()
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(existing?.nameOr(listName).orEmpty()) }
    var address by rememberSaveable { mutableStateOf(existing?.address.orEmpty()) }
    var lat by rememberSaveable { mutableStateOf(existing?.lat) }
    var lng by rememberSaveable { mutableStateOf(existing?.lng) }
    var radius by rememberSaveable { mutableIntStateOf(existing?.radiusMeters ?: StoreLocation.DEFAULT_RADIUS_METERS) }
    var autoInStore by rememberSaveable { mutableStateOf(existing?.autoInStore ?: true) }
    var exitUnpack by rememberSaveable { mutableStateOf(existing?.exitUnpack ?: true) }
    var locating by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val deniedMsg = stringResource(R.string.grocery_store_location_denied)
    val unavailableMsg = stringResource(R.string.grocery_store_location_unavailable)

    fun captureLocation() {
        scope.launch {
            locating = true
            errorMsg = null
            val captured = onCaptureCurrentLocation()
            locating = false
            if (captured == null) {
                errorMsg = unavailableMsg
            } else {
                lat = captured.first
                lng = captured.second
                if (address.isBlank() && !captured.third.isNullOrBlank()) {
                    address = captured.third.orEmpty()
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        if (results.values.any { it }) {
            captureLocation()
        } else {
            errorMsg = deniedMsg
        }
    }

    SpoilNotSheet(sheet, onDismissRequest = onDismiss, modifier = Modifier.testTag("sheet_store_location")) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(start = SheetMargin, end = SheetMargin, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SheetTitle(
                stringResource(R.string.grocery_store_title, listName),
                supporting = stringResource(R.string.grocery_store_location_hint),
            )

            FormTextField(
                value = name,
                onValueChange = { name = it.capTo(StoreLocation.MAX_NAME_LENGTH) },
                label = stringResource(R.string.grocery_store_name_label),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next,
                ),
                modifier = Modifier.testTag("store_name_field"),
            )

            FormTextField(
                value = address,
                onValueChange = {
                    address = it.take(120)
                    errorMsg = null
                },
                label = stringResource(R.string.grocery_store_address_label),
                helper = if (address.isBlank()) stringResource(R.string.grocery_store_address_hint) else null,
                modifier = Modifier.testTag("store_address_field"),
            )

            TonalButton(
                text = stringResource(
                    if (locating) R.string.grocery_store_locating else R.string.grocery_store_use_current,
                ),
                icon = Icons.Rounded.MyLocation,
                enabled = !locating,
                onClick = {
                    if (hasLocationPermission()) {
                        captureLocation()
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                            ),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("store_use_current_location"),
            )

            // Said once a place was just found; a saved store has nothing new to confirm.
            if (lat != null && lng != null && (lat != existing?.lat || lng != existing?.lng)) {
                Text(
                    stringResource(R.string.grocery_store_coords_saved, lat!!, lng!!),
                    style = SpoilNotText.RowSupporting,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            ErrorText(errorMsg)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ControlLabel(stringResource(R.string.grocery_store_radius))
                ConnectedButtonGroup(
                    options = listOf(100, 150, 250),
                    selected = radius,
                    optionLabel = { stringResource(R.string.grocery_store_radius_m, it) },
                    onPick = { radius = it },
                    optionTag = { "store_radius_$it" },
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(ListGroupGap)) {
                SwitchRow(
                    position = SegmentPosition.First,
                    icon = null,
                    title = stringResource(R.string.grocery_store_auto_enter),
                    summary = stringResource(R.string.grocery_store_auto_enter_sub),
                    checked = autoInStore,
                    onCheckedChange = { autoInStore = it },
                    modifier = Modifier.testTag("store_toggle_auto_enter"),
                )
                SwitchRow(
                    position = SegmentPosition.Last,
                    icon = null,
                    title = stringResource(R.string.grocery_store_auto_exit),
                    summary = stringResource(R.string.grocery_store_auto_exit_sub),
                    checked = exitUnpack,
                    onCheckedChange = { exitUnpack = it },
                    modifier = Modifier.testTag("store_toggle_auto_exit"),
                )
            }

            PrimaryButton(
                text = stringResource(R.string.action_save),
                enabled = !locating && name.isNotBlank() && ((lat != null && lng != null) || address.isNotBlank()),
                onClick = {
                    scope.launch {
                        val finalCoords = if (lat != null && lng != null) {
                            lat!! to lng!!
                        } else {
                            locating = true
                            val geocoded = onGeocodeAddress(address)
                            locating = false
                            geocoded
                        }
                        if (finalCoords == null) {
                            errorMsg = unavailableMsg
                            return@launch
                        }
                        onSave(
                            StoreLocation(
                                name = name.trim(),
                                address = address.trim().ifBlank { listName },
                                lat = finalCoords.first,
                                lng = finalCoords.second,
                                radiusMeters = radius,
                                autoInStore = autoInStore,
                                exitUnpack = exitUnpack,
                            ),
                        )
                    }
                },
                modifier = Modifier.testTag("store_location_save"),
            )

            if (existing != null) {
                TextButton(
                    onClick = onRemove,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("store_location_remove"),
                ) {
                    Text(stringResource(R.string.grocery_store_remove), style = SpoilNotText.ButtonMedium)
                }
            }
        }
    }
}
