# AGENTS.md

Veiledning for AI-kodingsagenter som arbeider i dette repoet.

## Prosjektoversikt

`familie-tilbake` er en Spring Boot-applikasjon skrevet i Kotlin for håndtering av tilbakekreving av barnetrygd, kontantstøtte og enslig forsørger. Applikasjonen er en del av NAV's tilbakekrevingsdomene og kjører på NAIS-plattformen.

## Teknisk stack

- **Språk:** Kotlin (JVM 25)
- **Rammeverk:** Spring Boot 4
- **Database:** PostgreSQL med Flyway-migrasjoner og Spring Data JDBC
- **Meldingskø:** IBM MQ / JMS og Apache Kafka(kun testing)
- **HTTP-klient:** Ktor
- **Bygg:** Gradle (Kotlin DSL)

## Modulstruktur

```
familie-tilbake/           # Rotprosjekt – Spring Boot-applikasjonen
├── felles/                # Delte utilities og hjelpeklasser
├── integrasjoner/         # Integrasjoner mot eksterne tjenester
├── kontrakter-ekstern/    # Kontrakter fra eksterne systemer
├── kontrakter-ekstern-v2/ # v2-varianter av eksterne kontrakter
├── kontrakter-fagsystem/  # Kontrakter mot fagsystemer
├── kontrakter-felles/     # Felles kontrakter
├── kontrakter-frontend/
│   ├── api/               # API-kontrakter mot frontend
│   └── dtoer/             # DTO-klasser for frontend
├── kontrakter-intern/     # Interne kontrakter
├── modell/                # Domenemodell
├── pdf/                   # PDF-generering (gammel kode, skal ikke benyttes)
└── testdata/              # Testhjelpere (kun test-scope)
```

## Bygge- og testkjøring

Velg verktøy etter oppgave:

| Oppgave | Foretrukket | Deretter | Til slutt |
|---|---|---|---|
| Bygge | intellij-mcp | Gradle-MCP | `./gradlew` |
| Formatere (ktlint) | Gradle-MCP | `./gradlew` | – |
| Kjøre tester | Gradle-MCP | intellij-mcp | `./gradlew` |

Kall kun `./gradlew` direkte når ingen av de foretrukne verktøyene i tabellen er tilgjengelige. Bygg med intellij-mcp gjennom IntelliJs innebygde bygg/kompilering. Kjør aldri Gradle-tasks gjennom intellij-mcp. Formater aldri kode gjennom intellij-mcp.

Følg verktøyenes egne beskrivelser for hvordan de brukes og hvordan resultatene leses.

### Arbeidsflyt

- Kjør alltid `ktlintFormat` før bygg og før commit.
- Kjør enkelttester eller én modul (f.eks. `:modell:test`) før hele testsuiten.

## Kodestilregler

- Følg standard Kotlin-konvensjoner
- Linjegrense er satt til `off` (ingen hard grense), men hold linjer lesbare
- Bruk kun kode fra `no.nav.tilbakekreving`-pakken for inspirasjon
- Logikk skal implementeres i `modell`-modulen
- rot-modulen skal kun inneholde kode som kobler modellen mot eksterne systemer
- Bruk aldri default-verdier i konstruktører, med unntak av entity-klasser i tilfeller det er nødvendig for bakoverkompatibilitet ved databaselesing

## Testkonvensjoner

- Bruk `test-writer`-agenten når du skriver eller oppdaterer tester – den kjenner de detaljerte testkonvensjonene i prosjektet.

## Databasemigrasjoner

Flyway-migrasjoner ligger under `src/main/resources/db/migration/`. Nye migrasjoner skal:
- Navngis `V<neste_versjon>__beskrivelse.sql`
- Være bakoverkompatible der det er mulig
- Aldri endre eksisterende migrasjonsfiler

## Viktige konvensjoner

- Alle nye REST endepunkter skal komme fra eksterne kontrakter generert av typespec i tilbakekreving-kontrakter
- Domenelogikk skal kun ligge i `modell`-modulen
- Spring boot skal abstraheres bort så tidlig som mulig
- All logging skal følge NAV's strukturerte loggformat (logstash-logback-encoder)
- Logging skal aldri bruke kotlin string templating, det skal håndteres av logback
- Bruk `Klokke`-interfacet (`no.nav.tilbakekreving.Klokke`) i stedet for `LocalDate.now()` / `LocalDateTime.now()` i modellen. `SystemKlokke` er produksjonsimplementasjonen. I tester brukes `KlokkeStub` (med fast tid) for tidssensitive tester, og `SystemKlokke` for tester som ikke er tidssensitive.
- Les, skriv og kjør kun kommandoer mot filer under arbeidsmappen (prosjektmappen). Forsøk aldri å nå filer utenfor prosjektet (f.eks. `/home/runner`, `/tmp` eller lignende) – bruk kun stier relative til arbeidsmappen.
- Skriv aldri filer utenfor prosjektmappen (f.eks. ikke `/tmp`). Midlertidige filer og skript skal legges under `build/`-mappen og ryddes opp etterpå.
- Gjør kodeendringer direkte med redigeringsverktøyene. Bruk aldri skript (f.eks. Python, `sed` eller heredocs) for å endre eller opprette kode med mindre det er repetitive endringer.

## CI/CD

- **Pull requests:** Kjører ktlint, bygg, JUnit-tester og e2e-tester
- **Merge til main:** Bygger og deployer automatisk til produksjon
- Draft pull requests kjører ikke bygg eller tester

## Avhengigheter mot andre repoer

- [familie-tilbake-frontend](https://github.com/navikt/familie-tilbake-frontend) – frontend
- [tilbakekreving-kontrakter](https://github.com/navikt/tilbakekreving-kontrakter) – kontrakter for REST-endepunkt og Kafka-events
