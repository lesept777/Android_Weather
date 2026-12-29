package com.example.meteo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meteo.R

private val BleuInfo = Color(0xFF1E88E5)

/** Fenêtre (i). Première ligne : titre ; « # » : titre de paragraphe ; « • » : point de liste. */
@Composable
internal fun DialogueInfo(texte: String, fermer: () -> Unit) {
    val lg = LocalLangue.current
    val lignes = texte.split("\n").filter { it.isNotBlank() }
    AlertDialog(
        onDismissRequest = fermer,
        title = { Text(lignes.first(), fontSize = 22.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                lignes.drop(1).forEach {
                    when {
                        it.startsWith("# ") -> Text(it.drop(2), Modifier.padding(top = 10.dp),
                            color = BleuInfo, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        it.startsWith("• ") -> Row {
                            Text("•", Modifier.width(14.dp), fontSize = 14.sp)
                            Text(it.drop(2), fontSize = 14.sp)
                        }
                        else -> Text(it, fontSize = 14.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(fermer) { Text(lg.t(R.string.c_fermer), color = BleuInfo, fontWeight = FontWeight.Bold) } }
    )
}
