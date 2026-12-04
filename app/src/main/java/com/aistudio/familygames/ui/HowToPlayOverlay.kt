package com.aistudio.familygames.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.familygames.ui.theme.scaledSp
import androidx.compose.ui.res.stringResource
import com.aistudio.familygames.R
import kotlinx.coroutines.delay

/**
 * How-to-play overlay (SPEC §4.7): before a game's FIRST round per install,
 * a full-screen overlay shows the goal in one sentence + the controls.
 * Auto-dismisses after 3 s OR on tap of «ابدأ». The 3 s is a minimum display
 * time only when the user does not tap. Never blocks a returning player.
 */
@Composable
fun HowToPlayOverlay(
    gameName: String,
    howToText: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(Unit) {
        delay(3000)
        onDismiss()
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text(
            text = gameName,
            fontSize = scaledSp(24f),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = howToText,
            fontSize = scaledSp(18f),
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)
        )
        Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(text = stringResource(R.string.start))
        }
    }
}
