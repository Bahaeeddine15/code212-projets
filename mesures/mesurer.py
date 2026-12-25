#!/usr/bin/env python3
"""Chantier 06 : délai et fréquence de livraison, comparaison de pipelines.

  python mesures/mesurer.py delais evenements.csv --debut 2026-12-15 --fin 2026-12-15
  python mesures/mesurer.py pipeline mesure1.csv mesure2.csv ...
"""
import argparse
import csv
import statistics
import sys
from datetime import date, datetime

sys.stdout.reconfigure(encoding="utf-8")


def lire(chemin):
    with open(chemin, newline="", encoding="utf-8-sig") as f:
        return list(csv.DictReader(f))


def instant(texte):
    # La fraction de seconde est ignorée : sa longueur varie dans l'export Java.
    return datetime.fromisoformat(texte.rstrip("Z").split(".")[0] + "+00:00")


def tableau(entetes, lignes):
    print("| " + " | ".join(entetes) + " |")
    print("|" + "---|" * len(entetes))
    for ligne in lignes:
        print("| " + " | ".join(str(c) for c in ligne) + " |")


def delais(args):
    """Délai = RECETTE_OK - COMMIT. Une version jamais livrée n'entre pas dans le délai."""
    debut, fin = date.fromisoformat(args.debut), date.fromisoformat(args.fin)
    if fin < debut:
        sys.exit("La fin de période précède le début")
    versions = {}
    for e in lire(args.csv):
        v = versions.setdefault((e["projet"], e["revision"]), {"commit": e["commit"], "build": "", "digest": ""})
        if v["commit"] != e["commit"]:
            sys.exit(f"{e['revision']} est associée à deux commits")
        v["build"] = e["build"] or v["build"]
        v["digest"] = e.get("digest") or v["digest"]
        v[e["evenement"]] = instant(e["horodatage"])
    lignes, mesures = [], []
    for (_, revision), v in versions.items():
        livree = v.get("RECETTE_OK")
        delai = "exclue"
        if livree and debut <= livree.date() <= fin:
            delai = round((livree - v["COMMIT"]).total_seconds() / 60, 1)
            mesures.append(delai)
            issue = "livrée"
        elif livree:
            issue = "livrée hors période"
        elif "RECETTE_KO" in v:
            issue = "échec de déploiement"
        elif "BUILD_KO" in v:
            issue = "échec du build"
        else:
            issue = "en cours"
        lignes.append((revision, v["commit"][:12], v["build"] or "-", v["digest"][7:19] or "-", issue, delai))
    tableau(("Version", "Commit", "Build", "Image", "Issue", "Délai commit-recette (min)"), lignes)
    jours = (fin - debut).days + 1
    print(f"\nPériode : {debut} au {fin}, {jours} jour(s) en UTC")
    print(f"Versions livrées : {len(mesures)}")
    if mesures:
        print(f"Délai médian : {statistics.median(mesures)} min (n={len(mesures)})")
    print(f"Fréquence : {len(mesures) / jours:.2f} livraison(s) par jour")


def pipeline(args):
    """Compare les durées avant (cache_maven=false) et après (true)."""
    lignes = [l for chemin in args.csv for l in lire(chemin)]
    groupes = {"false": [], "true": []}
    for l in lignes:
        groupes[l["cache_maven"]].append(float(l["duree_s"]))
    tableau(("Build", "Commit", "Cache Maven", "Durée (s)"),
            [(l["build"], l["commit"][:12], l["cache_maven"], l["duree_s"]) for l in lignes])
    print()
    resume = [(nom, len(g), min(g), statistics.median(g), max(g))
              for nom, g in (("Avant, sans cache", groupes["false"]), ("Après, avec cache", groupes["true"])) if g]
    tableau(("Pipeline", "n", "Min (s)", "Médiane (s)", "Max (s)"), resume)
    if len(resume) == 2:
        avant, apres = resume[0][3], resume[1][3]
        print(f"\nÉcart des médianes : {avant - apres:.0f} s ({(avant - apres) / avant:.0%})")
        if min(resume[0][1], resume[1][1]) < 5:
            print("Échantillon réduit : la tendance est indicative, pas une conclusion générale.")


p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
sp = p.add_subparsers(required=True)
d = sp.add_parser("delais")
d.add_argument("csv")
d.add_argument("--debut", required=True)
d.add_argument("--fin", required=True)
d.set_defaults(action=delais)
c = sp.add_parser("pipeline")
c.add_argument("csv", nargs="+")
c.set_defaults(action=pipeline)
args = p.parse_args()
args.action(args)
