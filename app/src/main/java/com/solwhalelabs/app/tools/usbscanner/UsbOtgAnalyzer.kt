package com.solwhalelabs.app.tools.usbscanner

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.provider.DocumentsContract
import java.io.ByteArrayOutputStream
import java.util.Locale

enum class UsbRiskLevel { CLEAN, REVIEW, RISK }

enum class UsbInterfaceKind(val label: String) {
    MASS_STORAGE("Mass Storage"),
    HID_KEYBOARD("HID Keyboard"),
    HID_MOUSE("HID Mouse"),
    HID_OTHER("HID Input"),
    CDC_SERIAL("CDC / Serial"),
    ADB_DEBUG("ADB / Debug"),
    VENDOR_SPECIFIC("Vendor-Specific"),
    HUB("USB Hub"),
    AUDIO("Audio"),
    VIDEO("Video"),
    MTP_PTP("MTP / Camera"),
    WIRELESS("Wireless"),
    SMART_CARD("Smart Card"),
    OTHER("Other"),
}

data class RawUsbInterface(
    val interfaceClass: Int,
    val interfaceSubclass: Int,
    val interfaceProtocol: Int,
)

data class RawUsbDevice(
    val productName: String?,
    val manufacturerName: String?,
    val vendorId: Int,
    val productId: Int,
    val deviceClass: Int,
    val interfaces: List<RawUsbInterface>,
)

data class UsbDeviceAssessment(
    val displayName: String,
    val manufacturer: String,
    val vidPid: String,
    val interfaceKinds: List<UsbInterfaceKind>,
    val level: UsbRiskLevel,
    val statusLabel: String,
    val note: String,
)

data class UsbHardwareReport(
    val devices: List<UsbDeviceAssessment>,
    val overallLevel: UsbRiskLevel,
    val summaryLabel: String,
    val error: String? = null,
)

data class ScannedFileEntry(
    val relativePath: String,
    val name: String,
    val sizeBytes: Long,
)

data class DriveFlagItem(
    val path: String,
    val reason: String,
    val level: UsbRiskLevel,
)

data class BackupStatus(
    val isIphoneBackup: Boolean,
    val encrypted: Boolean?,
    val detail: String,
)

data class NdjsonSummary(
    val path: String,
    val entryCount: Int,
    val uniqueDomains: Int,
)

data class DriveScanReport(
    val folderName: String,
    val totalFilesScanned: Int,
    val truncated: Boolean,
    val backupStatus: BackupStatus?,
    val ndjsonLogs: List<NdjsonSummary>,
    val flags: List<DriveFlagItem>,
    val overallLevel: UsbRiskLevel,
    val summaryLabel: String,
    val error: String? = null,
)

object UsbOtgAnalyzer {
    const val MAX_FILES = 1500
    const val MAX_DEPTH = 6
    private const val MAX_TEXT_READ_BYTES = 262_144

    // USB class constants (mirrors UsbConstants without requiring Android runtime in JVM unit tests).
    const val CLASS_AUDIO = 1
    const val CLASS_COMM = 2
    const val CLASS_HID = 3
    const val CLASS_STILL_IMAGE = 6
    const val CLASS_MASS_STORAGE = 8
    const val CLASS_HUB = 9
    const val CLASS_CDC_DATA = 10
    const val CLASS_SMART_CARD = 11
    const val CLASS_VIDEO = 14
    const val CLASS_WIRELESS = 224
    const val CLASS_VENDOR_SPEC = 255

    private val storageOrCableHints = listOf(
        "cable", "charge", "charger", "flash", "disk", "drive", "storage",
        "thumb", "stick", "sd", "card", "adapter", "usb-c", "otg", "power",
    )

    private val documentOrMediaExts = setOf(
        "pdf", "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic",
        "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "rtf",
        "csv", "mp3", "mp4", "mov", "avi", "wav", "zip", "rar",
    )

    private val highRiskExecutableExts = setOf(
        "exe", "bat", "ps1", "vbs", "scr", "dex", "pif", "com",
    )

    private val reviewPayloadExts = setOf(
        "apk", "sh", "jar", "msi", "cmd", "js",
    )

