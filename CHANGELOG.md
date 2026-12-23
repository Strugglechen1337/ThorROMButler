# Changelog

All notable user-facing changes are documented here.

## 1.11.0

### Deutsch

- Ganzer Durchlauf rückgängig: Im Log steht über jedem Durchlauf mit mehreren
  ROMs ein Knopf, der alle auf einmal zurücknimmt. Das Log behält den letzten
  Durchlauf dafür vollständig, auch bei mehr als 500 Einträgen.
- Dreamcast: Spiele, deren Hauptdatei nur `disc.gdi` heißt, bekommen einen Ordner
  mit dem Namen des Archivs oder des Download-Ordners. Bisher landeten alle in
  `dreamcast/disc` und blockierten sich gegenseitig.
- Mehrere gleichnamige Dateien in einem Archiv, etwa `Disc 1/disc.gdi` und
  `Disc 2/disc.gdi`, werden alle einsortiert. Bisher ging eine davon verloren,
  und das Archiv galt trotzdem als erledigt.
- „Rückgängig“ holt das Archiv aus dem Papierkorb zurück. Bisher blieb es dort
  und wurde nach sieben Tagen gelöscht.
- Der Papierkorb wird auch in Unterordnern des Download-Ordners nach sieben Tagen
  geleert.
- Ein begonnenes „Rückgängig“ läuft zu Ende, auch wenn du das Log verlässt.
- Gamepad: Das Steuerkreuz erreicht jetzt auch die Einträge im Log.

### English

- Undo a whole run: above every run with several ROMs, the log has a button that
  reverts all of them at once. The log keeps the latest run complete for this,
  even beyond 500 entries.
- Dreamcast: games whose main file is just called `disc.gdi` get a folder named
  after the archive or the download folder. Until now they all ended up in
  `dreamcast/disc` and blocked each other.
- Several files with the same name in one archive, such as `Disc 1/disc.gdi` and
  `Disc 2/disc.gdi`, are all sorted. Until now one of them was dropped, and the
  archive still counted as done.
- Undo brings the archive back from the trash. Until now it stayed there and was
  deleted after seven days.
- The trash is also emptied after seven days in subfolders of the download folder.
- An undo that has started is finished even if you leave the log.
- Gamepad: the D-pad now reaches the entries in the log as well.

## 1.10.3

### Deutsch

- Arcade-ZIPs mit `.bin`-Chips werden als Ganzes angeboten statt in einzelne
  Dateien zerlegt.
- Bibliotheks-Doktor: `.cue` und `.bin` zählen als ein Spiel, Disc 1 und Disc 2
  gelten nicht mehr als Varianten, und fehlende Spuren in `.gdi`-Dateien werden
  gemeldet.
- Die Sicherung gilt als veraltet, sobald ein Spiel darin fehlt, auch wenn die
  Datei ein altes Datum hat.
- Geteilte Dateien erscheinen sofort in der Liste und werden beim Drehen des
  Geräts nicht noch einmal kopiert.
- Hat Android die App im Hintergrund beendet, öffnet sich keine leere Zuordnung
  mehr, sondern wieder die Archivliste.
- Einsortieren bleibt auch in Ordnern mit tausenden Spielen schnell.
- Unveränderte Archive werden nicht bei jeder Rückkehr neu analysiert. „Neu
  scannen“ liest weiterhin alles neu.
- Gamepad: Das Steuerkreuz erreicht die Liste zwischen Kopf- und Fußleiste, und
  ein heller Rahmen zeigt den Fokus auf Schaltflächen.
- Die Fußleiste der Zuordnung ist im Querformat nur noch eine Zeile hoch.
- Das Log wird erst nach einer Rückfrage geleert.
- Log und Fehlermeldungen erscheinen in der Sprache der App.

### English

- Arcade ZIPs with `.bin` chips are offered as a whole instead of being split
  into single files.
- Library doctor: `.cue` and `.bin` count as one game, disc 1 and disc 2 are no
  longer variants, and missing tracks in `.gdi` files are reported.
- The backup counts as outdated as soon as a game is missing in it, even if the
  file has an old date.
- Shared files show up in the list right away and are not copied again when the
  device is rotated.
- If Android stopped the app in the background, it returns to the archive list
  instead of an empty review.
- Sorting stays fast in folders with thousands of games.
- Unchanged archives are not analyzed again on every return. "Rescan" still
  reads everything again.
- Gamepad: the D-pad reaches the list between the top and bottom bar, and a
  bright frame shows the focus on buttons.
- The bottom bar of the review is only one line high in landscape.
- Clearing the log asks for confirmation first.
- Log and error messages appear in the language of the app.

## 1.10.2

### Deutsch

- Dreamcast-Spiele im GDI-Format werden als eine Einheit einsortiert, inklusive
  der `.raw`-Spuren, die bisher fehlten.
- Duplikate aufräumen lässt Spuren aus `.gdi`-Dateien sowie die `.gdi`- und
  `.cue`-Dateien selbst liegen. Fehlt die Datei, die bleiben soll, wird die
  Gruppe nicht angefasst.
- Papierkorb: Die 7 Tage zählen ab dem Wegwerfen statt ab dem Dateidatum, und
  gleichnamige Archive überschreiben sich nicht mehr.
