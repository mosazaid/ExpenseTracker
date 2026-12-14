package com.mousa.mizani.presentation.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mousa.mizani.R

/**
 * Shows the default texts the app saves into transactions (when the user leaves a description
 * blank, pays a loan, settles a debt...) in the app language. Like [CategoryNames], the stored
 * English text is kept for search, export and backups; only the displayed text is translated, and
 * only on an exact match, so anything the user typed is shown as typed.
 */
object StoredTexts {

    /** A known stored text: its string resource and, for a prefixed one, the user's part. */
    data class Match(@StringRes val resId: Int, val arg: String? = null)

    private val exact: Map<String, Int> = mapOf(
        "Deposit Inflow" to R.string.stored_deposit_inflow,
        "Transfer to Vault" to R.string.stored_transfer_to_vault,
        "Capital Purchase" to R.string.stored_capital_purchase,
        "Vault to Wallet Transfer" to R.string.stored_vault_to_wallet,
        "Wallet to Vault Transfer" to R.string.stored_wallet_to_vault,
        "Transfer" to R.string.stored_transfer,
        "To wallet" to R.string.stored_to_wallet,
        "From wallet" to R.string.stored_from_wallet,
        "Card Purchase" to R.string.stored_card_purchase,
        "Fully Paid" to R.string.stored_fully_paid
    )

    /** Longest prefix first, so "Debt Repayment: " wins over "Repayment: ". */
    private val prefixes: List<Pair<String, Int>> = listOf(
        "Debt Repayment: " to R.string.stored_debt_repayment,
        "Loan payment: " to R.string.stored_loan_payment,
        "Repayment: " to R.string.stored_repayment,
        "Settled debt #" to R.string.stored_settled_debt,
        "Murabaha: " to R.string.stored_murabaha,
        "Partial: " to R.string.stored_partial
    )

    fun match(text: String): Match? {
        exact[text]?.let { return Match(it) }
        return prefixes.firstNotNullOfOrNull { (prefix, res) ->
            text.removePrefix(prefix).takeIf { text.startsWith(prefix) && it.isNotBlank() }?.let { Match(res, it) }
        }
    }
}

/**
 * Text saved on a transaction (description or sub-note) in the app language: a built-in
 * category name, a default text the app saved, or the text exactly as the user typed it.
 */
@Composable
fun localizedStoredText(text: String?): String {
    if (text.isNullOrEmpty()) return text.orEmpty()
    val match = StoredTexts.match(text) ?: return localizedCategoryName(text)
    return match.arg?.let { stringResource(match.resId, it) } ?: stringResource(match.resId)
}
