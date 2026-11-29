# Offene Fragen

Format: Frage · Annahme bis zur Klärung · Status

- Lizenz dieses Repos? · MIT (Entscheidung des Eigentümers 2026-11-29). Fremde Teile behalten ihre Lizenz, die App zeigt alle Lizenzen an · erledigt
- Polarität im BMP: Welcher Palettenindex leuchtet auf der G1? · Leuchtend = Index 0 (Bit 0), Palette 0 = weiß, 1 = schwarz, abgeleitet aus den Demo-Bildern `image_1.bmp`/`image_2.bmp`. Umschaltbar über `G1Bmp.encode(inkIsLit)` · offen, Spike Punkt 2
- Dürfen links und rechts parallel übertragen werden? · Ja, wie die EvenDemoApp (ADR-004) · offen, Spike Punkt 2
- Bleibt das Bild stehen, und wie verschwindet es wieder (Ruhemodus)? · Bild bleibt bis zum nächsten Befehl; Ruhemodus sendet \`0x18\` (Anzeige verlassen) an beide Bügel · offen, Spike Punkt 2
- Wie liest man den Akkustand der Brille aus? · Der Befehl ist in der Demo nicht beschrieben; die App zeigt keinen Akku · offen
- Stimmt der Kotlin-Renderer im Profil 400×240 pixelgenau mit `server/web/render.js` überein? · Nein, nur im Aufbau. Die Goldens unter `app/src/test/resources/golden` sind Regressions-Goldens des Kotlin-Renderers. Für einen echten Abgleich müsste der Server Referenzbilder (PBM) aus `render.js` erzeugen (siehe server-wuensche.md) · offen
- Seitenaufteilung im Profil 576×136 (90 px Inhalt je Seite, ←→ zuerst Seiten, dann Karten) passt zur Bedienung? · ja, ADR-005 · offen, Rundlauf Schritt 2–4
- Liefert der Xbox-Controller das Steuerkreuz als Tasten (`KEYCODE_DPAD_*`) oder als Achsen (`AXIS_HAT_X/Y`)? · Beides wird verarbeitet, doppelte Ereignisse werden entprellt · offen, Spike Punkt 5
- Kommen Controller-Ereignisse bei gesperrtem Bildschirm an? · Nur mit App im Vordergrund (ADR-003); die App hält den Bildschirm an und läuft über dem Sperrbildschirm · offen, Spike Punkt 5
- LC3-Frames am Gerät: 10 ms, 16 kHz, 20 Byte? Was steht in den 200 Byte eines `0xF1`-Pakets genau? · 10 Frames à 20 Byte je Paket, wie die Demo · offen, Spike Punkt 4
- Verhalten, wenn die offizielle Even-App verbunden ist · Verbindung scheitert oder ist instabil; Hinweis in der App, sie zu beenden · offen, Spike Punkt 1
- Antwortet die Brille auf `0x16` (CRC) mit Erfolg oder Fehler, und muss danach etwas erneut gesendet werden? · Antwort `0x16 0xC9` = ok, sonst ein neuer Versuch bei der nächsten Änderung · offen, Spike Punkt 2
- TouchBar: Kommen Tipp links/rechts als `0xF5 0x01` mit Seite aus dem Bügel? · Ja, die Seite ergibt sich aus dem Bügel, der das Ereignis schickt · offen, Rundlauf Schritt 5
