"""Recalcule les villes de référence de app/src/main/assets/analogues.csv (nom;lat;lon;été;hiver;pluie).

Valeurs : période 1995-2014 des tuiles NASA NEX-GDDP-CMIP6 publiées sur la branche « scenarios »
(moyenne des 4 modèles), donc la même source que les projections. Quelques minutes.
"""
import gzip, io, math, os, urllib.error, urllib.request

CHEMIN = "app/src/main/assets/analogues.csv"
DEPOT = os.environ.get("GITHUB_REPOSITORY", "lesept777/Android_Weather")
tuiles = {}

def tuile(la, lo):
    if (la, lo) not in tuiles:
        cellules = {}
        url = f"https://raw.githubusercontent.com/{DEPOT}/scenarios/tuiles/tuile_{la}_{lo}.csv.gz"
        try:
            with urllib.request.urlopen(url, timeout=120) as r:
                for ligne in gzip.open(io.BytesIO(r.read()), "rt"):
                    c = ligne.split(";")
                    if c[2] == "ssp126":    # la référence est la même dans chaque scénario
                        cellules.setdefault((float(c[0]), float(c[1])), []).append([float(c[i]) for i in (4, 5, 8)])
        except urllib.error.HTTPError as e:
            if e.code != 404:
                raise
        tuiles[(la, lo)] = cellules
    return tuiles[(la, lo)]

def valeurs(lat, lon):
    """(été, hiver, pluie) de la maille de terre la plus proche (à moins de 0,4°), sinon None."""
    cellules = tuile(math.floor(lat / 10) * 10, math.floor(lon / 10) * 10)
    if not cellules:
        return None
    proche = min(cellules, key=lambda c: math.hypot(c[0] - lat, c[1] - lon))
    if math.hypot(proche[0] - lat, proche[1] - lon) > 0.4:
        return None
    return [sum(v) / len(v) for v in zip(*cellules[proche])]

def main():
    sortie = ["# NASA NEX-GDDP-CMIP6 1995-2014"]
    with open(CHEMIN, encoding="utf-8") as f:
        for ligne in f:
            if ligne.strip() and not ligne.startswith("#"):
                nom, lat, lon = ligne.strip().split(";")[:3]
                v = valeurs(float(lat), float(lon))
                if v:
                    sortie.append(f"{nom};{lat};{lon};{v[0]:.1f};{v[1]:.1f};{v[2]:.0f}")
    with open(CHEMIN, "w", encoding="utf-8") as f:
        f.write("\n".join(sortie) + "\n")
    print(len(sortie) - 1, "villes")

if __name__ == "__main__":
    main()
