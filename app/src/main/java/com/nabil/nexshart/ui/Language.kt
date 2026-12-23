package com.nabil.nexshart.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

const val LANGUAGE_BANGLA = "বাংলা"

val LocalBangla = staticCompositionLocalOf { false }

/** Picks the text for the language chosen in Settings. */
@Composable
@ReadOnlyComposable
fun tr(english: String, bangla: String): String = if (LocalBangla.current) bangla else english
