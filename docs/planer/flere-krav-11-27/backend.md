# Flere relevante krav ved avslag etter § 11-27: plan for backend

Status: godkjent i fase 3 (gjennomgang). Ingen kode er endret.

## Mål

En sak kan ha flere relevante krav, men bare ett relevant krav uten avslag etter § 11-27. Kravet uten avslag
må være det siste (etter søknadsdato). Alle andre situasjoner, som stans, opphør og tom kvote, fortsetter på
samme krav som i dag.

Vi går fra helautomatisk til delautomatisk kravvurdering. `KravSteg` vurderer automatisk når svaret er
åpenbart, og løfter `VURDER_KRAV` ellers. Den gamle rettighetsperiodevurderingen (`VURDER_RETTIGHETSPERIODE`)
skrus av, og `KravSteg` setter rettighetsperioden ut fra kravene.

Alt ligger bak togglen `KravManuellVurdering`. Den er en vanlig av/på-toggle for alle saker (`isEnabled`), ikke
per sak, slik at backend og frontend får samme svar. Togglen erstatter også `Avslag11_27`, som skrus på samtidig.
Togglen er enveis: når saker har fått flere krav, skal den ikke slås av igjen.

## Begreper

- **Søknadsdato** er kravdatoen og bestemmer rekkefølgen på krav.
- **muligRettFra** er datoen vi vurderer fra. Den er lik søknadsdato, eller tidligere ved § 22-13 sjuende ledd.
- **Krav med avslag 11-27** er et gjeldende `RelevantSøknadKrav` der gjeldende `Avslag11_27Vurdering` for
  samme `Kravreferanse` har `skalAvslås1127 == true`. Vi starter med denne sjekken og utvider den senere ved behov.
- **Ikke avslått krav** er et gjeldende relevant søknadskrav uten avslag etter § 11-27. Det er det eneste avslaget
  som knyttes direkte til kravreferansen. Avslag på andre vilkår gjelder perioden, ikke kravet.

Migrerte krav (`RelevantMigrertKrav`) er utenfor denne planen. Regelen om at migrert krav og søknadskrav ikke
kan gjelde samtidig, står ved lag, og migreringsløpet i `KravSteg` endres ikke.

## Arkitekturbeslutninger

### B1. Invarianten håndheves i 11-27-steget, ikke i kravsteget

`KRAV` kommer før `VURDER_AVSLAG_11_27` i flyten. Hvis kravsteget krever maks ett ikke avslått krav, kan ikke
saksbehandler gjøre en søknad til nytt krav i samme behandling som avslaget settes: avslaget finnes ikke ennå
(deadlock). Derfor:

- Kravsteget tillater flere ikke avslåtte krav, men viser at dette må løses i 11-27-steget.
- 11-27-steget løfter `VURDER_AVSLAG_11_27` og slipper ikke behandlingen videre før invarianten holder.
- Viser det seg at søknaden skulle vært tilleggsopplysning, går saksbehandler tilbake til kravsteget.

Alternativet var å kreve avslaget før kravet, men det krever at 11-27-vurderingen flyttes foran `KRAV`, og det
bryter stegrekkefølgen (hard regel 3).

### B2. Rettighetsperioden utledes i `KravSteg.utfør`, ikke i løseren

Steget kjører etter hvert svar fra saksbehandler, så `utfør` kan avstemme rettighetsperioden mot kravene hver
gang. Da trenger vi ikke dobbeltskriving i løseren, og tilbakeføring og nye søknader blir håndtert likt.

### B3. Valg av vurderingsløp

| Sak | Løp |
|---|---|
| Migreringsbehandling | Som i dag (`migrerStegFraArena`) |
| `KravManuellVurdering` av | Helautomatisk som i dag |
| `KravManuellVurdering` på | Delautomatisk (ny) |

Togglen er enveis. Vi skriver ikke kode for å støtte at den skrus av igjen. Togglesjekken i `KravSteg`,
`VurderAvslag11_27Steg` og `RettighetsperiodeSteg` får en kort kommentar om at togglen ikke kan skrus av etter at
den har vært på: saker kan da ha flere krav, som helautomatikken og den gamle rettighetsperiodeløseren ikke
håndterer.

Togglen er ikke per sak. Før PR 1 brukte backend `erPåskruddForSak(KravManuellVurdering, "saksnummer", …)` i
`KravSteg`, `KravGrunnlagApi` og `FlytApi`, mens frontend leste et globalt flagg. PR 1 bytter alle sjekkene til
`isEnabled(KravManuellVurdering)`. `erPåskruddForSak` ligger igjen i `UnleashGateway` for andre toggler.

