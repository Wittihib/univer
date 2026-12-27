"""Zuordnung Lieferant -> Kreditorenkonto aus einer CSV (Konto;Name;USt-IdNr)."""
from __future__ import annotations

import csv
import io
import re
from pathlib import Path

# SKR03 mit vierstelligen Sachkonten: Kreditoren sind fuenfstellig
BEREICH = range(70000, 100000)
KOPF = ["Konto", "Name", "USt-IdNr"]


def name_schluessel(name: str) -> str:
    """Nur Schreibweise angleichen. Kein unscharfer Vergleich, Rechtsform zaehlt."""
    return " ".join(re.findall(r"[^\W_]+|&", name.casefold()))


def ustid_schluessel(ustid: str) -> str:
    return re.sub(r"[^A-Z0-9]", "", ustid.upper())


class Kreditoren:
    def __init__(self) -> None:
        self.namen: dict[str, int] = {}
        self.ustids: dict[str, int] = {}
        self.ustid_je_konto: dict[int, set[str]] = {}

    def eintragen(self, konto: int, name: str, ustid: str = "") -> None:
        if konto not in BEREICH:
            raise ValueError(f"Konto {konto} liegt nicht zwischen 70000 und 99999")
        n, u = name_schluessel(name), ustid_schluessel(ustid)
        if not n and not u:
            raise ValueError(f"Konto {konto}: Name oder USt-IdNr fehlt")
        for tabelle, schluessel in ((self.namen, n), (self.ustids, u)):
            if schluessel and tabelle.setdefault(schluessel, konto) != konto:
                raise ValueError(f"'{schluessel}' ist zwei Konten zugeordnet")
        if u:
            self.ustid_je_konto.setdefault(konto, set()).add(u)

    def finden(self, name: str, ustid: str) -> tuple[int | None, str]:
        """(Konto, '') oder (None, Grund)."""
        u = ustid_schluessel(ustid)
        nach_name = self.namen.get(name_schluessel(name))
        nach_ustid = self.ustids.get(u)
        if nach_ustid and nach_name and nach_ustid != nach_name:
            return None, f"Name ({nach_name}) und USt-IdNr ({nach_ustid}) widersprechen sich"
        if nach_ustid:
            return nach_ustid, ""
        if nach_name:
            bekannt = self.ustid_je_konto.get(nach_name)
            if u and bekannt and u not in bekannt:
                return None, f"USt-IdNr {u} weicht von Kreditor {nach_name} ab"
            return nach_name, ""
        return None, f"Kreditor unbekannt: {name}"


def laden(pfad: Path) -> Kreditoren:
    roh = pfad.read_bytes()
    try:
        text = roh.decode("utf-8-sig")
    except UnicodeDecodeError:
        text = roh.decode("cp1252")  # Excel "CSV (Trennzeichen-getrennt)"
    leser = csv.DictReader(io.StringIO(text), delimiter=";")
    if not leser.fieldnames or not set(KOPF[:2]) <= set(leser.fieldnames):
        raise ValueError(f"Kopfzeile muss lauten: {';'.join(KOPF)}")
    k = Kreditoren()
    for nr, z in enumerate(leser, start=2):
        if not any((v or "").strip() for v in z.values() if isinstance(v, str)):
            continue
        try:
            k.eintragen(int(z["Konto"]), z["Name"] or "", z.get("USt-IdNr") or "")
        except (ValueError, TypeError) as e:
            raise ValueError(f"{pfad.name}, Zeile {nr}: {e}") from None
    return k
