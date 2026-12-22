package com.kagzio.doc.presentation.ocr

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.kagzio.doc.presentation.theme.PrimaryBlue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrScreen(onBack: () -> Unit, viewModel: OcrViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(viewModel::pick) }
    val clipboard = LocalClipboardManager.current
    Column(Modifier.fillMaxSize().background(Color.White).verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", fontSize = 36.sp, color = PrimaryBlue, modifier = Modifier.clickable(onClick = onBack))
            Text("OCR", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue, modifier = Modifier.padding(start = 12.dp))
        }
        Spacer(Modifier.height(18.dp))
        if (state.step == OcrStep.UPLOAD) {
            Text("Turn scans into searchable text", fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text("Upload a PDF or image and extract its text.", color = Color.Gray)
            Spacer(Modifier.height(20.dp))
            Button(onClick = { picker.launch(arrayOf("application/pdf", "image/*")) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(PrimaryBlue)) { Text("Choose a file") }
        } else {
            Text(state.fileName, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(16.dp))
            if (state.step == OcrStep.OPTIONS) {
                LanguageMenu("Primary language", state.languages, state.primary, true, viewModel::primary)
                Spacer(Modifier.height(12.dp))
                LanguageMenu("Second language (optional)", state.languages.filter { it.code != state.primary?.code }, state.secondary, false, viewModel::secondary)
                Spacer(Modifier.height(16.dp))
                Text("Output", fontWeight = FontWeight.Bold)
                listOf(OcrOutputMode.BOTH to "Text + PDF", OcrOutputMode.TEXT to "Text only", OcrOutputMode.PDF to "Searchable PDF").forEach { (mode, label) ->
                    OutlinedButton(onClick = { viewModel.output(mode) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { Text(if (state.outputMode == mode) "✓  $label" else label, color = PrimaryBlue) }
                }
                Spacer(Modifier.height(16.dp))
                Button(onClick = viewModel::run, enabled = state.primary != null, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(PrimaryBlue)) { Text("Extract text") }
            } else if (state.step == OcrStep.PROCESSING) {
                CircularProgressIndicator(color = PrimaryBlue, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(12.dp)); Text("Reading your document… ${state.progress}%", modifier = Modifier.align(Alignment.CenterHorizontally))
            } else {
                Text("Extracted text", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Spacer(Modifier.height(8.dp)); Text(state.text.ifBlank { "No text preview available." }, modifier = Modifier.fillMaxWidth().background(Color(0xFFF4F6FA)).padding(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(state.text)) }, modifier = Modifier.weight(1f)) { Text("Copy") }
                    Button(onClick = { state.outputs.firstOrNull { it.extension.equals("txt", true) }?.let(viewModel::download) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(PrimaryBlue)) { Text("Download TXT") }
                }
                Spacer(Modifier.height(12.dp)); state.outputs.forEach { output ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(output.name, color = PrimaryBlue, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.download(output) }) { Text("Download") }
                    }
                }
            }
        }
        state.error?.let { Text(it, color = Color.Red, modifier = Modifier.padding(top = 12.dp)) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageMenu(label: String, items: List<OcrLanguage>, selected: OcrLanguage?, required: Boolean, onSelected: (OcrLanguage) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().menuAnchor()) { Text(selected?.name ?: label); ExposedDropdownMenuDefaults.TrailingIcon(expanded) }
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) { items.forEach { item -> DropdownMenuItem(text = { Text(item.name) }, onClick = { expanded = false; onSelected(item) }) } }
    }
}