### B4. `KravManuellVurdering` erstatter `Avslag11_27`

De to togglene skrus på samtidig. Hvis bare `KravManuellVurdering` var på, kunne 11-27-sperren løfte et behov
som `VurderAvslag11_27Løser` avviser, og behandlingen ville stått fast. Alle sjekker av `Avslag11_27` byttes til
`isEnabled(KravManuellVurdering)`:

- `VurderAvslag11_27Løser`
- `TidligereVurderingerImpl.lagSjekker`
- frontend: `SaksmenyDropdown` og `OpprettRevurdering` (se frontend.md)

Deretter fjernes `Avslag11_27` fra `FeatureToggle`, `FakeUnleash` og testene. Togglen er ikke lagret i
databasen eller publisert i kontrakten, så den kan fjernes.

## Delautomatisk vurdering i `KravSteg` 🔴

Gjelder `VurderingType.FØRSTEGANGSBEHANDLING` og `REVURDERING` i førstegangsbehandling og revurdering.

### Inndata

- `vedtatte`: gjeldende kravvurderinger fra forrige behandling.
- `nyeSøknader`: søknader i behandlingen, sortert etter mottatt dato.
- `avslag1127`: kravreferanser med avslag 11-27 i behandlingens aktive 11-27-grunnlag. Grunnlaget er kopiert fra
  forrige behandling, og inneholder også vurderinger fra denne behandlingen hvis den er tilbakeført.
- Om saksbehandler har lagret kravvurderinger i denne behandlingen (`vurdertAv` er ikke systembruker).

### Regler

Steget skiller mellom to typer vurderinger i behandlingen:

- **Vurderinger fra saksbehandler** (`vurdertAv` er ikke systembruker) blir aldri overskrevet av steget.
- **Systemvurderinger** regnes på nytt ved hver kjøring, ut fra `vedtatte` og saksbehandlers vurderinger i
  behandlingen. Det gjelder også etter at saksbehandler har lagret en vurdering: en ny søknad i samme behandling
  blir vurdert automatisk hvis det er åpenbart.

Steget vurderer de åpenbare søknadene automatisk og lar de uklare stå uten vurdering. Finnes det minst én
uklar søknad, løfter steget `VURDER_KRAV`. Systemvurderingene er da forslag som saksbehandler kan endre i samme
behov.

Hvis automatikken ville endret en vurdering fra saksbehandler, blir søknaden manuell i stedet. Eksempel: en ny
søknad før et krav som saksbehandler har vurdert i behandlingen, ville ellers tatt over og nedgradert kravet.

**Delvis automatikk støttes ikke i dag.** Kartleggingen viser to hindre:

- `VurderKravLøser.validerGyldighet` krever at løsningen alene dekker alle søknader i behandlingen, og lagrer
  `nye ∪ vedtatte`. Systemvurderinger fra denne behandlingen som ikke sendes på nytt, faller bort.
- Frontend (`byggKravVurderingerFraSkjema`) sender bare endrede vurderinger når saksbehandler har endret noe.
  En løsning for bare den uklare søknaden blir da avvist med «Mangler vurdering av krav for innsendt søknad».

Løsning: løseren slår sammen vurderingene før den validerer og lagrer.

1. Start med vurderingene i behandlingens aktive grunnlag som er vurdert i denne behandlingen.
2. Fjern de som gjelder samme krav som en ny vurdering (samme referanse, eller samme journalpost for en søknad
   uten referanse). Vi tar ikke vare på tidligere vurderinger av samme krav fra samme behandling, slik
   `MigrerKravService` gjør i dag.
3. Legg til de nye vurderingene og `vedtatte`. Vedtatte vurderinger fra tidligere behandlinger beholdes som
   historikk, og `gjeldendeVurderinger()` velger den nyeste.
4. Valider tilstrekkelighet og K1–K6 på resultatet.

Uendrede systemforslag ligger allerede i grunnlaget, så løsningen trenger bare vurderingene saksbehandler har
endret eller lagt til. En tom liste er gyldig når saksbehandler bekrefter forslagene uten endring. Forslagene
forblir da systemvurderinger og kan regnes på nytt. Frontend må slutte å sende uendrede forslag (se
frontend.md).

