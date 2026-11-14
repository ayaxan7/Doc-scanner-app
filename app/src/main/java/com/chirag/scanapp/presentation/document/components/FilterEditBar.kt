package com.chirag.scanapp.presentation.document.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chirag.scanapp.R
import com.chirag.scanapp.domain.model.PageFilter
import com.chirag.scanapp.presentation.theme.PrimaryBlue

/**
 * Returns the drawable resource representing this filter mode.
 * The user can drop custom image files (e.g. filter_original.png, etc.)
 * in res/drawable/ with these names.
 */
@get:DrawableRes
val PageFilter.drawableRes: Int
    get() = when (this) {
        PageFilter.ORIGINAL -> R.drawable.filter_normal
        PageFilter.VIBRANT -> R.drawable.filter_vibrant
        PageFilter.SOFT_TONE -> R.drawable.filter_soft_tone
        PageFilter.SHARP -> R.drawable.filter_vibrant
    }

/**
 * Filter mode bottom bar showing 4 static filter thumbnails for:
 * Original, Vibrant, Soft Tone, Sharp.
 *
 * Below the thumbnails is the "Apply to All Pages" action button.
 */
@Composable
fun FilterEditBar(
    selectedFilter: PageFilter,
    onSelectFilter: (PageFilter) -> Unit,
    onApplyToAllPages: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        // ── 4 Filter Preview Thumbnails ──────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            PageFilter.entries.forEach { filter ->
                val isSelected = filter == selectedFilter
                FilterPreviewItem(
                    filter = filter,
                    isSelected = isSelected,
                    onClick = { onSelectFilter(filter) },
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ── Apply to All Pages Action Row ───────────────────────────
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onApplyToAllPages)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_edit_doc),
                contentDescription = "Apply to All Pages",
                tint = PrimaryBlue,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Apply to All Pages",
                color = PrimaryBlue,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FilterPreviewItem(
    filter: PageFilter,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val borderColor = if (isSelected) PrimaryBlue else Color(0xFFCFD8DC)
    val borderWidth = if (isSelected) 2.dp else 1.dp

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(72.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 68.dp, height = 86.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(borderWidth, borderColor, RoundedCornerShape(8.dp))
                .background(Color(0xFFF8FAFC)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(filter.drawableRes),
                contentDescription = "${filter.label} preview",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = filter.label,
            color = Color(0xFF1E293B),
            fontSize = 12.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            lineHeight = 13.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}
