# KronoNews

App Android per uso personale che raccoglie titoli e articoli gratuiti da testate italiane, di Torino e del Canavese, più videogiochi, film, serie TV e musica.

- Sezioni Ultim'ora, Italia, Torino, Canavese, Piemonte, Svago ed Eventi a Torino e dintorni, con fonti accendibili una per una.
- Lettore pulito e browser integrato con blocco pubblicità.
- Scarta gli articoli riconosciuti come riservati agli abbonati.
- Notifiche a scelta per categoria, con un controllo circa ogni 30 minuti.
- Temi colore, chiaro o scuro, e caratteri a scelta.
- Ricerca unica tra le notizie caricate, i siti e Google News.
- Nessun server: scarica tutto il telefono.

I contenuti restano dei rispettivi editori: l'app non li ridistribuisce.

## Compilare

Servono Java 17 e l'SDK Android (percorso in `local.properties`).

```bash
./gradlew testDebugUnitTest assembleDebug
```

L'APK è in `app/build/outputs/apk/debug/`.

## Aggiornamenti

L'app controlla l'ultima release di questo repository e propone di scaricarla e installarla. Per pubblicarne una: aumentare `versionCode` e `versionName`, compilare, creare la release `v<versionName>` con l'APK allegato. Gli APK vanno firmati sempre con la stessa chiave, altrimenti Android rifiuta l'aggiornamento.
