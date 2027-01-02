"""Indicateurs climatiques mondiaux (terres, 60°S-90°N) à partir de NASA NEX-GDDP-CMIP6 (3 scénarios d'émissions).

  python preparer_scenarios.py MODELE sortie/     un modèle (long : 240 fichiers mondiaux à télécharger)
  python preparer_scenarios.py --fusion dossier/  écrit les tuiles de 10° et scenarios_fr.csv
"""
import glob, gzip, os, re, shutil, sys, tempfile, time, urllib.request
import numpy as np

# copie publique des mêmes fichiers sur AWS (bien plus fiable que le serveur THREDDS de la NASA)
BASE = "https://nex-gddp-cmip6.s3.us-west-2.amazonaws.com"
DOSSIER = "NEX-GDDP-CMIP6"
MODELES = ["MRI-ESM2-0", "EC-Earth3", "MPI-ESM1-2-HR", "CMCC-ESM2"]
SCENARIOS = ["ssp126", "ssp245", "ssp585"]
REFERENCE, FUTUR = range(1995, 2015), range(2030, 2050)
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

BLOC = 30    # jours lus à la fois (le monde entier ne tient pas d'un coup en mémoire)

def resumer(fichier, var):
    """(lats, lons, a, b, jours) : les sommes d'une année dont on déduit les indicateurs.
    tasmax : somme d'été, jours > 30 °C ; tasmin : somme d'hiver, jours de gel ; pr : total, total d'été.
    Dans l'hémisphère sud, l'été est décembre-février."""
    import netCDF4
    with netCDF4.Dataset(fichier) as d:
        lats, lons = np.asarray(d["lat"][:]), np.asarray(d["lon"][:])
        t = d["time"]
        mois = np.array([x.month for x in netCDF4.num2date(t[:], t.units, getattr(t, "calendar", "standard"))])
        sud = (lats < 0)[:, None]
        jja, djf = np.isin(mois, (6, 7, 8)), np.isin(mois, (12, 1, 2))
        nord_mois, sud_mois = (djf, jja) if var == "tasmin" else (jja, djf)
        a = np.zeros((len(lats), len(lons)), "f4")
        b = np.zeros_like(a)
        for debut in range(0, len(mois), BLOC):
            x = np.ma.filled(np.ma.asarray(d[var][debut:debut + BLOC], dtype="f4"), np.nan)
            saison = np.where(sud, x[sud_mois[debut:debut + BLOC]].sum(axis=0), x[nord_mois[debut:debut + BLOC]].sum(axis=0))
            if var == "pr":    # flux (kg/m²/s) -> mm
                a += x.sum(axis=0) * 86400
                b += saison * 86400
            else:              # kelvins -> °C
                nombre = np.where(sud, sud_mois[debut:debut + BLOC].sum(), nord_mois[debut:debut + BLOC].sum())
                a += saison - 273.15 * nombre
                b += (x > 303.15).sum(axis=0) if var == "tasmax" else (x <= 273.15).sum(axis=0)
        jours = np.where(sud[:, 0], sud_mois.sum(), nord_mois.sum())
    return lats, lons, a, b, jours

def extraire_avec_cache(chemin, var):
    fichier = os.path.join(CACHE, "m_" + os.path.basename(chemin) + ".npz")
    if os.path.exists(fichier):
        with np.load(fichier) as d:
            return tuple(d[k] for k in ("lats", "lons", "a", "b", "jours"))
    with tempfile.TemporaryDirectory() as dossier:
        annee = os.path.join(dossier, "annee.nc")
        telecharger(f"{BASE}/{chemin}", annee)
        lats, lons, a, b, jours = resumer(annee, var)
    os.makedirs(CACHE, exist_ok=True)
    # écriture en deux temps : jamais de fichier à moitié écrit dans le cache
    with open(fichier + ".tmp", "wb") as f:
        np.savez_compressed(f, lats=lats, lons=lons, a=a, b=b, jours=jours)
    os.replace(fichier + ".tmp", fichier)
    return lats, lons, a, b, jours

