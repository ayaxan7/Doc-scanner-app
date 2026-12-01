package com.kagzio.doc.presentation.support

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kagzio.doc.presentation.theme.PrimaryBlue

private val PageBackground = Color(0xFFF8FAFC)
private val DarkText = Color(0xFF1E293B)
private val MutedText = Color(0xFF64748B)
private val Gradient = Brush.horizontalGradient(listOf(Color(0xFF520067), Color(0xFF0052CC)))

private data class Faq(val question: String, val answer: String)

private val faqs = listOf(
    Faq("How do I scan a document?", "Tap Scan, frame your document, and capture it. You can review and save it when finished."),
    Faq("Can I scan multiple pages in one document?", "Yes. Keep scanning pages in the same session, then tap Done to save them together."),
    Faq("Where are my scanned documents saved?", "Your scans are saved in My Documents, where you can open, organize, and share them."),
    Faq("How does AI organize my documents?", "AI reads the document and suggests useful categories so your files are easier to find."),
    Faq("How can I find a document later?", "Use Search from the bottom navigation and enter a word from the document."),
    Faq("Why do I need to sign up after free scans?", "An account helps keep your documents and preferences available safely across the app."),
)

@Composable
fun HelpSupportScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var contactSelected by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    Scaffold(
        modifier = modifier,
        topBar = {
            Box(
                Modifier.fillMaxWidth().background(PrimaryBlue).statusBarsPadding().height(56.dp),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                }
                Text("Help & Support", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        },
        containerColor = PageBackground,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(PrimaryBlue).padding(6.dp),
                ) {
                    SupportTab("Q & A", !contactSelected) { contactSelected = false }
                    SupportTab("Contact Us", contactSelected) { contactSelected = true }
                }
            }
            if (!contactSelected) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Search") },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = PrimaryBlue) },
                        shape = RoundedCornerShape(24.dp),
                    )
                }
                item { Text("FAQs", color = Color.Black, fontSize = 20.sp, fontWeight = FontWeight.Medium) }
                items(faqs.size) { index ->
                    val faq = faqs[index]
                    if (searchQuery.isBlank() || faq.question.contains(searchQuery, ignoreCase = true)) {
                        FaqItem(faq)
                    }
                }
            } else {
                item {
                    Text("Contact Us", color = Color.Black, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("Need help with scanning, documents, or your account?", color = MutedText, fontSize = 13.sp, lineHeight = 13.sp)
                    Text("We’re here to support you.", color = MutedText, fontSize = 13.sp, lineHeight = 13.sp)
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        ContactCard("Call Us", "+91 9876543210", Icons.Default.Phone, Modifier.weight(1f))
                        ContactCard("Email Us", "support@scanapp.ai", Icons.Default.Email, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.SupportTab(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(if (selected) Color.White else Color.Transparent).clickable(onClick = onClick).padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (selected) PrimaryBlue else Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
}

@Composable
private fun FaqItem(faq: Faq) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 250),
        label = "FAQ arrow rotation",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFD1D5DB), RoundedCornerShape(12.dp))
            .clickable { expanded = !expanded }
            .animateContentSize(animationSpec = tween(durationMillis = 250))
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Q: ${faq.question}", Modifier.weight(1f), color = DarkText, fontSize = 14.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold)
            Icon(
                Icons.Default.ExpandMore,
                "${if (expanded) "Collapse" else "Expand"} answer",
                tint = PrimaryBlue,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(arrowRotation),
            )
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Text(faq.answer, color = MutedText, fontSize = 13.sp, lineHeight = 13.sp)
        }
    }
}

@Composable
private fun ContactCard(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Column(
        modifier.height(190.dp).clip(RoundedCornerShape(16.dp)).background(Gradient).padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(9.dp)).background(Color.White), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = PrimaryBlue, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(detail, color = Color.White, fontSize = 11.sp, lineHeight = 11.sp)
        Spacer(Modifier.height(4.dp))
        Text(if (title == "Call Us") "Our support team is available Mon–Fri, 9 AM to 6 PM" else "Reach out to us anytime and we’ll get back to you soon", color = Color.White.copy(alpha = .85f), fontSize = 10.sp, lineHeight = 10.sp)
    }
}
