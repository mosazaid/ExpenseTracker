package com.mousa.mizani.presentation.common

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

/**
 * A user-facing message that a ViewModel can hold without a Context: a string resource plus
 * its format arguments. The UI turns it into text with [asString]. An argument may itself be
 * a [MessageText] (for example a translated account name inside a longer sentence).
 */
data class MessageText(
    @StringRes val resId: Int,
    val args: List<Any> = emptyList()
) {
    @Composable
    fun asString(): String {
        val resolved = args.map { if (it is MessageText) it.asString() else it }
        return stringResource(resId, *resolved.toTypedArray())
    }

    fun asString(context: Context): String {
        val resolved = args.map { if (it is MessageText) it.asString(context) else it }
        return context.getString(resId, *resolved.toTypedArray())
    }
}
