#!/usr/bin/env python3
"""Chantier 05 : SIMULATION du déploiement progressif sur deux conteneurs locaux.

La stable et la candidate reçoivent la même charge en même temps. La candidate est refusée si son
p95 ou son taux d'erreur dépasse le seuil, ou s'il y a trop peu de requêtes.
Code retour : 0 = PROMOUVOIR, 3 = INTERROMPRE.
"""
import argparse
import json
import math
import threading
import time
import urllib.request

p = argparse.ArgumentParser(description=__doc__)
p.add_argument("--stable", required=True)
p.add_argument("--candidate", required=True)
p.add_argument("--chemin", default="/soumissions")
p.add_argument("--seuil-p95-ms", type=float, default=250)
p.add_argument("--seuil-erreurs", type=float, default=0.01)
p.add_argument("--duree-s", type=float, default=30)
p.add_argument("--min-requetes", type=int, default=100)
p.add_argument("--clients", type=int, default=4)
p.add_argument("--debit", type=float, default=2, help="requêtes par seconde et par client")
p.add_argument("--sortie", required=True)
a = p.parse_args()
direct = urllib.request.build_opener(urllib.request.ProxyHandler({}))


def client(url, fin, durees, erreurs):
    suivante = time.monotonic()
    while suivante < fin:
        time.sleep(max(0, suivante - time.monotonic()))
        debut = time.monotonic()
        try:
            with direct.open(url + a.chemin, timeout=5) as r:
                r.read()
        except OSError:
            erreurs.append(1)
        durees.append((time.monotonic() - debut) * 1000)
        suivante += 1 / a.debit


def centile(tri, q):
    return round(tri[max(0, math.ceil(q * len(tri)) - 1)], 1) if tri else 0


def resumer(durees, erreurs):
    tri = sorted(durees)
    return {"requetes": len(tri), "erreurs": len(erreurs), "p50_ms": centile(tri, .5), "p95_ms": centile(tri, .95)}


fin = time.monotonic() + a.duree_s
mesures = {"stable": ([], []), "candidate": ([], [])}
fils = [threading.Thread(target=client, args=(getattr(a, nom), fin, *m))
        for nom, m in mesures.items() for _ in range(a.clients)]
for f in fils:
    f.start()
for f in fils:
    f.join()

r = {nom: resumer(*m) for nom, m in mesures.items()}
c = r["candidate"]
motifs = []
if c["requetes"] < a.min_requetes:
    motifs.append(f"{c['requetes']} requêtes, minimum {a.min_requetes}")
if c["p95_ms"] > a.seuil_p95_ms:
    motifs.append(f"p95 {c['p95_ms']} ms > seuil {a.seuil_p95_ms:g} ms")
if c["requetes"] and c["erreurs"] / c["requetes"] > a.seuil_erreurs:
    motifs.append(f"taux d'erreur > {a.seuil_erreurs:.0%}")
decision = "INTERROMPRE" if motifs else "PROMOUVOIR"
r.update(mode="simulation locale sur deux conteneurs, sans répartition progressive du trafic",
         seuil_p95_ms=a.seuil_p95_ms, seuil_erreurs=a.seuil_erreurs, duree_s=a.duree_s,
         min_requetes=a.min_requetes, decision=decision, motifs=motifs)
with open(a.sortie, "w", encoding="utf-8") as f:
    json.dump(r, f, ensure_ascii=False, indent=2)

print(f"{'Version':<11}{'Requêtes':>9}{'Erreurs':>9}{'p50 (ms)':>10}{'p95 (ms)':>10}")
for nom in ("stable", "candidate"):
    m = r[nom]
    print(f"{nom:<11}{m['requetes']:>9}{m['erreurs']:>9}{m['p50_ms']:>10}{m['p95_ms']:>10}")
print(f"Seuil p95 {a.seuil_p95_ms:g} ms, {a.duree_s:g} s, minimum {a.min_requetes} requêtes")
print(f"DÉCISION (simulation) : {decision}" + (" : " + " ; ".join(motifs) if motifs else ""))
raise SystemExit(3 if motifs else 0)
