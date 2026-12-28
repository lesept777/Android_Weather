package com.example.meteo.climate

/** Période de dates civiles ; [elements] peut être incomplet si des années manquent. */
class Tranche<T>(val debut: Int, val fin: Int, val elements: List<T>) {
    val complete get() = elements.size == fin - debut + 1
    val libelle get() = if (debut == fin) "$debut" else "$debut-$fin"
}

/** Découpe en périodes d'exactement [pas] années, calées sur la dernière ; le début partiel est écarté. */
fun <T> tranches(liste: List<T>, pas: Int, annee: (T) -> Int): List<Tranche<T>> {
    if (liste.isEmpty()) return emptyList()
    val dernier = liste.maxOf { annee(it) }
    val nombre = (dernier - liste.minOf { annee(it) } + 1) / pas
    return (nombre - 1 downTo 0).map { k ->
        val fin = dernier - k * pas
        val debut = fin - pas + 1
        Tranche(debut, fin, liste.filter { annee(it) in debut..fin })
    }
}
