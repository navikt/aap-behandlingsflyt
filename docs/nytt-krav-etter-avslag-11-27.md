# Nytt krav etter avslag på § 11-27

Plan og beslutninger for del 1: teknisk implementasjon. Del 2 (å slå på flere krav i produksjon) ligger i
[`flere-krav-i-produksjon.md`](flere-krav-i-produksjon.md).

## Bakgrunn

Behandlingsflyt støtter i dag ikke flere krav. Mange steg antar ett krav, så en ny søknad blir automatisk vurdert
til `Tilleggsopplysning` i `KravSteg`. Grunnmuren for flere krav finnes (`KravGrunnlag.kravtidslinje()`,
`StønadsperiodeVurdering` per kravreferanse), men den brukes ikke.

Vi støtter flere krav i ett scenario: det siste kravet i forrige behandling er avslått på § 11-27, og en ny søknad
kommer inn etter dette kravet. Da skal søknaden bli et nytt krav, slik at kravtidslinjen får to segmenter.

Formålet er å kunne utforske hva som brekker. Slik analysen blir gjort, tas i del 2.

## Avgrensning

- Det gjelder bare automatisk vurdering i `KravSteg` (`vurderHelautomatisk`). `KravManuellVurdering` er utenfor
  omfanget og skal ikke slås på på en stund.
- `Sak.rettighetsperiode` røres ikke. Den fases ut til fordel for krav.
- `muligRettFra` regnes ut som ellers (`nyttKrav` i `KravSteg`).
- Ingen endringer i `kontrakt/`, databaseskjema eller Nais-manifest.
- Toggle per sak (`NyttKravEtterAvslag11_27`, variant `saksnummer`), av som standard. Ingen egen tilbakerulling:
  krav som er opprettet, blir stående hvis toggelen skrus av.
- Scenarier utenfor omfanget står under «Kjente begrensninger».

## Regel

Avslaget er en egenskap ved et krav, ikke en dato. `Avslag11_27Vurdering` er per `Kravreferanse`, og avslaget gjelder
kravets segment i kravtidslinjen. Regelen bruker derfor mengden av krav i forrige behandling som er avslått på
§ 11-27 (`AvslagSomGirNyttKrav.avslåtteKrav`).

De vedtatte kravene (forrige behandling), sortert på søknadsdato, deler tiden i segmenter. En søknad hører til
segment `i` når nøyaktig `i` vedtatte krav har søknadsdato strengt før søknadens mottaksdato. Eldste søknad i
segmentet kan bli krav:

| Segment | Betingelse | Resultat for eldste søknad |
|---|---|---|
| 0, ingen vedtatte krav | alltid | blir krav |
| 0, med vedtatte krav | mottatt før første krav | overtar første krav, som nedgraderes |
| `i > 0` | krav `i` er avslått på § 11-27 | blir nytt krav. Finnes krav `i + 1` og søknaden er mottatt før det, overtar den det kravet (nedgraderes) |
| `i > 0` | krav `i` er ikke avslått | tilleggsopplysning |

Alle andre søknader blir `Tilleggsopplysning`. Overtar en søknad et krav som er avslått på § 11-27, kastes en feil (B3). Er mengden av avslåtte krav tom (toggle av, ingen avslag eller
`forrigeBehandlingId` mangler), er resultatet identisk med oppførselen før flere krav ble støttet. Det er sikret med
en differensialtest mot en kopi av den gamle algoritmen (`KravKlassifisererTest`).

Eksempler (`KravKlassifisererTest` og `KravStegTest`):
- K1 avslått, søknad 2 kommer etter: søknad 2 blir K2. Kravtidslinjen har to segmenter.
- «1 | 3 | 2»: K1 avslått, K2 finnes. Søknad 3 er mottatt etter K1 og før K2. Den blir nytt krav, og K2 nedgraderes.
- K1 avslått, K2 innvilget, K3 avslått, søknad 4 etter K3: søknad 4 blir nytt krav.
- Søknad mottatt samme dag som et avslått krav: tilleggsopplysning (strengt etter).

Overstyring av `muligRettFra`: en søknad som overtar et krav arver kravets overstyring. Overstyring gjort i denne
behandlingen gis til det første nye kravet.

## Avslagskriterium

Kriteriet er isolert i grensesnittet `AvslagSomGirNyttKrav`, så det er lett å bytte.

Første implementasjon (`Avslag11_27FraVurderinger`) bruker gjeldende `Avslag11_27Vurdering` i forrige behandling
(`Avslag11_27Repository`) med `skalAvslås1127 == true`. Gjeldende vurdering er den nyeste per kravreferanse, som for
øvrige vurderinger per krav. Vurderingen har prioritet over samordning i `SamordningAnnenFullYtelseVilkår`, så dette er
det samme som `Vilkårtype.SAMORDNING` med `IKKE_OPPFYLT` og avslagsårsak `ANNEN_FULL_YTELSE_AVSLAG`. Et alternativ er å
lese vilkårsresultatet, men da må avslaget knyttes tilbake til et krav via kravsegmentet.

