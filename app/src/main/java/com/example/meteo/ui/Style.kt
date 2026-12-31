package com.example.meteo.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** 0 : sombre ; 1 : vert ; 2 : système (blocs coquille d’œuf). */
val LocalStyleBlocs = staticCompositionLocalOf { 0 }

// verts rangés du haut vers le bas de l'écran
private val VERTS = listOf(0xFFEEF8EC, 0xFFE4F3E0, 0xFFDAEFD5, 0xFFD0EACA, 0xFFC6E5BF, 0xFFBCE0B4,
    0xFFB2DBA9, 0xFFA8D69F, 0xFF9ED195).map { Color(it) }
private val SABLE = Color(0xFFE5D5B0)
private val CREME = Color(248, 244, 233)    // coquille d'œuf

/** Bloc dont la couleur suit le thème ; [transparent] laisse voir la photo de l'onglet Météo. */
@Composable
fun Carton(
    modifier: Modifier = Modifier.fillMaxWidth(), teinte: Int = 0, transparent: Boolean = false,
    contenu: @Composable ColumnScope.() -> Unit,
) {
    val fond = when (LocalStyleBlocs.current) {
        1 -> VERTS[teinte.coerceIn(0, VERTS.size - 1)]
        2 -> CREME
        else -> null
    }
    val couleurs = if (fond == null) CardDefaults.cardColors() else CardDefaults.cardColors(
        containerColor = if (transparent) fond.copy(alpha = .72f) else fond,
        contentColor = MaterialTheme.colorScheme.onSurface
    )
    Card(modifier, colors = couleurs, content = contenu)
}

/** Bouton à choix, vert dans le thème Vert. */
@Composable
fun Puce(choisi: Boolean, action: () -> Unit, libelle: @Composable () -> Unit, teinte: Int = 0,
         modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier) {
    val style = LocalStyleBlocs.current
    if (style == 0) FilterChip(choisi, action, libelle, modifier = modifier)
    else FilterChip(
        choisi, action, libelle, modifier = modifier,
        // fonds opaques : le globe de l'onglet Climat passe derrière les boutons
        colors = FilterChipDefaults.filterChipColors(
            containerColor = if (style == 1) VERTS[1] else CREME,
            selectedContainerColor = if (style == 1) VERTS[8] else SABLE
        )
    )
}
