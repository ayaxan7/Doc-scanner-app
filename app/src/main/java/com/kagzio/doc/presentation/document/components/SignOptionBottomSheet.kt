package com.kagzio.doc.presentation.document.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.kagzio.doc.R
import com.kagzio.doc.presentation.theme.InactiveGray
import com.kagzio.doc.presentation.theme.PrimaryBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignOptionBottomSheet(
    sheetState: androidx.compose.material3.SheetState,
    savedSignatures: List<SavedSignature> = emptyList(),
    onDismiss: () -> Unit,
    onOptionSelected: (String) -> Unit,
    onSavedSignatureSelected: (SavedSignature) -> Unit = {},
    onDeleteSavedSignature: (SavedSignature) -> Unit = {},
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(
            topStart = 24.dp,
            topEnd = 24.dp
        ),
        dragHandle = {
            // Drag handle
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 16.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF616161))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {


            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select Sign option",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF171717),
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = Color.Black,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onDismiss)
                )
            }

            HorizontalDivider(
                color = Color(0xFF333333),
                thickness = 1.dp
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Draw Sign
            SignOptionItem(
                title = "Draw Sign",
                icon = R.drawable.ic_draw_sign,
                selected = false,
                onClick = { onOptionSelected("draw") }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Add Text
            SignOptionItem(
                title = "Add Text",
                icon = R.drawable.ic_add_text,
                selected = false,
                onClick = { onOptionSelected("text") }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Import Sign
            SignOptionItem(
                title = "Import Sign",
                icon = R.drawable.ic_import_sign,
                selected = false,
                onClick = { onOptionSelected("import") }
            )

            if (savedSignatures.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Saved signatures",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF171717),
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(savedSignatures, key = { it.id }) { signature ->
                        SavedSignatureCard(
                            signature = signature,
                            onSelect = { onSavedSignatureSelected(signature) },
                            onDelete = { onDeleteSavedSignature(signature) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SavedSignatureCard(
    signature: SavedSignature,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    Box(
        modifier = Modifier
            .width(116.dp)
            .height(68.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFFAFAFA))
            .border(1.dp, Color(0xFFE5E5E5), RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect),
    ) {
        when (signature) {
            is SavedSignature.Image -> {
                AsyncImage(
                    model = signature.imagePath,
                    contentDescription = "Saved signature",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
            is SavedSignature.Text -> {
                Text(
                    text = signature.text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Normal,
                    fontStyle = FontStyle.Italic,
                    fontFamily = FontFamily.Cursive,
                    color = Color(0xFF1E293B),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 10.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(Color(0xFFE5E7EB))
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Delete saved signature",
                tint = Color(0xFF374151),
                modifier = Modifier.size(11.dp),
            )
        }
    }
}

@Composable
private fun SignOptionItem(
    title: String,
    @DrawableRes icon: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val blue = PrimaryBlue

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(
                if (selected) Color(0xFFE9EEFF)
                else Color(0xFFFAFAFA)
            )
            .border(
                width = 1.dp,
                color = if (selected) Color(0xFFDCE3F8)
                else Color(0xFFE5E5E5),
                shape = RoundedCornerShape(9.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource( icon),
            contentDescription = title,
            tint = if (selected) blue else InactiveGray,
            modifier = Modifier.size(21.dp)
        )

        Spacer(modifier = Modifier.width(18.dp))

        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold
            else FontWeight.Normal,
            color = if (selected) blue else Color(0xFF333333)
        )
    }
}