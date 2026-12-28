package com.kagzio.doc.presentation.docs

import androidx.annotation.DrawableRes
import com.kagzio.doc.R

data class DocsGettingStartedSection(
    val id: String,
    val title: String,
    val summary: String,
    val bullets: List<String>,
    val note: String? = null,
)

data class DocsOptionRow(
    val option: String,
    val description: String,
)

data class DocsToolGuide(
    val id: String,
    val homeLabel: String,
    val ctaLabel: String,
    @DrawableRes val iconRes: Int,
    val tagline: String,
    val accepts: List<String>,
    val limits: List<String>,
    val steps: List<String>,
    val options: List<DocsOptionRow>,
    val tips: List<String>,
)

object DocsContentCatalog {

    val gettingStartedSections: List<DocsGettingStartedSection> = listOf(
        DocsGettingStartedSection(
            id = "how_it_works",
            title = "How KAGZIO works",
            summary = "Every tool in KAGZIO follows the same simple flow so once you learn one, you can use them all.",
            bullets = listOf(
                "1. Pick a tool from the Home screen Tools grid (Scan, Upload file, Split, Merge, Compress, or Convert).",
                "2. Capture pages with the camera or pick files from your device or Google Drive.",
                "3. Choose your settings (quality, target format, page ranges, or page order).",
                "4. Preview all pages in a scrollable view before exporting.",
                "5. Download to your device, share, or send the result straight to another tool via More tools.",
            ),
        ),
        DocsGettingStartedSection(
            id = "files_and_limits",
            title = "Files and limits",
            summary = "Most tools run locally on your device for speed and privacy.",
            bullets = listOf(
                "Supported across Compress, Merge, Split, and Convert: PDF, Word (.doc, .docx, .rtf, .odt), Images (JPG, JPEG, PNG, WEBP, BMP, GIF, HEIC), TXT, and CSV.",
                "Maximum recommended file size: 50 MB per file.",
                "AI Summary works on every file format, including Excel spreadsheets and ZIP archives.",
            ),
        ),
        DocsGettingStartedSection(
            id = "more_tools",
            title = "Sending a result to another tool",
            summary = "Chain tools together without re-uploading from scratch.",
            bullets = listOf(
                "On the preview/completion screen of Compress, Merge, Split, or Convert, tap More tools.",
                "The dropdown automatically shows only the tools that support your output file's format.",
                "If no other file tool supports that format (for example, a ZIP archive), AI Summary is still shown.",
                "Picking a tool loads your output file directly into that tool's workflow.",
            ),
        ),
        DocsGettingStartedSection(
            id = "naming_and_saving",
            title = "Naming & saving your files",
            summary = "KAGZIO keeps your workspace organized automatically.",
            bullets = listOf(
                "Scanned and imported documents are saved locally in the app right away and categorized into folders.",
                "AI generates a smart title, summary, key points, and hashtags when you open the Summary tab.",
                "Downloaded files are saved to Downloads/ScanApp with the KAGZIO filename prefix/suffix and the right extension.",
                "Deleted documents move to local Trash for 30 days before permanent deletion.",
            ),
        ),
        DocsGettingStartedSection(
            id = "google_drive",
            title = "Saving to Google Drive",
            summary = "Back up and sync your documents across devices with your Google account.",
            bullets = listOf(
                "Open Profile → Settings → G-Drive Sync and turn the switch on.",
                "Sign in with your Google account and allow access (narrow drive.file scope).",
                "KAGZIO creates a visible folder named Kagzio in your Google Drive and syncs documents, folders, and metadata automatically in the background.",
                "Turning off G-Drive Sync signs out of that Google account. You can sign in again with any Google account later.",
            ),
            note = "Moving a document to local Trash hides it in the app for 30 days without immediately deleting it from Drive. Permanent deletion or 30-day expiry removes it from Drive.",
        ),
    )

