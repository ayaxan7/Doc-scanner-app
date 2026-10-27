package com.chirag.scanapp.presentation.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chirag.scanapp.R
import com.chirag.scanapp.data.DocumentItem
import com.chirag.scanapp.data.ToolItem
import com.chirag.scanapp.presentation.ui.common.BottomNavigationBar
import com.chirag.scanapp.presentation.ui.common.FloatingActionButtonItem
import com.chirag.scanapp.presentation.ui.common.components.SectionHeader
import com.chirag.scanapp.presentation.ui.theme.AccentTeal
import com.chirag.scanapp.presentation.ui.theme.PrimaryBlue
import com.chirag.scanapp.presentation.ui.theme.SecondaryColor
import com.chirag.scanapp.presentation.ui.theme.TagBlueBg
import com.chirag.scanapp.presentation.ui.theme.TagBlueText
import com.chirag.scanapp.presentation.ui.theme.TagYellowBg
import com.chirag.scanapp.presentation.ui.theme.TagYellowText
import com.chirag.scanapp.presentation.ui.theme.TextDark
import com.chirag.scanapp.presentation.ui.theme.TextGray


@Composable
fun HomeScreen() {
    var selectedNavIndex by remember { mutableIntStateOf(0) }

    val tools = remember {
        listOf(
            ToolItem("Scan", R.drawable.ic_scan),
            ToolItem("Upload", R.drawable.ic_upload),
            ToolItem("Split", R.drawable.ic_split),
            ToolItem("Merge Pdf", R.drawable.ic_merge),
            ToolItem("Compress Doc", R.drawable.ic_compress),
            ToolItem("Convert Files", R.drawable.ic_convert_files)
        )
    }

    val recentDocs = remember {
        listOf(
            DocumentItem(
                id = "1",
                title = "Starbucks Seattle",
                date = "May 12, 2024",
                size = "2.4 MB",
                tag = "Bill",
                tagColor = TagBlueText,
                tagBg = TagBlueBg
            ),
            DocumentItem(
                id = "2",
                title = "Passport Scan",
                date = "May 12, 2024",
                size = "2.4 MB",
                tag = "Docs",
                tagColor = TagYellowText,
                tagBg = TagYellowBg
            ),
            DocumentItem(
                id = "3",
                title = "Passport Scan",
                date = "May 12, 2024",
                size = "2.4 MB",
                tag = "Docs",
                tagColor = TagYellowText,
                tagBg = TagYellowBg
            )
        )
    }

    val favoriteDocs = remember {
        listOf(
            DocumentItem(
                id = "4",
                title = "Passport Scan",
                date = "May 12, 2024",
                size = "2.4 MB",
                tag = "Docs",
                tagColor = TagYellowText,
                tagBg = TagYellowBg
            )
        )
    }

    Scaffold(
        topBar = {
            HeaderSection()
        },

        bottomBar = {
            BottomNavigationBar(
                selectedIndex = selectedNavIndex,
                onItemSelected = { selectedNavIndex = it },
                modifier = Modifier.padding(
                    horizontal = 16.dp,
                    vertical = 14.dp
                )
            )
        },

        floatingActionButton = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FloatingActionButtonItem(
                    iconRes = R.drawable.ic_upload,
                    onClick = {}
                )

                FloatingActionButtonItem(
                    iconRes = R.drawable.ic_scan,
                    onClick = {}
                )
            }
        },

        floatingActionButtonPosition = FabPosition.End
    ) { innerPadding ->

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),

            contentPadding = PaddingValues(
                top = 20.dp,
                bottom = 20.dp
            )
        ) {

            // Tools Section
            item {
                ToolsSection(tools = tools)
            }

            // Secondary Banner
            item {
                Spacer(modifier = Modifier.height(20.dp))
                SecondaryBanner()
            }

            // Recent Documents Header
            item {
                Spacer(modifier = Modifier.height(24.dp))

                SectionHeader(
                    title = "Recent Documents",
                    actionText = "See Details",
                    onActionClick = {}
                )

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Recent Documents
            items(recentDocs) { doc ->
                DocumentCard(
                    document = doc,
                    modifier = Modifier.padding(
                        horizontal = 16.dp,
                        vertical = 6.dp
                    )
                )
            }

            // Favourite Documents Header
            item {
                Spacer(modifier = Modifier.height(24.dp))

                SectionHeader(
                    title = "Favourite Doc",
                    actionText = null,
                    onActionClick = null
                )

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Favourite Documents
            items(favoriteDocs) { doc ->
                DocumentCard(
                    document = doc,
                    modifier = Modifier.padding(
                        horizontal = 16.dp,
                        vertical = 6.dp
                    )
                )
            }
        }
    }
}

