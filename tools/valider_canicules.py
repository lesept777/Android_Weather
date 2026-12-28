"""Étape 3 : compare les jours de canicule d'une station Météo-France et d'ERA5-Land.
Usage : python valider_canicules.py 44 [--station NANTES] [--jour 35] [--nuit 20]
Aucun module à installer."""
import argparse, csv, gzip, io, json, urllib.request
from datetime import date, timedelta

API = "https://www.data.gouv.fr/api/1/datasets/donnees-climatologiques-de-base-quotidiennes/"

def lire_url(url):
    req = urllib.request.Request(url, headers={"User-Agent": "GEOMIA-validation"})
    with urllib.request.urlopen(req, timeout=300) as r:
        return r.read()

PLUIE = {}    # (département, station) -> {date: mm}

def stations(dep):
    """{nom: (lat, lon, {date: (tmax, tmin)})} d'après les fichiers du département."""
    res = {}
    fichiers = [f for f in json.loads(lire_url(API))["resources"]
                if f"departement_{dep}_" in f["title"] and "RR-T-Vent" in f["title"]
                and "avant" not in f["title"]]
    if not fichiers:
        raise SystemExit("Aucun fichier trouvé pour ce département.")
    for f in fichiers:
        print("Téléchargement :", f["title"])
        texte = gzip.decompress(lire_url(f["url"])).decode("utf-8", "replace")
        for l in csv.DictReader(io.StringIO(texte), delimiter=";"):
            l = {k.strip(): (v or "").strip() for k, v in l.items()}
            j = l["AAAAMMJJ"]
            jour = date(int(j[:4]), int(j[4:6]), int(j[6:]))
            temp = l.get("TX") and l.get("TN")
            if not temp and not l.get("RR"):
                continue
            s = res.setdefault(l["NOM_USUEL"], (float(l["LAT"]), float(l["LON"]), {}))
            if temp:
                s[2][jour] = (float(l["TX"]), float(l["TN"]))
            if l.get("RR"):
                PLUIE.setdefault((dep, l["NOM_USUEL"]), {})[jour] = float(l["RR"])
    return res

def era5(lat, lon, debut, fin):
    url = ("https://archive-api.open-meteo.com/v1/archive?"
           f"latitude={lat}&longitude={lon}&start_date={debut}&end_date={fin}"
           "&daily=temperature_2m_max,temperature_2m_min&models=era5_land&timezone=Europe%2FParis")
    d = json.loads(lire_url(url))["daily"]
    return {date.fromisoformat(t): (x, n) for t, x, n in
            zip(d["time"], d["temperature_2m_max"], d["temperature_2m_min"])
            if x is not None and n is not None}

def canicules(data, jour, nuit):
    """Même règle que Canicules.kt : les deux seuils atteints le même jour."""
    return {d for d, (x, n) in data.items() if x >= jour - 1e-9 and n >= nuit - 1e-9}

def main():
    p = argparse.ArgumentParser()
    p.add_argument("departement")
    p.add_argument("--station")
    p.add_argument("--jour", type=float, default=35)
    p.add_argument("--nuit", type=float, default=20)
    a = p.parse_args()
    toutes = stations(a.departement.zfill(2))
    noms = [n for n in toutes if not a.station or a.station.upper() in n.upper()]
    if not noms:
        raise SystemExit("Station introuvable. Disponibles : " + ", ".join(sorted(toutes)))
    nom = max(noms, key=lambda n: sum(d.year >= 1976 for d in toutes[n][2]))
    lat, lon, obs = toutes[nom]
    obs = {d: v for d, v in obs.items() if 1976 <= d.year <= 2025}
    grille = era5(lat, lon, min(obs), max(obs))
    communs = obs.keys() & grille.keys()      # comparaison sur les mêmes jours
    obs = {d: obs[d] for d in communs}
    grille = {d: grille[d] for d in communs}
    co, cg = canicules(obs, a.jour, a.nuit), canicules(grille, a.jour, a.nuit)
    print(f"\nStation {nom} ({lat}, {lon}), {len(communs)} jours communs")
    for i, libelle in enumerate(("maximales", "minimales")):
        biais = sum(grille[d][i] - obs[d][i] for d in communs) / len(communs)
        ete = [grille[d][i] - obs[d][i] for d in communs if d.month in (6, 7, 8)]
        print(f"Biais ERA5-Land des {libelle} : {biais:+.2f} °C (été {sum(ete)/len(ete):+.2f} °C)")
    print(f"Jours de canicule : station {len(co)}, ERA5-Land {len(cg)}, en commun {len(co & cg)}")
    sortie = f"validation_{a.departement}.csv"
    with open(sortie, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f, delimiter=";")
        w.writerow(["annee", "jours_station", "jours_era5"])
        for an in sorted({d.year for d in communs}):
            w.writerow([an, sum(d.year == an for d in co), sum(d.year == an for d in cg)])
    print("Détail par année :", sortie)

if __name__ == "__main__":
    main()
