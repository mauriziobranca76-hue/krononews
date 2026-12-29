# Edicola (krononews)

App Android per uso personale che raccoglie titoli e articoli gratuiti da testate italiane, di Torino e del Canavese.

- Sezioni Italia, Torino, Canavese e Piemonte, con fonti accendibili una per una.
- Lettore pulito e browser integrato con blocco pubblicità.
- Scarta gli articoli riconosciuti come riservati agli abbonati.
- Nessun server: scarica tutto il telefono.

I contenuti restano dei rispettivi editori: l'app non li ridistribuisce.

## Compilare

Servono Java 17 e l'SDK Android (percorso in `local.properties`).

```bash
./gradlew testDebugUnitTest assembleDebug
```

L'APK è in `app/build/outputs/apk/debug/`.
