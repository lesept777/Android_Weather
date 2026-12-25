"""Prépare les fichiers par station (Météo-France, Licence Ouverte 2.0) lus par l'appli."""
import csv, gzip, io, os, sys
from datetime import date
from valider_canicules import stations

def complet(jours, an):
    return sum(d.year == an for d in jours) >= 360

def main(sortie):
    os.makedirs(sortie, exist_ok=True)
    index, an = [], date.today().year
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
    if len(index) < 50:
        raise SystemExit(f"Seulement {len(index)} stations : publication annulée.")
    with open(os.path.join(sortie, "index.csv"), "w", encoding="utf-8", newline="") as f:
        csv.writer(f, delimiter=";").writerows(index)
    print(len(index), "stations")

if __name__ == "__main__":
    main(sys.argv[1])
