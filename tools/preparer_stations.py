"""Prépare les fichiers par station (Météo-France, Licence Ouverte 2.0) lus par l'appli."""
import csv, gzip, io, json, os, sys
from collections import Counter
from datetime import date, timedelta
from valider_canicules import PLUIE, lire_url, stations

def complet(jours, an):
    """Saison chaude presque complète : 145 jours sur 153 de mai à septembre."""
    return sum(d.year == an and 5 <= d.month <= 9 for d in jours) >= 145

# niveau 0 : seuil non pris en compte
SEUILS = [(j, n) for j in [0, *range(30, 41)] for n in [0, *range(15, 26)]]
# MASQUES[a][b] : bits des couples (i, k) tels que i < a et k < b
MASQUES = [[sum(1 << (i * 12 + k) for i in range(a) for k in range(b)) for b in range(13)] for a in range(13)]

def masques(obs, annees):
    """{jour: (a, b)} : nombre de niveaux de seuil atteints de jour et de nuit (le niveau 0 l'est toujours)."""
    res = {}
    for d, (x, n) in obs.items():
        a = 1 + max(0, min(11, int(x + 1e-6) - 29))
        b = 1 + max(0, min(11, int(n + 1e-6) - 14))
        if (a > 1 or b > 1) and d.year in annees:
            res[d] = (a, b, x)
    return res

def tables(couples):
    """{année: T} où T[i][k] = nombre de jours atteignant les niveaux i et k."""
    res = {}
    for d, (a, b, *_) in couples:
        t = res.get(d.year)
        if t is None:
            t = res[d.year] = [[0] * 13 for _ in range(13)]
        t[a - 1][b - 1] += 1
    for t in res.values():
        for i in range(11, -1, -1):
            for k in range(11, -1, -1):
                t[i][k] += t[i + 1][k] + t[i][k + 1] - t[i + 1][k + 1]
    return res

def ecrire(chemin, annees, valeur):
    with open(chemin, "w") as f:
        for i, (jour, nuit) in enumerate(SEUILS):
            f.write(f"{jour};{nuit};{','.join(f'{a}:{valeur(i, a)}' for a in annees)}\n")

