# Kontext 6: Audio, LC3 und Voxtral

## Die Kette

```text
Brille rechts ──BLE 0xF1 (LC3, 10-ms-Frames)──▶ App: Reihenfolge prüfen, Lücken auffüllen
   ──liblc3 (JNI)──▶ PCM s16le, mono, 16 kHz ──Stücke ≤ 64 KB──▶ PUT /rec/{id}/chunk/{n}
   ──POST /rec/{id}/done {"rate":16000,"chunks":k,"format":"s16le"}──▶ Server baut WAV
   ──▶ Voxtral (Mistral-API, Modell voxtral-mini-transcribe-*) ──▶ Text ──▶ Concierge ──▶ Karte über /events
```

## Warum die Umwandlung auf dem Handy?

Die Brille liefert **LC3** (Low Complexity Communication Codec, Bluetooth LE Audio). Voxtral und der Server erwarten gewöhnliches PCM bzw. WAV. Der Server kann heute nur PCM entgegennehmen (`format: s16le`, oder 8 Bit beim Playdate). Die Demo zeigt bereits, wie man LC3 auf Android mit `liblc3` per JNI dekodiert. Das übernimmst du. So bleibt der Server unverändert.

## LC3-Parameter (aus der Demo, im Spike bestätigen)

| Parameter | Wert |
| --- | --- |
| Abtastrate | 16 000 Hz |
| Frame-Dauer | 10 ms → 160 Samples je Frame |
| Kodierte Frame-Größe | 20 Byte (≈ 16 kbit/s) |
| Kanäle | 1 |
| Ausgabe | PCM 16 Bit signed little endian (`LC3_PCM_FORMAT_S16`) |

Ein `0xF1`-Paket kann mehrere Frames enthalten. Teile die Nutzdaten in 20-Byte-Frames und dekodiere jeden einzeln. Die Demo hält einen Decoder je Aufnahme. Erzeuge ihn einmal je Aufnahme statt je Paket.

## Reihenfolge und Lücken

- `seq` läuft 0–255 und springt dann auf 0. Fehlende Nummern bedeuten verlorene Pakete.
- Für verlorene Frames `lc3_decode` mit `NULL`-Daten aufrufen. Dann füllt liblc3 die Lücke mit Packet Loss Concealment statt mit Stille oder Knacken.
- Doppelte `seq` verwerfen.
- Zahl der verlorenen Pakete je Aufnahme loggen (ohne Inhalt) und im Spike auswerten.

## Upload

- Ablauf und Endpunkte: [02-geraete-api.md](02-geraete-api.md), Abschnitt „Aufnahme senden“.
- Während der Aufnahme schon Stücke hochladen ist erlaubt. Dann kommt die Antwort schneller. `done` erst nach dem letzten Stück.
- Die PCM-Datei lokal (App-Speicher) halten, bis `done` mit `200` beantwortet ist. Danach löschen.
- Aufnahmen unter 0,5 s verwerfen (versehentlich gedrückt), mit kurzem Hinweis auf der Brille.

## Voxtral auf dem Server

- Der Server ruft `https://api.mistral.ai/v1/audio/transcriptions` auf (Modell laut Code `voxtral-mini-transcribe-3`), mit einer WAV-Datei aus deinen PCM-Daten.
- Voraussetzung auf dem Server: `PDC_STT=voxtral` und `MISTRAL_API_KEY`. `GET /health` meldet `"stt":"voxtral"`. Steht dort `"none"`, ist Spracherkennung aus: Zeige das in der App und auf der Brille an und biete keine Aufnahme an.
- Audio verlässt den Server nur bei diesem Anbieter. Die App selbst spricht nie mit Mistral.

## Rückfall: Handy-Mikrofon

- `AudioRecord` mit `MIC` bzw. `VOICE_RECOGNITION`, 16 000 Hz, mono, `ENCODING_PCM_16BIT`. Dasselbe Upload-Format.
- Berechtigung `RECORD_AUDIO`. Foreground-Service-Typ `microphone` nur während der Aufnahme.

## Prüfpunkte im Spike

1. Probeaufnahme von der Brille: Frames zählen, Frame-Größe bestätigen, verlorene Pakete zählen.
2. Dekodiert als WAV speichern und anhören (Pegel, Rauschen, Verzerrung).
3. Dieselbe WAV über `curl` an `/rec` schicken und den erkannten Text in der Antwortkarte prüfen.
4. Vergleich mit dem Handy-Mikrofon für denselben Satz.
5. Ergebnis und Entscheidung (z. B. Verstärkung, Hochpass) in `docs/spike.md`.
