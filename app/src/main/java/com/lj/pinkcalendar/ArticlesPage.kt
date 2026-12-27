package com.lj.pinkcalendar

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray

data class Article(val id: String, val emoji: String, val title: String, val text: List<String>)

/** Read from res/raw/articles.json in the phone's language. */
@Composable
fun articles(): List<Article> {
    val r = LocalContext.current.resources
    return remember(locale()) {
        val a = JSONArray(r.openRawResource(R.raw.articles).use { it.readBytes().decodeToString() })
        (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            val text = o.getJSONArray("text")
            Article(o.getString("id"), o.getString("emoji"), o.getString("title"), (0 until text.length()).map { text.getString(it) })
        }
    }
}

@Composable
fun ArticlesPage(ui: Ui) {
    val articles = articles()
    val open = ui.article?.let { articles.getOrNull(it) }
    Column {
        TopBar(stringResource(R.string.tab_articles), if (open != null) ({ ui.article = null }) else null)
        // Keyed, so each article starts at its top.
        key(ui.article) {
            Column(Modifier.fillMaxSize().floral(LocalPalette.current).verticalScroll(rememberScrollState()).padding(10.dp), Arrangement.spacedBy(10.dp)) {
                if (open != null) Reader(open) else articles.forEachIndexed { i, a ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).clickable { ui.article = i }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(52.dp).background(LocalPalette.current.head, RoundedCornerShape(14.dp)), Alignment.Center) { Text(a.emoji, fontSize = 26.sp) }
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(a.title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(a.text.first(), color = InkSoft, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Glyph(Glyphs.Forward, null, Modifier.size(18.dp), InkSoft)
                    }
                }
            }
        }
    }
}

@Composable
private fun Reader(a: Article) = Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(18.dp), Arrangement.spacedBy(12.dp),
) {
    Text(a.emoji, fontSize = 40.sp, lineHeight = 48.sp)
    Text(a.title, fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold)
    a.text.forEach { Text(it, fontSize = 16.sp, lineHeight = 25.sp) }
    Text(stringResource(R.string.article_note), color = InkSoft, fontSize = 13.sp, lineHeight = 18.sp)
}