En søknad er bare åpenbar når forslaget ikke avhenger av hvordan en uklar søknad blir vurdert. Eksempel: krav A
har avslag, S1 er før A (uklar) og S2 er etter A. Blir S1 krav, skal S2 være tilleggsopplysning. Blir S1
tilleggsopplysning, skal S2 være nytt krav. S2 er derfor også uklar, og begge vurderes manuelt.

Dermed endres ikke et systemforslag fordi saksbehandler vurderer en uklar søknad. Når steget kjører på nytt etter
en løsning, blir systemforslagene de samme, og behovet trenger ikke åpnes igjen.

| Situasjon | Søknad S (dato = mottatt dato) | Resultat |
|---|---|---|
| Ingen relevante krav | Tidligste S | Nytt krav |
| | Øvrige S | Tilleggsopplysning |
| Ett ikke avslått krav K, ingen krav med avslag | S før K.søknadsdato | Tar over som krav, K nedgraderes til tilleggsopplysning, overstyring etter sjuende ledd følger med (som i dag) |
| | S etter K.søknadsdato | Tilleggsopplysning |
| Krav med avslag A (seneste: A_maks), ingen ikke avslåtte krav, alle S etter A_maks.søknadsdato | Tidligste S | Nytt krav |
| | Øvrige S | Tilleggsopplysning |
| Krav med avslag A, ingen ikke avslåtte krav, minst én S på eller før A_maks.søknadsdato | Alle S | Manuell |
| Krav med avslag og ett ikke avslått krav K | S etter K.søknadsdato | Tilleggsopplysning |
| | S på eller før K.søknadsdato | Manuell |
| Flere enn ett ikke avslått krav | Alle S | Manuell |

«Etter» betyr strengt etter. Samme dato regnes som «på eller før» og gir manuell vurdering.

Flere ikke avslåtte krav kan bare oppstå midt i en behandling, etter manuell kravvurdering og før 11-27-steget.

### Avklaringsbehov

`vedtakBehøverVurdering` er sann når:

- minst én søknad i behandlingen mangler systemvurdering (dagens sjekk), eller
- vurderingsbehovet er `VURDER_KRAV` (som i dag).

`erTilstrekkeligVurdert` beholder dagens sjekk (alle søknader er vurdert) og legger til reglene i
`KravValidering` (se under). Dermed blir en vurdering som har blitt ugyldig etter tilbakeføring, fanget opp.

## Validering av manuell kravvurdering 🔴

Nye regler i `KravValidering`. `VurderKravLøser` kaller dem på `nye ∪ vedtatte` (gjeldende vurderinger).
Regel K1–K4 er nye, og K5–K6 finnes fra før.

| # | Regel | Feilmelding (utkast) |
|---|---|---|
| K1 | Minst ett gjeldende relevant krav når saken har søknader | «Saken må ha minst ett relevant krav.» |
| K2 | Søknaden med tidligst dato er et relevant krav. Datoen er kravets søknadsdato for relevante krav og mottatt dato for tilleggsopplysninger, så et krav med søknadsdato endret etter femte ledd kan ligge først. Regelen gjelder også når et annet krav har tidligere `muligRettFra` på grunn av sjuende ledd | «Søknaden med tidligst søknadsdato kan ikke være en tilleggsopplysning.» |
| K3 | To relevante krav kan ikke ha samme søknadsdato | «To relevante krav kan ikke ha samme søknadsdato.» |
| K4 | Krav kan ikke krysse hverandre: hvis A.søknadsdato < B.søknadsdato, må A.muligRettFra < B.muligRettFra | «Rett fra-datoen for kravet med søknadsdato X kan ikke være før kravet med søknadsdato Y. Vurder sjuende ledd likt for begge kravene, eller ikke for noen av dem.» |
| K5 | `muligRettFra` er aldri senere enn søknadsdato (finnes) | uendret |
| K6 | Migrert krav og søknadskrav gjelder ikke samtidig (finnes) | uendret |

K4 krever ikke samme vurdering etter sjuende ledd for alle krav. Den slår bare inn når et krav legger seg foran
et krav med tidligere søknadsdato.

Kravløseren sjekker ikke antall ikke avslåtte krav (B1).

## Guard i 11-27-steget 🔴

Ny invariant `KravValidering.validerAvslag11_27MotKrav(krav, avslag1127)`, eller en egen
`Avslag11_27KravValidering`:

