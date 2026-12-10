package org.yaziokuyucu.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.yaziokuyucu.app.ui.theme.AccentYellow
import org.yaziokuyucu.app.ui.theme.CardBorderBeige
import org.yaziokuyucu.app.ui.theme.CardWhite
import org.yaziokuyucu.app.ui.theme.InkText
import org.yaziokuyucu.app.ui.theme.MutedInk
import org.yaziokuyucu.app.ui.theme.PaperBackground
import org.yaziokuyucu.app.ui.theme.YaziOkuyucuTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            YaziOkuyucuTheme {
                YaziOkuyucuNavHost()
            }
        }
    }
}

private object Routes {
    const val HOME = "home"
}

@Composable
private fun YaziOkuyucuNavHost() {
    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
    ) {
        composable(Routes.HOME) {
            HomePlaceholderScreen(
                onReadClick = { /* Wired to DocumentCapture in Stage 3 */ },
                onHelpClick = { /* Wired to Help sheet/screen in Stage 3 */ },
            )
        }
    }
}

@Composable
private fun HomePlaceholderScreen(
    onReadClick: () -> Unit,
    onHelpClick: () -> Unit,
) {
    val readCd = stringResource(R.string.cd_action_read)
    val helpCd = stringResource(R.string.cd_action_help)

    Scaffold(
        containerColor = PaperBackground,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge,
                )
                OutlinedButton(
                    onClick = onHelpClick,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
                        .semantics { contentDescription = helpCd },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CardBorderBeige),
                ) {
                    Text(
                        text = stringResource(R.string.action_help),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, CardBorderBeige),
            ) {
                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(20.dp),
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = onReadClick,
                modifier = Modifier
                    .size(96.dp)
                    .semantics { contentDescription = readCd },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentYellow,
                    contentColor = InkText,
                ),
                border = BorderStroke(3.dp, InkText),
            ) {
                Text(
                    text = stringResource(R.string.action_read),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.privacy_offline_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MutedInk,
                textAlign = TextAlign.Center,
            )
        }
    }
}
