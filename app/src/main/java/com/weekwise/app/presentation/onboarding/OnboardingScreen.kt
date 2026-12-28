package com.weekwise.app.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.weekwise.app.core.util.CurrencyFormatter
import com.weekwise.app.presentation.components.BentoCard
import com.weekwise.app.presentation.components.BentoEyebrow
import com.weekwise.app.presentation.components.BentoRow
import com.weekwise.app.presentation.components.SquircleIconBadge
import com.weekwise.app.presentation.theme.bentoTintedSurfaceColor
import com.weekwise.app.presentation.theme.cardBorderColor
import com.weekwise.app.presentation.theme.screenContainerColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onContinueToBudgetSetup: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = screenContainerColor()
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BentoEyebrow(
                    text = "WeekWise",
                    dotColor = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Weekly clarity for every budget.",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Set aside savings first, then spend with a calm daily pace that adapts after every entry.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Bento Feature Grid (2-column asymmetric top + full-width bottom)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BentoRow {
                    BentoFeatureTile(
                        icon = Icons.Rounded.Savings,
                        title = "Pay Yourself First",
                        subtitle = "Lock in weekly savings before spending starts.",
                        accentTint = MaterialTheme.colorScheme.primary,
                        containerColor = bentoTintedSurfaceColor(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                        ),
                        modifier = Modifier.weight(1.05f)
                    )
                    BentoFeatureTile(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "Smart Daily Pace",
                        subtitle = "Daily limit recalculates after each expense.",
                        accentTint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(0.95f)
                    )
                }

                BentoCard(
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SquircleIconBadge(
                            icon = Icons.Rounded.CalendarMonth,
                            tint = MaterialTheme.colorScheme.tertiary,
                            size = 34.dp,
                            iconSize = 17.dp
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Weekly Rollover",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Carry leftover funds into next week or sweep them straight into savings.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            BentoCard(
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    BentoEyebrow(
                        text = "Personalize",
                        dotColor = MaterialTheme.colorScheme.secondary
                    )
                    OutlinedTextField(
                        value = state.name,
                        onValueChange = viewModel::updateName,
                        label = { Text("Preferred Name (optional)") },
                        placeholder = { Text("e.g. Alex") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedBorderColor = cardBorderColor()
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Currency",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            CurrencyFormatter.supportedCurrencies.forEach { currency ->
                                FilterChip(
                                    selected = state.currencyCode == currency.code,
                                    onClick = { viewModel.updateCurrency(currency.code) },
                                    label = { Text("${currency.symbol} ${currency.code}") }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = onContinueToBudgetSetup,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text(
                    text = "Set Up My First Week",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun BentoFeatureTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentTint: Color,
    modifier: Modifier = Modifier,
    containerColor: Color = com.weekwise.app.presentation.theme.cardContainerColor()
) {
    BentoCard(
        containerColor = containerColor,
        contentPadding = PaddingValues(12.dp),
        modifier = modifier.fillMaxHeight()
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            SquircleIconBadge(
                icon = icon,
                tint = accentTint,
                size = 32.dp,
                iconSize = 16.dp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
