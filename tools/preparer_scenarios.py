"""Indicateurs climatiques sur la France à partir de NASA NEX-GDDP-CMIP6 (3 scénarios d'émissions).

  python preparer_scenarios.py MODELE sortie/     un modèle (long : environ 500 extraits NASA)
  python preparer_scenarios.py --fusion dossier/  réunit les résultats dans scenarios_fr.csv
"""
import glob, os, re, sys, tempfile, time, urllib.request
import numpy as np

BASE = "https://ds.nccs.nasa.gov/thredds"
DOSSIER = "AMES/NEX/GDDP-CMIP6"
MODELES = ["MRI-ESM2-0", "EC-Earth3", "MPI-ESM1-2-HR", "CMCC-ESM2"]
SCENARIOS = ["ssp126", "ssp245", "ssp585"]
REFERENCE, FUTUR = range(1995, 2015), range(2030, 2050)
# la grille va de 0 à 360° : la France est de part et d'autre du méridien zéro
BOITES = [(354.5, 359.875), (0.0, 9.875)]
SUD, NORD = 41.25, 51.25

ESSAIS = 10
CACHE = "cache"   # années déjà téléchargées, reprises à la relance

def lire_url(url):
    # le serveur NASA coupe souvent la connexion : on insiste, avec des pauses de plus en plus longues
    for essai in range(ESSAIS):
        try:
            with urllib.request.urlopen(url, timeout=300) as r:
                return r.read()
        except Exception as e:
            if essai == ESSAIS - 1:
                raise
            print("Nouvel essai après :", e, flush=True)
            time.sleep(min(30 * 2 ** essai, 600))

def nom_fichier(catalogue, var, modele, scenario, an):
    """Dernière version publiée du fichier annuel (grille gn ou gr, suffixe _v1.x ou _v2.0)."""
    motif = rf"{var}_day_{re.escape(modele)}_{scenario}_r1i1p1f1_g[nr]\d?_{an}(?:_v[0-9.]+)?\.nc"
    noms = sorted(set(re.findall(motif, catalogue)))
    if not noms:
        raise SystemExit(f"Fichier introuvable : {modele} {scenario} {var} {an}")
    return noms[-1]

def extraire(chemin, var, an):
    """(latitudes, longitudes, valeurs[jour, lat, lon] avec NaN en mer, mois de chaque jour)."""
    import netCDF4
    parties, lons = [], []
    for ouest, est in BOITES:
        url = (f"{BASE}/ncss/grid/{chemin}?var={var}&north={NORD}&south={SUD}&west={ouest}&east={est}&horizStride=1"
               f"&time_start={an}-01-01T12:00:00Z&time_end={an}-12-31T12:00:00Z&accept=netcdf4")
        with tempfile.NamedTemporaryFile(suffix=".nc") as f:
            f.write(lire_url(url))
            f.flush()
            with netCDF4.Dataset(f.name) as d:
                lats = np.asarray(d["lat"][:])
                lons.append((np.asarray(d["lon"][:]) + 180) % 360 - 180)
                t = d["time"]
                dates = netCDF4.num2date(t[:], t.units, getattr(t, "calendar", "standard"))
                parties.append(np.ma.filled(np.ma.asarray(d[var][:], dtype="f4"), np.nan))
    return lats, np.concatenate(lons), np.concatenate(parties, axis=2), np.array([x.month for x in dates])

def extraire_avec_cache(chemin, var, an):
    fichier = os.path.join(CACHE, os.path.basename(chemin) + ".npz")
    if os.path.exists(fichier):
        with np.load(fichier) as d:
            return d["lats"], d["lons"], d["valeurs"], d["mois"]
    lats, lons, valeurs, mois = extraire(chemin, var, an)
    os.makedirs(CACHE, exist_ok=True)
    # écriture en deux temps : jamais de fichier à moitié écrit dans le cache
    with open(fichier + ".tmp", "wb") as f:
        np.savez_compressed(f, lats=lats, lons=lons, valeurs=valeurs, mois=mois)
    os.replace(fichier + ".tmp", fichier)
    return lats, lons, valeurs, mois

def indicateurs(annees):
    """annees : liste de (maxi °C, mini °C, pluie mm, mois). Renvoie [6, lat, lon], mêmes définitions que l'appli."""
    ete, hiver = (6, 7, 8), (12, 1, 2)
    maxi = np.concatenate([a[0][np.isin(a[3], ete)] for a in annees])
    mini = np.concatenate([a[1][np.isin(a[3], hiver)] for a in annees])
    n = len(annees)
    chauds = sum((a[0] > 30).sum(axis=0) for a in annees) / n
    gel = sum((a[1] <= 0).sum(axis=0) for a in annees) / n
    pluie = sum(a[2].sum(axis=0) for a in annees) / n
    pluie_ete = sum(a[2][np.isin(a[3], ete)].sum(axis=0) for a in annees) / n
    return np.stack([maxi.mean(axis=0), mini.mean(axis=0), chauds, gel, pluie, pluie_ete])

def periode(modele, scenario, annees):
    catalogues = {v: lire_url(f"{BASE}/catalog/{DOSSIER}/{modele}/{scenario}/r1i1p1f1/{v}/catalog.html").decode()
                  for v in ("tasmax", "tasmin", "pr")}
    res = []
    for an in annees:
        valeurs = {}
        for v, cat in catalogues.items():
            chemin = f"{DOSSIER}/{modele}/{scenario}/r1i1p1f1/{v}/{nom_fichier(cat, v, modele, scenario, an)}"
            lats, lons, valeurs[v], mois = extraire_avec_cache(chemin, v, an)
        # kelvins -> °C ; flux de pluie (kg/m²/s) -> mm par jour
        res.append((valeurs["tasmax"] - 273.15, valeurs["tasmin"] - 273.15, valeurs["pr"] * 86400, mois))
        print(modele, scenario, an, flush=True)
    return lats, lons, indicateurs(res)

def lignes(modele, lats, lons, reference, futurs):
    for i, la in enumerate(lats):
        for j, lo in enumerate(lons):
            if np.isnan(reference[0, i, j]):
                continue    # mer
            for scenario, f in futurs.items():
                v = ";".join(f"{x:.1f}" for x in np.concatenate([reference[:, i, j], f[:, i, j]]))
                yield f"{la:.3f};{lo:.3f};{scenario};{modele};{v}\n"

def main(args):
    if args[0] == "--fusion":
        fichiers = glob.glob(os.path.join(args[1], "**", "modele_*.csv"), recursive=True)
        if len(fichiers) != len(MODELES):
            raise SystemExit(f"{len(fichiers)} modèles sur {len(MODELES)} : publication annulée")
        with open("scenarios_fr.csv", "w") as sortie:
            for f in sorted(fichiers):
                sortie.write(open(f).read())
        return
    modele, dossier = args
    lats, lons, reference = periode(modele, "historical", REFERENCE)
    futurs = {s: periode(modele, s, FUTUR)[2] for s in SCENARIOS}
    os.makedirs(dossier, exist_ok=True)
    with open(os.path.join(dossier, f"modele_{modele}.csv"), "w") as f:
        f.writelines(lignes(modele, lats, lons, reference, futurs))

if __name__ == "__main__":
    main(sys.argv[1:])
