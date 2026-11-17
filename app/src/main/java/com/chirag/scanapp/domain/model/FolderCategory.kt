package com.chirag.scanapp.domain.model

/**
 * A predefined folder category with its label, description, and default accent color.
 *
 * These seed categories are shipped with the app and serve as the initial taxonomy
 * that the AI can match documents against. The AI can also propose new folder names
 * that are normalized and deduplicated in code.
 */
data class FolderCategory(
    /** Stable slug used as the folder id, e.g. "bills", "invoices". */
    val id: String,
    /** Human-readable display name, e.g. "Bills", "Invoices". */
    val label: String,
    /** Short description of what kind of documents belong here, used in AI prompts. */
    val description: String,
    /** Default accent color for the folder card, as ARGB long. */
    val color: Long,
)

/**
 * Predefined seed taxonomy shipped with the app.
 *
 * The AI receives this list (plus any user-created folders) when deciding which
 * folder a document belongs in. If no existing folder fits, the AI may propose
 * a new folder name which is normalized/deduplicated in code before being saved.
 */
object SeedFolders {
    val categories: List<FolderCategory> = listOf(
        FolderCategory(
            id = "bills",
            label = "Bills",
            description = "Utility bills, phone bills, internet bills, electricity bills.",
            color = 0xFF1E40AF,
        ),
        FolderCategory(
            id = "invoices",
            label = "Invoices",
            description = "Invoices from clients, vendor invoices, service invoices.",
            color = 0xFFDC2626,
        ),
        FolderCategory(
            id = "receipts",
            label = "Receipts",
            description = "Purchase receipts, transaction receipts, payment confirmations.",
            color = 0xFF16A34A,
        ),
        FolderCategory(
            id = "legal",
            label = "Legal Documents",
            description = "Contracts, agreements, legal correspondence, court documents.",
            color = 0xFF9333EA,
        ),
        FolderCategory(
            id = "government",
            label = "Government Documents",
            description = "IDs, passports, licenses, registrations, tax documents, official forms.",
            color = 0xFF0891B2,
        ),
        FolderCategory(
            id = "medical",
            label = "Medical Documents",
            description = "Health records, prescriptions, test results, insurance cards.",
            color = 0xFFEA580C,
        ),
        FolderCategory(
            id = "financial",
            label = "Financial Documents",
            description = "Bank statements, investment documents, tax returns, budgets.",
            color = 0xFF7C3AED,
        ),
        FolderCategory(
            id = "insurance",
            label = "Insurance Documents",
            description = "Policies, claims, coverage documents, certificates of insurance.",
            color = 0xFFDB2777,
        ),
        FolderCategory(
            id = "education",
            label = "Education",
            description = "Diplomas, transcripts, certificates, school documents.",
            color = 0xFF155E75,
        ),
        FolderCategory(
            id = "personal",
            label = "Personal Documents",
            description = "Photos, personal notes, letters, personal correspondence.",
            color = 0xFFBE185D,
        ),
        FolderCategory(
            id = "real_estate",
            label = "Real Estate",
            description = "Property documents, leases, mortgages, deeds.",
            color = 0xFF047857,
        ),
        FolderCategory(
            id = "travel",
            label = "Travel",
            description = "Itineraries, visas, tickets, travel documents.",
            color = 0xFFC2410C,
        ),
    )
}
