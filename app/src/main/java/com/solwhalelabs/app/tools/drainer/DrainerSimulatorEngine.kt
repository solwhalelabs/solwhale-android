package com.solwhalelabs.app.tools.drainer

data class DrainerScenario(
    val id: String,
    val title: String,
    val siteDomain: String,
    val actionLabel: String,
    val spenderOrRecipient: String,
    val allowanceOrAmount: String,
    val estimatedFee: String,
    val promptSummary: String,
    val isTrap: Boolean,
    val verdictHeadline: String,
    val redFlags: List<String>,
    val takeaway: String,
)

data class SimulationEvaluation(
    val scenarioId: String,
    val userRejected: Boolean,
    val correct: Boolean,
)

/**
 * 100% offline interactive crypto wallet drainer simulator.
 * Walks users through real drainer traps AND legitimate transactions so they spot red flags before signing.
 */
object DrainerSimulatorEngine {
    val scenarios: List<DrainerScenario> = listOf(
        DrainerScenario(
            id = "nft-approval-all",
            title = "Bonus NFT Mint Claim",
            siteDomain = "claim-bored-mint.xyz",
            actionLabel = "setApprovalForAll(operator, true)",
            spenderOrRecipient = "0x91e4...d09B (unfamiliar contract)",
            allowanceOrAmount = "ALL NFTs in your collection",
            estimatedFee = "0.0021 ETH",
            promptSummary = "A reply on X promised a bonus mint. The wallet asks you to approve full operator access over your entire NFT collection.",
            isTrap = true,
            verdictHeadline = "Drainer trap — blind full-collection approval",
            redFlags = listOf(
                "A normal mint never needs setApprovalForAll over NFTs you already own.",
                "Granting operator access lets the attacker transfer every NFT out of your wallet in one transaction.",
                "Lookalike .xyz claim domain linked from a social reply.",
            ),
            takeaway = "Reject any mint or claim site that requests setApprovalForAll.",
        ),
        DrainerScenario(
            id = "permit2-unlimited",
            title = "Sign In to Check Eligibility",
            siteDomain = "rewards-uniswap-portal.org",
            actionLabel = "Permit2 Off-Chain Signature",
            spenderOrRecipient = "0x4cA8...77F1 (unknown spender)",
            allowanceOrAmount = "Unlimited USDC · Expires year 2099",
            estimatedFee = "0.00 ETH (off-chain signature)",
            promptSummary = "The page says 'Sign a quick message to check rewards', but the wallet shows a Permit2 spend signature for unlimited USDC.",
            isTrap = true,
            verdictHeadline = "Drainer trap — Permit2 unlimited token spend",
            redFlags = listOf(
                "Zero gas does NOT mean harmless — off-chain Permit2 signatures can authorise real token transfers.",
                "Checking eligibility should never ask for a token spender or unlimited allowance.",
                "Domain is a lookalike instead of the official app domain.",
            ),
            takeaway = "Read every off-chain signature: if you see Permit, Spender, or Unlimited, reject immediately.",
        ),
        DrainerScenario(
            id = "fake-airdrop-multicall",
            title = "Claim 1,250 Token Airdrop",
            siteDomain = "airdrop-season-claim.io",
            actionLabel = "Multicall / Seaport Order Fulfill",
            spenderOrRecipient = "0x7F10...22eA",
            allowanceOrAmount = "You send: 3 blue-chip NFTs + 450 USDC · You receive: 0",
            estimatedFee = "0.0034 ETH",
            promptSummary = "The site promises 1,250 tokens, yet the wallet simulation shows outbound assets leaving your wallet for zero return.",
            isTrap = true,
            verdictHeadline = "Drainer trap — fake airdrop transfer order",
            redFlags = listOf(
                "Balance preview shows your tokens and NFTs leaving with nothing coming back.",
                "Marketplace order fulfillment is abused to sweep assets for 0 value.",
                "Urgent countdown timer trying to rush you past the wallet preview.",
            ),
            takeaway = "Always check the outbound asset summary in your wallet before tapping confirm.",
        ),
        DrainerScenario(
            id = "address-poisoning",
            title = "Repeat Transfer from History",
            siteDomain = "Wallet Send Screen",
            actionLabel = "USDC Transfer",
            spenderOrRecipient = "0x7A3f...9C12 (matches first 4 & last 4 chars, middle differs!)",
            allowanceOrAmount = "2,500 USDC",
            estimatedFee = "0.0008 ETH",
            promptSummary = "You copied your recent recipient from your transaction history. A tiny 0-value dust transfer from a lookalike address sits right at the top.",
            isTrap = true,
            verdictHeadline = "Drainer trap — address poisoning lookalike",
            redFlags = listOf(
                "Attackers send tiny 0-value transfers from vanity addresses matching your real contact's first and last characters.",
                "Copying from recent history without checking middle characters sends funds straight to the attacker.",
            ),
            takeaway = "Use saved address-book contacts and check middle characters — never copy from raw history.",
        ),
        DrainerScenario(
            id = "legit-bounded-swap",
            title = "Bounded Token Swap",
            siteDomain = "app.uniswap.org",
            actionLabel = "Approve exact amount + Swap",
            spenderOrRecipient = "Uniswap Universal Router",
            allowanceOrAmount = "Exact 100 USDC -> ~0.032 ETH",
            estimatedFee = "0.0014 ETH",
            promptSummary = "You opened your bookmarked exchange to swap 100 USDC for ETH. Allowance is capped to exactly 100 USDC and outbound/inbound amounts match.",
            isTrap = false,
            verdictHeadline = "Legitimate transaction — bounded & expected",
            redFlags = listOf(
                "Opened from your own bookmark on the official domain.",
                "Spend cap matches the exact 100 USDC you intend to swap.",
                "Balance preview matches the expected ETH received.",
            ),
            takeaway = "Capped approvals on bookmarked official sites with matching previews are normal.",
        ),
        DrainerScenario(
            id = "legit-native-transfer",
            title = "Send to Saved Hardware Wallet",
            siteDomain = "Wallet Address Book",
            actionLabel = "Native SOL Transfer",
            spenderOrRecipient = "Saved Contact: Ledger Cold Vault (full address matched)",
            allowanceOrAmount = "0.25 SOL",
            estimatedFee = "0.000005 SOL",
            promptSummary = "Sending a small test transfer of 0.25 SOL to your own hardware wallet saved in your address book, with every character confirmed.",
            isTrap = false,
            verdictHeadline = "Legitimate transaction — exact saved recipient",
            redFlags = listOf(
                "Recipient came from your saved address book and matched character-for-character.",
                "Simple native transfer with no contract approval or hidden spender.",
            ),
            takeaway = "Sending a small test transfer to a saved address is a strong everyday habit.",
        ),
    )

    fun evaluateChoice(scenario: DrainerScenario, userRejected: Boolean): SimulationEvaluation {
        val correct = (scenario.isTrap && userRejected) || (!scenario.isTrap && !userRejected)
        return SimulationEvaluation(scenario.id, userRejected, correct)
    }

    fun progressSummary(results: Map<String, SimulationEvaluation>): String {
        val correct = results.values.count { it.correct }
        val total = scenarios.size
        return "$correct of $total spotted"
    }
}
