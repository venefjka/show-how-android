package app.showhow.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.delay

@Composable
fun NoticeTimeout(notice: String?, onDismiss: () -> Unit) {
    val dismiss by rememberUpdatedState(onDismiss)
    if (notice != null) LaunchedEffect(notice) {
        delay(4_000)
        dismiss()
    }
}
