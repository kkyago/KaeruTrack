package com.kaeru.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.kaeru.app.R

@Composable
fun relativeAgeText(days: Int): String {
    if (days < 0) return "--"
    if (days == 0) return stringResource(R.string.today)
    return when {
        days <= 30 -> pluralStringResource(R.plurals.days_ago, days, days)
        days < 365 -> {
            val months = days / 30
            pluralStringResource(R.plurals.months_ago, months, months)
        }
        else -> {
            val years = days / 365
            pluralStringResource(R.plurals.years_ago, years, years)
        }
    }
}

@Composable
fun relativeDurationText(days: Int): String {
    if (days < 0) return "--"
    if (days == 0) return stringResource(R.string.today)
    return when {
        days <= 30 -> pluralStringResource(R.plurals.days_count, days, days)
        days < 365 -> {
            val months = days / 30
            pluralStringResource(R.plurals.months_count, months, months)
        }
        else -> {
            val years = days / 365
            pluralStringResource(R.plurals.years_count, years, years)
        }
    }
}
