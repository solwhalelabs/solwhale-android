# SolWhale Android

Official **SolWhale** Android app (`com.solwhalelabs.app`) by SolWhale Labs.

## Capabilities
- **Website & Email Hack Check**: Checks account hijacking exposure, fake invoices, domain spoofing, leaked files, and DDoS hardening.
- **AI-Built App Check**: Checks Lovable, Bolt, v0, and Replit apps for exposed databases and leaked API keys.
- **Store Hack Check**: Checks WordPress, WooCommerce, and Shopify stores for checkout card skimmers and takeover risks.
- **Wi-Fi, Router & Smart Camera Check**: On-device interactive checklist for router takeover ports, camera stream leaks, and home Wi-Fi defence (zero invasive permissions).
- **Crypto Wallet Drainer Check**: Read-only Solana and EVM drainer check with on-device rejection of seed phrases and private keys before any network request.
- **Poisoned Package Check**: Inspects GitHub repositories or `package.json` files for malicious install scripts and typosquat packages.
- **Email Breach Check**: Checks known credential leak indexes with fail-closed error handling.
- **Plans & Account**: Direct Chrome Custom Tabs links to SolWhale plans, account sign-in, and NullSpy.

## Permissions
- `android.permission.INTERNET`
- `android.permission.ACCESS_NETWORK_STATE`

## Build & Test
```bash
gradle clean testReleaseUnitTest bundleRelease assembleRelease
```

© 2026 SolWhale Labs.