def periode(modele, scenario, annees):
    """(lats, lons, indicateurs [6, lat, lon]), mêmes définitions que l'appli ; NaN en mer."""
    variables = ("tasmax", "tasmin", "pr")
    catalogues = {v: lire_url(f"{BASE}/?list-type=2&prefix={DOSSIER}/{modele}/{scenario}/r1i1p1f1/{v}/").decode()
                  for v in variables}
    sommes = {v: [0, 0, 0] for v in variables}
    for an in annees:
        for v, cat in catalogues.items():
            chemin = f"{DOSSIER}/{modele}/{scenario}/r1i1p1f1/{v}/{nom_fichier(cat, v, modele, scenario, an)}"
            lats, lons, a, b, jours = extraire_avec_cache(chemin, v)
            sommes[v] = [sommes[v][0] + a.astype("f8"), sommes[v][1] + b.astype("f8"), sommes[v][2] + jours]
        print(modele, scenario, an, flush=True)
    n = len(annees)
    (maxi, chauds, j_ete), (mini, gel, j_hiver), (pluie, pluie_ete, _) = (sommes[v] for v in variables)
    mer = np.isnan(maxi)
    res = np.stack([maxi / j_ete[:, None], mini / j_hiver[:, None], chauds / n, gel / n, pluie / n, pluie_ete / n]).astype("f4")
    res[:, mer] = np.nan
    return lats, lons, res

def fusionner(dossier, sortie):
    fichiers = sorted(glob.glob(os.path.join(dossier, "**", "modele_*.npz"), recursive=True))
    if len(fichiers) != len(MODELES):
        raise SystemExit(f"{len(fichiers)} modèles sur {len(MODELES)} : publication annulée")
    donnees = {os.path.basename(f)[7:-4]: dict(np.load(f)) for f in fichiers}
    premier = next(iter(donnees.values()))
    lats, lons = premier["lats"], (premier["lons"] + 180) % 360 - 180
    terre = np.any([~np.isnan(d["reference"][0]) for d in donnees.values()], axis=0)
    os.makedirs(os.path.join(sortie, "tuiles"), exist_ok=True)

    def lignes(cellules):
        for i, j in cellules:
            for scenario in SCENARIOS:
                for modele, d in donnees.items():
                    if not np.isnan(d["reference"][0, i, j]):
                        v = ";".join(f"{x:.1f}" for x in d["reference"][:, i, j].tolist() + d[scenario][:, i, j].tolist())
                        yield f"{lats[i]:.3f};{lons[j]:.3f};{scenario};{modele};{v}\n"

    tuiles = {}
    for i, j in zip(*np.nonzero(terre)):
        cle = (int(lats[i] // 10) * 10, int(lons[j] // 10) * 10)
        tuiles.setdefault(cle, []).append((i, j))
    for (la, lo), cellules in tuiles.items():
        with gzip.open(os.path.join(sortie, "tuiles", f"tuile_{la}_{lo}.csv.gz"), "wt") as f:
            f.writelines(lignes(cellules))
    # ancien fichier, encore lu par les versions précédentes de l'appli
    france = [(i, j) for i, j in zip(*np.nonzero(terre)) if 41.25 <= lats[i] <= 51.25 and -5.5 <= lons[j] <= 9.875]
    with open(os.path.join(sortie, "scenarios_fr.csv"), "w") as f:
        f.writelines(lignes(france))
    print(len(tuiles), "tuiles")

def main(args):
    if args[0] == "--fusion":
        return fusionner(args[1], args[2])
    modele, dossier = args
    lats, lons, reference = periode(modele, "historical", REFERENCE)
    futurs = {s: periode(modele, s, FUTUR)[2] for s in SCENARIOS}
    os.makedirs(dossier, exist_ok=True)
    np.savez_compressed(os.path.join(dossier, f"modele_{modele}.npz"), lats=lats, lons=lons, reference=reference, **futurs)

if __name__ == "__main__":
    main(sys.argv[1:])