    val toolGuides: List<DocsToolGuide> = listOf(
        DocsToolGuide(
            id = "scan",
            homeLabel = "Scan",
            ctaLabel = "Open Scan tool",
            iconRes = R.drawable.ic_scan,
            tagline = "Capture paper documents with your camera, auto-crop edges, and save multi-page scans.",
            accepts = listOf("Device camera captures (single or multi-page)"),
            limits = listOf(
                "Runs on-device with CameraX and ML Kit text recognition",
                "Unlimited pages per scan session",
            ),
            steps = listOf(
                "Tap Scan on the Home screen.",
                "Point your camera at a document and tap the shutter button.",
                "Adjust crop corners or retake if needed, then add more pages or tap Done.",
                "Review your pages, apply filters/rotations/signatures, or open Summary for AI insights.",
            ),
            options = listOf(
                DocsOptionRow("Crop", "Adjust the 4-corner perspective quad or pick a preset aspect ratio."),
                DocsOptionRow("Rotate & Flip", "Rotate pages to any angle or flip them cleanly."),
                DocsOptionRow("Filters", "Apply Original, Grayscale, B&W, or Enhanced document filters."),
            ),
            tips = listOf(
                "Deleting all pages of a scan automatically removes the empty document and returns you to Home.",
            ),
        ),
        DocsToolGuide(
            id = "upload",
            homeLabel = "Upload file",
            ctaLabel = "Open Upload file tool",
            iconRes = R.drawable.ic_upload,
            tagline = "Import PDFs, Word files, Excel sheets, CSVs, text files, or images into KAGZIO.",
            accepts = listOf(
                "PDF documents",
                "Word (.doc, .docx)",
                "Excel (.xls, .xlsx), CSV, and TXT",
                "Images (JPG, PNG, WEBP, BMP, GIF)",
                "ZIP archives (content preview + AI Summary)",
            ),
            limits = listOf(
                "Multiple images or PDFs can be combined into one document",
                "Office, TXT, and CSV files are imported one at a time",
            ),
            steps = listOf(
                "Tap Upload file on the Home screen.",
                "Select one or more files from your device or Google Drive.",
                "Preview the imported document in read-only mode, or tap Edit in the top bar to modify.",
                "Use the Summary tab to generate an AI title, summary, key points, and folder category.",
            ),
            options = listOf(
                DocsOptionRow("Preview vs Edit", "Documents open safely in preview mode; tap the Edit icon in the top bar to edit."),
                DocsOptionRow("TXT & CSV editing", "Edit text or CSV content directly and download/share in the same format."),
            ),
            tips = listOf(
                "Each file format opens in a viewer tailored to that type, with AI Summary available for all.",
            ),
        ),
        DocsToolGuide(
            id = "split",
            homeLabel = "Split",
            ctaLabel = "Open Split tool",
            iconRes = R.drawable.ic_split,
            tagline = "Divide one PDF, Word document, TXT, or CSV into multiple smaller files.",
            accepts = listOf(
                "PDF",
                "Word (.doc, .docx, .rtf, .odt)",
                "Text (.txt) and CSV (.csv)",
            ),
            limits = listOf(
                "One file at a time (up to 50 MB)",
                "Up to 50 output files per split",
            ),
            steps = listOf(
                "Tap Split and choose a PDF, Word, TXT, or CSV file.",
                "Review page thumbnails and optionally reorder or pick custom pages.",
                "Choose a split mode: Equal groups, Custom ranges, or Every page.",
                "Tap Split, preview all pages of each part, and download individually or as a ZIP.",
            ),
            options = listOf(
                DocsOptionRow("Equal groups", "Divides the document into approximately equal page groups."),
                DocsOptionRow("Custom ranges", "Choose exact page ranges (e.g. 1–3, 4–6) or hand-pick pages."),
                DocsOptionRow("Every page", "Splits every single page into its own output file."),
            ),
            tips = listOf(
                "Word files split into .docx files preserving both text and embedded images.",
                "If you split into more than 10 files, Download All packages them into one ZIP.",
            ),
        ),
        DocsToolGuide(
            id = "merge",
            homeLabel = "Merge",
            ctaLabel = "Open Merge tool",
            iconRes = R.drawable.ic_merge,
            tagline = "Combine multiple files of the same format into one document in the exact page order you choose.",
            accepts = listOf(
                "PDF + PDF → PDF",
                "Word (.doc / .docx) + Word → DOCX",
                "Images (JPG, PNG, WEBP, etc.) + Images → PDF",
                "TXT + TXT → TXT",
                "CSV + CSV → CSV",
            ),
            limits = listOf(
                "At least 2 files of the same format family",
                "Mixing different formats (e.g. PDF + Word) is blocked to keep output clean",
            ),
            steps = listOf(
                "Tap Merge and pick two or more files of the same format.",
                "Tap Continue to view all individual page thumbnails under Final order.",
                "Hold and drag any page thumbnail to reorder pages, or tap a page to inspect it full-size.",
                "Choose Output quality, tap Merge, preview all merged pages, and Download or chain via More tools.",
            ),
            options = listOf(
                DocsOptionRow("Final order", "Drag and drop individual pages across files to set the exact output order."),
                DocsOptionRow("Output quality", "Low reduces image size; Medium and High preserve sharper detail."),
            ),
            tips = listOf(
                "The file picker automatically locks to the format of your first selected file.",
            ),
        ),
        DocsToolGuide(
            id = "compress",
            homeLabel = "Compress",
            ctaLabel = "Open Compress tool",
            iconRes = R.drawable.ic_compress,
            tagline = "Shrink PDFs, Word documents, images, or text/CSV files while keeping them readable.",
            accepts = listOf(
                "PDF → compressed PDF",
                "Word (.doc, .docx) → compressed DOCX",
                "All image formats → compressed JPG / WEBP",
                "TXT & CSV → compressed ZIP",
            ),
            limits = listOf(
                "One file at a time (up to 50 MB)",
            ),
            steps = listOf(
                "Tap Compress and select a supported file.",
                "Pick Low, Medium, or High preset—or drag the quality slider to tune target size.",
                "Tap Compress file and scroll through all output pages in the preview.",
                "Tap Download or continue with More tools.",
            ),
            options = listOf(
                DocsOptionRow("Low / Medium / High", "Quick presets for 50%, 75%, or 85% target quality."),
                DocsOptionRow("Custom slider", "Fine-tune compression percentage from 10% to 100%."),
            ),
            tips = listOf(
                "KAGZIO never returns a compressed file larger than your original.",
            ),
        ),
        DocsToolGuide(
            id = "convert",
            homeLabel = "Convert",
            ctaLabel = "Open Convert tool",
            iconRes = R.drawable.ic_convert_files,
            tagline = "Convert files between PDF, Word (DOCX), Images (JPG, JPEG, PNG), TXT, and CSV.",
            accepts = listOf(
                "PDF, Word (.doc, .docx)",
                "Images (JPG, JPEG, PNG, WEBP, BMP, GIF, HEIC)",
                "TXT and CSV",
            ),
            limits = listOf(
                "One file at a time",
                "Multi-page image conversions are packaged into a single ZIP",
            ),
            steps = listOf(
                "Tap Convert and upload a supported file.",
                "Pick the target format from the dropdown (only valid targets for your input are shown).",
                "Choose Low, Balance, or High output quality.",
                "Tap Convert, inspect the scrollable output preview, and Download or chain with More tools.",
            ),
            options = listOf(
                DocsOptionRow("Target format", "Converts Word output cleanly to .docx (no legacy .doc extension mismatch)."),
                DocsOptionRow("Quality", "Balances file size and rendering resolution for PDF and image outputs."),
            ),
            tips = listOf(
                "You can send a converted PDF straight to Compress, Split, Merge, or AI Summary via More tools.",
            ),
        ),
        DocsToolGuide(
            id = "edit",
            homeLabel = "Edit",
            ctaLabel = "Got it",
            iconRes = R.drawable.ic_edit_doc,
            tagline = "Crop, rotate, apply filters, add signatures or text, and delete pages inside any document.",
            accepts = listOf(
                "Scanned & PDF documents (full page editor)",
                "TXT & CSV files (text editor via top-bar Edit icon)",
                "Word & Excel files (read-only preview + AI Summary)",
            ),
            limits = listOf(
                "Changes auto-save locally and sync to Google Drive if connected",
            ),
            steps = listOf(
                "Open any document and tap the Edit icon in the top bar.",
                "Use the bottom toolbar to Add pages, Crop, Rotate, Filter, or Add sign.",
                "For signatures, draw a signature, type text, or import a saved signature image and drag/scale it onto any page.",
                "Tap the trash icon on a page to remove it; removing all pages deletes the document and returns Home.",
            ),
            options = listOf(
                DocsOptionRow("Add sign", "Draw a signature, place typed text, or reuse saved signatures."),
                DocsOptionRow("Filter", "Apply visual filters to the current page or all pages at once."),
                DocsOptionRow("Extract Text & Summary", "Extract text on-device with ML Kit and generate AI summaries."),
            ),
            tips = listOf(
                "TXT and CSV documents open in read-only mode without a bottom toolbar—tap Edit in the top bar to modify text.",
            ),
        ),
        DocsToolGuide(
            id = "summary",
            homeLabel = "AI Summary",
            ctaLabel = "Got it",
            iconRes = R.drawable.ic_summarise_doc,
            tagline = "Generate an AI title, concise summary, key points, and smart hashtags for any file.",
            accepts = listOf(
                "All file formats: PDF, Word, Excel, CSV, TXT, Images, and ZIP",
            ),
            limits = listOf(
                "Requires an active internet connection for AI analysis",
            ),
            steps = listOf(
                "Open any document and tap the Summary tab (or the Summary icon in the top bar).",
                "Or tap More tools → AI Summary from any tool's result screen.",
                "Wait a few seconds while KAGZIO extracts text/pages and generates your summary.",
                "Download or share the document directly from the Summary tab.",
            ),
            options = listOf(
                DocsOptionRow("Smart tags & folders", "AI hashtags and summaries automatically categorize documents into folders."),
                DocsOptionRow("Export from Summary", "Download or share the document directly from the bottom bar."),
            ),
            tips = listOf(
                "AI Summary is always available in More tools, even for formats like ZIP or Excel.",
            ),
        ),
        DocsToolGuide(
            id = "ocr",
            homeLabel = "Extract Text",
            ctaLabel = "Open Extract Text tool",
            iconRes = R.drawable.ic_add_text,
            tagline = "Recognise text in scanned PDFs and photos. Copy extracted text, download TXT, or get a searchable PDF.",
            accepts = listOf(
                "PDF documents",
                "Images (JPG, JPEG, PNG, WEBP, BMP, GIF)",
            ),
            limits = listOf(
                "One file at a time (up to 50 MB)",
            ),
            steps = listOf(
                "Tap Extract Text and upload a scanned PDF or image.",
                "Select the primary language in the document and an optional second language.",
                "Choose an output format: Text + PDF, Text only, or Searchable PDF.",
                "Tap Extract text, inspect or copy the scrollable extracted text, and download or chain via More tools.",
            ),
            options = listOf(
                DocsOptionRow("Language in the document", "Primary language used for text recognition (defaults to English)."),
                DocsOptionRow("Second language (optional)", "Select a second language if the page mixes two languages."),
                DocsOptionRow("Output", "Text + PDF extracts text and creates a searchable PDF; Text only or Searchable PDF outputs one format."),
            ),
            tips = listOf(
                "When Searchable PDF is generated, it is also saved into your local KAGZIO documents.",
            ),
        ),
        DocsToolGuide(
            id = "ai_chat",
            homeLabel = "Ask AI",
            ctaLabel = "Open Home",
            iconRes = R.drawable.ic_ai_chat,
            tagline = "Chat with any open document in Preview or Summary mode to get answers strictly from its contents.",
            accepts = listOf(
                "Scanned documents & PDFs",
                "Word (.doc, .docx), Excel (.xls, .xlsx), and CSV files",
            ),
            limits = listOf(
                "Answers are strictly scoped to the currently open document",
                "Chat history stays in memory until you close the document",
                "Requires an active internet connection",
            ),
            steps = listOf(
                "Open any document in Preview mode or switch to its Summarise Doc tab.",
                "Tap the Ask AI floating button in the bottom-right corner.",
                "Pick one of the starter questions or type your own question about the document.",
                "Tap Copy under any message to copy it to your clipboard.",
            ),
            options = listOf(
                DocsOptionRow("Starter questions", "Three quick prompts on an empty chat to get an overview or key details fast."),
                DocsOptionRow("Document-only scope", "Questions unrelated to the open file are politely declined."),
            ),
            tips = listOf(
                "Your conversation stays intact if you leave Ask AI and return while the same document is still open.",
            ),
        ),
        DocsToolGuide(
            id = "extract_form",
            homeLabel = "Extract Form",
            ctaLabel = "Open Extract Form tool",
            iconRes = R.drawable.ic_add_text,
            tagline = "Detect and extract structured form fields (Name, Address, Dates, IDs) into text and a formatted PDF.",
            accepts = listOf(
                "PDF documents and Images",
                "Word (.doc, .docx), Excel (.xls, .xlsx), and CSV files",
            ),
            limits = listOf(
                "One file at a time (up to 50 MB)",
                "Only extracts structured form fields — plain paragraphs are skipped",
                "Requires an active internet connection",
            ),
            steps = listOf(
                "Tap Tools → More → AI → Extract Form on the Home screen.",
                "Upload your form document and tap Extract Form.",
                "Review the extracted Label: Value fields in the scrollable box or tap Copy text.",
                "Tap Download PDF or Share PDF to save or send the generated form PDF.",
            ),
            options = listOf(
                DocsOptionRow("Copy text", "Copies all extracted form fields as Label: Value lines to your clipboard."),
                DocsOptionRow("Download / Share PDF", "Generates a clean, formatted PDF containing only the extracted form fields."),
            ),
            tips = listOf(
                "If a document contains only regular paragraphs with no form fields, KAGZIO notifies you instead of creating an empty PDF.",
            ),
        ),
        DocsToolGuide(
            id = "extract_table",
            homeLabel = "Extract Table",
            ctaLabel = "Open Extract Table tool",
            iconRes = R.drawable.ic_convert_files,
            tagline = "Extract tables from documents, preview them in-app, and export as Excel, CSV, or both in a ZIP.",
            accepts = listOf(
                "PDF documents and Images",
                "Word (.doc, .docx), Excel (.xls, .xlsx), and CSV files",
            ),
            limits = listOf(
                "One file at a time (up to 50 MB)",
                "Requires an active internet connection",
            ),
            steps = listOf(
                "Tap Tools → More → AI → Extract Table on the Home screen.",
                "Upload your document and tap Extract Table.",
                "Preview all detected tables in the scrollable table cards.",
                "Tap Export as or Share as and choose Excel, CSV, or Both (ZIP).",
            ),
            options = listOf(
                DocsOptionRow("Excel / CSV / Both (ZIP)", "Export a single format or package both CSV and Excel into a ZIP archive."),
                DocsOptionRow("Multiple tables", "When more than one table is found, choose Together (one file/workbook) or Separately (ZIP)."),
            ),
            tips = listOf(
                "Use New file in the top bar anytime to upload and process another document.",
            ),
        ),
        DocsToolGuide(
            id = "ai_signature",
            homeLabel = "AI Signature Comparison",
            ctaLabel = "Open AI Signature Comparison",
            iconRes = R.drawable.ic_ai_chat,
            tagline = "Compare 2 to 4 signature images to inspect visual similarities and differences in slant, proportions, strokes, spacing, and flourishes.",
            accepts = listOf(
                "2 to 4 signature images (JPG, JPEG, PNG, WEBP)",
            ),
            limits = listOf(
                "Up to 50 MB per image",
                "Visual comparison only — not forensic verification or proof of authenticity",
                "Requires an active internet connection",
            ),
            steps = listOf(
                "Tap Tools → More → AI → AI Signature Comparison on the Home screen.",
                "Select 2 to 4 signature images and optionally choose an output language.",
                "Tap Compare signatures and wait for the analysis to finish.",
                "Review the summary, sections, and feature table, Download/Share TXT, or tap Ask AI to chat about the results.",
            ),
            options = listOf(
                DocsOptionRow("Language", "Defaults to Same as the document, or select any of the 22 supported languages."),
                DocsOptionRow("Download / Share TXT", "Saves or shares the full comparison report as a plain text (.txt) file."),
                DocsOptionRow("Ask AI", "Opens the AI assistant pre-loaded with the comparison report for follow-up questions."),
            ),
            tips = listOf(
                "Use clear, cropped signature images on a plain background for the clearest feature breakdown.",
            ),
        ),
    )

    fun guideFor(toolId: String): DocsToolGuide =
        toolGuides.firstOrNull { it.id.equals(toolId, ignoreCase = true) } ?: toolGuides.first()
}
