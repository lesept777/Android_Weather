"""Prépare les fichiers par station (Météo-France, Licence Ouverte 2.0) lus par l'appli."""
import csv, gzip, io, json, os, sys
from datetime import date, timedelta
from valider_canicules import lire_url, stations

def complet(jours, an):
    """Saison chaude presque complète : 145 jours sur 153 de mai à septembre."""
    return sum(d.year == an and 5 <= d.month <= 9 for d in jours) >= 145

def candidats(obs, annees):
    """Fenêtres de 3 jours assez chaudes pour au moins le seuil le plus bas."""
    res = []
    for d in obs:
        f = [d + timedelta(k) for k in range(3)]
        if d.year in annees and all(x in obs for x in f):
            x, n = sum(obs[j][0] for j in f), sum(obs[j][1] for j in f)
            if x >= 90 - 1e-9 and n >= 45 - 1e-9:
                res.append((x, n, f))
    return res

def population(dep):
    url = f"https://geo.api.gouv.fr/departements/{dep}/communes?fields=population"
    return sum(c.get("population", 0) for c in json.loads(lire_url(url)))

def national(sortie, deps, annees):
    """Jours de canicule par an : moyenne des stations par département, puis pondérée par la population."""
    try:
        poids = {d: population(d) for d in deps}
    except Exception as e:
        print("Populations indisponibles, départements à poids égal :", e)
        poids = {d: 1 for d in deps}
    with open(os.path.join(sortie, "national.csv"), "w") as f:
        for jour in range(30, 41):
            for nuit in range(15, 26):
                valeurs = []
                for an in annees:
                    total = masse = 0
                    for dep, liste in deps.items():
                        nb = []
                        for cand, complets in liste:
                            if an in complets:
                                marques = {j for x, n, fen in cand
                                           if x >= 3 * jour - 1e-9 and n >= 3 * nuit - 1e-9 for j in fen}
                                nb.append(sum(j.year == an for j in marques))
                        if nb:
                            total += poids[dep] * sum(nb) / len(nb)
                            masse += poids[dep]
                    if masse:
                        valeurs.append(f"{an}:{total / masse:.3f}")
                f.write(f"{jour};{nuit};{','.join(valeurs)}\n")

def main(sortie):
    os.makedirs(sortie, exist_ok=True)
    index, an, deps = [], date.today().year, {}
    annees = range(an - 50, an)
    for n in range(1, 96):
        dep = f"{n:02d}"
        try:
            toutes = stations(dep)
        except (Exception, SystemExit) as e:
            print("Département ignoré", dep, e)
            continue
        for i, (nom, (lat, lon, obs)) in enumerate(sorted(toutes.items())):
            obs = {d: v for d, v in obs.items() if d.year >= 1970}
            # station encore active et au moins 40 années complètes
            if not obs or max(obs).year < an - 1 or sum(complet(obs, a) for a in range(an - 50, an)) < 40:
                continue
            ident = f"{dep}_{i}"
            with gzip.open(os.path.join(sortie, ident + ".csv.gz"), "wt") as f:
                f.writelines(f"{d},{x},{m}\n" for d, (x, m) in sorted(obs.items()))
            index.append([ident, nom, lat, lon])
            complets = {a for a in annees if complet(obs, a)}
            deps.setdefault(dep, []).append((candidats(obs, complets), complets))
    if len(index) < 50:
        raise SystemExit(f"Seulement {len(index)} stations : publication annulée.")
    with open(os.path.join(sortie, "index.csv"), "w", encoding="utf-8", newline="") as f:
        csv.writer(f, delimiter=";").writerows(index)
    national(sortie, deps, annees)
    print(len(index), "stations")

if __name__ == "__main__":
    main(sys.argv[1])