    private val allExecutableExts = highRiskExecutableExts + reviewPayloadExts

    fun formatVidPid(vendorId: Int, productId: Int): String =
        String.format(Locale.US, "%04X:%04X", vendorId and 0xFFFF, productId and 0xFFFF)

    fun classifyInterface(iface: RawUsbInterface): UsbInterfaceKind = when (iface.interfaceClass) {
        CLASS_MASS_STORAGE -> UsbInterfaceKind.MASS_STORAGE
        CLASS_HID -> when {
            iface.interfaceSubclass == 1 && iface.interfaceProtocol == 1 -> UsbInterfaceKind.HID_KEYBOARD
            iface.interfaceSubclass == 1 && iface.interfaceProtocol == 2 -> UsbInterfaceKind.HID_MOUSE
            else -> UsbInterfaceKind.HID_OTHER
        }
        CLASS_COMM, CLASS_CDC_DATA -> UsbInterfaceKind.CDC_SERIAL
        CLASS_VENDOR_SPEC -> when {
            iface.interfaceSubclass == 0x42 && (iface.interfaceProtocol == 0x01 || iface.interfaceProtocol == 0x03) ->
                UsbInterfaceKind.ADB_DEBUG
            else -> UsbInterfaceKind.VENDOR_SPECIFIC
        }
        CLASS_HUB -> UsbInterfaceKind.HUB
        CLASS_AUDIO -> UsbInterfaceKind.AUDIO
        CLASS_VIDEO -> UsbInterfaceKind.VIDEO
        CLASS_STILL_IMAGE -> UsbInterfaceKind.MTP_PTP
        CLASS_WIRELESS -> UsbInterfaceKind.WIRELESS
        CLASS_SMART_CARD -> UsbInterfaceKind.SMART_CARD
        else -> UsbInterfaceKind.OTHER
    }

    fun analyzeHardware(devices: List<RawUsbDevice>): UsbHardwareReport {
        if (devices.isEmpty()) {
            return UsbHardwareReport(
                devices = emptyList(),
                overallLevel = UsbRiskLevel.CLEAN,
                summaryLabel = "No USB device connected",
            )
        }
        val assessed = devices.map { dev ->
            val kinds = dev.interfaces.map(::classifyInterface).distinct().ifEmpty {
                listOf(classifyInterface(RawUsbInterface(dev.deviceClass, 0, 0)))
            }
            val vidPid = formatVidPid(dev.vendorId, dev.productId)
            val displayName = dev.productName?.trim().orEmpty().ifBlank { "USB Device ($vidPid)" }
            val manufacturer = dev.manufacturerName?.trim().orEmpty().ifBlank { "Unknown vendor" }
            val combinedName = "$displayName $manufacturer".lowercase(Locale.US)

            val hasKeyboard = UsbInterfaceKind.HID_KEYBOARD in kinds
            val hasStorage = UsbInterfaceKind.MASS_STORAGE in kinds
            val hasSerial = UsbInterfaceKind.CDC_SERIAL in kinds
            val hasVendor = UsbInterfaceKind.VENDOR_SPECIFIC in kinds
            val hasAdb = UsbInterfaceKind.ADB_DEBUG in kinds
            val looksLikeCableOrDrive = storageOrCableHints.any { it in combinedName }

            val (level, statusLabel, note) = when {
                hasKeyboard && (hasStorage || hasSerial || hasVendor || looksLikeCableOrDrive) -> Triple(
                    UsbRiskLevel.RISK,
                    "Risk",
                    "Keyboard emulation detected",
                )
                hasAdb -> Triple(
                    UsbRiskLevel.REVIEW,
                    "Review",
                    "Active debug interface",
                )
                hasKeyboard -> Triple(
                    UsbRiskLevel.REVIEW,
                    "Review",
                    "Keyboard input active",
                )
                hasSerial || hasVendor -> Triple(
                    UsbRiskLevel.REVIEW,
                    "Review",
                    "Serial or custom interface",
                )
                else -> Triple(
                    UsbRiskLevel.CLEAN,
                    "Clean",
                    "Standard USB device",
                )
            }
            UsbDeviceAssessment(
                displayName = displayName,
                manufacturer = manufacturer,
                vidPid = vidPid,
                interfaceKinds = kinds,
                level = level,
                statusLabel = statusLabel,
                note = note,
            )
        }
        val riskCount = assessed.count { it.level == UsbRiskLevel.RISK }
        val reviewCount = assessed.count { it.level == UsbRiskLevel.REVIEW }
        val overall = when {
            riskCount > 0 -> UsbRiskLevel.RISK
            reviewCount > 0 -> UsbRiskLevel.REVIEW
            else -> UsbRiskLevel.CLEAN
        }
        val summary = when {
            riskCount > 0 -> "$riskCount high-risk USB device${if (riskCount == 1) "" else "s"}"
            reviewCount > 0 -> "$reviewCount device${if (reviewCount == 1) "" else "s"} to review"
            else -> "${assessed.size} connected · Clean"
        }
        return UsbHardwareReport(
            devices = assessed,
            overallLevel = overall,
            summaryLabel = summary,
        )
    }

