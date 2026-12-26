"""Stations hors de France (NOAA GHCN-Daily) : une par case de 0,5 degré, et courbes nationales."""
import csv, gzip, io, math, os, sys, time, urllib.request
from collections import Counter, defaultdict
from concurrent.futures import ThreadPoolExecutor
from datetime import date
from preparer_stations import candidats, complet

BASE = "https://www.ncei.noaa.gov/pub/data/ghcn/daily/"
# code GHCN (FIPS) -> code ISO
PAYS = dict(p.split(":") for p in (
    "US:US CH:CN AL:AL AU:AT BE:BE BK:BA BO:BY BU:BG CY:CY DA:DK EI:IE EN:EE EZ:CZ FI:FI GM:DE GR:GR "
    "HR:HR HU:HU IC:IS IT:IT LG:LV LH:LT LO:SK LU:LU MD:MD MJ:ME MK:MK MT:MT NL:NL NO:NO PL:PL PO:PT "
    "RI:RS RO:RO SI:SI SP:ES SW:SE SZ:CH UK:GB UP:UA").split())
SEUILS = [(j, n) for j in range(30, 41) for n in range(15, 26)]

def lire(nom):
    for essai in range(3):
        try:
            req = urllib.request.Request(BASE + nom, headers={"User-Agent": "SkyPulse"})
            with urllib.request.urlopen(req, timeout=300) as r:
                return r.read()
        except OSError:
            if essai == 2:
                raise
            time.sleep(5)

def observations(ident):
    t, x, n = gzip.decompress(lire(f"by_station/{ident}.csv.gz")).decode(), {}, {}
    for l in csv.reader(io.StringIO(t)):
        if len(l) > 5 and l[2] in ("TMAX", "TMIN") and not l[5] and l[1] >= "1970":
            (x if l[2] == "TMAX" else n)[l[1]] = int(l[3]) / 10
    return {date(int(j[:4]), int(j[4:6]), int(j[6:])): (x[j], n[j])
            for j in x.keys() & n.keys() if x[j] >= n[j]}

def meilleure(groupe, sortie, annees):
    """Première station de la case ayant au moins 40 saisons chaudes complètes."""
    for ident, nom, lat, lon in groupe[:3]:
        try:
            obs = observations(ident)
        except Exception as e:
            print("illisible", ident, e)
            continue
        complets = {a for a in annees if complet(obs, a)} if obs else set()
        if len(complets) < 40 or max(obs).year < annees[-1]:
            continue
        with gzip.open(os.path.join(sortie, ident + ".csv.gz"), "wt") as f:
            f.writelines(f"{d},{x},{m}\n" for d, (x, m) in sorted(obs.items()))
        cand, table = candidats(obs, complets), {}
        for j, n in SEUILS:
            jours = {d for x, m, fen in cand if x >= 3 * j - 1e-9 and m >= 3 * n - 1e-9 for d in fen}
            table[j, n] = Counter(d.year for d in jours)
        return [ident, nom, lat, lon, PAYS[ident[:2]]], complets, table
    return None

def national(sortie, pays, stations, annees):
    """Moyenne par case de 2 degrés, puis moyenne des cases."""
    with open(os.path.join(sortie, f"national_{pays}.csv"), "w") as f:
        for seuil in SEUILS:
            valeurs = []
            for an in annees:
                cases = defaultdict(list)
                for (_, _, lat, lon, _), complets, table in stations:
                    if an in complets:
                        cases[math.floor(lat / 2), math.floor(lon / 2)].append(table[seuil][an])
                if cases:
                    moyenne = sum(sum(v) / len(v) for v in cases.values()) / len(cases)
                    valeurs.append(f"{an}:{moyenne:.3f}")
            f.write(f"{seuil[0]};{seuil[1]};{','.join(valeurs)}\n")

def main(sortie):
    os.makedirs(sortie, exist_ok=True)
    an = date.today().year
    annees = list(range(an - 50, an))
    noms = {l[:11]: l[41:71].strip() for l in lire("ghcnd-stations.txt").decode().splitlines()}
    periodes = defaultdict(dict)
    for l in lire("ghcnd-inventory.txt").decode().splitlines():
        ident, lat, lon, element, premier, dernier = l.split()
        if ident[:2] in PAYS and element in ("TMAX", "TMIN"):
            periodes[ident][element] = (int(premier), int(dernier), float(lat), float(lon))
    cases = defaultdict(list)
    for ident, p in periodes.items():
        if len(p) == 2 and all(v[0] <= an - 46 and v[1] >= an - 1 for v in p.values()):
            _, _, lat, lon = p["TMAX"]
            debut = max(v[0] for v in p.values())
            cle = ident[:2], math.floor(lat * 2), math.floor(lon * 2)
            cases[cle].append((debut, (ident, noms.get(ident, ident).replace(";", " "), lat, lon)))
    groupes = [[s for _, s in sorted(g)] for g in cases.values()]
    print(len(groupes), "cases à examiner")
    with ThreadPoolExecutor(8) as ex:
        retenues = [r for r in ex.map(lambda g: meilleure(g, sortie, annees), groupes) if r]
    par_pays = defaultdict(list)
    for r in retenues:
        par_pays[r[0][4]].append(r)
    for pays, stations in par_pays.items():
        if len(stations) >= 10:
            national(sortie, pays, stations, annees)
        print(pays, len(stations), "stations")
    with open(os.path.join(sortie, "index_ghcn.csv"), "w", encoding="utf-8", newline="") as f:
        csv.writer(f, delimiter=";").writerows(r[0] for r in retenues)

if __name__ == "__main__":
    main(sys.argv[1])