- Rückgängig: Verschobene Dateien kommen alle zurück oder keine, und der
  Vorgang lässt sich wiederholen. Beim Entpacken wird auch die Archivgröße
  geprüft.
- Abbrechen stoppt mitten in einer Datei und räumt sie weg. Bereits fertige
  Spiele bleiben im Log und lassen sich rückgängig machen.

### English

- Dreamcast games in GDI format are sorted as one unit, including the `.raw`
  tracks that were previously left out.
- Duplicate cleanup leaves tracks listed in `.gdi` files alone, as well as the
  `.gdi` and `.cue` files themselves. If the file to keep is gone, the group is
  not touched.
- Trash: the 7 days count from trashing instead of the file date, and archives
  with equal names no longer replace each other.
- Undo: moved files either all return or none do, and undo can be repeated.
  Undoing an extraction also checks the archive size.
- Cancel stops in the middle of a file and removes it. Games already finished
  stay in the log and can be undone.

## 1.10.1

### Deutsch

- Bibliotheks-Doktor: BIOS-, DAT- und Sicherungs-Bereitschaft in einer
  gemeinsamen Karte, Aktions-Buttons rechts.
- Scan-Screen: kompakterer Hauptbutton mit Abstand zur Gestenleiste.
- Einstellungs-Screen intern in Karten-Bausteine aufgeteilt, neue
  Performance-Tests für 10.000 ROMs.

### English

- Library Doctor: BIOS, DAT, and backup readiness in one shared card, action
  buttons on the right.
- Scan screen: more compact main button that clears the gesture bar.
- Settings screen split into card components internally, new performance
  tests for 10,000 ROMs.

## 1.10.0

### Deutsch

- Bibliotheks-Doktor: bytegleiche Duplikate werden gruppiert aufgelistet; pro
  Gruppe bestimmst du, welche Kopie bleibt. Die übrigen Kopien wandern nach
  `.thor_duplicates/` im ROM-Ordner (nichts wird gelöscht).
- Geänderte Dateien und von `.m3u`/`.cue` referenzierte Dateien werden beim
  Wegräumen übersprungen.
- Statusleisten-Icons auch im Hell-Modus lesbar, untere Leiste im
  Zuordnungs-Screen mit voller Breite, gedimmte übersprungene Karten,
  besserer Kontrast im Doktor.
- Scan-Screen zeigt „x sicher · y zu prüfen“.

### English

- Library Doctor: byte-identical duplicates are listed in groups; per group
  you choose which copy stays. The other copies move to `.thor_duplicates/`
  inside the ROM folder (nothing is deleted).
- Changed files and files referenced by `.m3u`/`.cue` are skipped during
  cleanup.
- Status bar icons readable in light mode, full-width bottom bar on the
  assignment screen, dimmed skipped cards, better contrast in the Doctor.
- The scan screen shows "x certain · y to review".

## 1.9.7

### Deutsch

- Schnellerer Abschluss nach dem Einsortieren großer Mengen: Gelerntes wird
  gebündelt gespeichert statt pro ROM.
- Das Aktions-Log wird nur noch gelegentlich neu geschrieben.
- Neuer Konsistenztest für Version, Changelog, Release-Notizen und Was-ist-neu.

### English

- Faster finish after sorting large collections: learning is saved in one
  batch instead of per ROM.
- The action log is only compacted occasionally.
- New consistency test for version, changelog, release notes, and what's new.

## 1.9.6

### Deutsch

- Acht neue Systeme: MSX, ColecoVision, Vectrex, Pokémon Mini, PICO-8,
  ZX Spectrum, Amstrad CPC, Game & Watch.
- Kurze Ordnernamen (FC, SFC, MD, PS, FBA, cps, WSWAN, G&W …) dienen als
  Hinweis für ROMs und Archive; Vorschläge bleiben bestätigungspflichtig.
- Arcade-/Neo-Geo-ZIPs in passenden Ordnern erhalten einen Vorschlag.
- PS1-EBOOT.PBP wird über den Ordnerhinweis zugeordnet.
- Was-ist-neu-Dialog zeigt wieder die aktuellen Hinweise.
- Farbverlauf im Review-Screen.

### English

- Eight new systems: MSX, ColecoVision, Vectrex, Pokémon Mini, PICO-8,
  ZX Spectrum, Amstrad CPC, Game & Watch.
- Short folder names (FC, SFC, MD, PS, FBA, cps, WSWAN, G&W …) act as a hint
  for ROMs and archives; suggestions still require confirmation.
- Arcade / Neo Geo ZIPs in matching folders get a suggestion.
- PS1 EBOOT.PBP is matched through the folder hint.
- The "what's new" dialog shows the current notes again.
- Color gradient on the review screen.

## 1.9.5

### Deutsch

- Kein Einfrieren mehr bei der Zuordnung großer Sammlungen: Zuordnung in
  Paketen, Ordnerprüfung nur einmal pro System.
- „Alle übernehmen“ und „Fehlende Ordner anlegen“ deutlich schneller.
- Fehlender ROM-Basisordner führt nicht mehr zum Absturz.

### English

