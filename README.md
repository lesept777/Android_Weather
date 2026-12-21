# Météo

Appli Android (Kotlin + Jetpack Compose) : météo d'une ville (Open-Meteo).

## Où modifier quoi

| Je veux…                                  | Fichier                                         |
|-------------------------------------------|-------------------------------------------------|
| changer la ville de premier lancement     | `Ville.kt` (`PAR_DEFAUT`)                       |
| ajouter une donnée (UV, vent, …)          | `data/Weather.kt` + `data/WeatherRepository.kt` |
| ajouter un affichage / un bloc            | `ui/WeatherScreen.kt` → `WeatherContent`        |
| ajouter un bouton ou une entrée de menu   | `ui/WeatherScreen.kt` (barre du haut, `DropdownMenu`) |
| modifier / ajouter un graphique           | `ui/Graphiques.kt`                              |
| modifier le bloc des 7 jours              | `ui/WeatherScreen.kt` → `ProchainsJours`        |
| ajouter un jeu d'icônes météo             | voir « Icônes » ci-dessous                      |
| modifier les fenêtres Villes / Réglages   | `ui/Dialogues.kt`                               |
| ajouter un réglage                        | `data/Prefs.kt` (classe `Reglages`) + `ui/Dialogues.kt` |
| ajouter une action / de la logique        | `WeatherViewModel.kt`                           |

## Compiler

Chaque push sur `main` lance GitHub Actions, qui produit un APK **release allégé** (R8).
L'APK est dans Actions → dernière exécution → artefact « meteo-apk ».
Il est signé avec la clé de debug : il s'installe par-dessus une version précédente.

## Mémoire

- Build release : code et ressources inutilisés supprimés (`app/build.gradle.kts`).
- Liste horizontale des heures en `LazyRow` ; horloge mise à jour 1 fois par minute et seulement
  quand l'écran est visible ; formateurs de date créés une seule fois.

## Icônes

Les icônes météo sont des VectorDrawable dans `app/src/main/res/drawable/` (`ic_mc_*` : Meteocons,
`ic_ef_*` : Erik Flowers). L'utilisateur choisit le jeu dans Réglages → Icônes météo.

Pour ajouter un jeu :
1. convertir les SVG : `python3 tools/svg2vd.py icone.svg app/src/main/res/drawable/ic_xx_nom.xml`
   (gère les chemins, cercles, dégradés linéaires/radiaux, translate/rotate/scale ; pas les filtres ni les flous) ;
2. ajouter une table dans `ui/IconesMeteo.kt` (situation météo → icône) ;
3. ajouter une valeur à `PackIcones` (`data/Prefs.kt`) et une puce dans `ui/Dialogues.kt`.

Licences : voir `LICENSES.md`.
