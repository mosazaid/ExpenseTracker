package com.mousa.mizani.presentation.feature.overview

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mousa.mizani.R
import com.mousa.mizani.core.format.CurrencyUtils
import com.mousa.mizani.presentation.theme.*
import java.util.*

@Composable
internal fun HeroBalanceCard(
    totalBalance: Double,
    cashBalance: Double,
    bankBalance: Double,
    walletBalance: Double = 0.0,
    modifier: Modifier = Modifier
) {
    val safeCash = cashBalance.coerceAtLeast(0.0)
    val safeBank = bankBalance.coerceAtLeast(0.0)
    val safeWallet = walletBalance.coerceAtLeast(0.0)
    val hasWallet = safeWallet > 0.0

    // Assets denominator accurately incorporates wallet when present so Bank doesn't absorb 100%
    val totalAssets = (safeCash + safeBank + safeWallet).coerceAtLeast(0.01)
    val cashRatio = (safeCash / totalAssets).toFloat().coerceIn(0f, 1f)
    val bankRatio = (safeBank / totalAssets).toFloat().coerceIn(0f, 1f)
    val walletRatio = (safeWallet / totalAssets).toFloat().coerceIn(0f, 1f)

    val animatedCashRatio by animateFloatAsState(
        targetValue = cashRatio,
        animationSpec = tween(durationMillis = 350),
        label = "cashRatio"
    )
    val animatedBankRatio by animateFloatAsState(
        targetValue = bankRatio,
        animationSpec = tween(durationMillis = 350),
        label = "bankRatio"
    )
    val animatedWalletRatio by animateFloatAsState(
        targetValue = walletRatio,
        animationSpec = tween(durationMillis = 350),
        label = "walletRatio"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        shadowElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.total_available_balance),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hasWallet) {
                        Text(
                            text = "${stringResource(R.string.action_wallet)}: ${CurrencyUtils.formatCurrency(safeWallet)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF7E57C2)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = CurrencyUtils.activeCurrencyCode,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = CurrencyUtils.formatCurrency(totalBalance),
                style = MaterialTheme.typography.displaySmall.withTabularNums(),
                fontWeight = FontWeight.Bold,
                color = when {
                    totalBalance < 0 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )

            // Segmented Asset Distribution Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    if (animatedCashRatio > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(animatedCashRatio)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    if (animatedBankRatio > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(animatedBankRatio)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                    }
                    if (hasWallet && animatedWalletRatio > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(animatedWalletRatio)
                                .fillMaxHeight()
                                .background(Color(0xFF7E57C2))
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = "${stringResource(R.string.account_cash)}: ${(cashRatio * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                        Text(
                            text = "${stringResource(R.string.account_bank)}: ${(bankRatio * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (hasWallet) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF7E57C2))
                            )
                            Text(
                                text = "${stringResource(R.string.action_wallet)}: ${(walletRatio * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
