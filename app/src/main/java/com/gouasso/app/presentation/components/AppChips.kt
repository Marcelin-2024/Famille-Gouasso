package com.gouasso.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/**
 * Types de statut pour déterminer la couleur du badge.
 */
enum class StatusType {
    SUCCESS, // Payé, Validée, Vérifié, Terminée
    WARNING, // En attente, En cours
    ERROR,   // Impayé, Expirée, Annulée
    INFO,    // Planifiée, Nouvelle
    NEUTRAL  // Neutre / Inconnu
}

/**
 * Badge visuel de statut (Payé, En attente, Impayé, Validée, etc.).
 */
@Composable
fun StatusChip(
    status: String,
    modifier: Modifier = Modifier,
    statusType: StatusType = parseStatusType(status)
) {
    val (containerColor, contentColor) = when (statusType) {
        StatusType.SUCCESS -> Color(0xFFE8F5E9) to Color(0xFF2E7D32)
        StatusType.WARNING -> Color(0xFFFFF3E0) to Color(0xFFE65100)
        StatusType.ERROR -> Color(0xFFFFEBEE) to Color(0xFFC62828)
        StatusType.INFO -> Color(0xFFE3F2FD) to Color(0xFF1565C0)
        StatusType.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = status,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Groupe horizontal de puces de filtrage sélectionnables.
 */
@Composable
fun FilterChipGroup(
    options: List<String>,
    selectedOption: String,
    onOptionSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 4.dp)
    ) {
        items(options) { option ->
            val isSelected = option.equals(selectedOption, ignoreCase = true)
            FilterChip(
                selected = isSelected,
                onClick = { onOptionSelected(option) },
                label = {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                },
                shape = RoundedCornerShape(20.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

private fun parseStatusType(status: String): StatusType {
    val lowercase = status.lowercase()
    return when {
        lowercase.contains("inactif") ||
            lowercase.contains("congé") ||
            lowercase.contains("conge") -> StatusType.NEUTRAL
        lowercase.contains("suspendu") ||
            lowercase.contains("impayé") ||
            lowercase.contains("expiré") ||
            lowercase.contains("annulé") ||
            lowercase.contains("interrompu") ||
            lowercase.contains("refusé") ||
            lowercase.contains("rejeté") ||
            lowercase.contains("échoué") ||
            lowercase.contains("echoue") -> StatusType.ERROR
        lowercase.contains("payé") ||
            lowercase.contains("validé") ||
            lowercase.contains("vérifié") ||
            lowercase.contains("terminé") ||
            lowercase.contains("accepté") ||
            lowercase.contains("actif") ||
            lowercase.contains("réussi") ||
            lowercase.contains("reussi") -> StatusType.SUCCESS
        lowercase.contains("attente") || lowercase.contains("cours") -> StatusType.WARNING
        lowercase.contains("planifié") ||
            lowercase.contains("nouveau") ||
            lowercase.contains("créée") ||
            lowercase.contains("creee") -> StatusType.INFO
        else -> StatusType.NEUTRAL
    }
}

@Preview(showBackground = true)
@Composable
fun AppBadgePreview() {
    MaterialTheme {
        Box(
            modifier = Modifier.fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            FilterChipGroup(
                options = listOf("Option 1", "Option 2", "Option 3"),
                selectedOption = "Option 2",
                onOptionSelected = {}
            )
        }
    }
}
