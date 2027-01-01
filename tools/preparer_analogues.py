"""Recalcule les villes de référence (ERA5-Land 1995-2014) de app/src/main/assets/analogues.csv.

Long (environ 2 h) : l'attente entre deux villes respecte les quotas gratuits d'Open-Meteo.
"""
import json, time, urllib.error, urllib.request

CHEMIN = "app/src/main/assets/analogues.csv"
ENTETE = "# ERA5-Land 1995-2014"

def telecharger(lat, lon):
    url = (f"https://archive-api.open-meteo.com/v1/archive?latitude={lat}&longitude={lon}"
           "&start_date=1995-01-01&end_date=2014-12-31&models=era5_land&timezone=auto"
           "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum")
    for essai in range(6):
        try:
            with urllib.request.urlopen(url, timeout=120) as r:
                return json.load(r)["daily"]
        except urllib.error.HTTPError as e:
            if e.code != 429 or essai == 5:
                raise
            time.sleep(600)    # quota atteint

def indicateurs(jour, lat):
    ete, hiver = (6, 7, 8), (12, 1, 2)
    if lat < 0:
        ete, hiver = hiver, ete
    mois = [int(d[5:7]) for d in jour["time"]]
    def moyenne(nom, saison):
        v = [x for x, m in zip(jour[nom], mois) if m in saison and x is not None]
        return sum(v) / len(v)
    pluie = sum(x for x in jour["precipitation_sum"] if x is not None) / 20
    return moyenne("temperature_2m_max", ete), moyenne("temperature_2m_min", hiver), pluie

def main():
    villes = [l.strip().split(";")[:3] for l in open(CHEMIN, encoding="utf-8") if l.strip() and l[0] != "#"]
    sortie = [ENTETE]
    for nom, lat, lon in villes:
        ete, hiver, pluie = indicateurs(telecharger(lat, lon), float(lat))
        sortie.append(f"{nom};{lat};{lon};{ete:.1f};{hiver:.1f};{pluie:.0f}")
        print(sortie[-1], flush=True)
        time.sleep(125)
    open(CHEMIN, "w", encoding="utf-8").write("\n".join(sortie) + "\n")

if __name__ == "__main__":
    main()
