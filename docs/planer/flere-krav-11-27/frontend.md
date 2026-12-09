# Flere relevante krav ved avslag etter § 11-27: plan for frontend (aap-saksbehandling)

Status: godkjent i fase 3 (gjennomgang). Planen ligger i aap-behandlingsflyt. Ingen endringer i aap-saksbehandling.
Backendplanen står i [backend.md](backend.md).

## Mål

Saksbehandler kan:

- se hvilke krav som har avslag etter § 11-27
- forstå at saken bare kan ha ett krav uten slikt avslag, og at det må være det siste kravet
- vurdere sjuende ledd bare i kravsteget

Backend er fasit for all validering. Frontend validerer det samme på forhånd for å gi tidlig og tydelig
tilbakemelding, og viser feilmeldingen fra backend når den kommer.

## Forutsetninger fra backend

Nye felt, alle bakoverkompatible:

- `KravGrunnlagDto.erManuellVurderingPåskrudd`
- `KravGrunnlagDto.harFlereIkkeAvslåtteKrav`
- `RelevantKravDto.harAvslag11_27`
- 11-27-grunnlaget: `kravSomMåAvslås: string[]` (kravreferanser)

Typene genereres på nytt fra OpenAPI (`package.json`, skriptene for typegenerering) før arbeidet starter.

## Endringer

### 1. Kravsteget (`components/behandlinger/krav/`)

- **Togglen per sak.** `VurderKrav.tsx` bruker i dag `useFeatureFlag('KravManuellVurdering')`, som ikke er
  per sak. Bytt til `grunnlag.erManuellVurderingPåskrudd`, så frontend og backend er enige om løpet.
- **Flere relevante krav.** Sjekk at `KravBoks` og `KravTabell` lar saksbehandler sette flere søknader til
  relevant krav. Fjern eventuelle begrensninger til ett krav.
- **Delvis automatikk.** Backend kan ha vurdert noen søknader automatisk og latt andre stå åpne. De uklare
  søknadene kommer i `søknaderUtenKravvurdering` og åpnes i skjemaet som i dag. Systemforslagene vises i
  `KravTabell` og kan endres. Backend slår sammen løsningen med vurderingene som ligger i grunnlaget, så
  `byggKravVurderingerFraSkjema` sender bare vurderinger saksbehandler har endret eller lagt til. Fjern grenen
  som sender alle `nyeVurderinger` når ingenting er endret. Ellers blir systemforslagene lagret som
  saksbehandlers vurderinger og regnes aldri på nytt. En tom liste er gyldig, og «Bekreft» må fungere når
  løsningen er tom.
- **Skill forslag fra uklare søknader.** Merk systemforslag i `KravTabell` med «Automatisk vurdert», så
  saksbehandler ser hva systemet har vurdert og hva som mangler.
- **Avslag 11-27 per krav.** `KravTabellRadInnhold` viser en `Tag` (Aksel) «Avslag § 11-27» når
  `harAvslag11_27` er sann.
- **Informasjon om begrensningen.** Når skjemaet har mer enn ett relevant krav uten avslag 11-27, eller
  `harFlereIkkeAvslåtteKrav` er sann, viser steget en `InlineMessage`/`LocalAlert` med `status="info"`. Teksten sier at
  saken bare kan ha ett krav uten avslag etter § 11-27, at det må være kravet med senest søknadsdato, og hvilke
  krav (med søknadsdato) som må få avslag i steget for § 11-27. Steget blokkerer ikke innsending.
- **Klientvalidering** i `vurderKravUtils.ts`, speilet fra backend K1–K4:
  - K1: minst ett relevant krav
  - K2: søknaden med tidligst søknadsdato kan ikke være tilleggsopplysning
  - K3: ingen relevante krav med samme søknadsdato
  - K4: krav kan ikke krysse hverandre på grunn av sjuende ledd

  Feilene vises i `ErrorSummary` og knyttes til feltet når det går, ellers til skjemaet.

### 2. Steget for § 11-27 (`components/behandlinger/samordning/avslag11_27/`)

- Viser alle relevante krav (allerede i `avslag11_27Krav`), sortert etter søknadsdato.
- Når `kravSomMåAvslås` ikke er tom: `LocalAlert` med `status="warning"` som navngir kravene (søknadsdato) som må
  avslås før behandlingen kan gå videre. Varselet lenker til kravsteget, for tilfellet der søknaden heller skulle
  vært tilleggsopplysning.
- Klientvalidering av A1–A2 før innsending: maks ett krav uten «skal avslås», og det må være det siste.
- Når backend avviser løsningen (400), vises meldingen med den felles håndteringen i `useLøsAvklaringsbehov`.
  Sjekk at meldingen faktisk vises.
- **Togglen `Avslag11_27` fjernes.** Backend erstatter den med `KravManuellVurdering` per sak. Bytt
  `useFeatureFlag('Avslag11_27')` i `SaksmenyDropdown.tsx` og `OpprettRevurdering.tsx` til verdien per sak fra
  backend (kilden avklares, se backend.md). Fjern `Avslag11_27` fra `unleashToggles.ts`. Sjekk at
  `AvslagAndreYtelserMedDataFetching` viser kortet når backend har løftet behovet uten manuelt vurderingsbehov.

### 3. Rettighetsperiode

- `lib/utils/vurderingsbehovOptions.ts`: skjul `VURDER_RETTIGHETSPERIODE` når manuell kravvurdering er på for
  saken. Saksmenyen bruker samme verdi per sak som valget for § 11-27.
- `Rettighetsperiode.tsx` endres ikke. Uten åpent behov viser den ikke skjema, og åpne behandlinger fullføres som
  i dag.
- Hjelpeteksten om sjuende ledd i `KravBoks` sier at vurderingen nå setter rettighetsperioden.

## Tester (Vitest og Testing Library)

- `VurderKravUtils.test.ts`: K1–K4 med de samme kanttilfellene som i backend. `byggKravVurderingerFraSkjema`
  sender bare endrede og nye vurderinger, og tom liste når ingenting er endret.
- `VurderKrav.test.tsx`: infoboksen ved flere ikke avslåtte krav (med kravene som må avslås), taggen for avslag, merket
  «Automatisk vurdert», bekreftelse med tom løsning og togglen fra grunnlaget.
- `Avslag11_27.test.tsx`: varselet og listen over krav som må avslås, A1–A2 i klientvalideringen, visning av
  backendfeil.
- Test av `vurderingsbehovOptions`: `VURDER_RETTIGHETSPERIODE` er skjult når manuell kravvurdering er på.
- `SaksmenyDropdown` og `OpprettRevurdering`: valget for § 11-27 følger verdien per sak.

## Tekst og universell utforming

- Alle nye tekster (info, varsel, feilmeldinger, tag) sendes til `@forfatter` før merge.
- Varsler bruker Aksel-komponenter med riktig `status`. Feil i `ErrorSummary` lenker til feltet.

## Utrulling

Frontend rulles ut etter backend. Feltene er nye, så rekkefølgen er trygg. Ny oppførsel vises bare når
`erManuellVurderingPåskrudd` er sann. Togglen `Avslag11_27` kan først slettes i Unleash når frontend bruker
verdien per sak, ellers forsvinner valget for § 11-27 fra saksmenyen.

## Rød sone

Ingen for frontend. Klientvalideringen speiler backendregler, og backend er fasit.
