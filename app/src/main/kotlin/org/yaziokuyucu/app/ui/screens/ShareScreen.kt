package org.yaziokuyucu.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.yaziokuyucu.app.R
import org.yaziokuyucu.app.ui.theme.CardBorderBeige
import org.yaziokuyucu.app.ui.theme.CardWhite
import org.yaziokuyucu.app.ui.theme.InkText
import org.yaziokuyucu.app.ui.theme.MutedInk
import org.yaziokuyucu.app.ui.theme.PaperBackground
import org.yaziokuyucu.app.ui.theme.PrimaryActionBlue

@Composable
fun ShareScreen(
    previewMessage: String,
    hasSessionPhoto: Boolean,
    onBackClick: () -> Unit,
    onSendClick: (includePhoto: Boolean) -> Unit,
) {
    // Decision 1: "Belgenin fotoğrafını da ekle" MUST default to OFF.
    var includePhoto by rememberSaveable { mutableStateOf(false) }

    val backCd = stringResource(R.string.cd_action_back_summary)
    val includePhotoCd = stringResource(R.string.cd_share_include_photo)
    val sendCd = stringResource(R.string.cd_action_send_share)

    Scaffold(
        containerColor = PaperBackground,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedButton(
                onClick = onBackClick,
                modifier = Modifier
                    .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                    .semantics { contentDescription = backCd },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = CardWhite,
                    contentColor = InkText,
                ),
                border = BorderStroke(1.dp, CardBorderBeige),
            ) {
                Text(
                    text = stringResource(R.string.action_back_summary),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            Text(
                text = stringResource(R.string.share_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.semantics { heading() },
            )

            Text(
                text = stringResource(R.string.share_preview_label),
                style = MaterialTheme.typography.labelMedium,
                color = MutedInk,
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, CardBorderBeige),
            ) {
                Text(
                    text = previewMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkText,
                    modifier = Modifier.padding(18.dp),
                )
            }

            if (hasSessionPhoto) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                        .toggleable(
                            value = includePhoto,
                            role = Role.Checkbox,
                            onValueChange = { includePhoto = it },
                        )
                        .semantics { contentDescription = includePhotoCd },
                    shape = RoundedCornerShape(14.dp),
                    color = CardWhite,
                    border = BorderStroke(1.dp, if (includePhoto) PrimaryActionBlue else CardBorderBeige),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(
                            checked = includePhoto,
                            onCheckedChange = null,
                        )
                        Text(
                            text = stringResource(R.string.share_include_photo),
                            style = MaterialTheme.typography.bodyLarge,
                            color = InkText,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Decision 1 mandatory note
                Text(
                    text = stringResource(R.string.share_photo_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedInk,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = { onSendClick(hasSessionPhoto && includePhoto) },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                    .semantics { contentDescription = sendCd },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InkText,
                    contentColor = CardWhite,
                ),
            ) {
                Text(
                    text = stringResource(R.string.action_send_share),
                    style = MaterialTheme.typography.labelLarge,
                    color = CardWhite,
                )
            }

            Text(
                text = stringResource(R.string.share_privacy_footer),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
            )
        }
    }
}
