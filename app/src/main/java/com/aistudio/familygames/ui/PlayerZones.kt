package com.aistudio.familygames.ui

import androidx.compose.ui.Alignment

/**
 * Corner control clusters, one per player (SPEC §4.2/§4.3): P0
 * bottom-left, P1 bottom-right, P2 top-right, P3 top-left — opposite
 * corners team up, so teammates are never adjacent.
 *
 * Left-handed (§4.6) mirrors the layout horizontally: the bottom players'
 * zones swap, and the top players' zones swap too, so teammates STAY
 * diagonal after the mirror. Every game with corner button clusters
 * (tanks, racing, snake, catch-the-moment) uses this one list.
 */
fun cornerAlignments(leftHanded: Boolean): List<Alignment> = if (leftHanded) {
    listOf(Alignment.BottomEnd, Alignment.BottomStart, Alignment.TopStart, Alignment.TopEnd)
} else {
    listOf(Alignment.BottomStart, Alignment.BottomEnd, Alignment.TopEnd, Alignment.TopStart)
}