def ecrire_national(sortie, suffixe, groupes, poids, annees):
    """Moyenne pondérée des groupes, jours « au moins une station », et jours « un seuil suffit »."""
    stations = [s for l in groupes.values() for s in l]
    couvertes = sorted(set().union(*(c for _, c in stations)) & set(annees))
    union, maxi = {}, {}
    chauds = {}    # par jour : plus haute maximale pour chaque niveau de nuit atteint
    for jours, _ in stations:
        for d, (a, b, x) in jours.items():
            h = chauds.setdefault(d, [-99] * 12)
            h[b - 1] = max(h[b - 1], x)
            union[d] = union.get(d, 0) | MASQUES[a][b]
            x, n = maxi.get(d, (1, 1))
            maxi[d] = (max(a, x), max(b, n))
    compte = {an: [0] * 144 for an in couvertes}
    for d, m in union.items():
        if d.year in compte:
            v = compte[d.year]
            while m:
                bit = m & -m
                v[bit.bit_length() - 1] += 1
                m -= bit
    for h in chauds.values():    # maximale parmi les stations atteignant au moins ce niveau
        for k in range(10, -1, -1):
            h[k] = max(h[k], h[k + 1])
    tries = sorted(d for d in union if d.year in compte)
    with open(os.path.join(sortie, f"national3_bloc{suffixe}.csv"), "w") as f:
        for i, (jour, nuit) in enumerate(SEUILS):
            par_an = {an: [] for an in couvertes}
            for d in tries:
                if union[d] >> i & 1:
                    par_an[d.year].append(d)
            champs = []
            for an, liste in par_an.items():
                episodes = serie = longue = 0
                debut = avant = chaud = None
                for d in liste:
                    if avant is not None and (d - avant).days == 1:
                        serie += 1
                    else:
                        episodes, serie = episodes + 1, 1
                    if serie > longue:
                        longue, debut = serie, d - timedelta(serie - 1)
                    if chaud is None or chauds[d][i % 12] > chauds[chaud][i % 12]:
                        chaud = d
                    avant = d
                tmax = chauds[chaud][i % 12] if chaud else ""
                champs.append(f"{an}:{len(liste)}:{episodes}:{longue}:{debut or ''}:{tmax}:{chaud or ''}")
            f.write(f"{jour};{nuit};{','.join(champs)}\n")
    par_station = {g: [(tables(j.items()), c) for j, c in l] for g, l in groupes.items()}
    vide = [[0] * 13 for _ in range(13)]

    def moyenne(i, an):
        total = masse = 0
        for g, liste in par_station.items():
            v = [t.get(an, vide)[i // 12][i % 12] for t, complets in liste if an in complets]
            if v:
                total += poids[g] * sum(v) / len(v)
                masse += poids[g]
        return f"{total / masse:.3f}"

    extremes = tables(maxi.items())

    def un_seuil(i, an):
        t, j, n = extremes.get(an, vide), i // 12, i % 12
        return t[j][0] + t[0][n] - t[j][n] if j and n else t[j][n]

    ecrire(os.path.join(sortie, f"national3_moy{suffixe}.csv"), couvertes, moyenne)
    ecrire(os.path.join(sortie, f"national3_jours{suffixe}.csv"), couvertes, lambda i, an: compte[an][i])
    ecrire(os.path.join(sortie, f"national3_un{suffixe}.csv"), couvertes, un_seuil)

def extremes_station(obs, pluie, annees, debut_froid):
    """an:tmin:date:pluie max:date:jours sous 0,-5…-30 °C (champs vides si l'année est incomplète)."""
    champs = []
    for an in annees:
        t = [(v[1], d) for d, v in obs.items() if d.year == an]
        p = [(v, d) for d, v in pluie.items() if d.year == an]
        froid = ["", "", ""]
        if an >= debut_froid and len(t) >= 350:
            mini, jour = min(t)
            froid = [mini, jour, "|".join(str(sum(x <= s for x, _ in t)) for s in range(0, -31, -5))]
        fort, quand = max(p) if len(p) >= 350 else ("", "")
        champs.append(f"{an}:{froid[0]}:{froid[1]}:{fort}:{quand}:{froid[2]}")
    return ",".join(champs)

def population(dep):
    if dep == "20":    # Météo-France regroupe la Corse ; l'INSEE la sépare en 2A et 2B
        return population("2A") + population("2B")
    url = f"https://geo.api.gouv.fr/departements/{dep}/communes?fields=population"
    return sum(c.get("population", 0) for c in json.loads(lire_url(url)))

def ponderer(deps, lire=population):
    """Population de chaque département ; un échec isolé prend la valeur médiane des autres."""
    poids = {}
    for d in deps:
        try:
            poids[d] = lire(d) or None
        except Exception as e:
            print("Population indisponible pour le département", d, ":", e)
            poids[d] = None
    connus = sorted(p for p in poids.values() if p)
    defaut = connus[len(connus) // 2] if connus else 1
    return {d: p or defaut for d, p in poids.items()}

def anomalies(chemin):
    """Écart quotidien de la maximale d'une station à sa normale 1991-2020 (même date ± 7 jours)."""
    maxi = {}
    with gzip.open(chemin, "rt") as f:
        for ligne in f:
            c = ligne.split(",")
            if c[1]:
                maxi[date.fromisoformat(c[0])] = float(c[1])
    normales, ecarts = {}, {}
    for d, v in maxi.items():
        cle = (d.month, d.day)
        if cle not in normales:
            centre = d.replace(day=28) if cle == (2, 29) else d
            valeurs = [maxi[j] for a in range(1991, 2021) for i in range(-7, 8)
                       if (j := centre.replace(year=a) + timedelta(i)) in maxi]
            normales[cle] = sum(valeurs) / len(valeurs) if len(valeurs) >= 300 else None
        if normales[cle] is not None:
            ecarts[d] = v - normales[cle]
    return ecarts

def ecrire_ecarts(sortie, suffixe, groupes, poids):
    """Moyenne des stations de chaque groupe puis moyenne pondérée des groupes, jour par jour."""
    somme, masse = {}, {}
    for cle, idents in groupes.items():
        jours = {}
        for ident in idents:
            for d, v in anomalies(os.path.join(sortie, ident + ".csv.gz")).items():
                jours.setdefault(d, []).append(v)
        for d, l in jours.items():
            somme[d] = somme.get(d, 0) + poids[cle] * sum(l) / len(l)
            masse[d] = masse.get(d, 0) + poids[cle]
    total = sum(poids[c] for c in groupes)
    with open(os.path.join(sortie, f"national_ecarts{suffixe}.csv"), "w", encoding="utf-8") as f:
        # un jour n'est gardé que s'il couvre au moins 60 % du pays
        f.writelines(f"{d},{somme[d] / masse[d]:.2f}\n" for d in sorted(somme) if masse[d] >= 0.6 * total)

def main(sortie):
    os.makedirs(sortie, exist_ok=True)
    index, an, deps, extremes = [], date.today().year, {}, []
    annees = range(an - 50, an)
    historique = range(1950, an)    # canicules et pluies nationales
    for n in range(1, 96):
        dep = f"{n:02d}"
        try:
            toutes = stations(dep)
        except (Exception, SystemExit) as e:
            print("Département ignoré", dep, e)
            continue
        for i, (nom, (lat, lon, obs)) in enumerate(sorted(toutes.items())):
            obs = {d: v for d, v in obs.items() if d.year >= 1950}
            # station encore active et au moins 40 années complètes
            if not obs or max(obs).year < an - 1 or sum(complet(obs, a) for a in range(an - 50, an)) < 40:
                continue
            ident = f"{dep}_{i}"
            with gzip.open(os.path.join(sortie, ident + ".csv.gz"), "wt") as f:
                pluie = PLUIE.get((dep, nom), {})
                for d in sorted(obs.keys() | {d for d in pluie if d.year >= 1950}):
                    x, m = obs.get(d, ("", ""))
                    f.write(f"{d},{x},{m},{pluie.get(d, '')}\n")
            pleines = sum(min(sum(d.year == a for d in obs), sum(d.year == a for d in pluie)) >= 360 for a in annees)
            index.append([ident, nom, lat, lon, "FR", pleines])
            extremes.append((dep, nom, lat, lon, extremes_station(obs, pluie, historique, annees[0])))
            complets = {a for a in historique if complet(obs, a)}
            deps.setdefault(dep, []).append((masques(obs, complets), complets))
    if len(index) < 50:
        raise SystemExit(f"Seulement {len(index)} stations : publication annulée.")
    with open(os.path.join(sortie, "index.csv"), "w", encoding="utf-8", newline="") as f:
        csv.writer(f, delimiter=";").writerows(index)
    poids = ponderer(deps)
    groupes = {}
    for ligne in index:
        groupes.setdefault(ligne[0].split("_")[0], []).append(ligne[0])
    ecrire_ecarts(sortie, "", groupes, poids)
    ecrire_national(sortie, "", deps, poids, historique)
    with open(os.path.join(sortie, "national_extremes.csv"), "w", encoding="utf-8") as f:
        f.writelines(f"{d};{n};{la};{lo};{poids[d]};{v}\n" for d, n, la, lo, v in extremes)
    print(len(index), "stations")

if __name__ == "__main__":
    main(sys.argv[1])
