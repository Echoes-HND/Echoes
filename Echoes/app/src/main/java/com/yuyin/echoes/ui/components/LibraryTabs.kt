package com.yuyin.echoes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 曲库那一排文字页签：`歌曲 · 最爱 · 歌手`。
 *
 * 原来是一颗心形图标按钮 + 一整页标题「我的音乐」，两套口径还占两行；
 * 现在收成几个词并排，选中的用朱红并带一道短线，未选的留低透明度，
 * 一眼就能看出「现在是哪一页、另外两页在哪」。三个页签依次往右滑就到。
 */
@Composable
fun LibraryTabs(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        TabLabel(text = "歌曲", active = selected == 0) { onSelect(0) }
        Spacer(Modifier.width(18.dp))
        TabLabel(text = "最爱", active = selected == 1) { onSelect(1) }
        Spacer(Modifier.width(18.dp))
        TabLabel(text = "歌手", active = selected == 2) { onSelect(2) }
    }
}

@Composable
private fun TabLabel(text: String, active: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.headlineSmall,
            color = if (active) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
        )
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .height(2.dp)
                .width(if (active) 26.dp else 0.dp)
                .background(
                    if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                    RoundedCornerShape(1.dp)
                )
        )
    }
}
