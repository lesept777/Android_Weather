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
| modifier les fenêtres Villes / Réglages   | `ui/Dialogues.kt`                               |
| ajouter un réglage                        | `data/Prefs.kt` (classe `Reglages`) + `ui/Dialogues.kt` |
| ajouter une action / de la logique        | `WeatherViewModel.kt`                           |

## Compiler

Chaque push sur `main` lance GitHub Actions. L'APK est dans
Actions → dernière exécution → artefact « meteo-apk ».