    /** Parses XML Manifest.plist for IsEncrypted boolean; returns null if unreadable or binary. */
    fun parseManifestEncryption(content: String?): Boolean? {
        if (content.isNullOrBlank()) return null
        if (content.startsWith("bplist")) return null
        val regex = Regex("<key>\\s*IsEncrypted\\s*</key>\\s*<(true|false)\\s*/?>", RegexOption.IGNORE_CASE)
        val match = regex.find(content) ?: return null
        return match.groupValues[1].equals("true", ignoreCase = true)
    }

    /** Summarizes an Apple App Privacy Report .ndjson file locally. */
    fun summarizeNdjson(path: String, content: String): NdjsonSummary {
        var entries = 0
        val domains = LinkedHashSet<String>()
        val domainRegex = Regex("\"domain\"\\s*:\\s*\"([^\"]+)\"")
        for (line in content.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            entries++
            val m = domainRegex.find(trimmed)
            if (m != null) domains += m.groupValues[1].lowercase(Locale.US)
            if (entries >= 2000) break
        }
        return NdjsonSummary(path = path, entryCount = entries, uniqueDomains = domains.size)
    }

    fun isDoubleExtensionTrap(fileName: String): Boolean {
        val parts = fileName.lowercase(Locale.US).split(".").filter { it.isNotBlank() }
        if (parts.size < 3) return false
        val last = parts.last()
        val prev = parts[parts.size - 2]
        return last in allExecutableExts && prev in documentOrMediaExts
    }

