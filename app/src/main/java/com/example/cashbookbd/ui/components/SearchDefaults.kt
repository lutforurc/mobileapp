package com.example.cashbookbd.ui.components

/**
 * How many characters must be typed before a type-ahead dropdown queries the
 * server. Shared by every searchable dropdown so the threshold is defined once.
 *
 * One character matches most of the table, so searching on it costs a round
 * trip to return a list nobody can usefully scan. Two is enough: the pickers'
 * endpoints only refuse an EMPTY keyword and cap their own result count
 * (checked 2026-12-03), so this is a client-side choice.
 */
const val MIN_SEARCH_CHARS = 2

/** The pause after the last keystroke before a type-ahead dropdown searches. */
const val SEARCH_DEBOUNCE_MS = 300L
