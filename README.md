# Météo

Appli Android (Kotlin + Jetpack Compose) : météo actuelle d'une ville.

## Où modifier quoi

| Je veux…                               | Fichier                                   |
|----------------------------------------|-------------------------------------------|
| changer de ville                       | `Ville.kt`                                |
| ajouter une donnée (vent, humidité…)   | `data/Weather.kt` + `data/WeatherRepository.kt` |
| ajouter un affichage                   | `ui/WeatherScreen.kt` → `WeatherContent`  |
| ajouter un bouton                      | `ui/WeatherScreen.kt` (`Button(onClick = …)`) |
| ajouter une entrée au menu             | `ui/WeatherScreen.kt` → `DropdownMenu`    |
| ajouter une action / de la logique     | `WeatherViewModel.kt`                     |

## Compiler

Chaque push sur `main` lance GitHub Actions. L'APK est dans
Actions → dernière exécution → artefact « meteo-apk ».