- No more freezing when assigning large collections: batched assignment,
  one folder check per system.
- "Accept all" and "Create missing folders" are much faster.
- A missing ROM base folder no longer crashes the app.

## 1.9.4

### Deutsch

- Scan-Fehler zeigen eine Fehlerkarte mit „Erneut versuchen“ statt Absturz.
- Nicht lesbare `.cue`-/`.m3u`-Dateien brechen den Scan nicht mehr ab.
- Beschädigtes Log oder volles Laufwerk führt nicht mehr zum Absturz.
- Sanfter Farbverlauf im Scan-Screen.

### English

- Scan errors show an error card with "Try again" instead of crashing.
- Unreadable `.cue`/`.m3u` files no longer abort the scan.
- A corrupt log or a full disk no longer causes a crash.
- Soft color gradient on the scan screen.

## 1.9.3

### Deutsch

- Archiv-Analyse mit niedriger Priorität: die Oberfläche bleibt auch bei
  tausenden Archiven bedienbar.
- Immer nur ein 7z/LZMA2-Archiv gleichzeitig (weniger Speicherdruck).
- Fortschrittsbalken „Analyse läuft … x / y“ oben in der Liste.
- Zwei neue Farbthemes: Ragnarök und Aurora.

### English

- Archive analysis runs at low priority: the UI stays usable even with
  thousands of archives.
- Only one 7z/LZMA2 archive is analyzed at a time (less memory pressure).
- Progress bar "Analysis running … x / y" at the top of the list.
- Two new color themes: Ragnarök and Aurora.

## 1.9.2

### Deutsch

- Kein Einfrieren mehr beim Analysieren sehr großer ROM-Sammlungen: Ergebnisse
  werden gebündelt angezeigt, Platzierungsanimationen auf den Karten entfallen.
- Fortschrittsanzeige „Analyse läuft … x / y“ im Review-Button.
- Archive, ROMs, Patches und BIOS-Dateien werden parallel gesucht.
- Hängende Archiv-Analysen werden nach dem Zeitlimit tatsächlich unterbrochen.

### English

- No more freezing while analyzing very large ROM collections: results are
  shown in batches and per-card placement animations were removed.
- Progress display "Analysis running … x / y" on the review button.
- Archives, loose ROMs, patches and BIOS files are searched in parallel.
- Hanging archive analyses are actually interrupted after the time limit.

## 1.9.1

### Deutsch

- Einsortierungen führen jetzt ein kleines Transaktionsjournal. Wird die App
  oder ihr Prozess während einer großen Extraktion unerwartet beendet, werden
  unvollständige Archivdaten vor dem nächsten Versuch sofort erkannt und
  entfernt, statt bis zu 24 Stunden versteckten Speicher zu belegen.
- Bei einer im kritischen Moment bereits temporär verschobenen losen ROM kann
  die Quelle anhand des Journals sicher an ihren ursprünglichen Ort
  zurückgebracht werden. Unterbrochene Kopien behalten weiterhin ihre Quelle.
- Emulator-Belastungstest mit 4.641 Funden, beschädigten Archiven, RAR5,
  wiederholten Scans, App-Wechseln und Drehungen sowie einer vollständig
  gestreamten 3-GB-ZIP-Extraktion. Die Speicherplatzsperre bei zu wenig freiem
  Platz und die Wiederholung nach hartem Prozessabbruch wurden ebenfalls
  geprüft.

### English

- Sorting operations now keep a small transaction journal. If the app or its
  process is interrupted during a large extraction, incomplete archive data is
  detected and removed before the next attempt instead of occupying hidden
  storage for up to 24 hours.
- If a loose ROM had already been staged during the critical interruption
  window, the journal can safely restore it to its original location.
  Interrupted copies continue to preserve their source.
- Emulator stress test with 4,641 findings, damaged archives, RAR5, repeated
  scans, app switching and rotations, plus a fully streamed 3 GB ZIP
  extraction. Low-space blocking and retry after a hard process interruption
  were verified as well.

## 1.9.0

### Deutsch

- Neuer Sammlungs-Assistent: Erfolgreich einsortierte, ausdrücklich manuelle
  Systementscheidungen werden als kleine Endungs-/Systemstatistik nur lokal auf
  dem Gerät gespeichert. Abgebrochene oder fehlgeschlagene Vorgänge werden
  nicht gelernt.
- Spätere unbekannte Dateien können dadurch einen klar gekennzeichneten
  „Gelernten Vorschlag" erhalten. Er bleibt `WAHRSCHEINLICH`, wird nie
  automatisch ausgewählt und muss weiterhin bestätigt werden. Bei
  widersprüchlichen gleich starken Erfahrungen wird absichtlich nichts
  vorgeschlagen.
- Das Lernen lässt sich in den Einstellungen abschalten; der gesamte lokale
  Lernstand kann separat gelöscht werden. Einstellungs-Export und -Import
  sichern die validierten, auf 256 Beziehungen begrenzten Lerndaten mit.
- Der Bibliotheks-Doktor empfiehlt bei gleichnamigen Varianten unverbindlich
  eine Version anhand von Gerätesprache, Region, bekannten Bad-Dump-Markern und
  Revision. Gründe stehen in der Detailansicht und im zweisprachigen Bericht;
  bei Gleichstand gibt es keine willkürliche Empfehlung.