- A1: Maks ett ikke avslått krav.
- A2: Hvis det finnes et ikke avslått krav, er det kravet med senest søknadsdato.

Den brukes slik:

- **`VurderAvslag11_27Løser`:** validerer på `nye ∪ vedtatte` 11-27-vurderinger mot behandlingens aktive
  kravgrunnlag og kaster `UgyldigForespørselException` ved brudd. Dette stopper også at et eksisterende avslag
  fjernes, slik at saken får to ikke avslåtte krav.
- **`VurderAvslag11_27Steg.vedtakBehøverVurdering`:** blir også sann når invarianten er brutt og
  `KravManuellVurdering` er på for saken. Dette gjelder også når et tidligere steg gir avslag
  (`muligMedRettTilAAP == false`), så vedtaket aldri får to ikke avslåtte krav.
- **`VurderAvslag11_27Steg.erTilstrekkeligVurdert`:** krever at grunnlag finnes og at invarianten holder. Går
  saksbehandler tilbake og legger til et krav, åpner behovet seg igjen.

Løseren trenger `KravRepository`, og steget trenger `KravRepository` og `UnleashGateway`. Begge følger
konstruktøridiomet i `AGENTS.md`.

## Rettighetsperioden fra krav 🔴

Gjelder bare delautomatisk løp og saker uten migrert krav. Når `KravSteg.utfør` er ferdig med kravene:

1. `fom` = minste `muligRettFra` blant gjeldende relevante søknadskrav, også de med avslag 11-27 (avslaget må
   ligge innenfor perioden for å komme med i vedtaket).
2. `tom` = `Tid.MAKS`.
3. Er perioden ulik sakens periode, kaller steget `sakService.overstyrRettighetsperioden` og tilpasser
   vilkårsresultatet. Dette gjelder både førstegangsbehandling og revurdering.
4. Ingen relevante søknadskrav (krav ikke vurdert ennå): steget rører ikke perioden.
5. Har saken en trukket søknad (`TrukketSøknadRepository`, `skalTrekkes`): steget rører ikke perioden, fordi
   `SøknadSteg` har satt en ugyldig periode.

**Godtatt risiko.** Rettighetsperioden ligger på saken og kan endres av flere behandlinger (`FarligMutering`).
Hvis en revurdering flytter `fom` senere og så avbrytes, blir den nye perioden stående. Når perioden
innskrenkes, gjelder TODO-en om underveis fortsatt. Begge deler gjelder også dagens løser. Teamet godtar
risikoen.

Reglene er de samme som i dag:

- Overstyring etter sjuende ledd gir tidligere `fom`.
- Angres overstyringen, går `fom` tilbake til søknadsdato.
- `fom` kan aldri bli senere enn søknadsdato, fordi K2 og K5 sikrer at tidligste søknad er krav med
  `muligRettFra` ≤ søknadsdato.

`HåndterMottattDokumentService.oppdaterRettighetsperioden` (flytter `fom` tidligere ved mottak) beholdes.

**Vilkårsresultatet.** `RettighetsperiodeSteg.oppdaterVilkårsresultatForNyPeriode` flyttes uendret til
`VilkårService.tilpassTilRettighetsperiode(behandlingId, rettighetsperiode)`. `KravSteg` og
`RettighetsperiodeSteg` kaller begge den. Funksjonen oppfører seg som i dag, inkludert TODO-en om innskrenking.

## Gammel rettighetsperiodevurdering skrus av

Når `KravManuellVurdering` er på for saken:

- `RettighetsperiodeSteg` løfter ikke `VURDER_RETTIGHETSPERIODE`, verken for vurderingsbehovet
  `VURDER_RETTIGHETSPERIODE` eller `HELHETLIG_VURDERING`, og tilpasser ikke vilkårsresultatet (det gjør
  `KravSteg`).
- **Unntak for åpne behandlinger:** har behandlingen allerede et ikke-avbrutt `VURDER_RETTIGHETSPERIODE`-behov,
  kjører steget som i dag. Behandlingen fullføres med gammel løsning og dobbeltskriving.
- `VurderRettighetsperiodeLøser` og `MigrerKravService` endres ikke i denne planen.
- Steget blir liggende i flyten som no-op. Steget og koden fjernes i en egen plan.

## API

Tilleggene er bakoverkompatible, slik at frontend kan rulles ut etterpå.

`KravGrunnlagDto` (`/api/behandling/{referanse}/grunnlag/krav`):

