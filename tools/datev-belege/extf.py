"""DATEV-Format (EXTF 700, Buchungsstapel 13) schreiben. Ohne API, rein lokal."""
from __future__ import annotations

import calendar
import re
from dataclasses import dataclass
from datetime import date, datetime, timedelta
from decimal import Decimal
from pathlib import Path

SPALTEN = (Path(__file__).parent / "spalten.txt").read_text(encoding="utf-8").splitlines()


@dataclass
class Buchung:
    betrag: Decimal  # brutto, immer positiv
    sh: str  # "S" oder "H", bezogen auf das Konto
    konto: int
    gegenkonto: int
    bu: str
    belegdatum: date
    belegfeld1: str
    text: str


def q(wert: str) -> str:
    return '"' + wert.replace('"', '""') + '"'


def belegnummer(wert: str) -> str:
    """Belegfeld 1: nur die laut DATEV erlaubten Zeichen, max. 36."""
    return re.sub(r"[^A-Za-z0-9_$&%*+\-/]", "", wert)[:36]


def buchungstext(wert: str) -> str:
    sauber = " ".join(wert.replace(";", ",").replace('"', "'").split())
    return sauber.encode("cp1252", "replace").decode("cp1252")[:60]


def wj_ende(wj_beginn: date) -> date:
    jahr = wj_beginn.year + 1
    tag = min(wj_beginn.day, calendar.monthrange(jahr, wj_beginn.month)[1])
    return date(jahr, wj_beginn.month, tag) - timedelta(days=1)


def stapel(buchungen: list[Buchung], berater: int, mandant: int, wj_beginn: date) -> str:
    """Ein Stapel je Kalendermonat."""
    daten = [b.belegdatum for b in buchungen]
    erster, letzter = min(daten), max(daten)
    if (erster.year, erster.month) != (letzter.year, letzter.month):
        raise ValueError("Stapel darf nur einen Monat enthalten")
    if erster < wj_beginn or letzter > wj_ende(wj_beginn):
        raise ValueError("Belegdatum liegt ausserhalb des Wirtschaftsjahres")
    von = max(erster.replace(day=1), wj_beginn)
    bis = min(erster.replace(day=calendar.monthrange(erster.year, erster.month)[1]), wj_ende(wj_beginn))

    kopf = [
        q("EXTF"), "700", "21", q("Buchungsstapel"), "13",
        datetime.now().strftime("%Y%m%d%H%M%S%f")[:17], "", q("RE"), q(""), q(""),
        str(berater), str(mandant), f"{wj_beginn:%Y%m%d}", "4",
        f"{von:%Y%m%d}", f"{bis:%Y%m%d}", q(f"Eingangsrechnungen {erster:%m/%Y}"), q(""),
        "1", "0", "0", q("EUR"), "", q(""), "", "", q("03"), "", "", q(""), q(""),
    ]
    zeilen = [";".join(kopf), ";".join(SPALTEN)]
    for b in buchungen:
        f = [""] * len(SPALTEN)
        f[0] = f"{b.betrag:.2f}".replace(".", ",")
        f[1] = q(b.sh)
        f[2] = q("EUR")
        f[6] = str(b.konto)
        f[7] = str(b.gegenkonto)
        f[8] = q(b.bu) if b.bu else ""
        f[9] = f"{b.belegdatum:%d%m}"
        f[10] = q(belegnummer(b.belegfeld1))
        f[13] = q(buchungstext(b.text))
        f[113] = "0"  # keine Festschreibung; leer wuerde automatisch festschreiben
        zeilen.append(";".join(f))
    return "\r\n".join(zeilen) + "\r\n"


def schreiben(pfad: Path, inhalt: str) -> None:
    pfad.write_bytes(inhalt.encode("cp1252", "replace"))
