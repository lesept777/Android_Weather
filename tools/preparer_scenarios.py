"""Indicateurs climatiques sur la France à partir de NASA NEX-GDDP-CMIP6 (3 scénarios d'émissions).

  python preparer_scenarios.py MODELE sortie/     un modèle (long : 240 fichiers mondiaux à télécharger)
  python preparer_scenarios.py --fusion dossier/  réunit les résultats dans scenarios_fr.csv
"""
import glob, os, re, shutil, sys, tempfile, time, urllib.request
import numpy as np

# copie publique des mêmes fichiers sur AWS (bien plus fiable que le serveur THREDDS de la NASA)
BASE = "https://nex-gddp-cmip6.s3.us-west-2.amazonaws.com"
DOSSIER = "NEX-GDDP-CMIP6"
MODELES = ["MRI-ESM2-0", "EC-Earth3", "MPI-ESM1-2-HR", "CMCC-ESM2"]
SCENARIOS = ["ssp126", "ssp245", "ssp585"]
REFERENCE, FUTUR = range(1995, 2015), range(2030, 2050)
# la grille va de 0 à 360° : la France est de part et d'autre du méridien zéro
BOITES = [(354.5, 359.875), (0.0, 9.875)]
SUD, NORD = 41.25, 51.25

ESSAIS = 10
CACHE = "cache"   # années déjà téléchargées, reprises à la relance

def essayer(action):
    """Relance une lecture réseau qui échoue, avec des pauses de plus en plus longues."""
    for essai in range(ESSAIS):
        try:
            return action()
        except Exception as e:
            if essai == ESSAIS - 1:
                raise
            print("Nouvel essai après :", e, flush=True)
            time.sleep(min(10 * 2 ** essai, 300))

def lire_url(url):
    def action():
        with urllib.request.urlopen(url, timeout=300) as r:
            return r.read()
    return essayer(action)

def telecharger(url, fichier):
    """Écrit un gros fichier sur le disque et vérifie qu'il est complet."""
    def action():
        with urllib.request.urlopen(url, timeout=300) as r, open(fichier, "wb") as f:
            attendu = int(r.headers["Content-Length"])
            shutil.copyfileobj(r, f, 1 << 20)
        if os.path.getsize(fichier) != attendu:
            raise IOError("fichier tronqué")
    essayer(action)

def nom_fichier(catalogue, var, modele, scenario, an):
    """Dernière version publiée du fichier annuel (grille gn ou gr, suffixe _v1.x ou _v2.0)."""
    motif = rf"{var}_day_{re.escape(modele)}_{scenario}_r1i1p1f1_g[nr]\d?_{an}(?:_v[0-9.]+)?\.nc"
    noms = sorted(set(re.findall(motif, catalogue)))
    if not noms:
        raise SystemExit(f"Fichier introuvable : {modele} {scenario} {var} {an}")
    return noms[-1]

def extraire(chemin, var):
    """(latitudes, longitudes, valeurs[jour, lat, lon] avec NaN en mer, mois de chaque jour)."""
    import netCDF4
    # le fichier annuel couvre le monde : il est supprimé dès que la France en est extraite
    with tempfile.TemporaryDirectory() as dossier:
        fichier = os.path.join(dossier, "annee.nc")
        telecharger(f"{BASE}/{chemin}", fichier)
        with netCDF4.Dataset(fichier) as d:
            toutes_lat, toutes_lon = np.asarray(d["lat"][:]), np.asarray(d["lon"][:])
            i = np.flatnonzero((toutes_lat >= SUD) & (toutes_lat <= NORD))
            lignes_fr = slice(i[0], i[-1] + 1)
            parties, lons = [], []
            for ouest, est in BOITES:
                j = np.flatnonzero((toutes_lon >= ouest) & (toutes_lon <= est))
                colonnes = slice(j[0], j[-1] + 1)
                lons.append((toutes_lon[colonnes] + 180) % 360 - 180)
                parties.append(np.ma.filled(np.ma.asarray(d[var][:, lignes_fr, colonnes], dtype="f4"), np.nan))
            t = d["time"]
            dates = netCDF4.num2date(t[:], t.units, getattr(t, "calendar", "standard"))
            return toutes_lat[lignes_fr], np.concatenate(lons), np.concatenate(parties, axis=2), np.array([x.month for x in dates])

def extraire_avec_cache(chemin, var):
    fichier = os.path.join(CACHE, "s3_" + os.path.basename(chemin) + ".npz")
    if os.path.exists(fichier):
        with np.load(fichier) as d:
            return d["lats"], d["lons"], d["valeurs"], d["mois"]
    lats, lons, valeurs, mois = extraire(chemin, var)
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
    catalogues = {v: lire_url(f"{BASE}/?list-type=2&prefix={DOSSIER}/{modele}/{scenario}/r1i1p1f1/{v}/").decode()
                  for v in ("tasmax", "tasmin", "pr")}
    res = []
    for an in annees:
        valeurs = {}
        for v, cat in catalogues.items():
            chemin = f"{DOSSIER}/{modele}/{scenario}/r1i1p1f1/{v}/{nom_fichier(cat, v, modele, scenario, an)}"
            lats, lons, valeurs[v], mois = extraire_avec_cache(chemin, v)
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
