import csv
from datetime import date
from types import SimpleNamespace

import pytest

import belege
import extf
import kreditoren

WJ = date(2026, 1, 1)


def rechnung(**kw):
    daten = dict(
        lieferant="Muster GmbH", lieferant_ustid="DE 123 456 789", rechnungsnummer="RE 2026.17", rechnungsdatum="2026-03-05",
        waehrung="EUR", art="rechnung", gesamtbrutto="119.00", pruefhinweise=[],
        positionen=[belege.Position(konto=4930, steuersatz=19, brutto="119.00", beschreibung="Papier")],
    )
    return belege.Rechnung(**{**daten, **kw})


def test_stapel_aufbau():
    buchungen, gruende = belege.kontieren(rechnung(), 70000, WJ)
    assert not gruende
    zeilen = list(csv.reader(extf.stapel(buchungen, 1001, 1, WJ).splitlines(), delimiter=";"))
    assert len(zeilen[0]) == 31 and zeilen[0][20] == "0"
    assert zeilen[0][14:16] == ["20260301", "20260331"]
    assert len(zeilen[1]) == len(zeilen[2]) == 125
    z = zeilen[2]
    assert [z[0], z[1], z[6], z[7], z[8], z[9], z[10], z[113]] == [
        "119,00", "S", "4930", "70000", "9", "0503", "RE202617", "0"]


def test_automatikkonto_ohne_bu_und_gutschrift():
    pos = [belege.Position(konto=3400, steuersatz=19, brutto="119.00", beschreibung="Ware")]
    buchungen, _ = belege.kontieren(rechnung(art="gutschrift", positionen=pos), 70000, WJ)
    assert (buchungen[0].bu, buchungen[0].sh) == ("", "H")


def test_zweifel_werden_nicht_gebucht():
    for kw in (dict(gesamtbrutto="120.00"), dict(waehrung="USD"), dict(rechnungsdatum="2025-12-31"),
               dict(pruefhinweise=["Reverse Charge"]), dict(gesamtbrutto="abc")):
        buchungen, gruende = belege.kontieren(rechnung(**kw), 70000, WJ)
        assert buchungen == [] and gruende, kw


def test_gesamtlauf_mit_dublette(tmp_path):
    stamm = tmp_path / "k.csv"
    stamm.write_text("Konto;Name;USt-IdNr\n70010;Müller & Co;\n70001;Muster GmbH;DE123456789\n", encoding="cp1252")
    for name in ("a.pdf", "b.PDF"):
        (tmp_path / name).write_bytes(b"%PDF-1.4 test")
    antwort = SimpleNamespace(stop_reason="end_turn", parsed_output=rechnung())
    client = SimpleNamespace(beta=SimpleNamespace(messages=SimpleNamespace(parse=lambda **kw: antwort)))
    aus = tmp_path / "aus"
    code = belege.main([str(tmp_path), "--berater", "1001", "--mandant", "1",
                        "--wj-beginn", "2026-01-01", "--ausgabe", str(aus), "--kreditoren", str(stamm)], client=client)
    assert code == 0
    assert len((aus / "EXTF_Buchungsstapel_202603.csv").read_bytes().splitlines()) == 3
    assert b";70001;" in (aus / "EXTF_Buchungsstapel_202603.csv").read_bytes()
    assert not (aus / "kreditoren_neu.csv").exists()
    assert "Dublette" in (aus / "pruefliste.csv").read_text(encoding="utf-8-sig")


def test_kreditorenzuordnung():
    k = kreditoren.Kreditoren()
    k.eintragen(70001, "Muster GmbH", "DE123456789")
    k.eintragen(70002, "Andere AG")
    assert k.finden("MUSTER  GmbH.", "")[0] == 70001
    assert k.finden("Neuer Name", "de 123456789")[0] == 70001
    assert k.finden("Muster AG", "")[0] is None
    assert k.finden("Muster GmbH", "DE999999999")[0] is None
    assert k.finden("Andere AG", "DE123456789")[0] is None
    for konto, name in ((1600, "X"), (70003, "Muster GmbH")):
        with pytest.raises(ValueError):
            k.eintragen(konto, name)


def test_unbekannter_lieferant(tmp_path):
    (tmp_path / "a.pdf").write_bytes(b"%PDF-1.4 test")
    antwort = SimpleNamespace(stop_reason="end_turn", parsed_output=rechnung())
    client = SimpleNamespace(beta=SimpleNamespace(messages=SimpleNamespace(parse=lambda **kw: antwort)))
    aus = tmp_path / "aus"
    basis = [str(tmp_path), "--berater", "1001", "--mandant", "1", "--wj-beginn", "2026-01-01",
             "--ausgabe", str(aus), "--kreditoren", str(tmp_path / "fehlt.csv")]
    assert belege.main(basis, client=client) == 0
    assert not list(aus.glob("EXTF_*"))
    assert "Muster GmbH;DE123456789" in (aus / "kreditoren_neu.csv").read_text(encoding="utf-8-sig")
    assert belege.main(basis + ["--sammelkonto", "70000"], client=client) == 0
    assert b";70000;" in (aus / "EXTF_Buchungsstapel_202603.csv").read_bytes()
