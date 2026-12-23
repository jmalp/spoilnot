package com.parcha.spoilnot.feature.pantry.ui

import android.text.format.DateFormat
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.parcha.spoilnot.R
import com.parcha.spoilnot.core.designsystem.theme.StatusTone
import com.parcha.spoilnot.feature.pantry.domain.Amounts
import com.parcha.spoilnot.feature.pantry.domain.Category
import com.parcha.spoilnot.feature.pantry.domain.DateType
import com.parcha.spoilnot.feature.pantry.domain.DiscardReason
import com.parcha.spoilnot.feature.pantry.domain.ExpiryStatus
import com.parcha.spoilnot.feature.pantry.domain.Location
import com.parcha.spoilnot.feature.pantry.domain.QuantityUnit
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Fixed status palette tones (DESIGN 6.4): week counts as fresh. */
fun ExpiryStatus.tone(): StatusTone = when (this) {
    ExpiryStatus.Expired -> StatusTone.Expired
    ExpiryStatus.Today, ExpiryStatus.Tomorrow -> StatusTone.Urgent
    ExpiryStatus.Soon -> StatusTone.Soon
    ExpiryStatus.Week, ExpiryStatus.Fresh -> StatusTone.Fresh
    ExpiryStatus.NoDate -> StatusTone.NoDate
}

fun ExpiryStatus.icon(): ImageVector = when (this) {
    ExpiryStatus.Expired -> Icons.Rounded.DeleteOutline
    ExpiryStatus.Today, ExpiryStatus.Tomorrow -> Icons.Rounded.WarningAmber
    ExpiryStatus.Soon -> Icons.Rounded.Schedule
    ExpiryStatus.Week, ExpiryStatus.Fresh -> Icons.Rounded.CheckCircle
    ExpiryStatus.NoDate -> Icons.Rounded.Remove
}

/** The full wording from the status table (DESIGN 5.2), for batch rows and screen readers. */
@Composable
fun statusText(expiry: LocalDate?, dateType: DateType, today: LocalDate, estimated: Boolean): String {
    val text = statusText(expiry, dateType, today)
    return if (estimated) stringResource(R.string.status_estimated, text) else text
}

@Composable
fun statusText(expiry: LocalDate?, dateType: DateType, today: LocalDate): String {
    val status = ExpiryStatus.of(expiry, today)
    val days = expiry?.let { ExpiryStatus.daysUntil(it, today).toInt() } ?: 0
    val useBy = dateType == DateType.UseBy
    return when (status) {
        ExpiryStatus.Expired -> if (useBy) {
            pluralStringResource(R.plurals.status_expired_use_by, abs(days), abs(days))
        } else {
            stringResource(R.string.status_expired_best_before)
        }

        ExpiryStatus.Today -> stringResource(
            if (useBy) R.string.status_today_use_by else R.string.status_today_best_before,
        )

        ExpiryStatus.Tomorrow ->
            stringResource(if (useBy) R.string.status_tomorrow_use_by else R.string.status_tomorrow_best_before)

        ExpiryStatus.Soon -> pluralStringResource(
            if (useBy) R.plurals.status_soon_use_by else R.plurals.status_soon_best_before,
            days,
            days,
        )

        ExpiryStatus.Week -> pluralStringResource(R.plurals.status_week, days, days)

        ExpiryStatus.Fresh -> formatDate(expiry!!, today)

        ExpiryStatus.NoDate -> stringResource(R.string.status_no_date)
    }
}

/** The short status a row says in its second line (DESIGN 19.6), such as "Tomorrow" or "2 days". */
@Composable
fun chipText(expiry: LocalDate?, dateType: DateType, today: LocalDate, estimated: Boolean): String {
    val text = chipText(expiry, dateType, today)
    return if (estimated) stringResource(R.string.chip_estimated, text) else text
}

@Composable
fun chipText(expiry: LocalDate?, dateType: DateType, today: LocalDate): String {
    val status = ExpiryStatus.of(expiry, today)
    val days = expiry?.let { ExpiryStatus.daysUntil(it, today).toInt() } ?: 0
    return when (status) {
        ExpiryStatus.Expired ->
            stringResource(if (dateType == DateType.UseBy) R.string.chip_expired else R.string.chip_past_best_before)

        ExpiryStatus.Today -> stringResource(R.string.chip_today)

        ExpiryStatus.Tomorrow -> stringResource(R.string.chip_tomorrow)

        ExpiryStatus.Soon, ExpiryStatus.Week -> pluralStringResource(R.plurals.chip_days, days, days)

        ExpiryStatus.Fresh -> formatDate(expiry!!, today)

        ExpiryStatus.NoDate -> stringResource(R.string.status_no_date)
    }
}

/**
 * Localized short date: "Oct 20" (or "20 Oct" in en-GB) for a date this year or within [DAY_SHOWN_MONTHS] months, so
 * what was bought in late December still shows its day (review UI-01); "Mar 2027" for a date in another year further
 * off (DESIGN 5.2).
 */
