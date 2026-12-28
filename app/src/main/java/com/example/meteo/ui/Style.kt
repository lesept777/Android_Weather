package com.example.meteo.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** 0 : sombre ; 1 : clair (pastels variés) ; 2 : système (blocs blanc cassé). */
val LocalStyleBlocs = staticCompositionLocalOf { 0 }

private val PASTELS = listOf(0xFFFFE3EC, 0xFFE3F2FD, 0xFFE8F5E9, 0xFFFFF3E0, 0xFFF3E5F5, 0xFFFFFDE7, 0xFFE0F7FA).map { Color(it) }
private val SOUTENUS = listOf(0xFFF8BBD0, 0xFFBBDEFB, 0xFFC8E6C9, 0xFFFFE0B2, 0xFFE1BEE7, 0xFFFFF59D, 0xFFB2EBF2).map { Color(it) }
private val CREME = Color(253, 255, 204)

/** Bloc dont la couleur suit le thème ; [transparent] laisse voir la photo de l'onglet Météo. */
@Composable
fun Carton(
    modifier: Modifier = Modifier.fillMaxWidth(), teinte: Int = 0, transparent: Boolean = false,
    contenu: @Composable ColumnScope.() -> Unit,
) {
    val fond = when (LocalStyleBlocs.current) {
        1 -> PASTELS[teinte.mod(PASTELS.size)]
        2 -> CREME
        else -> null
    }
    val couleurs = if (fond == null) CardDefaults.cardColors() else CardDefaults.cardColors(
        containerColor = if (transparent) fond.copy(alpha = .72f) else fond,
        contentColor = MaterialTheme.colorScheme.onSurface
    )
    Card(modifier, colors = couleurs, content = contenu)
}

/** Bouton à choix, pastel en thème clair. */
@Composable
fun Puce(choisi: Boolean, action: () -> Unit, libelle: @Composable () -> Unit, teinte: Int = 0) {
    if (LocalStyleBlocs.current != 1) FilterChip(choisi, action, libelle)
    else FilterChip(
        choisi, action, libelle,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = PASTELS[teinte.mod(PASTELS.size)],
            selectedContainerColor = SOUTENUS[teinte.mod(SOUTENUS.size)]
        )
    )
}
