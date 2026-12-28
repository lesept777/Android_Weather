package com.example.meteo.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.sp
import com.example.meteo.R
import com.example.meteo.climate.Tranche

/** Signale les périodes auxquelles il manque des années de mesures. */
@Composable
fun <T> Incomplet(periodes: List<Tranche<T>>) {
    val manques = periodes.filter { !it.complete }
    if (manques.isEmpty()) return
    val liste = manques.joinToString { "${it.libelle} (${it.elements.size}/${it.fin - it.debut + 1})" }
    Text(LocalLangue.current.t(R.string.c_incomplet, liste), fontSize = 11.sp)
}