fun formatDate(date: LocalDate, today: LocalDate): String {
    val near = !date.isBefore(today.minusMonths(DAY_SHOWN_MONTHS)) &&
        !date.isAfter(today.plusMonths(DAY_SHOWN_MONTHS))
    return if (date.year == today.year || near) {
        localized(date, "MMMd", "MMM d")
    } else {
        localized(date, "MMMyyyy", "MMM yyyy")
    }
}

/** The date field's date, always in full: "Jan 4, 2027" (or "4 Jan 2027" in en-GB). */
fun formatFullDate(date: LocalDate): String = localized(date, "yMMMd", "MMM d, yyyy")

/** Dates this close to today show their day even in another year. */
private const val DAY_SHOWN_MONTHS = 6L

private fun localized(date: LocalDate, skeleton: String, fallback: String): String {
    val locale = Locale.getDefault()
    val pattern = runCatching { DateFormat.getBestDateTimePattern(locale, skeleton) }
        .getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: fallback
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

@StringRes
fun Location.label(): Int = when (this) {
    Location.Fridge -> R.string.location_fridge
    Location.Freezer -> R.string.location_freezer
    Location.Pantry -> R.string.location_pantry
    Location.Other -> R.string.location_other
    else -> R.string.location_other
}

/** Localized name for built-in locations, or the household's custom name verbatim. */
@Composable
fun Location.displayName(): String = if (isBuiltIn) stringResource(label()) else wire

fun Location.icon(): ImageVector = when (this) {
    Location.Fridge -> Icons.Outlined.Kitchen
    Location.Freezer -> Icons.Outlined.AcUnit
    Location.Pantry -> Icons.Outlined.Inventory2
    Location.Other -> Icons.Outlined.Place
    else -> Icons.Outlined.Place
}

@StringRes
fun Category.label(): Int = when (this) {
    Category.Produce -> R.string.category_produce
    Category.Dairy -> R.string.category_dairy
    Category.MeatFish -> R.string.category_meat_fish
    Category.Bakery -> R.string.category_bakery
    Category.Frozen -> R.string.category_frozen
    Category.PantryStaples -> R.string.category_pantry_staples
    Category.Drinks -> R.string.category_drinks
    Category.Snacks -> R.string.category_snacks
    Category.Cooked -> R.string.category_cooked
    Category.Other -> R.string.category_other
}

@StringRes
fun QuantityUnit.label(): Int = when (this) {
    QuantityUnit.Pieces -> R.string.unit_pcs
    QuantityUnit.Grams -> R.string.unit_g
    QuantityUnit.Kilograms -> R.string.unit_kg
    QuantityUnit.Ounces -> R.string.unit_oz
    QuantityUnit.Pounds -> R.string.unit_lb
    QuantityUnit.Milliliters -> R.string.unit_ml
    QuantityUnit.Liters -> R.string.unit_l
    QuantityUnit.FluidOunces -> R.string.unit_fl_oz
}

@StringRes
fun DateType.label(): Int = if (this == DateType.UseBy) R.string.date_type_use_by else R.string.date_type_best_before

@StringRes
fun DiscardReason.label(): Int = when (this) {
    DiscardReason.Expired -> R.string.reason_expired
    DiscardReason.Spoiled -> R.string.reason_spoiled
    DiscardReason.DidNotLike -> R.string.reason_didnt_like
    DiscardReason.Other -> R.string.reason_other
}

/** "2" or "500 g" (after v1): a count of pieces needs no unit, so rows don't say "2 pcs". */
@Composable
fun amountText(quantity: Double, unit: QuantityUnit?): String = if (unit == null || unit == QuantityUnit.Pieces) {
    formatQuantity(quantity)
} else {
    "${formatQuantity(quantity)} ${stringResource(unit.label())}"
}

/**
 * The amount at the end of a pantry row (after v1): "× 3" for pieces, nothing for a single one, "500 g" otherwise,
 * so a bare "1" never sits there without saying what it counts.
 */
@Composable
fun rowAmount(quantity: Double, unit: QuantityUnit): String? = when {
    unit != QuantityUnit.Pieces -> amountText(quantity, unit)
    quantity == 1.0 -> null
    else -> "× ${formatQuantity(quantity)}"
}

/** The amount for TalkBack: "2 pieces", "500 g". */
@Composable
fun amountDescription(quantity: Double, unit: QuantityUnit?): String =
    if (unit == null || unit == QuantityUnit.Pieces) {
        pluralStringResource(R.plurals.amount_pieces, pluralCount(quantity), formatQuantity(quantity))
    } else {
        amountText(quantity, unit)
    }

/** The plural form for a possibly fractional amount: exactly 1 is singular, anything else plural. */
private fun pluralCount(quantity: Double): Int = if (quantity == 1.0) 1 else 2

/** 2, 1.5 or 0.25: no trailing zeros, in ASCII digits so forms can read it back ([Amounts]). */
fun formatQuantity(value: Double): String = Amounts.format(value)

/** Small pill such as Out or Low. */
@Composable
fun Badge(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier
            .background(MaterialTheme.colorScheme.errorContainer, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}
