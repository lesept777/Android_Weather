"""Prépare les fichiers par station (Météo-France, Licence Ouverte 2.0) lus par l'appli."""
import csv, gzip, io, json, os, sys
from collections import Counter
from datetime import date, timedelta
from valider_canicules import lire_url, stations

def complet(jours, an):
    """Saison chaude presque complète : 145 jours sur 153 de mai à septembre."""
    return sum(d.year == an and 5 <= d.month <= 9 for d in jours) >= 145

SEUILS = [(j, n) for j in range(30, 41) for n in range(15, 26)]
# MASQUES[a][b] : bits des couples de seuils atteints par a seuils de jour et b seuils de nuit
MASQUES = [[sum(1 << (i * 11 + k) for i in range(a) for k in range(b)) for b in range(12)] for a in range(12)]

def masques(obs, annees):
    """{jour: bits des couples de seuils atteints le même jour (maximale ET minimale)}."""
    res = {}
    for d, (x, n) in obs.items():
        a = min(11, int(x + 1e-6) - 29)
        b = min(11, int(n + 1e-6) - 14)
        if a > 0 and b > 0 and d.year in annees:
            res[d] = MASQUES[a][b]
    return res

def extremes(obs, annees):
    """Jours assez chauds pour au moins un des seuils les plus bas."""
    return {d: v for d, v in obs.items() if (v[0] >= 30 or v[1] >= 15) and d.year in annees}

def ecrire(chemin, annees, valeur):
    with open(chemin, "w") as f:
        for i, (jour, nuit) in enumerate(SEUILS):
            f.write(f"{jour};{nuit};{','.join(f'{a}:{valeur(i, a)}' for a in annees)}\n")

def ecrire_national(sortie, suffixe, groupes, poids, annees):
    """Deux fichiers : moyenne pondérée des groupes, et jours où au moins une station dépasse."""
    complet_un = [s for l in groupes.values() for s in l]
    maxi = {}    # par jour : plus haute maximale et plus haute minimale du pays
    for _, complets, ext in complet_un:
        for d, (x, n) in ext.items():
            a, b = maxi.get(d, (-99, -99))
            maxi[d] = (max(a, x), max(b, n))
    histo = Counter((d.year, max(0, min(11, int(x + 1e-6) - 29)), max(0, min(11, int(n + 1e-6) - 14)))
                    for d, (x, n) in maxi.items())
    stations = [(j, c) for j, c, _ in complet_un]
    couvertes = sorted(set().union(*(c for _, c in stations)) & set(annees))
    pays = {}
    for jours, _ in stations:
        for d, m in jours.items():
            pays[d] = pays.get(d, 0) | m
    union = Counter((d.year, m) for d, m in pays.items())
    tables = {g: [(Counter((d.year, m) for d, m in j.items()), c) for j, c, _ in l] for g, l in groupes.items()}

    def compte(h, i, an):
        return sum(n for (a, m), n in h.items() if a == an and m >> i & 1)

    def moyenne(i, an):
        total = masse = 0
        for g, liste in tables.items():
            v = [compte(h, i, an) for h, complets in liste if an in complets]
            if v:
                total += poids[g] * sum(v) / len(v)
                masse += poids[g]
        return f"{total / masse:.3f}"

    ecrire(os.path.join(sortie, f"national2_moy{suffixe}.csv"), couvertes, moyenne)
    ecrire(os.path.join(sortie, f"national2_jours{suffixe}.csv"), couvertes, lambda i, an: compte(union, i, an))

    def un_seuil(i, an):
        return sum(k for (y, a, b), k in histo.items() if y == an and (a > i // 11 or b > i % 11))

    ecrire(os.path.join(sortie, f"national2_un{suffixe}.csv"), couvertes, un_seuil)

def population(dep):
    url = f"https://geo.api.gouv.fr/departements/{dep}/communes?fields=population"
    return sum(c.get("population", 0) for c in json.loads(lire_url(url)))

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
            deps.setdefault(dep, []).append((masques(obs, complets), complets, extremes(obs, complets)))
    if len(index) < 50:
        raise SystemExit(f"Seulement {len(index)} stations : publication annulée.")
    with open(os.path.join(sortie, "index.csv"), "w", encoding="utf-8", newline="") as f:
        csv.writer(f, delimiter=";").writerows(index)
    try:
        poids = {d: population(d) for d in deps}
    except Exception as e:
        print("Populations indisponibles, départements à poids égal :", e)
        poids = {d: 1 for d in deps}
    ecrire_national(sortie, "", deps, poids, annees)
    print(len(index), "stations")

if __name__ == "__main__":
    main(sys.argv[1])
