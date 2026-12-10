package org.yaziokuyucu.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.yaziokuyucu.app.R
import org.yaziokuyucu.app.ui.theme.CardBorderBeige
import org.yaziokuyucu.app.ui.theme.CardWhite
import org.yaziokuyucu.app.ui.theme.InkText
import org.yaziokuyucu.app.ui.theme.PaperBackground
import org.yaziokuyucu.app.ui.theme.PrimaryActionBlue

@Composable
fun TtsSetupScreen(
    onOpenSettingsClick: () -> Unit,
    onRecheckClick: () -> Unit,
    onContinueSilentClick: () -> Unit,
) {
    val openSettingsCd = stringResource(R.string.cd_tts_setup_open_settings)
    val recheckCd = stringResource(R.string.cd_tts_setup_recheck)
    val continueCd = stringResource(R.string.cd_tts_setup_continue_silent)

    Scaffold(
        containerColor = PaperBackground,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.tts_setup_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.semantics { heading() },
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, CardBorderBeige),
            ) {
                Text(
                    text = stringResource(R.string.tts_setup_body),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(20.dp),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onOpenSettingsClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                    .semantics { contentDescription = openSettingsCd },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryActionBlue,
                    contentColor = CardWhite,
                ),
            ) {
                Text(
                    text = stringResource(R.string.tts_setup_open_settings),
                    style = MaterialTheme.typography.labelLarge,
                    color = CardWhite,
                )
            }

            OutlinedButton(
                onClick = onRecheckClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                    .semantics { contentDescription = recheckCd },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CardWhite,
                    contentColor = InkText,
                ),
                border = BorderStroke(1.dp, InkText),
            ) {
                Text(
                    text = stringResource(R.string.tts_setup_recheck),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            OutlinedButton(
                onClick = onContinueSilentClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                    .semantics { contentDescription = continueCd },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CardWhite,
                    contentColor = InkText,
                ),
                border = BorderStroke(1.dp, CardBorderBeige),
            ) {
                Text(
                    text = stringResource(R.string.tts_setup_continue_silent),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