- `RelevantKravDto.harAvslag11_27: Boolean`
- `harFlereIkkeAvslåtteKrav: Boolean` er sann når invariant A1 er brutt.

11-27-grunnlaget (`VURDER_AVSLAG_11_27`):

- `kravSomMåAvslås: List<UUID>` inneholder referansene til alle ikke avslåtte krav unntatt det siste, når A1 eller A2 er
  brutt.

Endringen krever ingen nye endepunkter og ingen endring i tilgang. `kontrakt/` endres ikke.

## Filer som endres

| Fil | Endring |
|---|---|
| `forretningsflyt/steg/KravSteg.kt` | Løpsvalg (B3), delautomatisk vurdering, rettighetsperiode fra krav |
| `faktagrunnlag/saksbehandler/krav/KravValidering.kt` | K1–K4, invariant A1–A2 |
| `faktagrunnlag/saksbehandler/krav/KravGrunnlag.kt` | Hjelpere: `ikkeAvslåtteKrav()` og `relevanteSøknadskravSortert()` |
| `behandling/avklaringsbehov/løser/VurderKravLøser.kt` | Slår sammen med eksisterende vurderinger i behandlingen, kaller K1–K4 |
| `behandling/avklaringsbehov/løser/VurderAvslag11_27Løser.kt` | Kaller A1–A2, bytter toggle (B4) |
| `behandling/vilkår/TidligereVurderingerImpl.kt` | Bytter toggle (B4) |
| `unleash/FeatureToggle.kt`, `lib-test/.../FakeUnleash.kt` | Fjerner `Avslag11_27` |
| `forretningsflyt/steg/VurderAvslag11_27Steg.kt` | Behov og tilstrekkelighet etter invariant |
| `forretningsflyt/steg/RettighetsperiodeSteg.kt` | No-op bak toggle, flytter ut vilkårsfunksjonen |
| `faktagrunnlag/delvurdering/vilkårsresultat/VilkårService.kt` | Ny metode `tilpassTilRettighetsperiode`, flyttet uendret fra `RettighetsperiodeSteg` |
| `api/.../krav/KravGrunnlagApi.kt`, `KravGrunnlagDto.kt` | Nye felt |
| `api/.../avslag11_27/...GrunnlagApi` | `kravSomMåAvslås` |

Ingen nye repositories, gateways, jobber eller toggles. Registreringslistene endres derfor ikke, bortsett fra at
`Avslag11_27` fjernes fra `FakeUnleash`. Det trengs ingen Flyway-migrering.

## Test

Raske tester (`-PcoreTestsOnly=true`):

- **`KravValideringTest` (ny, ren enhetstest):** K1–K4 og A1–A2, inkludert kanttilfeller:
  - samme dato
  - krav som krysser andre krav på grunn av sjuende ledd
  - sjuende ledd på bare ett krav uten kryssing (gyldig)
- **`KravStegTest`:**
  - hver rad i regeltabellen
  - delvis automatikk: åpenbare søknader vurderes, uklare står åpne
  - en søknad som avhenger av en uklar søknad, blir også uklar: krav A har avslag, S1 før A og S2 etter A gir
    manuell vurdering av begge, og S2 får ikke systemforslag
  - systemforslag endres ikke av saksbehandlers løsning: steget kjører, saksbehandler løser de uklare
    søknadene, steget kjører igjen, og systemvurderingene er de samme som før (samme type og referanse)
  - kravsteget overskriver aldri en vurdering fra saksbehandler
  - idempotens ved ny kjøring
  - løpsvalg B3
  - rettighetsperioden: overstyring, angring, krav med avslag, trukket søknad, migrert sak

  Se om de deaktiverte testene rundt linje 603 og 664 kan aktiveres eller skrives om.
- **`VurderKravLøserTest`:** K1–K4 gir 400. En løsning for bare den uklare søknaden beholder systemvurderingene
  fra behandlingen. En tom løsning er gyldig når alle søknader har systemvurdering.
- **`VurderAvslag11_27LøserTest`:** fjernet avslag som gir to ikke avslåtte krav, og avslag på det siste kravet mens et
  tidligere krav ikke er avslått.
- **`VurderAvslag11_27StegTest` og `RettighetsperiodeStegTest`:** behov ved brudd og no-op bak toggle, også
  unntaket for åpent behov.

Flyttester (Docker, én klasse per kjøring):

