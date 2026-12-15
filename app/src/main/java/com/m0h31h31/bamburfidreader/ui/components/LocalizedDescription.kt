package com.m0h31h31.bamburfidreader.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** Read the label during composition so accessibility services see language changes too. */
@Composable
internal fun Modifier.localizedDescription(@StringRes id: Int): Modifier {
    val label = stringResource(id)
    return semantics { contentDescription = label }
}
