package com.solwhalelabs.app.tools.usbguard

enum class PowerSource(val label: String) {
    NONE("Not plugged in"),
    AC("Wall charger"),
    USB("USB port"),
    WIRELESS("Wireless charger"),
}

enum class UsbGuardLevel(val label: String) {
    CLEAR("Clear"),
    CHARGE_ONLY("Charge only"),
    DATA_WARNING("Data channel active"),
}

data class UsbSnapshot(
    val powerSource: PowerSource,
    val usbConnected: Boolean,
    val usbConfigured: Boolean,
    val mtpEnabled: Boolean = false,
    val ptpEnabled: Boolean = false,
    val adbEnabled: Boolean = false,
    val rndisEnabled: Boolean = false,
    val midiEnabled: Boolean = false,
    val accessoryEnabled: Boolean = false,
    val attachedHostDevices: Int = 0,
)

data class UsbGuardVerdict(
    val level: UsbGuardLevel,
    val headline: String,
    val detail: String,
    val activeChannels: List<String>,
    val actions: List<String>,
)

/**
 * Pure-Kotlin live USB connection evaluator for Juice-Jacking Guard.
 * Uses standard Android BatteryManager / USB_STATE / UsbManager state with zero dangerous permissions.
 */
object UsbGuardAnalyzer {
    fun evaluate(snapshot: UsbSnapshot): UsbGuardVerdict {
        val channels = buildList {
            if (snapshot.mtpEnabled) add("File transfer (MTP)")
            if (snapshot.ptpEnabled) add("Photo transfer (PTP)")
            if (snapshot.adbEnabled) add("USB debugging (ADB)")
            if (snapshot.rndisEnabled) add("USB tethering")
            if (snapshot.midiEnabled) add("MIDI data")
            if (snapshot.accessoryEnabled) add("USB accessory")
            if (snapshot.attachedHostDevices > 0) add("Connected USB host device (${snapshot.attachedHostDevices})")
            if (isEmpty() && snapshot.usbConfigured) add("USB data link configured")
        }

        if (channels.isNotEmpty()) {
            return UsbGuardVerdict(
                level = UsbGuardLevel.DATA_WARNING,
                headline = "USB data channel active",
                detail = "This cable or port requested data access (${channels.joinToString(", ")}). If you are at an airport, hotel, café, or unfamiliar charger, unplug now or switch USB mode to Charge only.",
                activeChannels = channels,
                actions = listOf(
                    "Open USB Preferences and choose 'No data transfer'.",
                    "Unplug from unfamiliar wall USB ports and use your own AC plug or power bank.",
                    "Turn off USB debugging in Developer Options when you are not developing.",
                ),
            )
        }

        if (snapshot.powerSource == PowerSource.USB || snapshot.usbConnected) {
            return UsbGuardVerdict(
                level = UsbGuardLevel.CHARGE_ONLY,
                headline = "USB connected (charge only)",
                detail = "Power is arriving over USB and no active file-transfer or debugging channel was detected. Keep your screen locked and decline any 'Allow USB access' popups.",
                activeChannels = emptyList(),
                actions = listOf(
                    "Keep USB mode set to 'No data transfer'.",
                    "Use a power-only USB data blocker when charging away from home.",
                ),
            )
        }

        if (snapshot.powerSource == PowerSource.AC) {
            return UsbGuardVerdict(
                level = UsbGuardLevel.CLEAR,
                headline = "Wall charger (power only)",
                detail = "Your phone reports an AC power adapter with no USB data channel active.",
                activeChannels = emptyList(),
                actions = listOf("Using your own wall plug avoids untrusted USB data pins."),
            )
        }

        if (snapshot.powerSource == PowerSource.WIRELESS) {
            return UsbGuardVerdict(
                level = UsbGuardLevel.CLEAR,
                headline = "Wireless charger",
                detail = "Wireless charging supplies power only — no USB data connection is active.",
                activeChannels = emptyList(),
                actions = listOf("Wireless pads cannot negotiate USB data transfers."),
            )
        }

        return UsbGuardVerdict(
            level = UsbGuardLevel.CLEAR,
            headline = "Not connected",
            detail = "No USB cable or charger is currently plugged into this device.",
            activeChannels = emptyList(),
            actions = listOf("Plug in a cable and return here anytime to inspect whether it asks for data access."),
        )
    }
}