16 av 19 flyttester bruker `AlleAvskruddUnleash` (`FakeUnleashBaseWithDefaultDisabled` uten flagg) og kjører
derfor allerede med `KravManuellVurdering` av. De er regresjon for det gamle løpet, som gjelder i prod til
togglen er på, og trenger ingen endring:

- `RettighetsperiodeFlytTest`, `FlytOrkestratorTest`, `KvalitetssikringFlytTest`
- `SykepengeerstatningFlytTest`, `KlageFlytTest`, `EnklereFlytOrkestratorTest` og de andre som bruker
  `AlleAvskruddUnleash`

Tester som bruker `LokalUnleash`, får togglen på og dermed nytt løp i PR 4:
`StudentFlytTest`, `BarnepensjonFlytTest`, API-testene i `app` (`OpprettOgFullførBehandlingApiTest`, `ApiTest`,
`MigrerFraArenaApiTest`) og enkelte tester for avklaringsbehov og informasjonskrav. Sjekk dem i PR 4. Endrer en
forventning seg fordi automatikken løser et `VURDER_KRAV`-behov, rettes forventningen, ikke koden.

Testfakes som skal ha togglen på, overstyrer `isEnabled(featureToggle)` og kaller `super.isEnabled` for de andre
flaggene, slik `KravManuellVurderingUnleash` i `KravStegTest` og `Avslag11_27FlytTestUnleash` gjør.

Ny `FlereKravAvslag11_27FlytTest` (togglen på):

- vedtak med avslag 11-27 på krav A, så revurdering med søknad B etter A: B blir nytt krav automatisk, og
  rettighetsperioden starter på A sin `muligRettFra`
- søknad før A: `VURDER_KRAV` løftes, og ingen søknad får systemforslag
- deadlock-scenariet: B gjøres til krav manuelt i samme behandling som A avslås. 11-27 stopper til A er avslått,
  og løseren avviser et forsøk på å fjerne avslaget på A
- tilbake til krav, der B blir tilleggsopplysning, og 11-27-behovet lukkes
- sjuende ledd på krav B uten kryssing: rettighetsperioden endres ikke. Med kryssing: valideringsfeil
- angret sjuende ledd: rettighetsperioden går tilbake til søknadsdato

Regresjon med togglen på:

- `Avslag11_27FlytTest` (bytter fra `Avslag11_27` til `KravManuellVurdering`)
- `EnklereFlytOrkestratorTest` (stegsekvens)
- `RettighetsperiodeFlytTest`: en ny test med togglen på viser at `VURDER_RETTIGHETSPERIODE` ikke løftes, og at
  rettighetsperioden følger krav

Avklaringsbehov kjører med `NyttKravPeriodiserteAvklaringsbehov` på. Se etter avvik i
`AvklaringsbehovValidering` når saken har flere krav.

## Sikkerhet og personvern

Endringen har ingen nye dataflyter, felt med personopplysninger, mottakere eller endepunkter. Logglinjer bruker
saksnummer og behandlings-ID, aldri fødselsnummer.

## Observerbarhet

Teamet vil ikke ha nye metrikker nå. Én `info`-logg i `KravSteg` når den delautomatiske vurderingen faller
tilbake til manuell, med årsak (for eksempel «søknad før krav med avslag 11-27») og saksnummer.

## Utrulling og rollback

1. Backend merges med `KravManuellVurdering` av i prod. Helautomatikken gjelder fortsatt, og 11-27 er av.
2. Frontend med nye felt og guards rulles ut.
3. Togglen slås på i dev, deretter i prod. Den gjelder alle saker samtidig, uten utrulling per saksnummer og
   uten brukerstrategi (frontend evaluerer per bruker, backend ikke). Sjekk Unleash-oppsettet før PR 1 merges:
   `isEnabled` leser toggelens vanlige tilstand, ikke saksnummerlisten i varianten.
4. Åpne behandlinger med `VURDER_RETTIGHETSPERIODE` fullføres med gammel løsning.

Rollback: togglen er enveis (B3). Feil i det nye løpet rettes med en ny versjon, ikke ved å skru av togglen
etter at saker har fått flere krav.

## Rød sone

Implementeres av nav-pilot, utvikleren reviewer. Før hvert punkt spør nav-pilot utvikleren om
implementasjonsdetaljene som er listet under «Avklares før implementering», og venter på svar.

