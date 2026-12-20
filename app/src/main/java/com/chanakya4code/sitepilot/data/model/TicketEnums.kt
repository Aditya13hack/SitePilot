package com.chanakya4code.sitepilot.data.model

enum class TicketSeverity(val displayLabel: String, val sortOrder: Int) {
    CRITICAL("Critical", 0),
    HIGH("High", 1),
    MEDIUM("Medium", 2),
    LOW("Low", 3);

    companion object {
        fun fromRaw(raw: String?): TicketSeverity =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

enum class TicketCategory(val displayLabel: String) {
    ELECTRICAL("Electrical"),
    PLUMBING("Plumbing"),
    STRUCTURAL("Structural"),
    SAFETY("Safety"),
    HVAC("HVAC"),
    GENERAL("General");

    companion object {
        fun fromRaw(raw: String?): TicketCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: GENERAL
    }
}

enum class TicketStatus(val displayLabel: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String?): TicketStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OPEN
    }
}

enum class UserRole(
    val displayLabel: String,
    val shortCode: String,
    val canResolveAndSignOff: Boolean,
    val permissionSummary: String
) {
    INSPECTOR(
        displayLabel = "Inspector",
        shortCode = "INS",
        canResolveAndSignOff = false,
        permissionSummary = "Capture snags & mark progress"
    ),
    ENGINEER(
        displayLabel = "Engineer",
        shortCode = "ENG",
        canResolveAndSignOff = false,
        permissionSummary = "Inspect, diagnose & update progress"
    ),
    SUPERVISOR(
        displayLabel = "Supervisor",
        shortCode = "SUP",
        canResolveAndSignOff = true,
        permissionSummary = "Full access including Resolved sign-off"
    );

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull {
                it.name.equals(raw?.trim(), ignoreCase = true) ||
                    it.shortCode.equals(raw?.trim(), ignoreCase = true)
            } ?: INSPECTOR
    }
}

enum class SignatureVerification(val displayLabel: String) {
    VERIFIED("Verified"),
    UNSIGNED("Unsigned"),
    INVALID("Invalid");

    companion object {
        fun fromRaw(raw: String?): SignatureVerification =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNSIGNED
    }
}

enum class FeedFilter(val label: String) {
    ALL("All"),
    CRITICAL("Critical"),
    HIGH("High"),
    OPEN("Open"),
    RESOLVED("Resolved"),
    VIA_MESH("Via Mesh")
}

enum class SyncEventType {
    SERVICE_STARTED,
    SERVICE_STOPPED,
    DISCOVERED,
    CONNECTED,
    DISCONNECTED,
    SENT_MANIFEST,
    RECEIVED_MANIFEST,
    SENT_TICKET,
    RECEIVED_TICKET,
    SENT_PHOTO,
    RECEIVED_PHOTO,
    ERROR
}
