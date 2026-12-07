package com.example.ui.components

import androidx.compose.runtime.compositionLocalOf

/** True when the merchant chose to hide amounts on screen; amounts then show as dots. */
val LocalHideAmounts = compositionLocalOf { false }

const val MASKED_AMOUNT = "₹ ••••"