- 🔴 Delautomatisk beslutningslogikk i `KravSteg`: regeltabellen, delvis automatikk, løpsvalg B3.
- 🔴 Sammenslåing av vurderinger i `VurderKravLøser`.
- 🔴 Valideringsreglene K1–K4 og invarianten A1–A2.
- 🔴 Utledning av rettighetsperioden fra krav.

Sjekkliste for review:

- [ ] `KravSteg`: hver rad i regeltabellen har en test, ny kjøring gir samme resultat, steget overskriver
      aldri en vurdering fra saksbehandler, og en søknad som avhenger av en uklar søknad, får ikke
      systemforslag.
- [ ] `VurderKravLøser`: sammenslåingen mister ingen vurdering fra andre krav, og en tidligere vurdering av
      samme krav fra samme behandling blir ikke lagret.
- [ ] K1–K4 og A1–A2: hver regel har positiv og negativ test, og feilmeldingene er forståelige for
      saksbehandler.
- [ ] Rettighetsperioden: `fom` er aldri senere enn tidligste søknadsdato, vilkårsresultatet følger med, og
      migrerte saker og trukne søknader blir ikke rørt.

Grønn sone, kan delegeres:

- DTO- og API-felt
- toggle-sjekk og unntak i `RettighetsperiodeSteg`
- bytte fra `Avslag11_27` til `KravManuellVurdering` (B4)
- `FakeUnleash`-varianter for nye tester med togglen på
- utflytting av vilkårsfunksjonen
- testskjeletter og testdata
- frontend

## Besluttet i fase 2

1. 11-27-steget løfter behov ved flere ikke avslåtte krav også når et tidligere steg gir avslag.
2. Steget vurderer de åpenbare søknadene automatisk og lar de uklare stå åpne.
3. K2 bruker kravets søknadsdato for relevante krav og mottatt dato for tilleggsopplysninger.
4. To relevante krav med samme søknadsdato gir valideringsfeil (K3).
5. Løseren slår sammen med vurderingene i behandlingen. Tidligere vurderinger av samme krav fra samme
   behandling lagres ikke.
6. Kravsteget overskriver aldri en vurdering fra saksbehandler.
7. En ny søknad i samme behandling vurderes automatisk hvis det er åpenbart, også etter at saksbehandler har
   lagret vurderinger. De andre vurderingene endres ikke.
8. En søknad er bare åpenbar når forslaget ikke avhenger av en uklar søknad. Systemforslag endres derfor ikke
   av saksbehandlers løsning, og `VURDER_KRAV` trenger ikke åpnes igjen. Testene i `KravStegTest` sikrer dette.

## Besluttet i fase 3

1. `KravManuellVurdering` er enveis og en vanlig av/på-toggle for alle saker. Ingen kode for å skru den av, bare
   en kommentar (B3).
2. `KravManuellVurdering` erstatter `Avslag11_27` (B4).
3. Eksisterende flyttester for rettighetsperioden kjører med togglen av (det gjør de allerede via
   `AlleAvskruddUnleash`). Nye flyttester dekker avslag 11-27 og
   nytt krav, og regresjonstester kjører med togglen på.
4. Risikoen ved at rettighetsperioden ligger på saken, er godtatt.
5. Saksbehandler trenger ikke se rettighetsperioden i kravsteget.

## Avklares før implementering

Avklart i fase 4:

- Hjelperne for ikke avslåtte krav ligger i en egen klasse i en feature-pakke.
- A1–A2 ligger i `KravValidering`.
- `TidligereVurderingerImpl`: velg løsningen som krever minst og enklest kode.
- Togglen er av/på for alle saker. Frontend bruker `useFeatureFlag('KravManuellVurdering')` og trenger ikke
  `erManuellVurderingPåskrudd` fra backend.
- Feilmeldingene i planen brukes som utgangspunkt og forbedres senere.
- Backend leveres i fem PR-er: toggle-bytte, validering og sperren i 11-27, sammenslåing i løseren,
  delautomatisk `KravSteg` med rettighetsperioden, API-felt.

Gjenstår:

Ingenting.

- Vilkårsfunksjonen: dagens `RettighetsperiodeSteg.oppdaterVilkårsresultatForNyPeriode` flyttes uendret til
  `VilkårService.tilpassTilRettighetsperiode(behandlingId, rettighetsperiode)`. `RettighetsperiodeSteg` kaller
  den med samme periode som i dag, og `KravSteg` kaller den når rettighetsperioden endres. Ingen endring i
  oppførsel for det gamle løpet.
