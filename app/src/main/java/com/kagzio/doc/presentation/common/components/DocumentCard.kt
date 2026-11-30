package com.kagzio.doc.presentation.common.components

import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.kagzio.doc.R
import com.kagzio.doc.domain.model.DocumentType
import com.kagzio.doc.presentation.home.model.DocumentUiModel
import com.kagzio.doc.presentation.theme.PrimaryBlue
import com.kagzio.doc.presentation.theme.TextDark
import com.kagzio.doc.presentation.theme.TextGray
import java.io.File

@Composable
fun DocumentCard(
    document: DocumentUiModel,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onMenuClick: () -> Unit = {},
    menuExpanded: Boolean = false,
    onMenuDismiss: () -> Unit = {},
    onFavourite: () -> Unit = {},
    onShare: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    Card(
        modifier = modifier
            .padding(start = 20.dp, end = 20.dp, bottom =8.dp )
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            val thumbPath = document.thumbnailPath
            when {
                document.documentType == DocumentType.CSV -> CsvThumbnail()
                thumbPath != null && thumbPath.isNotEmpty() -> {
                    AsyncImage(
                        model = File(thumbPath),
                        contentDescription = document.title,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .size(width = 86.dp, height = 56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF1E242B)),
                    )
                    Log.d("DocumentCard", "thumbPath: $thumbPath")
                }

                else -> ReceiptThumbnail()
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = document.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

//                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = "${document.date} • ${document.size}",
                    fontSize = 12.sp,
                    color = TextGray,
                    lineHeight = 12.sp,
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(6.dp))
                if (!document.tag.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .background(document.tagBg)
                            .padding(
                                horizontal = 10.dp, vertical = 2.dp
                            )
                    ) {
                        Log.d("DocumentCard", "tag: ${document.tag}")
                        Text(
                            text = document.tag,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = document.tagColor,
                            lineHeight = 10.sp
                        )
                    }
                }
            }

            Box {
                IconButton(
                    onClick = onMenuClick
                ) {
                    Canvas(
                        modifier = Modifier.size(16.dp)
                    ) {
                        val r = 2.2f

                        drawCircle(
                            color = TextGray,
                            radius = r,
                            center = Offset(size.width / 2, size.height * 0.2f)
                        )

                        drawCircle(
                            color = TextGray,
                            radius = r,
                            center = Offset(size.width / 2, size.height * 0.5f)
                        )

                        drawCircle(
                            color = TextGray,
                            radius = r,
                            center = Offset(size.width / 2, size.height * 0.8f)
                        )
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = onMenuDismiss,
                    offset = DpOffset(x = (-64).dp, y = 0.dp),
                    modifier = Modifier
                        .background(Color.White)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFF1F5F9), RoundedCornerShape(12.dp)),
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = if (document.isFavourite) "Unfavourite" else "Favourite",
                                fontSize = 14.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF1E293B),
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(
                                    id = if (document.isFavourite) R.drawable.ic_heart else R.drawable.ic_profile_heart
                                ),
                                contentDescription = "Favourite",
                                tint = if (document.isFavourite) PrimaryBlue else Color(0xFF64748B),
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        contentPadding = PaddingValues(
                            horizontal = 14.dp,
                            vertical = 0.dp,
                        ),
                        onClick = onFavourite,
                    )

                    HorizontalDivider(
                        color = Color(0xFFF1F5F9),
                        thickness = 1.dp,
                    )

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Share",
                                fontSize = 14.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF1E293B),
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_share),
                                contentDescription = "Share",
                                tint = PrimaryBlue,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        contentPadding = PaddingValues(
                            horizontal = 14.dp,
                            vertical = 0.dp,
                        ),
                        onClick = onShare,
                    )

                    HorizontalDivider(
                        color = Color(0xFFF1F5F9),
                        thickness = 1.dp,
                    )

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Delete",
                                fontSize = 14.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFDC2626),
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_delete_page),
                                contentDescription = "Delete",
                                tint = Color(0xFFDC2626),
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        contentPadding = PaddingValues(
                            horizontal = 14.dp,
                            vertical = 0.dp,
                        ),
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}

@Composable
fun ReceiptThumbnail() {
    Box(
        modifier = Modifier
            .size(
                width = 86.dp, height = 56.dp
            )
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1E242B)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier.size(
                width = 54.dp, height = 36.dp
            )
        ) {
            val w = size.width
            val h = size.height

            val paperPath = Path().apply {
                moveTo(w * 0.1f, h * 0.2f)
                lineTo(w * 0.85f, h * 0.15f)

                cubicTo(
                    w * 0.95f, h * 0.45f, w * 0.8f, h * 0.85f, w * 0.7f, h * 0.9f
                )

                lineTo(w * 0.15f, h * 0.85f)

                cubicTo(
                    w * 0.05f, h * 0.5f, w * 0.05f, h * 0.35f, w * 0.1f, h * 0.2f
                )

                close()
            }

            drawPath(
                path = paperPath, color = Color(0xFFECEFF1)
            )

            val textColor = Color(0xFF90A4AE)

            drawLine(
                textColor,
                Offset(w * 0.22f, h * 0.32f),
                Offset(w * 0.65f, h * 0.30f),
                strokeWidth = 2f
            )

            drawLine(
                textColor,
                Offset(w * 0.22f, h * 0.44f),
                Offset(w * 0.55f, h * 0.42f),
                strokeWidth = 2f
            )

            drawLine(
                textColor,
                Offset(w * 0.22f, h * 0.56f),
                Offset(w * 0.70f, h * 0.54f),
                strokeWidth = 2f
            )

            drawLine(
                textColor,
                Offset(w * 0.22f, h * 0.68f),
                Offset(w * 0.48f, h * 0.66f),
                strokeWidth = 2f
            )
        }
    }
}

@Composable
private fun CsvThumbnail() {
    Box(
        modifier = Modifier
            .size(
                width = 86.dp, height = 56.dp
            )
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1E242B)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.size(54.dp, 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "CSV",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.size(width = 44.dp, height = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Box(modifier = Modifier
                    .size(6.dp, 4.dp)
                    .background(Color(0xFFCFD8DC)))
                Box(modifier = Modifier
                    .size(6.dp, 4.dp)
                    .background(Color(0xFFCFD8DC)))
                Box(modifier = Modifier
                    .size(6.dp, 4.dp)
                    .background(Color(0xFFCFD8DC)))
            }
        }
    }
}
