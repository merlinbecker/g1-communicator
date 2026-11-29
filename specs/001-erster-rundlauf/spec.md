# Spec 001: Erster Rundlauf

**Status**: umgesetzt (Code und Unit-Tests), Gerätechecks offen (docs/abnahme/rundlauf-1.md)
**Grundlage**: docs/auftrag.md (F1–F6), docs/kontext/*
**Betroffene arc42-Kapitel**: 1–13 (Erstfassung)

## Ziel

Karten des Pocket Concierge erscheinen auf der Even Realities G1. Bedienung mit Xbox-Controller, TouchBar oder Handy, Sprechen über das Brillenmikrofon. Ein vollständiger Rundlauf: Anfrage → Karte auf der Brille → Auswahl/Abhaken/Sprechen → Antwortkarte.

## User Stories

### US1 (P1, F1): Server verbinden
Als Nutzer trage ich Server-Adresse und Token ein, sehe, ob Server und Spracherkennung bereit sind, und bekomme neue Karten live.

**Akzeptanz**
1. Nur `https://`-Adressen ohne Pfad werden angenommen; andere werden mit Hinweis abgelehnt.
2. „Verbindung prüfen“ ruft `GET /health` auf und zeigt Agent und `stt`; bei `stt` = `none` erscheint „Spracherkennung auf dem Server nicht eingerichtet“.
3. Beim Start werden fehlende Karten über `/inbox?since=&limit=20` geholt, danach live über `/events?since=`. Nach einem Abbruch Backoff 1–60 s und Fortsetzung ab dem gespeicherten Cursor.
4. Die letzten 30 Karten bleiben gespeichert und sind offline sichtbar.
5. 401/403/5xx erscheinen als verständliche Meldung.

### US2 (P1, F2): Karten zeichnen
Als Nutzer sehe ich jede Karte als 1-Bit-Bild, auf dem Handy im Format 400×240 und auf der Brille im Format 576×136.

**Akzeptanz**
1. Elemente `text`, `list`, `icon`, `bar`, `kv`, `sep`, `checklist` werden wie in `server/web/render.js` gezeichnet, `*fett*`/`_kursiv_`, Kürzung mit „…“.
2. Unbekannte Elemente werden übersprungen, kaputtes JSON wird zur Fehlerkarte.
3. Kopf mit Typ-Icon, Titel, Position; Fußzeile mit Status und „A Aktionen“; Aktionen-Overlay; Fokus in Checklisten; „vorgemerkt“.
4. Auf der Brille wird bei Überlänge geblättert (Seitenanzeige „S1/2“), in der Vorschau gescrollt.

### US3 (P1, F3): Brille verbinden und anzeigen
**Akzeptanz**
1. „Brille suchen“ findet Paare `G1_<kanal>_L_…`/`_R_…`; nur vollständige Paare sind wählbar. Das Paar wird gespeichert und beim Start wieder verbunden.
2. MTU 251, Heartbeat alle 8 s, Neuverbindung mit Backoff.
3. Die aktuelle Karte wird als BMP (576×136, 1 Bit) übertragen, nur bei Änderung. Dauer und Erfolg erscheinen in der App.
4. Rückfall Textmodus `0x4E` (Einstellung) mit höchstens 5 Zeilen.

### US4 (P1, F4): Bedienung
**Akzeptanz**
1. Controller: ↑↓ fokussiert bzw. wählt im Overlay (mit Wiederholung beim Halten), ←→ blättert Seiten, dann Karten, A kurz öffnet/bestätigt, A ab 250 ms = Sprechen, B schließt.
2. TouchBar: Tipp links ↑, Tipp rechts ↓, Doppeltipp B, langes Drücken links Sprechen.
3. Abhaken erscheint sofort als „vorgemerkt“ und wird als `POST /interaction` mit eindeutiger `id` gesendet (bis zu 6 Versuche mit derselben `id`).
4. Dieselbe Bedienung auf dem Handy: Tasten unter der Vorschau, Tippen in die 400×240-Vorschau.

### US5 (P1, F5): Sprechen
**Akzeptanz**
1. Start schaltet das Mikrofon der Brille ein (`0x0E 0x01`), Ende aus. LC3-Pakete werden über `seq` geordnet, Lücken (auch über 255→0) per PLC gefüllt, Duplikate verworfen.
2. PCM s16le mono 16 kHz wird lokal gespeichert und in Stücken ≤ 64 KB hochgeladen, `done` mit `{"rate":16000,"chunks":n,"format":"s16le"}`. Fortsetzung über `GET /rec/{id}`; Datei wird erst nach Quittung gelöscht.
3. Während der Aufnahme zeigt die Brille „● Aufnahme n s“, ab 25 s „gleich Ende“, bei 30 s endet die Aufnahme.
4. Aufnahmen unter 0,5 s werden verworfen („Zu kurz“).
5. Ohne Brille wird das Handy-Mikrofon im selben Format genutzt.

### US6 (P2, F6): Komfort
1. Text vom Handy senden (`POST /task-text`).
2. Ruhemodus: Brille zeigt nichts, Karten werden gesammelt; A beendet ihn.
3. Benachrichtigung mit Verbindungszustand (Foreground Service).

## Nicht im Umfang
Mehrere Brillen gleichzeitig, Akku-Anzeige der Brille (Befehl unbekannt, docs/offene-fragen.md), Assets vom Server, Release-Signatur.

## Annahmen
Siehe docs/offene-fragen.md (BMP-Polarität, parallele Übertragung, Seitenaufteilung, Controller-Codes).
