package uz.mylive.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import uz.mylive.planner.core.designsystem.i18n.LocalStrings
import uz.mylive.planner.core.network.CalendarFeedDto

/** Settings block: make the private calendar link, open it in a calendar app, or turn it off. */
@Composable
fun CalendarFeedSection(link: CalendarFeedDto?, failed: Boolean, onCreate: () -> Unit, onOff: () -> Unit) {
    val strings = LocalStrings.current
    val uri = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(strings.calendarTitle, style = MaterialTheme.typography.labelMedium)
        Text(strings.calendarHint, style = MaterialTheme.typography.bodySmall)
        if (link == null) {
            OutlinedButton(onClick = onCreate) { Text(strings.calendarCreate) }
        } else {
            SelectionContainer { Text(link.url, style = MaterialTheme.typography.bodySmall) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    // webcal:// opens a calendar app; without one, fall back to the https link.
                    runCatching { uri.openUri(link.webcalUrl) }.onFailure { runCatching { uri.openUri(link.url) } }
                }) { Text(strings.calendarOpen) }
                TextButton(onClick = onOff) { Text(strings.calendarOff) }
            }
        }
        if (failed) Text(strings.calendarError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}
