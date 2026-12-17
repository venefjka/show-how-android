package app.showhow.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.showhow.designsystem.R

@Composable
fun PaperStackMark() {
    Image(
        painter = painterResource(R.drawable.ic_paper_stack),
        contentDescription = null,
        modifier = Modifier.size(18.dp, 21.dp),
    )
}