- Der Assistent verschiebt weiterhin nichts ohne Bestätigung und löscht keine
  vermeintlich schlechtere Variante.

### English

- New collection assistant: successfully processed, explicitly manual system
  choices are stored as a small extension/system statistic only on the device.
  Cancelled or failed operations are never learned.
- Later unknown files may receive a clearly labelled "Learned suggestion".
  It remains `PROBABLE`, is never selected automatically, and still requires
  confirmation. Equally strong conflicting experience deliberately produces
  no suggestion.
- Learning can be disabled in Settings and all local learning can be cleared
  separately. Settings export/import includes the validated learning data,
  bounded to 256 relationships.
- For same-title variants, Library Doctor can recommend one version based on
  device language, region, known bad-dump markers, and revision. Reasons are
  included in details and the bilingual report; ties produce no arbitrary
  recommendation.
- The assistant still moves nothing without confirmation and never deletes a
  supposedly inferior variant.

## 1.8.0

### Deutsch

- Neuer Bibliotheks-Doktor als eigener Bildschirm: Ein Lauf bündelt
  Sammlungsstatistik, falsch einsortierte ROMs, Varianten, BIOS-/DAT-Status
  und Sicherungsbereitschaft in einer ruhigen, handlungsorientierten Ansicht.
- `.m3u`-Playlists und `.cue`-Dateien werden auf leere, unlesbare oder fehlende
  Verweise geprüft. Relative Unterordner, Kommentare, URLs sowie zitierte und
  einfache CUE-Dateinamen werden korrekt behandelt.
- Gepackte Arcade- und Neo-Geo-ZIPs werden über ihr Verzeichnis geprüft, ohne
  Inhalte zu entpacken. Diese Sets zählen jetzt außerdem korrekt in Statistik
  und SHA-256-Duplikatprüfung.
- Befunde bieten Details und können für den aktuellen Lauf ausgeblendet
  werden. Eindeutige Fehlzuordnungen gehen in die bestehende Review-Reparatur;
  eine fällige konfigurierte ROM-Sicherung lässt sich direkt starten.
- Der zweisprachige Markdown-Gesundheitsbericht enthält alle Befunde und auf
  Wunsch die Ergebnisse der separaten SHA-256-Tiefenprüfung. Die App löscht
  weiterhin nichts automatisch und erfindet keine fehlenden Disc-Dateien.

### English

- New dedicated Library Doctor screen: one run combines collection statistics,
  misplaced ROMs, variants, BIOS/DAT status, and backup readiness in a calm,
  action-oriented view.
- `.m3u` playlists and `.cue` sheets are checked for empty, unreadable, or
  missing references. Relative subfolders, comments, URLs, and both quoted and
  simple CUE file names are handled correctly.
- Packed Arcade and Neo Geo ZIPs are checked through their directory without
  extracting content. These sets are now also counted correctly in statistics
  and the SHA-256 duplicate scan.
- Findings provide details and can be hidden for the current run. Certain
  misplacements open the existing review repair; a due configured ROM backup
  can be started directly.
- The bilingual Markdown health report includes every finding and optionally
  the separate SHA-256 deep-scan results. The app still deletes nothing
  automatically and never invents missing disc files.

## 1.7.3

### Deutsch

- Aufräumarbeiten nach einem Code-Review: Beim „Rückgängig" eines
  Multi-Disc-Spiels wird jetzt auch die automatisch erzeugte
  `.m3u`-Playlist entfernt, statt als Leiche zurückzubleiben.
- Per „Teilen → Thor ROM Butler" gesendete Dateien mit gleichem Namen wie
  eine vorhandene Datei bekommen jetzt ein `(1)`-Suffix, statt still
  verworfen zu werden.
- Abgebrochene Archiv-Analysen (z. B. beim erneuten Scannen) werden früher
  gestoppt und laufen nicht mehr unnötig im Hintergrund weiter.

### English

- Cleanup after a code review: undoing a multi-disc game now also removes
  the auto-generated `.m3u` playlist instead of leaving it dangling.
- Files sent via "Share → Thor ROM Butler" that share a name with an
  existing file now get a `(1)` suffix instead of being silently dropped.
- Cancelled archive analyses (e.g. on rescan) are stopped sooner and no
  longer keep churning in the background.

## 1.7.2

### Deutsch

- Fehler behoben, durch den der goldene „einsortiert!"-Blitz nach dem
  Einsortieren hängen blieb und sich nicht wegtippen ließ — die App musste
  geschlossen werden. Der Erfolgs-Moment verschwindet jetzt von selbst und
  lässt sich zusätzlich durch Antippen sofort schließen.
- Absturz bei großen Ordnern behoben: Ein Archiv, dessen Analyse den
  Arbeitsspeicher sprengt (sehr große 7z/LZMA2-Kompression), wird jetzt
  sauber als fehlgeschlagen angezeigt, statt die ganze App zu beenden. Ein
  einzelnes problematisches Archiv bleibt eine Fehlerkarte — der Rest des
  Scans läuft weiter.

### English

