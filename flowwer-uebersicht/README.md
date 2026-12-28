# Beleg-Übersicht (Android)

App und Widget: ungestartete Belege (nach Lieferant) und Belege in Bearbeitung (nach Flow).
Liest ausschließlich per GET das FLOWWER-OData-Reporting (`X-FLOWWER-ODataKey`), etwa alle 30 Minuten.
Kontokennung und Token werden in der App eingegeben und nur auf dem Gerät gespeichert.

Bauen: `./build.sh` → `build/beleg-uebersicht.apk`.
