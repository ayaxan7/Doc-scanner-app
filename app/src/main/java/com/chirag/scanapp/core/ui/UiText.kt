package com.chirag.scanapp.core.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

sealed interface UiText {

    data class Literal(val value: String) : UiText

    data class Resource(@param:StringRes val id: Int, val args: List<Any> = emptyList()) : UiText

    fun literalOrNull(): String? = (this as? Literal)?.value
}

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Literal -> value
    is UiText.Resource -> stringResource(id, *args.toTypedArray())
}