- Fixed a bug where the golden "sorted in!" bolt froze after sorting and
  couldn't be tapped away — the app had to be closed. The success moment
  now dismisses itself and can also be tapped to close instantly.
- Fixed a crash on large folders: an archive whose analysis exhausts memory
  (very large 7z/LZMA2 compression) is now cleanly reported as failed
  instead of taking down the whole app. A single problematic archive stays
  one error card — the rest of the scan continues.

## 1.7.1

### Deutsch

- Der BIOS-Ordner schlägt sich jetzt selbst vor: Die App durchsucht die
  üblichen Orte (BIOS/-Ordner auf allen Speichern, RetroArch/system,
  bios/ neben dem ROM-Ordner) und bevorzugt Ordner, die bereits bekannte
  BIOS-Dateien enthalten. Ein Tipp auf „Übernehmen" genügt; existiert noch
  nichts, wird ein BIOS-Ordner neben dem ROM-Ordner angelegt.
- Core-Konventionen automatisch: Dreamcast-BIOS (dc_boot/dc_flash/naomi)
  landet ab jetzt im Unterordner dc/, wie Flycast es erwartet.

### English

- The BIOS folder now suggests itself: the app checks the usual places
  (BIOS/ folders on all volumes, RetroArch/system, bios/ next to the ROM
  folder) and prefers folders that already contain known BIOS files. One
  tap on "Apply" is enough; if nothing exists yet, a BIOS folder is
  created next to the ROM folder.
- Core conventions handled automatically: Dreamcast BIOS
  (dc_boot/dc_flash/naomi) now lands in the dc/ subfolder as expected by
  Flycast.

## 1.7.0

### Deutsch

- BIOS-Einsortierung: Erkannte BIOS-/Firmware-Dateien (PS1 scph*, GBA/NDS,
  Dreamcast, Kickstart, syscard, …) bekommen im Scan eine eigene Karte und
  wandern mit einem Tipp in einen frei wählbaren BIOS-Ordner (z. B. den
  System-Ordner des Emulators).
- Nichts wird überschrieben (Namenskollisionen bekommen ein `(1)`-Suffix),
  der Lauf steht als eine Aktion im Log und lässt sich rückgängig machen.
- Neuer optionaler BIOS-Ordner in den Einstellungen neben dem DAT-Ordner.

### English

- BIOS sorting: detected BIOS/firmware files (PS1 scph*, GBA/NDS,
  Dreamcast, Kickstart, syscard, …) get their own card in the scan and
  move to a freely chosen BIOS folder with one tap (e.g. your emulator's
  system folder).
- Nothing is overwritten (name collisions get a `(1)` suffix), the run is
  logged as one action and can be undone.
- New optional BIOS folder in Settings next to the DAT folder.

## 1.6.0

### Deutsch

- Design-Release: neue Display-Schrift (Chakra Petch, SIL OFL) für alle
  Überschriften, modernisierte Formen-Skala mit großzügigeren Eckenradien.
- Einstellungen entrümpelt: lange Erklärtexte sind hinter ⓘ-Icons
  einklappbar — jede Karte ist auf einen Blick erfassbar, alle Details
  bleiben einen Tipp entfernt.
