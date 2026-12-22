# SkyPulse (by Lesept)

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

4 jeux au choix de l'utilisateur (Réglages → Icônes météo), tous dans `app/src/main/res/` :

| Jeu            | Type                | Fichiers                                   |
|----------------|---------------------|--------------------------------------------|
| Meteocons      | vectoriel, couleur  | `drawable/ic_mc_*.xml`                     |
| Erik Flowers   | vectoriel, 1 couleur (teinte du thème) | `drawable/ic_ef_*.xml`   |
| Réaliste       | images WebP (grande `_l` / petite `_s`) | `drawable-nodpi/ic_re_*.webp` |
| Widget         | images WebP (grande `_l` / petite `_s`) | `drawable-nodpi/ic_wd_*.webp` |

Le choix du dessin selon le code météo est dans `ui/IconesMeteo.kt`.
Pour ajouter un jeu : ajouter les fichiers, une table dans `ui/IconesMeteo.kt`, une valeur à `PackIcones`
(`data/Prefs.kt`) et une puce dans `ui/Dialogues.kt`. Pour convertir des SVG simples en icônes vectorielles :
`python3 tools/svg2vd.py icone.svg app/src/main/res/drawable/ic_xx_nom.xml`
(chemins, cercles, dégradés linéaires/radiaux, translate/rotate/scale ; pas les filtres ni les flous).

## Langue

Français (défaut) ou anglais : Réglages → Langue, ou menu ⋮ (entrée « English » / « Français »).
Les textes sont écrits `lg.t("français", "english")` ; `lg = LocalLangue.current` dans un composable.
Pour une 3ᵉ langue : ajouter une valeur à `Langue` (`data/Prefs.kt`) et adapter `t(...)`.

## Démarrage et thème

- Écran de démarrage (splash), affiché à **chaque** lancement :
  - Android 8 à 11 : la fenêtre de démarrage montre directement l'image (`drawable/splash_window.xml`
    + `drawable-nodpi/splash_fond.jpg`, format 9:16) ; pas de fond bleu.
  - Android 12 et + : le système impose son propre écran (fond neutre sombre, icône transparente).
  - Puis `ui/SplashSkyPulse.kt` affiche l'image plein écran (`drawable-nodpi/splash_skypulse.jpg`) avec un
    indicateur animé et un message traduit : 1 s au minimum, jusqu'à ce que la météo soit prête
    (10 s au maximum), voir `MainActivity.kt`.
- Thème sombre par défaut (`Reglages.theme` dans `data/Prefs.kt`).

Licences : voir `LICENSES.md`.
