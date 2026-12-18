package com.parcha.spoilnot.feature.household.ui

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert

/** Shows a normalized code as "ABCDE-23456" while the field holds "ABCDE23456" (DESIGN 5.1). */
object InviteCodeTransformation : OutputTransformation {
    private const val GROUP = 5

    override fun TextFieldBuffer.transformOutput() {
        if (length > GROUP) insert(GROUP, "-")
    }
}