    fun analyzeDriveEntries(
        folderName: String,
        entries: List<ScannedFileEntry>,
        manifestPlistText: String? = null,
        ndjsonSummaries: List<NdjsonSummary> = emptyList(),
        truncated: Boolean = false,
    ): DriveScanReport {
        val flags = mutableListOf<DriveFlagItem>()
        var hasManifest = false

        for (entry in entries) {
            val lowerName = entry.name.lowercase(Locale.US)
            if (lowerName == "manifest.plist") {
                hasManifest = true
            }
            if (lowerName == "autorun.inf") {
                flags += DriveFlagItem(entry.relativePath, "Autorun script", UsbRiskLevel.RISK)
                continue
            }
            if (isDoubleExtensionTrap(lowerName)) {
                flags += DriveFlagItem(entry.relativePath, "Double-extension payload", UsbRiskLevel.RISK)
                continue
            }
            val dot = lowerName.lastIndexOf('.')
            val ext = if (dot >= 0 && dot < lowerName.lastIndex) lowerName.substring(dot + 1) else ""
            when {
                ext in highRiskExecutableExts ->
                    flags += DriveFlagItem(entry.relativePath, "Executable payload (.$ext)", UsbRiskLevel.RISK)
                ext in reviewPayloadExts ->
                    flags += DriveFlagItem(entry.relativePath, "Installable or script (.$ext)", UsbRiskLevel.REVIEW)
            }
        }

        val backupStatus = if (hasManifest) {
            val encrypted = parseManifestEncryption(manifestPlistText)
            when (encrypted) {
                true -> BackupStatus(true, true, "Encrypted iPhone backup")
                false -> {
                    flags.add(0, DriveFlagItem("Manifest.plist", "Unencrypted iPhone backup", UsbRiskLevel.RISK))
                    BackupStatus(true, false, "Unencrypted iPhone backup")
                }
                null -> BackupStatus(true, null, "iPhone backup detected")
            }
        } else null

        val sortedFlags = flags.sortedWith(
            compareBy<DriveFlagItem> {
                when (it.level) {
                    UsbRiskLevel.RISK -> 0
                    UsbRiskLevel.REVIEW -> 1
                    UsbRiskLevel.CLEAN -> 2
                }
            }.thenBy { it.path },
        )

        val riskCount = sortedFlags.count { it.level == UsbRiskLevel.RISK }
        val reviewCount = sortedFlags.count { it.level == UsbRiskLevel.REVIEW }
        val overall = when {
            riskCount > 0 -> UsbRiskLevel.RISK
            reviewCount > 0 -> UsbRiskLevel.REVIEW
            else -> UsbRiskLevel.CLEAN
        }
        val summary = when {
            riskCount > 0 -> "$riskCount risk item${if (riskCount == 1) "" else "s"} found"
            reviewCount > 0 -> "$reviewCount item${if (reviewCount == 1) "" else "s"} to review"
            else -> "Clean · ${entries.size} file${if (entries.size == 1) "" else "s"} scanned"
        }

        return DriveScanReport(
            folderName = folderName.ifBlank { "Selected folder" },
            totalFilesScanned = entries.size,
            truncated = truncated,
            backupStatus = backupStatus,
            ndjsonLogs = ndjsonSummaries,
            flags = sortedFlags,
            overallLevel = overall,
            summaryLabel = summary,
        )
    }

    /** Defensive Android 14-16 reader for connected USB-C / OTG hardware. */
    fun readConnectedDevices(context: Context): UsbHardwareReport {
        return try {
            val manager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
                ?: return UsbHardwareReport(emptyList(), UsbRiskLevel.CLEAN, "USB host unavailable")
            val deviceMap = try {
                manager.deviceList ?: emptyMap()
            } catch (_: SecurityException) {
                return UsbHardwareReport(emptyList(), UsbRiskLevel.REVIEW, "USB access restricted", error = "System restricted USB device list")
            } catch (_: Exception) {
                return UsbHardwareReport(emptyList(), UsbRiskLevel.CLEAN, "Unable to read USB bus")
            }
            val rawDevices = deviceMap.values.mapNotNull { dev -> safeExtractDevice(dev) }
            analyzeHardware(rawDevices)
        } catch (_: SecurityException) {
            UsbHardwareReport(emptyList(), UsbRiskLevel.REVIEW, "USB access restricted", error = "USB permission required")
        } catch (_: Exception) {
            UsbHardwareReport(emptyList(), UsbRiskLevel.CLEAN, "No USB device connected")
        }
    }

    private fun safeExtractDevice(device: UsbDevice): RawUsbDevice? = try {
        val product = try { device.productName } catch (_: SecurityException) { null } catch (_: Exception) { null }
        val manufacturer = try { device.manufacturerName } catch (_: SecurityException) { null } catch (_: Exception) { null }
        val count = try { device.interfaceCount } catch (_: Exception) { 0 }
        val ifaces = buildList {
            for (i in 0 until count) {
                try {
                    val iface = device.getInterface(i)
                    add(RawUsbInterface(iface.interfaceClass, iface.interfaceSubclass, iface.interfaceProtocol))
                } catch (_: Exception) {
                    // Skip unreadable interface descriptor
                }
            }
        }
        RawUsbDevice(
            productName = product,
            manufacturerName = manufacturer,
            vendorId = device.vendorId,
            productId = device.productId,
            deviceClass = device.deviceClass,
            interfaces = ifaces,
        )
    } catch (_: Exception) {
        null
    }

