# SolWhale Android

Official **SolWhale** Android app (`com.solwhalelabs.app`) by SolWhale Labs.

## Join Closed testing on Google Play

SolWhale Android v2.2.0 is in Closed testing on Google Play. We are looking for Android testers to keep it installed for 14 days.

1. [Join the Google Group](https://groups.google.com/g/solwhalelabs-testers) with the Google account on your Android phone.
2. [Opt in on Google Play](https://play.google.com/apps/testing/com.solwhalelabs.app) and tap **Become a tester**.
3. [Install from Google Play](https://play.google.com/store/apps/details?id=com.solwhalelabs.app).

All steps: [solwhalelabs.com/nullspy/#google-play](https://solwhalelabs.com/nullspy/#google-play)

## v1.1.0
- **Native Home search screen**: "What do you want to protect today?" with a pill search bar, `+` bottom sheet of all tools by category, quick shortcuts, rotating placeholder hints, and a local Recent checks strip that appears after the first completed check.
- **4 native tabs**: Home, Scan, Apps (NullSpy, SolWhale Wi-Fi Radar, SolWhale PassGen with Open / Get app), Account.
- **In-app tool view**: solwhalelabs.com tools open inside the app with a native top bar (Back, title, Share, Reload).
- Follow @solwhalelabs on X from the Home footer pill or the Account tab.

## Capabilities
- **Website & Email Hack Check**: Checks account hijacking exposure, fake invoices, domain spoofing, leaked files, and DDoS hardening.
- **AI-Built App Check**: Checks Lovable, Bolt, v0, and Replit apps for exposed databases and leaked API keys.
- **Store Hack Check**: Checks WordPress, WooCommerce, and Shopify stores for checkout card skimmers and takeover risks.
- **Wi-Fi, Router & Smart Camera Check**: On-device interactive checklist for router takeover ports, camera stream leaks, and home Wi-Fi defence (zero invasive permissions).
- **Crypto Wallet Drainer Check**: Read-only Solana and EVM drainer check with on-device rejection of seed phrases and private keys before any network request.
- **Poisoned Package Check**: Inspects GitHub repositories or `package.json` files for malicious install scripts and typosquat packages.
- **Email Breach Check**: Checks known credential leak indexes with fail-closed error handling.
- **Plans & Account**: SolWhale plans, account sign-in, and NullSpy open in the in-app tool view.

## Permissions
- `android.permission.INTERNET`
- `android.permission.ACCESS_NETWORK_STATE`

## Build & Test
```bash
gradle clean testReleaseUnitTest bundleRelease assembleRelease
```

© 2026 SolWhale Labs.
