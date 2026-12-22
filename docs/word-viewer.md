# Offline Word viewer

Word previews use Apache POI (XWPF for DOCX, HWPF for DOC) to generate escaped HTML. An Android WebView displays it read-only with JavaScript, file/content access and network loading disabled. Embedded supported DOCX images use data URLs. The original document is never written by the renderer.

Aspose is no longer a dependency; no Aspose license or evaluation watermark is involved in newly rendered previews. Existing conversion features retain their shared POI dependencies and Android compatibility stubs.

DOCX supports paragraph order, basic run formatting, alignment, tables, cell backgrounds, headers/footers and embedded PNG/JPEG images. DOC supports paragraph and basic run formatting. This is a reflowing preview, not Word's pagination engine: complex lists, merged cells, floating objects, inherited styles, legacy DOC tables/images and exact page layout are not fully reproduced.

The same Word preview is available inside the summary screen. Rendering is offline; existing explicit AI features are separate and retain their current behavior.

Excel remains a separate read-only worksheet grid. The broader spreadsheet styling and virtualization redesign has not been implemented in this change.