`forrigeBehandlingId` er siste ytelsesbehandling for saken. Avslag på § 11-27 er ikke bare mulig i
førstegangsbehandling: `VurderAvslag11_27Steg` ligger i den delte stegflyten, trigges av vurderingsbehovet
`VURDER_AVSLAG_11_27` som legges til manuelt, og avslag videreføres inn i revurderinger (`Avslag11_27FlytTest`).

**Avslag i inneværende behandling påvirker ikke kravene (avklart av teamet).** `KravSteg.finnAvslåtteKrav` leser
bare `forrigeBehandlingId`, aldri grunnlaget til behandlingen som kjører (`KravSteg.kt`, `AvslagSomGirNyttKrav.kt`).
Det er med vilje. Løseren lagrer `nye ∪ tidligere vedtatte` vurderinger i behandlingens eget grunnlag, og der vinner
nyeste vurdering per referanse, men det grunnlaget brukes ikke av klassifiseringen. Konsekvenser (lest i kode):
- En ny 11-27-vurdering i denne behandlingen, med utfall «ikke avslå» på et krav som er avslått i forrige behandling,
  opphever ikke avslaget i klassifiseringen. Senere søknader kan fortsatt bli nye krav.
- Et nytt avslag i denne behandlingen på et krav som ikke var avslått i forrige, gir ikke nytt krav før neste behandling.
- Gjentatte kjøringer av `KravSteg` gir samme avslåtte mengde. Steget er idempotent på dette punktet.
- `KravSteg` ligger før `VurderAvslag11_27Steg` i `Revurdering.kt`. Ved første kjøring finnes ingen ny vurdering.

Samspillet mellom ny klassifisering og 11-27-vurderinger i samme behandling er et eget funn. Se «Kjente begrensninger»
punkt 6 og «Funn: ustabile kravreferanser» i [`flere-krav-i-produksjon.md`](flere-krav-i-produksjon.md).

Forenklinger som er lette å endre i grensesnittet:
- Kriteriet sjekker ikke at § 11-27 er eneste avslagsgrunn.
- Grensen er søknadsdato: søknader mottatt samme dag som kravets søknadsdato regnes ikke som «etter».

## Struktur

- `faktagrunnlag/saksbehandler/krav/AvslagSomGirNyttKrav.kt`: grensesnittet og `Avslag11_27FraVurderinger`.
- `faktagrunnlag/saksbehandler/krav/KravKlassifiserer.kt`: ren funksjon uten IO. Tar søknader, vedtatte krav, krav fra
  denne behandlingen og avslåtte krav. Returnerer hvilke søknader som blir krav, hvilke som blir tilleggsopplysning og
  hvilke krav som nedgraderes.
- `KravSteg.vurderHelautomatisk` bruker klassifisereren og lager entitetene (`Kravreferanse.ny()`, `Instant.now()`).
- `BehandlingsflytFeature.NyttKravEtterAvslag11_27`, sjekkes med `erPåskruddForSak`.
- En logglinje når det finnes avslåtte krav. Den inneholder behandlings-id og antall, ingen personopplysninger.

## Test

- Eksisterende `KravStegTest` er uendret grønn (karakterisering), og differensialtesten i `KravKlassifisererTest`
  sammenligner mot den gamle algoritmen for 128 kombinasjoner av søknader og vedtatte krav.
- Enhetstester for `KravKlassifiserer`: alle eksemplene over, flere segmenter, overstyring og samme dag.
- `KravStegTest`: de to tidligere deaktiverte testene er aktivert, pluss toggle av, re-kjøring og søknad etter
  innvilget krav.
- Flyttest i `NyttKravEtterAvslag11_27FlytTest` (krever Docker): førstegangsbehandling avslått på § 11-27, så ny
  søknad. Én test verifiserer to relevante krav og to segmenter. En eksplorerende test driver den nye behandlingen til
  innvilgelse og markerer funn (`FUNN 1` til `FUNN 3`). Funnene er samlet i
  [`flere-krav-i-produksjon.md`](flere-krav-i-produksjon.md), og én omvei (TULL) i lovvalg er merket i testen.

## Beslutninger for å holde omfanget nede

