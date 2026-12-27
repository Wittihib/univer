# Eingangsrechnungen → DATEV-Buchungsstapel (SKR03)

PDF-Rechnungen werden mit der Claude-API ausgelesen und als EXTF-Datei (Format 700) ausgegeben.
Gebucht wird nichts automatisch: Import und Festschreibung machst du in DATEV Rechnungswesen.

## Start

```bash
python3 -m venv .venv && . .venv/bin/activate
pip install -r requirements.txt
ant auth login   # oder ANTHROPIC_API_KEY setzen
python belege.py belege/ --berater 1001 --mandant 1 --wj-beginn 2027-01-01
```

`ant`-CLI: https://platform.claude.com/docs/en/cli-sdks-libraries/cli/quickstart

Ergebnis in `ausgabe/` (alte Stapel dort werden bei jedem Lauf ersetzt):

- `EXTF_Buchungsstapel_JJJJMM.csv`: ein Stapel je Monat, ohne Festschreibung
- `pruefliste.csv`: Belege, die nicht kontiert wurden, mit Grund

Import: Bestand → Importieren → Stapelverarbeitung.

## Kreditoren

`kreditoren.csv` im Arbeitsordner (oder `--kreditoren PFAD`), Semikolon-getrennt:

```
Konto;Name;USt-IdNr
70001;Muster GmbH;DE123456789
70001;Muster Handels GmbH;
70002;Beispiel AG;
```

- Zuordnung über USt-IdNr, sonst über den Namen (Groß/Klein und Satzzeichen egal, sonst exakt).
- Mehrere Zeilen je Konto sind als Alias erlaubt.
- Widersprüche zwischen Name und USt-IdNr landen in der Prüfliste.
- Unbekannte Lieferanten werden nicht gebucht. Sie stehen in `ausgabe/kreditoren_neu.csv`:
  Konto eintragen, Zeilen nach `kreditoren.csv` kopieren, neu starten.
- Mit `--sammelkonto 70000` werden Unbekannte stattdessen auf dieses Konto gebucht.

Ein neuer Lauf liest alle PDFs im Ordner erneut (kostet erneut) und erzeugt die Stapel neu.
Schon importierte Belege vorher aus dem Ordner nehmen, sonst werden sie doppelt gebucht.

## Vor dem ersten echten Einsatz

- Testimport in einem Testbestand. Besonders die BU-Schlüssel 9 (19 %) und 8 (7 %) prüfen.
- Kontenliste `KONTEN` in `belege.py` an das Mandat anpassen.
- Die Kreditorenkonten aus `kreditoren.csv` in DATEV mit Stammdaten anlegen.
- Jede Buchung gegen den Beleg prüfen, die Auslese kann falsch sein.
- Datenschutz (AVV, § 203 StGB, § 62a StBerG) vor Mandantendaten klären.

## Tests

`pytest` (ohne API-Zugriff)