- Federnde Animationen: Screen-Übergänge gleiten mit Spring-Physik, der
  Gamepad-Fokus poppt sanft, und nach einem fehlerfreien Einsortieren
  erscheint ein goldener Blitz-Moment („N ROMs einsortiert!").
- Scan-Screen: pulsierender Blitz während des Scans und ein schwebendes
  Blitz-Badge im „Alles aufgeräumt"-Zustand.

### English

- Design release: new display font (Chakra Petch, SIL OFL) for all
  headlines, modernized shape scale with more generous corner radii.
- Decluttered settings: long explanations collapse behind ⓘ icons —
  every card is scannable at a glance, all details stay one tap away.
- Springy animations: screen transitions glide with spring physics, the
  gamepad focus pops gently, and a golden bolt moment ("N ROMs sorted
  in!") celebrates a clean sorting run.
- Scan screen: pulsing bolt while scanning and a floating bolt badge in
  the all-tidied-up state.

## 1.5.0

### Deutsch

- Neue ROM-Sicherung: Das komplette ROM-Verzeichnis mit allen Systemen wird
  als 1:1-Ordnerspiegel in ein frei wählbares Ziel gesichert (SD-Karte, USB,
  beliebiger Ordner). Folgeläufe sind inkrementell und kopieren nur Neues.
- Wiederherstellung eingebaut: Fehlende Dateien werden aus der Sicherung
  zurückkopiert — vorhandene Dateien in der Bibliothek werden dabei nie
  überschrieben.
- Läuft als Foreground-Service mit Fortschritts-Benachrichtigung und
  Abbrechen; ein Abbruch behält bereits kopierte Dateien (nächster Lauf
  setzt inkrementell fort). Speicherplatz wird vorab geprüft.
- Ein Manifest an der Sicherung zeigt Datum, Dateizahl und Größe der
  letzten Sicherung direkt in den Einstellungen.

### English

- New ROM library backup: the complete ROM folder with all systems is
  mirrored 1:1 into a target of your choice (SD card, USB, any folder).
  Follow-up runs are incremental and only copy what is new.
- Restore built in: missing files are copied back from the backup — files
  already in the library are never overwritten.
- Runs as a foreground service with progress notification and cancel;
  cancelling keeps completed files (the next run continues incrementally).
  Free space is checked upfront.
- A manifest at the backup shows date, file count, and size of the last
  backup right in Settings.

## 1.4.2

### Deutsch

- GameCube- und Wii-Abbilder im CISO-Format werden jetzt anhand ihres
  Container- und Disc-Headers automatisch dem richtigen System zugeordnet.
- Die Erkennung arbeitet direkt auf dem Dateianfang und funktioniert daher
  auch für CISO-Dateien innerhalb von ZIP-, 7z- und RAR4-Archiven, ohne das
  komplette Spiel vorab in den Arbeitsspeicher zu laden.
- Fehlt eine gültige GameCube- oder Wii-Kennung, bleibt die Zuordnung wie
  vorgesehen `UNKNOWN`; die App entscheidet in diesem Fall nicht eigenmächtig.

### English

- GameCube and Wii images in CISO format are now assigned automatically by
  inspecting both the container and embedded disc headers.
- Detection reads only the file prefix, so it also works for CISO files inside
  ZIP, 7z, and RAR4 archives without loading the complete game into memory.
- If no valid GameCube or Wii marker is present, assignment remains `UNKNOWN`;
  the app still leaves the decision to the user.

## 1.4.1

### Deutsch

- Fehler behoben, durch den ein lesbares Archiv ohne automatisch erkannte
  ROM-Endung nach manueller Systemwahl als komplette Datei in den ROM-Ordner
  verschoben wurde. Betroffen waren insbesondere 7z-Archive mit unbekannten
  oder eigenen Dateiendungen.
- Der Analyzer behält solche internen Dateien jetzt für die manuelle Zuordnung
  als entpackbare Archiveinträge bei. 7z- und RAR4-Archive werden dadurch auch
  in diesem Fallback-Fall regulär entpackt.
- Die Ausnahme ist jetzt eng gefasst: Nur ein ZIP, das ausdrücklich Arcade
  oder Neo Geo zugeordnet wurde, bleibt als vollständiges ROM-Set gepackt.

### English

- Fixed a bug where a readable archive without an automatically recognized ROM
  extension was moved as a complete file after manual system assignment. This
  particularly affected 7z archives with unknown or custom file extensions.
- The analyzer now preserves those internal files as extractable archive
  entries for manual assignment. 7z and RAR4 archives are therefore extracted
  normally in this fallback case as well.
- The exception is now deliberately narrow: only a ZIP explicitly assigned to
  Arcade or Neo Geo remains packed as a complete ROM set.

## 1.4.0

- Added a ROM patcher for IPS/UPS/BPS patches (fan translations,
  romhacks): drop the patch next to the ROM with the same file name and
  apply it with one tap — the original stays untouched, checksums are
  verified where the format provides them (UPS/BPS).
- Multi-disc games now get an automatic `.m3u` playlist when several
  discs land in a system folder (existing playlists are never touched;
  can be disabled in Settings).
- New opt-in "Rename to DAT names": verified single-file ROMs are renamed
  to their canonical No-Intro/Redump name when sorted in.
- Added frontend profiles: switch all system folder names to the
  Batocera/Knulli or Onion OS (Miyoo) convention in one step — ES-DE
  remains the default.

## 1.3.0

### Deutsch

- Der LAN-Empfang überträgt Dateien jetzt in fortsetzbaren Blöcken. Die
  Browser-Warteschlange zeigt pro Datei Fortschritt, Geschwindigkeit und
  Restzeit und bietet Abbrechen sowie Wiederholen. Unterbrochene große Uploads
  werden nach erneuter Auswahl derselben Datei fortgesetzt.
- Unvollständige Uploads bleiben in einem versteckten Arbeitsordner und werden
  erst nach vollständiger Übertragung atomar im Download-Ordner sichtbar.
  Verwaiste Teildateien werden nach sieben Tagen entfernt.
- Die Sitzungsansicht zeigt einen lokal erzeugten QR-Code und bietet Kopieren,
  Teilen sowie eine Verbindungsprüfung für Berechtigung, Netzwerk, LAN-Adresse,
  Zielordner und Server.
- Die Bibliotheks-Prüfung kann optional gleich große ROM-Dateien per
  Streaming-SHA-256 vergleichen. Bytegleiche Gruppen, Prüfsummen und das
  mögliche Einsparpotenzial werden angezeigt und im Markdown-Export ergänzt;
  die App löscht dabei nichts.
- Ein freiwillig teilbarer Diagnosebericht erfasst App-, Android-, Geräte-,
  Speicher-, Berechtigungs- und LAN-Status. ROM-Namen und geschützte
  Sitzungscodes werden bewusst ausgelassen.

### English

- LAN receive now transfers files in resumable chunks. The browser queue shows
  per-file progress, speed, and ETA with cancel and retry actions. Interrupted
  large uploads continue when the same file is selected again.
- Incomplete uploads stay in a hidden working directory and become visible in
  Downloads only after an atomic final commit. Stale partial files are removed
  after seven days.
- The session view displays a locally generated QR code and adds copy, share,
  and connection checks for permission, network, LAN address, target folder,
  and server reachability.
- The library check can optionally compare same-sized ROM files with streaming
  SHA-256. Byte-identical groups, hashes, and reclaimable space are shown and
  added to the Markdown export; the app never deletes them automatically.
- A voluntarily shared diagnostic report captures app, Android, device,
  storage, permission, and LAN status. ROM names and protected session codes
  are deliberately omitted.

## 1.2.2

### Deutsch

- Die Schnelleinstellungs-Kachel öffnet jetzt eine kompakte Anzeige mit der
  vollständigen, zufälligen Sitzungsadresse. Das funktioniert auf allen von der
  App unterstützten Android-Versionen ab Android 13.
- Die Adresse ist auswählbar und kann kopiert werden; der Empfang lässt sich im
  selben Fenster beenden. Ein erneuter Tipp auf die aktive Kachel zeigt die
  Adresse wieder an.
- Der sechsstellige Sitzungscode steht zusätzlich direkt im sichtbaren
  Kachelnamen, auch wenn die Android-Oberfläche den Untertitel ausblendet.

### English

- The Quick Settings tile now opens a compact view with the complete random
  session address on every supported Android version starting with Android 13.
- The address is selectable and can be copied; receiving can be stopped in the
  same window. Tapping an active tile again shows the address again.
- The six-character session code is also included in the visible tile label,
  even when the Android skin hides tile subtitles.

## 1.2.1

### Deutsch

- LAN-Empfang unter Android 17 repariert: Die dort erforderliche
  `ACCESS_LOCAL_NETWORK`-Laufzeitberechtigung wird erst angefragt, wenn der
  Nutzer den Empfang ausdrücklich startet.
- Der Berechtigungsfluss funktioniert sowohl in den Einstellungen als auch
  über die Schnelleinstellungs-Kachel. Ohne Freigabe wird kein LAN-Server
  gestartet.
- Ein automatischer Server-Test prüft geschützte Sitzungsadresse,
  Multipart-Upload und die unveränderte Dateiübernahme.

### English

- Fixed LAN receive on Android 17: the required `ACCESS_LOCAL_NETWORK` runtime
  permission is requested only when the user explicitly starts receiving.
- Permission handling works from both Settings and the Quick Settings tile. No
  LAN server is started without access.
- An automated server test covers the protected session address, multipart
  upload, and byte-identical file storage.

## 1.2.0

### Deutsch

- Versionierte System-Packs: Die eingebauten Systemdefinitionen liegen jetzt
  als geprüftes JSON-Schema v1 mit sicherem Code-Fallback vor.
- Eigene Systeme können in den Einstellungen angelegt, bearbeitet und entfernt
  sowie über `ThorRomButler-system-pack.json` importiert/exportiert werden.
- Pack-Größe, Felder, IDs, Zielordner, Endungen und Magic-Regeln werden vor der
  Aktivierung geprüft. Eingebaute Systeme können nicht überschrieben werden.
- Konfligierende Endungen werden sichtbar gewarnt und bleiben für die
  automatische Erkennung `UNKNOWN`.
- Eine Importvorschau zeigt Pack-Name, Systemanzahl und Konflikte, bevor eigene
  Systeme ersetzt werden.
- Einstellungs-Backups werden vollständig validiert und in einer atomaren
  DataStore-Transaktion übernommen; unsichere Zielordner werden abgelehnt.
- GitHub-Beschreibung und Issue-Vorlagen sind durchgehend Deutsch/Englisch;
  Compose-Tests sichern Pack-Vorschau und Editor-Validierung ab.

### English

- Versioned system packs: built-in system definitions now use a validated JSON
  schema v1 with a safe code fallback.
- Custom systems can be created, edited, and removed in Settings, then imported
  or exported through `ThorRomButler-system-pack.json`.
- Pack size, fields, IDs, target folders, extensions, and magic rules are
  validated before activation. Built-in systems cannot be overwritten.
- Conflicting extensions are shown as warnings and remain `UNKNOWN` for
  automatic detection.
- An import preview shows the pack name, system count, and conflicts before
  custom systems are replaced.
- Settings backups are validated completely and applied in one atomic DataStore
  transaction; unsafe target folders are rejected.
- The GitHub description and issue forms are fully bilingual; Compose tests
  cover the pack preview and editor validation.

## 1.1.1

### Deutsch

- Sicheres Ersetzen: Neue ROM-Dateien werden zunächst vollständig in eine
  versteckte Teildatei geschrieben und geprüft. Vorhandene Dateien bleiben bis
  zum erfolgreichen Abschluss gesichert und werden bei Fehlern wiederhergestellt.
- Quellarchive bleiben bei neuen Installationen standardmäßig erhalten.
  „Rückgängig“ erkennt Archive nun auch im siebentägigen Papierkorb.
- LAN-Empfang mit zufälliger Sitzungsadresse, atomarer Dateiübernahme,
  Speicherplatzprüfung und automatischem Ende nach 30 Minuten.
- Geteilte Dateien werden mit bereinigten Dateinamen und atomar übernommen.
- Android Lint ist fehlerfrei und läuft jetzt verpflichtend in der CI.

### English

- Safe replacement: new ROM files are fully written to a hidden partial file
  and verified first. Existing targets stay backed up until commit and are
  restored after failures.
- Source archives are kept by default on new installations. Undo now also
  recognizes archives in the seven-day trash folder.
- LAN receive now uses a random session address, atomic file commits, free-space
  checks, and an automatic 30-minute timeout.
- Shared files are imported atomically with sanitized file names.
- Android Lint is error-free and now runs as a required CI check.

## 1.1.0

- Added a Quick Settings tile for the LAN receive mode: toggle receiving
  from the notification shade without opening the app; when active, the
  tile shows the upload URL.
- Dependency maintenance (XZ 1.12) and faster builds via Gradle
  configuration cache.
- New social preview image for the GitHub repo.

## 1.0.1

- Much faster analysis of solid 7z archives: header prefixes are now read
  in a single pass instead of reopening (and re-decompressing) the archive
  per entry.
- Archives are analyzed two at a time, and a 90-second timeout per archive
  ensures one broken/pathological file no longer stalls the whole scan.

## 1.0.0

- Added gamepad controls: D-pad/stick focus navigation across all screens,
  A confirms, B goes back — fully additive, touch keeps working everywhere.
- Added color themes: Thor (blue/gold), Odin (violet/silver) and
  CRT (phosphor green/amber); glow effects follow the theme.
- Accessibility audit: all interactive elements labeled for TalkBack.

## 0.10.0

- Added LAN receive mode: a local upload page served by the app — open
  the shown address in a PC browser (same Wi-Fi) and drop ROMs straight
  into the download folder. Runs as a foreground service with a stop
  action; files are never overwritten.

## 0.9.0

- Added DAT verification: sorted ROMs are checked by CRC32 against
  user-provided No-Intro/Redump .dat files (Settings → DAT folder); the
  verdict is recorded in the log.
- Added a 1G1R duplicate overview to the library check: same titles in
  multiple regions/revisions are listed (details in the collection export).

## 0.8.1

- Storage preflight now warns in red and blocks sorting when space is
  insufficient.
- The scan screen detects a revoked all-files permission and offers to
  re-grant it instead of showing an empty state.
- One-time what's-new dialog after app updates.
- Share target: send files from other apps straight to the butler.
- Collection export as Markdown from the library check.

## 0.8.0

- Added adaptive two-column layout for scan and review on wide/landscape
  screens (AYN Thor & co.).
- Added support for multiple source folders in addition to the download
  folder.
- Added optional trash mode: processed archives move to a hidden trash
  folder (auto-purged after 7 days) instead of being deleted.
- Added settings backup: export/import all settings as JSON via the
  download folder.
- Added per-app language switch (Android 13+ system settings).
- Added the missing MIT LICENSE file and GitHub repository topics.

## 0.7.0

- Added optional watcher mode: periodic background check of the download
  folder with a notification for new finds (sorting still needs your
  confirmation).
- Added library check: per-system statistics plus detection of misplaced
  ROMs, which can be re-sorted through the normal review flow.
- Butler-flavored empty state and SD-card FAQ in the README.

## 0.6.0

- Added undo for sorted ROMs directly from the log (extracted files are
  removed while the source archive still exists; moved files go back).
- Added per-system folder overrides in Settings for non-ES-DE frontends
  (e.g. `roms/ps1` instead of `roms/psx`).
- Added folder-name detection hints: ambiguous files inside folders like
  `SNES/` or `PS2/` now get a "probable" suggestion.
- Added a local, privacy-friendly crash report that can be shared manually.
- Review list now sorts items needing decisions first and shows a
  confidence color legend.
- Added a battery-optimization shortcut in Settings for long sorting runs.

## 0.5.0

- Added 8 systems: Atari 7800, Atari Lynx, PC Engine/TurboGrafx-16, Sega 32X,
  Neo Geo Pocket (Color), WonderSwan (Color).
- Added "create new folder" inside the folder picker.
- Added opt-in automatic update check on app start (badge on the settings icon).
- Fixed the in-app update check to use the renamed GitHub repository.
- Notification permission is now also requested on the review screen for
  existing installations.
- Updated the empty-scan hint to mention loose ROM files.

## 0.4.0

- Added retry flow for failed sorting jobs; failed ROMs remain in review and can be started again.
- Added storage preflight hints before sorting, including a 7z RAM warning for large archives.
- Added log sharing/export from the Log screen.
- Added optional support link in Settings and GitHub funding metadata.
- Added GitHub issue templates and release documentation.
- Added README badges and large-archive guidance.

## 0.3.1

- Fixed 7z/LZMA2 extraction memory handling for large archives.
- Enabled Android `largeHeap` for archive extraction workloads.
- Improved cleanup and user-facing log messages when extraction runs out of memory.

## 0.3.0

- Added CHD detection.
- Added Arcade and Neo Geo handling that keeps ROM sets packed.
- Added in-app update check and download.
- Added English app translation.
- Expanded supported systems and archive handling.

## 0.2.0

- Added loose ROM file handling.
- Added duplicate detection and replace-on-request behavior.
- Added foreground extraction service.
- Added settings for deleting processed archives.