Ikke implementert. Detaljer og testscenarier står i [`flere-krav-i-produksjon.md`](flere-krav-i-produksjon.md#beslutninger-ikke-implementert).

- **B1:** omgjøring av vedtatt avslag på § 11-27 skal hindres med en guard (`VurderAvslag11_27Løser`). Meldingen skal be
  saksbehandler kontakte teamet, som endrer kravene manuelt i et administrasjonsgrensesnitt som ikke finnes ennå. Da
  slipper vi å støtte sammenslåing av krav foreløpig.
- **B2:** avslag på § 11-27 etter innvilgelse skal fungere og må testes, særlig med samordning langt frem i tid.
- **B3 (implementert):** en ny søknad som ville nedgradert et krav som er avslått på § 11-27 (for eksempel en
  tilbakedatert søknad) gir en feil i `KravKlassifiserer`, uavhengig av segment, så utviklerne kan håndtere saken manuelt.
  Før guarden lot regelen søknaden overta kravet, og avslaget falt da bort.
- **B4:** behandlingsovergripende vurderinger (beregningstidspunkt, refusjon, andre statlige ytelser) skal valideres når et
  nytt krav lages og en tidligere vurdering er arvet.

## Kjente begrensninger

Disse er bevisst ikke løst i del 1, og må tas tak i før funksjonen kan brukes bredt.

1. **Søknad som kommer mens behandlingen som avslår er åpen.** Regelen leser vedtatte krav og avslag fra
   `forrigeBehandlingId`. En søknad som kommer før avslaget er vedtatt, blir `Tilleggsopplysning` og klassifiseres ikke
   om når avslaget er vedtatt. Dette blir mest sannsynlig et manuelt krav. Det er for komplisert å løse nå.
2. **Ny søknad etter innvilgelse, for eksempel ny kvote.** Er det siste kravet innvilget, gjør regelen ingenting, og
   søknaden blir `Tilleggsopplysning` som i dag. Scenariet «avslag, innvilgelse, flere år senere ny søknad pga. ny kvote
   og nytt avslag» er ikke støttet. Det er et eget regelsett og skal ikke gjøres i denne oppgaven. Regelen tåler at et
   senere krav (K3) er avslått etter en innvilgelse: søknad 4 etter K3 blir nytt krav, men selve K3 må komme på en
   annen måte.
3. **Vurderinger for nye krav.** Et nytt krav får automatisk `StønadsperiodeVurdering` fra
   `AvklarStønadsperiodeSteg`, som lager en vurdering per gjeldende relevant krav (`NY_STØNADSPERIODE`, start lik
   `muligRettFra`). Det steget kjører før `VurderAvslag11_27Steg`, så avslag på 11-27 stopper det ikke
   (`AvklarStønadsperiodeStegTest`). Det nye kravet får ikke automatisk `Avslag11_27Vurdering`, og trenger det ikke:
   avslaget er knyttet til kravets segment i kravtidslinjen. Avslaget på forrige krav slutter der det nye kravet
   begynner, og et krav uten vurdering gir ingen avslag (`SamordningAnnenFullYtelseVilkårTest`). Nytt avslag krever
   vurderingsbehovet `VURDER_AVSLAG_11_27`, som legges til manuelt. Når en søknad overtar et krav (1 | 3 | 2), får det
   nye kravet en ny automatisk stønadsperiodevurdering. En manuell vurdering på det nedgraderte kravet følger ikke med.
4. **Tilbakedatert søknad før et avslått krav.** Gir feil (B3) og må håndteres manuelt. Blokkerer behandlingen etter tre forsøk.
5. **Overstyring i denne behandlingen** gis bare til det første nye kravet. `KravKlassifiserer` feiler med `check` hvis
   behandlingen allerede har mer enn ett nytt krav, siden vi antar at det aldri skjer. `klassifiser` kan likevel selv
   lage flere nye krav i én kjøring (flere segmenter etter avslåtte krav), og da vil neste kjøring av steget feile.
6. **Rettighetsperiode og overstyring av `muligRettFra` med flere krav.** Overstyring av krav 2 etter at det har kommet
   inn, og tilbakestilling, gir feil validering, feil `fom` på saken eller feil krav. Se
   [`flere-krav-i-produksjon.md`](flere-krav-i-produksjon.md#funn-rettighetsperiode-og-overstyring-av-muligrettfra-med-flere-krav).
   Lest i kode, ikke bekreftet med test.
7. **Ny søknad etter at 11-27 er vurdert i samme behandling.** `KravSteg` lager `Kravreferanse.ny()` for hvert nytt krav
   ved hver kjøring. Kommer en ny søknad etter at saksbehandler har vurdert 11-27 på et krav, tilbakeføres behandlingen
   til `KravSteg`, kravet får ny referanse, og 11-27-vurderingen ligger igjen på den gamle. Den faller ut av
   vilkårstidslinjen, og det nye kravet mangler vurdering. `VurderAvslag11_27Steg.erTilstrekkeligVurdert` sjekker bare at
   et grunnlag finnes, så behovet er ikke nødvendigvis åpent for det nye kravet. Lest i kode, ikke bekreftet med test.
   Beslutning (mest sannsynlig): referansen gjøres ikke stabil. `erTilstrekkeligVurdert` skal i stedet oppdage utdatert
   referanse, slik at behovet løftes på nytt. Ikke implementert.
   Detaljer i [`flere-krav-i-produksjon.md`](flere-krav-i-produksjon.md#funn-ustabile-kravreferanser-ved-ny-kjøring-av-kravsteg).

## Rød sone

`KravKlassifiserer` er kjernelogikk og et nytt konsept. Utvikleren har bedt om at nav-pilot implementerer den, og
reviewer etterpå. Sjekkliste for rød sone ligger i PR-beskrivelsen.

## Fase 3 (review)

Hoppet over etter eksplisitt ønske om å gå rett til implementasjon. Endringen har ingen nye personopplysninger,
ingen endret auth og ingen nye endepunkter. Toggelen er av som standard.