    /** Defensive bounded SAF folder scanner for USB drives & local backup directories. */
    fun scanDocumentTree(context: Context, treeUri: Uri): DriveScanReport {
        val resolver = context.contentResolver
        val rootDocId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (_: Exception) {
            return DriveScanReport(
                folderName = "Selected folder",
                totalFilesScanned = 0,
                truncated = false,
                backupStatus = null,
                ndjsonLogs = emptyList(),
                flags = emptyList(),
                overallLevel = UsbRiskLevel.CLEAN,
                summaryLabel = "Unable to open folder",
                error = "Could not access selected folder",
            )
        }

        val rootName = queryDisplayName(context, treeUri, rootDocId) ?: rootDocId.substringAfterLast('/')
        val entries = mutableListOf<ScannedFileEntry>()
        val ndjsonSummaries = mutableListOf<NdjsonSummary>()
        var manifestText: String? = null
        var truncated = false

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
        )

        fun walk(parentDocId: String, prefix: String, depth: Int) {
            if (depth > MAX_DEPTH || entries.size >= MAX_FILES) {
                truncated = true
                return
            }
            val childrenUri = try {
                DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            } catch (_: Exception) {
                return
            }
            val cursor = try {
                resolver.query(childrenUri, projection, null, null, null)
            } catch (_: SecurityException) {
                return
            } catch (_: Exception) {
                return
            } ?: return

            cursor.use { c ->
                val idIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                while (c.moveToNext()) {
                    if (entries.size >= MAX_FILES) {
                        truncated = true
                        break
                    }
                    val docId = if (idIdx >= 0) c.getString(idIdx) else null
                    val name = if (nameIdx >= 0) c.getString(nameIdx) else null
                    val mime = if (mimeIdx >= 0) c.getString(mimeIdx) else null
                    val size = if (sizeIdx >= 0 && !c.isNull(sizeIdx)) c.getLong(sizeIdx) else 0L
                    if (docId.isNullOrBlank() || name.isNullOrBlank()) continue

                    val relPath = if (prefix.isEmpty()) name else "$prefix/$name"
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(docId, relPath, depth + 1)
                    } else {
                        entries += ScannedFileEntry(relPath, name, size)
                        val lower = name.lowercase(Locale.US)
                        if (lower == "manifest.plist" && manifestText == null) {
                            manifestText = readBoundedUtf8(context, treeUri, docId)
                        } else if (lower.endsWith(".ndjson") && ndjsonSummaries.size < 10) {
                            val text = readBoundedUtf8(context, treeUri, docId)
                            if (text != null) {
                                ndjsonSummaries += summarizeNdjson(relPath, text)
                            }
                        }
                    }
                }
            }
        }

        try {
            walk(rootDocId, "", 0)
        } catch (_: SecurityException) {
            return DriveScanReport(
                folderName = rootName,
                totalFilesScanned = entries.size,
                truncated = true,
                backupStatus = null,
                ndjsonLogs = ndjsonSummaries,
                flags = emptyList(),
                overallLevel = UsbRiskLevel.REVIEW,
                summaryLabel = "Folder access interrupted",
                error = "Storage permission was revoked during scan",
            )
        } catch (_: Exception) {
            // Return whatever we safely gathered
        }

        return analyzeDriveEntries(
            folderName = rootName,
            entries = entries,
            manifestPlistText = manifestText,
            ndjsonSummaries = ndjsonSummaries,
            truncated = truncated,
        )
    }

    private fun queryDisplayName(context: Context, treeUri: Uri, docId: String): String? = try {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        context.contentResolver.query(
            docUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    } catch (_: Exception) {
        null
    }

    private fun readBoundedUtf8(context: Context, treeUri: Uri, docId: String): String? = try {
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        context.contentResolver.openInputStream(docUri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            var total = 0
            while (total < MAX_TEXT_READ_BYTES) {
                val n = input.read(buf, 0, minOf(buf.size, MAX_TEXT_READ_BYTES - total))
                if (n <= 0) break
                out.write(buf, 0, n)
                total += n
            }
            out.toString(Charsets.UTF_8.name())
        }
    } catch (_: SecurityException) {
        null
    } catch (_: Exception) {
        null
    }
}
