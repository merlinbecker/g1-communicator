# Gerätechecks je Funktion

Nicht durch Unit-Tests abgedeckt; am Gerät abhaken.

## F1 Server
- [ ] Nicht-HTTPS-Adresse wird abgelehnt.
- [ ] Falsches Token → Meldung „Token falsch (401)“.
- [ ] Tailscale aus → „Server nicht erreichbar“, danach automatische Neuverbindung.
- [ ] App beenden, neu starten: letzte Karten sofort sichtbar (offline).
- [ ] Token erscheint nirgends im Log (`adb logcat | grep -i token` leer).

## F2 Darstellung
- [ ] Vorschau 400×240 entspricht der Web-UI im Aufbau (Kopf, Fußzeile, Overlay).
- [ ] Lange Karte: Brille zeigt „S1/2“, ←→ blättert.

## F3 Brille
- [ ] Suche zeigt nur vollständige Paare.
- [ ] Gespeichertes Paar verbindet sich nach App-Neustart.
- [ ] Gleiche Karte zweimal → keine zweite Übertragung (Log).
- [ ] Text-Modus zeigt die Karte als Text.

## F4 Bedienung
- [ ] ↑↓ halten wiederholt.
- [ ] Handy-Tasten und Tippen in die Vorschau steuern wie der Controller.
- [ ] Einstellungen → Controller-Belegung „A/B getauscht“ wirkt.

## F5 Sprechen
- [ ] Aufnahme < 0,5 s → „Zu kurz“, nichts hochgeladen.
- [ ] Nach 25 s „gleich Ende“, nach 30 s Ende.
- [ ] Ohne Brille: Handy-Mikrofon nimmt auf und lädt hoch.
- [ ] `stt = none`: Hinweis statt Aufnahme.

## F6 Komfort
- [ ] Text senden erzeugt eine Antwortkarte.
- [ ] Ruhemodus: Brille dunkel, A beendet ihn, gesammelte Karten sichtbar.
- [ ] Benachrichtigung zeigt Server- und Brillenzustand.
- [ ] Mit aktivierter Akku-Optimierung über Nacht: Dienst läuft noch? ja / nein
