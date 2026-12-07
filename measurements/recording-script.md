# Recording script — WER corpus

Read each line **exactly as written**, at a natural pace, in one take. Do not correct the model or
improvise; the reference in `manifest.csv` is the ground truth, including the punctuation.

## Before you start

- Quiet room, phone 20–30 cm from the mouth, held like you would dictate.
- Record through the app's own recorder (16 kHz mono), or any recorder that can export 16 kHz WAV.
  Keep the same setup for every take — the comparison is only fair if the conditions match.
- One file per line, named after the `file` column: `measurements/audio/ro-cmd-01.wav`.
- If a take is botched (cough, notification, misread), redo it. Keep the best take.
- Never edit the reference to match what the model heard. That destroys the measurement.
- Audio stays out of git (`measurements/audio/` is ignored): it is your voice and it is large.

## How the benchmark uses this

The instrumented benchmark transcribes each file with the engine under test and computes WER against
the `reference` column after normalising case, punctuation and whitespace. It measures the **raw
engine output**; the rule-based clean-up and the spoken-punctuation commands are verified separately
by unit tests, so that formatter bugs do not count as model errors.

The first honest number to get is Romanian. If Whisper tiny is unusable there, the policy's
"cloud-preferred language" branch stops being a hunch and becomes the point.

## Romanian — 10 short commands

1. Deschide notițele.
2. Trimite mesajul către Ana.
3. Adaugă un memento pentru mâine la ora cinci.
4. Caută rețete cu pui și orez.
5. Sună-o pe mama.
6. Pornește cronometrul pentru zece minute.
7. Notează că trebuie să cumpăr lapte.
8. Șterge ultimul rând.
9. Pune o virgulă aici.
10. Fă o linie nouă și scrie concluzia.

## Romanian — 10 notes

1. La ședința de luni am decis să mutăm lansarea pe cincisprezece ianuarie. Andrei se ocupă de testele pe telefon, iar Maria pregătește prezentarea pentru client.
2. Cumpără două kilograme de roșii, o pâine integrală, iaurt grecesc, cafea și șase ouă. Dacă găsești avocado, ia două.
3. Vineri plecăm spre Brașov la ora șapte dimineața. Trebuie să punem în rezervare parcarea pentru două nopți și să întrebăm dacă micul dejun este inclus.
4. Când apăs butonul de înregistrare fără permisiune, aplicația ar trebui să afișeze un dialog, nu să se închidă. Pe Pixel se întâmplă doar prima dată după instalare.
5. Bună ziua, vă trimit versiunea actualizată a documentului. Am modificat secțiunea despre costuri și am adăugat un tabel cu termenele. Aștept comentariile dumneavoastră până joi.
6. Ideea pentru aplicație este să transcrie pe telefon, să păstreze un draft instant și să trimită audio la un model mare doar când telefonul este pe Wi-Fi și la încărcare.
7. Călești ceapa în ulei până devine transparentă, adaugi morcovul ras și lași trei minute. Pui bulionul, condimentele și apa, apoi fierbi la foc mic douăzeci de minute.
8. Pentru examen trebuie să repet capitolul despre ciclul de viață al activității, diferența dintre ViewModel și SavedStateHandle și modul în care WorkManager supraviețuiește la reboot.
9. Astăzi am reușit să termin partea de inferență locală. A mers repede, dar modelul greșește numele proprii. Mâine vreau să măsor cât de bine se descurcă pe română.
10. Pentru mâine: trimit raportul, verific pull request-ul, sun la service pentru mașină și cumpăr baterii pentru microfon.

## English — 5 optional notes

These are a sanity baseline for the same multilingual model, not the main measurement. Skip them if
time is short; Romanian comes first.

1. Schedule a meeting with the team on Thursday at three and send the agenda beforehand.
2. The build failed because the Room schema changed without a migration; add a version bump and a test.
3. Remind me to buy coffee filters and oat milk on the way home.
4. In the demo, start with the offline case, then show the cloud refinement when the phone joins Wi-Fi.
5. We measured zero point zero eight real-time factor for the tiny model on the emulator, but we still need numbers from the phone.