@Composable
fun HeaderSection() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(PrimaryBlue)
            .statusBarsPadding()
//            .padding(
//                horizontal = 16.dp,
//                vertical = 12.dp
//            )
    ) {

        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {

            // Logo
            Image(
                painter = painterResource(
                    id = R.drawable.ic_drop_file
                ),
                contentDescription = "Drop File",
                modifier = Modifier.size(
                    width = 110.dp,
                    height = 40.dp
                )
            )

            // Notification
            Image(
                painter = painterResource(
                    id = R.drawable.ic_notifications
                ),
                contentDescription = "Notification",
                modifier = Modifier.size(24.dp)
            )
        }

        // AI-Powered Smart Tags Banner
        Image(
            painter = painterResource(
                id = R.drawable.ai_homescreen_banner
            ),
            contentDescription = "AI-Powered Smart Tags Banner",
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        )
    }
}

@Composable
fun ToolsSection(tools: List<ToolItem>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {

        Text(
            text = "Tools",
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = TextDark
        )

        val rows = tools.chunked(3)

        for (row in rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (item in row) {
                    Box(
                        modifier = Modifier.weight(1f)
                    ) {
                        ToolCard(item = item)
                    }
                }
            }
        }
    }
}

@Composable
fun ToolCard(item: ToolItem) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = SecondaryColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    vertical = 14.dp,
                    horizontal = 4.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(
                    id = item.iconRes
                ),
                contentDescription = item.title,
                tint = PrimaryBlue,
                modifier = Modifier.size(24.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = PrimaryBlue,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SecondaryBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF4C1D95),
                        Color(0xFF1E3A8A),
                        Color(0xFF2563EB)
                    )
                )
            )
            .padding(18.dp)
    ) {

        Canvas(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(110.dp)
        ) {
            val p = Path().apply {
                moveTo(size.width * 0.3f, 0f)
                lineTo(size.width, size.height * 0.2f)
                lineTo(size.width * 0.8f, size.height)
                lineTo(0f, size.height * 0.75f)
                close()
            }

            drawPath(
                p,
                color = Color.White.copy(alpha = 0.08f),
                style = Stroke(width = 16f)
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    painter = painterResource(
                        id = R.drawable.ic_ai
                    ),
                    contentDescription = null,
                    tint = AccentTeal,
                    modifier = Modifier.size(14.dp)
                )

                Text(
                    text = "NEW FEATURE",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Can't Open a File?",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Open supported file formats right here. No need to\nswitch between apps.",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(14.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50.dp))
                    .background(Color.White)
                    .clickable { }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Upload & Open File",
                    color = PrimaryBlue,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}


@Composable
fun DocumentCard(
    document: DocumentItem,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 0.5.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            ReceiptThumbnail()

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = document.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = "${document.date} • ${document.size}",
                    fontSize = 12.sp,
                    color = TextGray
                )

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(document.tagBg)
                        .padding(
                            horizontal = 10.dp,
                            vertical = 2.dp
                        )
                ) {
                    Text(
                        text = document.tag,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = document.tagColor
                    )
                }
            }

            IconButton(
                onClick = {}
            ) {
                Canvas(
                    modifier = Modifier.size(16.dp)
                ) {
                    val r = 2.2f

                    drawCircle(
                        color = TextGray,
                        radius = r,
                        center = Offset(
                            size.width / 2,
                            size.height * 0.2f
                        )
                    )

                    drawCircle(
                        color = TextGray,
                        radius = r,
                        center = Offset(
                            size.width / 2,
                            size.height * 0.5f
                        )
                    )

                    drawCircle(
                        color = TextGray,
                        radius = r,
                        center = Offset(
                            size.width / 2,
                            size.height * 0.8f
                        )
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
                width = 86.dp,
                height = 56.dp
            )
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1E242B)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier.size(
                width = 54.dp,
                height = 36.dp
            )
        ) {
            val w = size.width
            val h = size.height

            val paperPath = Path().apply {
                moveTo(w * 0.1f, h * 0.2f)
                lineTo(w * 0.85f, h * 0.15f)

                cubicTo(
                    w * 0.95f,
                    h * 0.45f,
                    w * 0.8f,
                    h * 0.85f,
                    w * 0.7f,
                    h * 0.9f
                )

                lineTo(w * 0.15f, h * 0.85f)

                cubicTo(
                    w * 0.05f,
                    h * 0.5f,
                    w * 0.05f,
                    h * 0.35f,
                    w * 0.1f,
                    h * 0.2f
                )

                close()
            }

            drawPath(
                path = paperPath,
                color = Color(0xFFECEFF1)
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


