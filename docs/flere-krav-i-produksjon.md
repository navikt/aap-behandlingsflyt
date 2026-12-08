# Flere krav i produksjon

Overordnet plan for del 2. Den detaljerte analysen tas i en egen sesjon. Del 1 er beskrevet i
[`nytt-krav-etter-avslag-11-27.md`](nytt-krav-etter-avslag-11-27.md).

## Mål

Alle steg skal kunne forholde seg til flere relevante krav, slik at toggelen `NyttKravEtterAvslag11_27` kan skrus
på i prod, først per sak og siden for alle.

## Arbeidsløp

1. **Kartlegg stegene.** Slå på toggelen i testene og la flyttestene feile. Klassifiser hvert steg som
   krav-bevisst, avhengig av `Sak.rettighetsperiode` eller trenger endring. Kjente steder:
   - `FatteVedtakSteg` (avslagskontroll for hele rettighetsperioden)
   - `LovvalgMedlemskapVurderingService` (TODO om vurdering per krav)
   - `AvklarStønadsperiodeSteg` (alle søknadskrav blir `NY_STØNADSPERIODE`)
   - `VurderLovvalgSteg`, `VurderAlderSteg`, `VurderSykdomSteg`, `FastsettGrunnlagSteg`, `SamordningAvslagSteg`
     (bruker `Sak.rettighetsperiode` via `FlytKontekstMedPeriodeService`)
   - `KravSteg` (antakelsen om ett krav i `vurderHelautomatisk`, og validering mot samtidig migrert krav)
2. **Avklaringsbehov per krav.** Avklar om `NyttKravPeriodiserteAvklaringsbehov` skal slås på, og hva som mangler
   for at periodiserte behov virker med to segmenter. `RelevantKravType.AVSLAG` kan ignoreres: det er en kravtype for
   stønadsperioden og betyr ikke det samme som avslag i saken i kravperioden.
3. **Utgående data.** Sjekk at to segmenter ikke gir feil resultat i vedtaksbrev (`VedtakDokumentGenerator`),
   forvaltningsmelding (`SendForvaltningsmeldingSteg`), hendelser (`BehandlingHendelseServiceImpl`) og kvote
   (`KvoteService`). Avklar om statistikk, oppgave, tilgang eller utbetaling berøres. Kravtidslinjen vises
   ikke i `kontrakt/`, men i `KravGrunnlagApi` og `StønadsperiodeGrunnlagApi`.
4. **Saksbehandlerflaten.** `KravGrunnlagApi` og `StønadsperiodeGrunnlagApi` (og frontend) må tåle to krav.
5. **Utvid regelen.** Når stegene er klare, vurder om regelen skal gjelde flere scenarier enn avslag på § 11-27, og
   om kravet om automatisk vurdering kan erstattes av manuell vurdering (`KravManuellVurdering`).
6. **Utrulling.** Dev per sak, deretter noen saker i prod, deretter bredere. Hvert trinn har exit-kriterium: kjente
   funn fra steg 1 til 4 er lukket eller bevisst akseptert.

## Beslutninger (ikke implementert)

Fattet av teamet for å holde omfanget nede. Ingen av dem er gjort i kode eller tester ennå.

### B1: Omgjøring av avslag på § 11-27 skal hindres

Et avslag på § 11-27 som er vedtatt for et krav kan ikke gjøres om til innvilgelse. Da slipper vi foreløpig å støtte
at krav slås sammen: omgjøres avslaget på krav 1 mens krav 2 finnes, blir krav 1 relevant igjen og overlapper krav 2.
(Dette er vår tolkning av «merging». Se åpne spørsmål.)

Forslag til guard (ikke gjort):
- **Hvor:** `VurderAvslag11_27Løser.løs`. Sammenlign de innsendte vurderingene mot gjeldende vurderinger i forrige
  behandling (`Avslag11_27Repository`, per `Kravreferanse`). Avvis en vurdering med `skalAvslås1127 == false` når
  forrige behandling har `true` for samme krav.
- **Feil:** `UgyldigForespørselException` (blir HTTP 400, som repoets konvensjon for brukerfeil). Meldingen skal si at
  omgjøring av avslag på § 11-27 ikke støttes, og at saksbehandler må kontakte teamet slik at kravene kan endres manuelt.
  Et administrasjonsgrensesnitt for dette finnes ikke ennå.
- **Gjelder bare vedtatte avslag.** Et avslag som er lagt inn i samme behandling og ikke er vedtatt, kan fortsatt endres.
  Å videreføre et vedtatt avslag, og å endre begrunnelsen uten å endre utfallet, skal fortsatt gå.
- **Testen som må endres:** `Avslag11_27FlytTest` («revurdering - tidligere avslag 11-27 videreføres eller kan
  overstyres») asserterer i dag at en ny vurdering i revurdering overstyrer forrige avslag. Den må i stedet forvente
  avvisning. Videreføringsdelen av testen beholdes.
- **Å undersøke:** andre veier som kan gjøre om et avslag (tilbakeføring til steget, trukket søknad,
  `KravManuellVurdering` når den slås på, overstyring av `muligRettFra` på et avslått krav).

### B2: Avslag på § 11-27 etter innvilgelse skal fungere

Avslag etter innvilgelse på samme krav skal ikke sperres. Forslaget om å sperre det er forkastet. Det må testes at det
fungerer, særlig når samordningen ligger langt frem i tid.

**Testscenario (ikke skrevet):**
1. Førstegangsbehandling innvilges. Samordning med annen ytelse (andre statlige ytelser eller samordning med
   gradering) har en periode langt frem i tid, utenfor det som utbetales i dag.
2. En omgjøring: revurdering med `VURDER_AVSLAG_11_27` og `skalAvslås1127 = true`.
3. Revurderingen skal kunne kjøres til vedtak uten feil i beregning, samordning, underveis, utbetaling eller brev.

**Forventet (må bekreftes med teamet, se åpent spørsmål 12):** vilkåret `SAMORDNING` er `IKKE_OPPFYLT` med
`ANNEN_FULL_YTELSE_AVSLAG`, og behandlingen avsluttes med riktig vedtak.

**Status:** en enkel variant uten samordning er kjørt som eksperiment. Første behandling ble innvilget og `AVSLUTTET`.
Revurderingen åpnet `VURDER_AVSLAG_11_27`, avslaget ble godtatt, og behandlingen nådde `FORESLÅ_VEDTAK`. Den ble ikke
kjørt til vedtak. Samordning langt frem i tid er ikke testet. Avslaget ble lagt på hele kravets periode fra kravets
start til slutten, altså også over perioden som allerede var innvilget.

### B3: Guard mot søknad som ville nedgradert et avslått krav (implementert)

Funn: `KravKlassifiserer` lot en søknad som er eldre enn et krav overta kravet, uavhengig av om kravet var avslått på
§ 11-27. Da ble det avslåtte kravet nedgradert til `Tilleggsopplysning`, avslaget falt bort (vurderingen peker på et
krav som ikke lenger er relevant), og det nye kravet hadde ingen avslagsvurdering. Det var i praksis en omgjøring av
avslaget som gikk utenom B1, og det kunne gi to relevante krav uten avslag.

Juridisk er en søknad mottatt før et avslått krav ikke det samme kravet. Det gir mening at avslaget ikke skal gjelde den
nye søknaden, men da blir tilleggsopplysningslogikken pussig: et avslått krav ville blitt en tilleggsopplysning til det
nye. Dette lukter manuell vurdering, som vi ikke har skikkelig støtte for ennå.

**Beslutning og implementasjon:** en generell guard, uten spesialhåndtering av segment 0. Når klassifisereren avgjør at
en søknad overtar et krav, og kravet er avslått på § 11-27, kastes
`IllegalStateException("[Utviklerfeil] ...")` (repoets konvensjon for invarianter). Meldingen har kravreferanse,
søknadens mottaksdato og kravets søknadsdato, ikke personopplysninger. Utviklerne plukker opp feilen og håndterer saken
manuelt til vi har støtte for manuell vurdering.

- **Hvor:** `KravKlassifiserer.klassifiser`, i løkken over segmentene, rett etter at `finnKravISegment` har valgt hvilket
  krav som overtas.
- **Hva som ikke berøres:** søknad etter et avslått krav (blir nytt krav), søknad som overtar et krav som ikke er
  avslått (1 | 3 | 2 med innvilget krav 2, og tilbakedatert søknad før et innvilget krav), og saker uten avslåtte krav eller
  med toggelen av. Uten avslåtte krav er oppførselen identisk med før (differensialtesten er uendret).
- **Konsekvens:** et unntak i `KravSteg.utfør` ruller tilbake steget. Jobben prøves tre ganger og blokkerer deretter
  behandlingen til drift griper inn. Søknaden er da allerede lagret som `MottattDokument`. Feilen må være synlig i logg
  eller alarm, og vi må vite hvordan behandlingen frigjøres (åpent spørsmål 13).
- **Tester:** `KravKlassifisererTest` (første krav avslått, eneste krav avslått, søknad mellom to avslåtte krav, første
  krav ikke avslått, og at guarden ikke slår til når ingenting nedgraderes) og `KravStegTest` (feil med toggle på,
  uendret oppførsel med toggle av). Flyttestene er grønne.

### B4: Validering av behandlingsovergripende vurderinger når nytt krav lages

Funn: beregningstidspunkt (og refusjon og andre statlige ytelser) er behandlingsovergripende og lagres bare som det
saksbehandler sender inn. Har et tidligere krav vært innvilget før det ble avslått (B2), ligger den gamle vurderingen
i grunnlaget når den nye behandlingen starter (`tilbakestillGrunnlag` og `kopier`). Behovet åpnes uansett
(`oppdaterAvklaringsbehov` oppretter det når `vedtakBehøverVurdering` er sann og det ikke finnes noe behov), så det
hoppes ikke over i det stille. Men løseren (`FastsettBeregningstidspunktLøser` og de andre) lagrer innholdet uten å
sammenligne med forrige vurdering eller med det nye kravet. Saksbehandler kan dermed bekrefte en gammel dato som hører
til det avslåtte kravet, og beregningen blir feil for det nye. `BeregningstidspunktVurdering` har heller ingen
`vurdertIBehandling`, så det er ikke enkelt å se om vurderingen er ny. Dette er lest i koden, ikke prøvd.

**Beslutning:** vi skal ha validering i disse tilfellene. Når behandlingen har fått et nytt krav og det finnes en
vurdering arvet fra forrige behandling, skal løsningen være en bevisst vurdering for det nye kravet. Hva som skal
valideres er ikke avklart (åpent spørsmål 14).

Kandidater (ikke valgt):
- Avvis en løsning som er identisk med den arvede vurderingen, slik at saksbehandler må ta stilling. Svak: en uendret
  dato kan være riktig.
- Krev at datoen er forenlig med det nye kravet. Hva «forenlig» betyr for beregningstidspunktet er et fagspørsmål.
- Krev at det lagres hvilken behandling og hvilket krav vurderingen gjelder (`vurdertIBehandling`, kravreferanse).
  Dette er også veien mot beregningstidspunkt per krav.
- For andre statlige ytelser: valider at perioder som gjelder et krav som har gitt ytelse ikke fjernes ved en feil.

## Funn fra flyttest

Kilde: `NyttKravEtterAvslag11_27FlytTest` (Postgres). Scenario: førstegangsbehandling avslått på § 11-27, så ny
søknad. Kontroll: samme scenario med toggelen av gir bare `SKRIV_VEDTAKSBREV` i den nye behandlingen.

Endringer i krav og stønadsperiode er gjort i del 1. Alt under er utenfor kravene og stønadsperioden, og er bare
dokumentert og markert i testen (`FUNN n`). Hvert funn har en verifiseringsgrad:
- **Eksperiment:** kjørt i flyttesten.
- **Lest i kode:** funnet ved å lese koden, ikke bekreftet med kjøring.
- **Antakelse:** ikke verifisert.

| # | Hvor | Funn | Status i testen |
|---|---|---|---|
| 1 | Lovvalg og medlemskap | Det nye kravet åpner `AVKLAR_LOVVALG_MEDLEMSKAP`. Se «Funn 1: lovvalg» under. | **Omvei (TULL).** `løsLovvalgHeleRettighetsperioden`. Testen asserterer at lovvalg er eneste åpne behov rett etter søknaden. |
| 2 | Sykdom, bistand, refusjon, sykdomsbrev, bekreft, kvalitetssikring, beregningstidspunkt, oppholdskrav, andre statlige ytelser | De åpnes av det nye kravet, men ikke i kontrollen. Se «Funn 2» under. | Ingen omvei. Settet og rekkefølgen er fastlåst. |
| 3 | Vilkår i første krav sin periode | Alle vilkår i perioden er uendret mellom første og ny behandling (utfall og avslagsårsak). | Asserteres. |

Verifisert for innvilgelse av det nye kravet: behandlingen blir `AVSLUTTET` med `VEDTAK_INNVILGELSE`, rettighetstype
finnes fra det nye kravets startdato og ikke i det avslåtte kravets periode, og avslaget på § 11-27 gjelder bare det
første kravet. Andre vilkår (alder, kvote, sykepengeerstatning) er `IKKE_OPPFYLT` på samme måte som for en vanlig
innvilgelse. Utbetaling, brevinnhold, statistikk og oppgave er ikke undersøkt. Sykdomsvilkåret er `IKKE_OPPFYLT` for
hele perioden i førstegangsbehandlingen i testoppsettet. Det er uendret, men oppsettet er ikke realistisk for en sak
som bare er avslått på § 11-27.

### Funn 1: lovvalg

**Årsak (eksperiment):** flagget `HentInnLovvalgRegisterdataForNyesteAktuelleKrav` er ikke på i testens unleash.
Slått på åpnes ikke lovvalg i den nye behandlingen. Første åpne behov er da `AVKLAR_SYKDOM`, og resten av flyten
går til innvilgelse uten omveien, med uendrede vilkår i første krav sin periode.

**Mekanisme (lest i kode):**
- `VurderLovvalgSteg` beregner delvurderinger for hver stønadsperiodestart, altså én per krav (`utledRelevanteDatoer`).
- Delvurderingen for en dato er automatisk godkjent bare hvis inntektsgrunnlaget har en post for datoen
  (`LovvalgMedlemskapVurderingService`, oppslag på `relevantDato`).
- `LovvalgMedlemskapInformasjonskrav` henter bare inntekt for `Sak.rettighetsperiode.fom` når flagget er av. Det nye
  kravets dato mangler dermed inntekt, delvurderingen blir ikke automatisk godkjent, og perioden mangler både
  automatisk og manuell vurdering.
- TODO-en «må gjøres per krav» i `LovvalgMedlemskapVurderingService` er altså ikke selve feilen. Oppslaget bruker
  datoen som sendes inn. Manglende data er årsaken.
- `AvklarPeriodisertLovvalgMedlemskapLøser` validerer at forrige behandlings manuelle vurderinger pluss de nye dekker
  hele `Sak.rettighetsperiode`. Automatiske vurderinger lagres separat (`LovvalgDelvurderingRepository`) og teller
  ikke med. Er det første kravet vurdert automatisk, er det derfor umulig å løse bare det nye kravets periode.
  Dette er ikke berørt av flagget, men det er bare relevant hvis det nye kravet fortsatt må vurderes manuelt.

**Forslag til kodeendringer (ikke gjort):**
1. Slå på `HentInnLovvalgRegisterdataForNyesteAktuelleKrav` for sakene som skal ha funksjonen. Sjekk først om flagget
   allerede er på i prod. Fjern deretter omveien i flyttesten og la `FUNN 1`-assertionen snus til at lovvalg ikke
   åpnes. Det er den enkleste løsningen og krever ingen kodeendring i lovvalg.
2. Hvis det nye kravet likevel kan trenge manuell lovvalgsvurdering (for eksempel når inntekt mangler):
   `AvklarPeriodisertLovvalgMedlemskapLøser.løs` og valideringen i `LovvalgMedlemskapGrunnlag` bør kontrollere dekning
   mot manuelle vurderinger pluss automatisk vurderte perioder, ikke bare manuelle. Da kan første krav beholde sin
   automatiske vurdering mens bare den nye perioden vurderes.
3. Legg til en test i `LovvalgMedlemskapInformasjonskravTest` eller `LovvalgMedlemskapVurderingServiceTest` som viser
   at manglende inntektspost for `relevantDato` gir ikke-automatisk vurdering.

### Funn 2: øvrige behov

**Felles årsak (lest i kode, støttet av kontrollen):** § 11-27-avslaget er knyttet til første krav sin
`Kravreferanse` (`Avslag11_27Vurdering`, `tilTidslinje`). Et nytt krav får ny referanse og et eget segment i
kravtidslinjen. På det segmentet finnes det ingen avslagsvurdering, så `TidligereVurderinger` ser mulig
behandlingsgrunnlag, og stegene åpner behov for en periode som ikke var vurdert i forrige behandling. En
`Tilleggsopplysning` endrer ikke kravtidslinjen, så avslaget gjelder fortsatt hele den gamle perioden, og
`girIngenBehandlingsgrunnlag` stopper stegene.

`NyttKravPeriodiserteAvklaringsbehov` er ikke på i testen, så det er ikke den som åpner de periodiserte behovene.

| Behov | Steg og betingelse (lest i kode) |
|---|---|
| `AVKLAR_SYKDOM`, `AVKLAR_BISTANDSBEHOV`, `AVKLAR_OPPHOLDSKRAV` | Periodisert oppdatering (`oppdaterAvklaringsbehovForPeriodisertYtelsesvilkår`). Perioden til det nye kravet er relevant og var ikke vurdert i forrige behandling. |
| `REFUSJON_KRAV`, `FASTSETT_BEREGNINGSTIDSPUNKT`, `SAMORDNING_ANDRE_STATLIGE_YTELSER` | Behandlingsovergripende. Steget stopper først på avslags- og grunnlagsvakten, og åpner behovet når vakten ikke lenger treffer og `MOTTATT_SØKNAD` er relevant. |
| `SKRIV_SYKDOMSVURDERING_BREV`, `BEKREFT_VURDERINGER_OPPFØLGING`, `KVALITETSSIKRING` | Følger av at sykdom og bistand åpnes. `KVALITETSSIKRING` krever også faktisk førstegangsbehandling, som `BehandlingService` utleder for en revurdering uten rett. |

**Er det riktig å løse med bare det nye kravets startdato?**
- Sykdom, bistand og oppholdskrav: ja (lest i kode). Løserne slår sammen forrige behandlings vurderinger med de nye.
  Flyttesten viser uendrede vilkår i første krav sin periode (eksperiment).
- Beregningstidspunkt: modellen har én dato per behandling, og løseren lagrer bare den innsendte datoen. I
  førstegangsbehandlingen er det ikke lagret noen vurdering (avslått), så det finnes ingenting å miste i dette
  scenarioet (eksperiment). Skal et krav med vedtatt beregningstidspunkt få et nytt krav, vil den nye datoen
  erstatte den gamle for hele saken (lest i kode, ikke prøvd).
- Refusjon og andre statlige ytelser: modellene har periodedata, og repositoryene deaktiverer eksisterende grunnlag
  ved lagring, så løserne lagrer bare det nye. I testen er begge uten perioder (refusjon har bare `harKrav` og
  `navKontor`, andre statlige har tomme perioder), så vi kan ikke se om perioder fra første krav går tapt. Antakelse
  uten bevis.

**Forslag til kodeendringer (ikke gjort):**
1. **Beregningstidspunkt:** avklar om datoen skal være felles for saken eller per krav. Hvis per krav, må
   `BeregningstidspunktVurdering` og `FastsettBeregningstidspunktLøser` knyttes til kravreferanse, og
   `BeregningAvklarFaktaSteg.erTilstrekkeligVurdert` må sjekke hvert krav.
2. **Refusjon:** `RefusjonkravLøser` bør slå sammen eksisterende vurderinger med nye ved lagring hvis refusjon skal
   gjelde per periode. Avklar først om refusjon er per sak.
3. **Andre statlige ytelser:** `AvklarSamordningAndreStatligeYtelserLøser` bør bevare historiske perioder når en ny
   vurdering lagres, og `SamordningAndreStatligeYtelserSteg` bør beregne behov per krav.
4. **Oppholdskrav:** `VurderOppholdskravSteg` starter vilkårsvurderingen ved `rettighetsperiode.fom` til `Tid.MAKS`,
   selv om manuelle vurderinger er periodisert. Bruk kravsegmentene hvis hvert krav skal ha eget vilkårsgrunnlag.
5. **Utvid flyttesten** med data i refusjon og andre statlige ytelser i første behandling, og assert at de er
   uendret i den nye. Uten det er punktene 2 og 3 uverifisert.

**Avklart av teamet:**
- `HentInnLovvalgRegisterdataForNyesteAktuelleKrav` er på i prod, så omveien i lovvalg (`FUNN 1`) forsvinner når
  testens unleash får samme flagg.
- Sykdomsbrev og bekreft vurderinger skal gjøres hver gang sykdomssteget har en ny vurdering, uavhengig av krav.
  Det stemmer med dagens oppførsel, og krever ingen endring.
- Beregningstidspunkt, refusjon og andre statlige ytelser skal på sikt være per krav, men er ikke implementert slik.
  Se «Analyse: er det trygt at beregningstidspunkt, refusjon og andre statlige ytelser ikke er per krav?» under.

## Analyse: er det trygt at beregningstidspunkt, refusjon og andre statlige ytelser ikke er per krav?

Kort svar: ja i scenarioet vi støtter (alle tidligere krav er avslått), men bare så lenge ingen tidligere krav har gitt
ytelse. Klassifisereren sjekker ikke det vilkåret i dag.

Hvorfor det går fint når første krav er avslått:
- Det avslåtte kravet gir ingen ytelse. Vedtaket for første behandling har `virkningstidspunkt = null`, og det er
  ingen rettighetstype i perioden (eksperiment). Det finnes derfor ingen utbetaling, ingen beregning og ingen brev
  som avhenger av en dato eller vurdering for det avslåtte kravet.
- Den nye behandlingen regnes som faktisk førstegangsbehandling (`BehandlingService.utledFaktiskBehandlingstype`,
  fordi forrige behandling ikke ga rett). Alle tre behovene åpnes derfor som første gang, og de nye vurderingene er
  de første som gjelder en ytelse.

| Behov | Lagring og bruk | Hva skjer når det nye kravet løses | Trygt nå? |
|---|---|---|---|
| Beregningstidspunkt | Én `BeregningstidspunktVurdering` per behandling (én dato). Brukes av beregning, brev og vilkårsoppsummering. Steget åpner når det ikke finnes en vedtatt vurdering (`!eksistererVedtattVurdering(forrige)`), og første behandling har ingen (eksperiment: `null`). | Den nye datoen blir den eneste. | Ja. Det finnes ingen dato for det avslåtte kravet å miste. |
| Refusjon | Liste av `RefusjonkravVurdering` (`harKrav`, `navKontor`, uten perioder i praksis). `IverksettVedtakSteg` bruker vurderingen og tidligste virkningstidspunkt i saken til å opprette oppfølgingsoppgave for sosial refusjon. | Vurderingen settes på nytt. Tidligste virkningstidspunkt i saken er det nye kravets (første vedtak er avslag med `virkning = null`, det nye har virkning på kravdatoen), så oppgaven opprettes som for en vanlig førstegangsinnvilgelse (eksperiment). | Ja. |
| Andre statlige ytelser | `SamordningAndreStatligeYtelserVurdering` med perioder. Brukes av utbetaling, brev, vedtaksdokument og statistikk til å redusere ytelsen per periode. Løseren erstatter hele vurderingen. | Perioder fra første behandling kommer bare med hvis saksbehandler tar dem med. I testen er listen tom (kan ikke vise tap). Perioder i det avslåtte kravets periode er uten betydning, siden det ikke utbetales noe der. | Ja for det avslåtte kravet. Uverifisert hvis saksbehandler sender inn perioder bare for det nye kravet og tidligere perioder gjelder et krav som ga ytelse. |

Når det ikke er trygt:
- **Ytelse i tidligere krav.** Klassifisereren lager nytt krav når *siste* vedtatte krav er avslått på § 11-27. Den
  sjekker ikke at *alle* tidligere krav er avslått. Hvis et tidligere krav har gitt ytelse, vil det nye kravets
  vurderinger av beregningstidspunkt og andre statlige ytelser overskrive dem for hele behandlingen. Det gjelder også
  refusjon, hvis tidligste virkningstidspunkt ligger i en tidligere behandling (da opprettes ingen oppgave).
- **Avslag etter innvilgelse er mulig og skal fungere (B2).** Et krav kan innvilges og utbetales, og så avslås på
  § 11-27 i en senere revurdering. Eksperiment: første behandling innvilget (`AVSLUTTET`, virkning fra kravdatoen), så
  manuell revurdering med `VURDER_AVSLAG_11_27`. Behovet åpnes, avslaget godtas, og `SAMORDNING` blir `IKKE_OPPFYLT`
  med `ANNEN_FULL_YTELSE_AVSLAG` fra kravets start til slutten. Det finnes ingen sperre i `VurderAvslag11_27Steg`,
  `VurderAvslag11_27Løser` eller valideringen, og det er ønsket. Da kan et tidligere krav ha gitt ytelse før det ble
  avslått. Nytt krav etter et slikt avslag kan derfor overskrive beregningstidspunkt og andre statlige ytelser fra
  det tidligere kravet. Det er åpent spørsmål 2.
- **Tilbakedatert søknad som overtar et avslått krav (B3).** Avslaget faller bort, og du kan få to relevante krav uten
  avslag. Da stemmer ikke antakelsen om at beregningstidspunktet følger «det ene kravet som ikke er avslått».
  Guard er implementert (B3).
- **Arvet vurdering etter innvilgelse og avslag (B4).** Beregningstidspunktet følger ikke kravet i kode, bare saksbehandlers
  valg. Validering er besluttet, ikke implementert.
- **Delvis avslag (åpent spørsmål 12).** Dekker avslaget bare deler av kravets periode, har kravet fortsatt ytelse, og det
  trengs to beregningstidspunkt.
- **1 | 3 | 2 når krav 2 er innvilget.** Søknad 3 overtar krav 2. Beregningstidspunkt og andre statlige ytelser
  vurderes på nytt (behovene åpnes), og saksbehandler fastsetter dem for krav 3. Det er riktig, siden krav 3 erstatter
  krav 2, men det er ikke per krav.

Forslag (ikke gjort, se «Åpne spørsmål»):
1. Guard mot omgjøring av vedtatt avslag på § 11-27 (B1). Avslag etter innvilgelse sperres ikke (B2).
2. I `KravKlassifiserer`: lag bare nytt krav når alle vedtatte krav før søknaden er avslått, ellers behandle søknaden
   som tilleggsopplysning. Utsatt.
3. Når beregningstidspunkt, refusjon og andre statlige ytelser gjøres per krav, kan vilkårene over fjernes.
4. Utvid flyttesten med data i refusjon og andre statlige ytelser i første behandling, og assert at de er bevart eller
   bevisst erstattet.

## NyttKravPeriodiserteAvklaringsbehov og branchen `periodisert-avklaringsbehov-validering`

Bakgrunn: toggelen `NyttKravPeriodiserteAvklaringsbehov` er ikke på i prod, men skal på. Den påvirker to steder:
`AvklaringsbehovService.nårEndringIKrav` (perioder der kravreferansen har endret seg må vurderes på nytt) og
`AvklaringsbehovValidering.nårKravHarLøsning` (hvert krav må ha en vurdering som starter innenfor kravets periode,
som `harVurderingForKrav`). Det siste er mekanismen for «ny vurdering på eller etter kravtidspunkt».

**Eksperimenter** (flyttesten med `HentInnLovvalgRegisterdataForNyesteAktuelleKrav` og
`NyttKravPeriodiserteAvklaringsbehov` på). Branchen ble testet i en kopi av repoet med `main` og branchen slått
sammen, fordi den ikke kunne slås sammen rent (se under).

| Variant | Resultat |
|---|---|
| `main` med toggelen på | **Feiler** når sykdom løses med det nye kravets startdato: «Mangler vurderinger på eller etter dato 07.09.2026 på grunn av krav». Datoen er det *første* kravets. `validerMotKravPerioder` krever en vurdering i hvert kravs periode, også i det avslåtte kravets, der sykdom ikke er relevant. Første behandling har ingen sykdomsvurdering lagret (eksperiment: tom liste), så kravet kan ikke dekkes uten å vurdere sykdom i den avslåtte perioden. |
| `main` + branchen, toggelen på | **Flyttesten går grønt.** Alle behov løses med det nye kravets startdato, vilkårene i det første kravets periode er uendret, og det nye kravet får rettighetstype. Lovvalg åpnes ikke. |
| `main` + branchen, 1 \| 3 \| 2 (krav 2 innvilget, søknad 3 mellom krav 1 og 2) | Søknad 3 overtar krav 2, krav 2 nedgraderes, `AVKLAR_SYKDOM` åpnes først. Sykdom løst fra søknad 3 sin dato godtas, og `AVKLAR_BISTANDSBEHOV` åpnes etterpå. Behandlingen ble ikke kjørt til vedtak. |

Branchen løser altså det gapet vi fant: kravdekning kreves nå bare i perioder der vilkåret er relevant
(`perioderVilkåretErRelevant`), ikke i hele kravtidslinjen, og ikke for «ekte frivillige» behov.

**Mulige feil og mangler på branchen** (ikke rettet):
1. **Ikke oppdatert mot `main`.** Merge gir konflikt i `AvklaringsbehovValideringTest`. Branchens
   `AvklaringsbehovValideringTest` og `KravDatoFlyttetFramoverFlytTest` kompilerer ikke mot `main` (`muligRettFra` og
   `søknadsdato` på `RelevantKrav`, `gjeldendeRelevanteKrav` på `KravGrunnlag`, `JournalpostId?`). Branchen må
   rebases før den merges.
2. **Inarvede vurderinger teller som kravdekning (lest i kode, ikke verifisert med eksperiment).** `harVurderingForKrav`
   godtar enhver vurdering som starter innenfor kravets periode, også en som er arvet fra forrige behandling. Når
   søknad 3 overtar krav 2 (1 | 3 | 2) ligger krav 2 sin vurdering (start på krav 2 sin dato) innenfor krav 3 sin
   periode. Da er krav 3 «dekket» av en gammel vurdering, og bare gapet mellom krav 3 og krav 2 må vurderes på nytt.
   Er ønsket at krav 3 *alltid* skal ha en ny vurdering fra sin startdato, må kravet være at en vurdering fra
   *denne behandlingen* starter innenfor kravets periode (`vurdertIBehandling == behandlingId`) for krav der
   referansen er endret (samme sammenligning som `nårEndringIKrav`).
3. **Kravdekning forutsetter stønadsperiode.** `nårKravHarLøsning` bygger kravperiodene fra stønadsperiodene i
   behandlingen. Det fungerer fordi `AvklarStønadsperiodeSteg` kjører før periodiserte steg. Rekkefølgen må bevares.
4. **`hentLagredeLøstePerioder` er fjernet** i andre commit, og dekning regnes nå bare fra `hentVurderinger(forrige)`.
   Det fungerer for sykdom, bistand og oppholdskrav i scenarioet. Andre periodiserte løsninger er ikke testet.

**Hva som skal til for å støtte scenarioet i flyttesten med toggelen på:**
1. Rebase og merge `periodisert-avklaringsbehov-validering` (punkt 1 over).
2. Slå på `HentInnLovvalgRegisterdataForNyesteAktuelleKrav` og `NyttKravPeriodiserteAvklaringsbehov` i testens
   unleash, og la `erPåskruddForSak` returnere sant også for den siste (den brukes per sak, variant `saksnumre`).
3. Fjern omveien `løsLovvalgHeleRettighetsperioden`, og snu `FUNN 1`-assertionen til at lovvalg ikke åpnes.
4. Legg til en 1 | 3 | 2-flyttest (krav 2 innvilget, så søknad 3). Eksperimentet viser at kravet overtas riktig, men
   behandlingen er ikke drevet til vedtak.
5. Avklar punkt 2 under «Mulige feil og mangler» (se «Åpne spørsmål»).

## Funn: ustabile kravreferanser ved ny kjøring av KravSteg

Gjelder den automatiske banen i `KravSteg` (`vurderHelautomatisk`), når manuell kravvurdering ikke er på og saken ikke
har migrert krav. Verifiseringsgrad: **lest i kode**. Ingen test dekker kombinasjonen.

**Utgangspunkt (avklart av teamet):** avslag på § 11-27 i inneværende behandling skal ikke påvirke kravene i samme
behandling. `finnAvslåtteKrav` leser derfor forrige behandling med vilje.

**Problem:** koblingen mellom krav og 11-27-vurdering er eksakt `Kravreferanse`, og referansen er ikke stabil.

1. `KravSteg.nyttKrav` lager `Kravreferanse.ny()` (`UUID.randomUUID()`) for hvert klassifisert nytt krav, ved hver kjøring.
2. `KravRepositoryImpl.lagre` deaktiverer aktivt grunnlag og lagrer et nytt når grunnlaget er ulikt. Med tilfeldig
   referanse er det ulikt selv når søknadene og klassifiseringen er uendret.
3. `KravSteg` kjenner ikke `Avslag11_27Repository` og avstemmer ikke 11-27-vurderinger mot nye referanser.
4. 11-27-vurderinger kobles til krav i `VurderingForKrav.tidslinje` (oppslag på `referanse` mot `kravtidslinjen()`).
   Vurderinger uten gjeldende krav tas ikke med i tidslinjen (`SamordningAnnenFullYtelseVilkår`, `TidligereVurderingerImpl`).
   De slettes heller ikke, og `Avslag11_27GrunnlagApi` returnerer alle lagrede vurderinger.
5. Tilbakeføring kjører ingen kode (`StegOrkestrator.utførTilbake` setter bare `TILBAKEFØRT`). Callbacken
   `tilbakestillGrunnlag` i `VurderAvslag11_27Steg` kalles bare når avklaringsbehovet ikke lenger trengs.
6. `erTilstrekkeligVurdert` i `VurderAvslag11_27Steg` sjekker bare at det finnes et 11-27-grunnlag, ikke at hvert
   gjeldende krav har en vurdering.

**Scenario:**
1. Forrige behandling har krav `R` med 11-27-avslag.
2. Ny søknad i denne behandlingen gir nytt krav `R2`. Saksbehandler vurderer 11-27 på `R2`. Alt er konsistent så langt.
3. En ny søknad kommer inn i samme behandling. `SøknadInformasjonskrav` gir `ENDRET`, flyten tilbakeføres til
   `KravSteg`, og klassifiseringen kjører på nytt.
4. Samme søknad får referansen `R2′`. Vurderingen ligger fortsatt på `R2`.

**Resultat:** en foreldreløs 11-27-vurdering (ingen gjeldende krav), og et gjeldende krav (`R2′`) uten vurdering. Hva som
skjer med avklaringsbehovet, avhenger av behovets status og vurderingsbehovene i behandlingen. Avslaget på `R` fra
forrige behandling berøres ikke.

**Ikke undersøkt:**
- Om `KravSteg` hopper over lagring når klassifiseringen gir samme søknader. Hvis ikke, kan det samme skje også uten
  toggelen `NyttKravEtterAvslag11_27`, for eksempel ved ny søknad etter en 11-27-vurdering på det første kravet.
- Andre vurderinger knyttet til `Kravreferanse` (for eksempel `StønadsperiodeVurdering` og periodiserte vurderinger) og
  om de rammes på samme måte.
- Manuell kravvurdering (`KravManuellVurdering`) og migrerte krav. Banene er ikke undersøkt.

**Beslutning (teamet, mest sannsynlig):** kravreferansen for nye krav trenger ikke være stabil. Løsningen er at
avklaringsbehovet løftes på nytt, og at `erTilstrekkeligVurdert` oppdager at en vurdering peker på en utdatert
kravreferanse. Ikke implementert.

**Retning for kodeendringer (ikke gjort, rød sone):**
1. **Oppdag utdatert referanse.** `VurderAvslag11_27Steg.erTilstrekkeligVurdert` skal være sann bare når hvert gjeldende
   søknadskrav (`kravGrunnlag.gjeldendeSøknadKrav()`) har en gjeldende 11-27-vurdering på sin referanse. En vurdering på
   en referanse som ikke lenger er gjeldende, teller ikke. Da åpnes avklaringsbehovet for det nye kravet via
   `AvklaringsbehovService.oppdaterAvklaringsbehov`.
2. **Foreldreløse vurderinger.** Avklar om de skal bli liggende (de har ingen effekt i tidslinjen) eller fjernes når
   behovet løftes. `tilbakestillGrunnlag` deaktiverer hele grunnlaget og kopierer fra forrige behandling, så det er for
   grovt hvis vurderinger på krav som fortsatt er gjeldende skal bevares.
3. **Gjenbruk av eksisterende mekanisme.** `AvklaringsbehovService.nårEndringIKrav` (perioder der kravreferansen har
   endret seg må vurderes på nytt) ligger bak `NyttKravPeriodiserteAvklaringsbehov`. Sjekk om den kan brukes for 11-27,
   eller om 11-27 trenger en egen sjekk. Ikke undersøkt.
4. **Tester.** `VurderAvslag11_27StegTest` (finnes ikke): grunnlag med vurdering på utdatert referanse er ikke
   tilstrekkelig, vurdering på gjeldende referanse er det, og forrige behandlings avslag teller ikke som vurdering av et
   nytt krav. Flyttest: 11-27 på nytt krav, ny søknad og tilbakeføring, og assert at behovet åpnes igjen for det nye
   kravet. `KravStegTest` trenger ingen endring for stabil referanse.

**Å avklare før implementasjon:**
- Skal `erTilstrekkeligVurdert` kreve vurdering for *alle* gjeldende søknadskrav, eller bare krav som ikke allerede er
  avslått i forrige behandling? Et videreført avslag på `R` skal ikke kreve ny vurdering.
- Dagens `erTilstrekkeligVurdert` brukes også ved første åpning av behovet. En strengere sjekk må ikke åpne behov i
  behandlinger der `VURDER_AVSLAG_11_27` ikke er relevant. Sjekk betingelsene i `VurderAvslag11_27Steg` (`erRelevant`,
  vurderingsbehov) og `AvklaringsbehovService`.
- Endringen påvirker åpne behandlinger som kjører steget på nytt etter utrulling. Verifiser at ingen får et åpent behov
  de ikke kan løse.

## Funn: rettighetsperiode og overstyring av `muligRettFra` med flere krav

Gjelder `VurderRettighetsperiodeLøser`, `MigrerKravService` og `SakService.overstyrRettighetsperioden`.
Verifiseringsgrad: **lest i kode**. Ingen test dekker kombinasjonen.

**Utgangspunkt:** saksbehandler overstyrer rettighetsperioden (§ 22-13 7. ledd) på krav 1, krav 1 avslås på § 11-27, og
en ny søknad gir krav 2.

**Krav 2 påvirkes ikke av overstyringen på krav 1.** `KravKlassifiserer` og `KravSteg` leser aldri
`RettighetsperiodeVurdering`. Krav 2 får `min(mottatt dato, overstyring)`, og overstyringen kommer bare fra kravet
vurdert i samme behandling (ved ny kjøring) eller fra et overtatt krav (1 | 3 | 2). Overstyringen på krav 1 blir liggende
på krav 1.

**`RettighetsperiodeVurdering` er ikke knyttet til et krav.** Den lagres per behandling og kopieres videre fra forrige
behandling uten kravreferanse. Vedtaksdokumentet og vilkårsoppsummeringen viser den derfor som om den gjelder krav 2.

**Feil når saksbehandler overstyrer etter at krav 2 har kommet inn:**

1. **Valideringen bruker feil søknad.** `innskrenkerTilEtterSøknadstidspunkt` sammenligner mot eldste søknad i saken
   (`DatoFraDokumentUtleder.utledSøknadsdatoForSak` bruker `minOf`), altså søknaden til krav 1. En overstyring av krav 2
   til en dato mellom de to søknadene avvises med «Kan ikke endre starttidspunkt til å gjelde ETTER søknadstidspunkt», selv
   om datoen er gyldig for krav 2.
2. **Sakens `fom` kan flyttes feil vei.** `overstyrRettighetsperioden(sak, nyStartDato, MAKS)` erstatter `fom` i stedet for
   å ta minimum. Eksempel: krav 1 har søknad 1. jan og er overstyrt til 1. okt året før. Overstyrer saksbehandler krav 2 til
   1. des (før krav 1s søknad, så valideringen i punkt 1 slipper den gjennom), flyttes `fom` fra 1. okt til 1. des. Krav 1
   har da `muligRettFra` 1. okt mens saken starter 1. des.
3. **Tilbakestilling treffer feil krav.** `reverserKravForOverstyrtMuligRett` velger kravet med overstyring og nyest
   `opprettet`, og grunnlaget inneholder også krav 1 kopiert fra forrige behandling.
   - Har krav 2 ingen overstyring, velges krav 1. `require` mot eldste søknad passerer, og det avslåtte, vedtatte kravet får
     overstyringen nullstilt i denne behandlingen.
   - Har krav 2 overstyring, velges krav 2. Da feiler `require` med `IllegalArgumentException`, fordi krav 2 ikke har
     eldste søknad.

«Nyeste krav» i `oppdaterKravForOverstyrtMuligRett` (høyest `muligRettFra` i `kravtidslinje`) treffer normalt krav 2. Det
holder ikke hvis krav 2 overstyres til en dato før `muligRettFra` på krav 1.

**Rettighetsperioden i dag:** `sak.rettighetsperiode.fom` er én felles dato for saken, og mange steg leser den. Så lenge
`fom` er minimum av `muligRettFra` over de gjeldende kravene, fungerer det. Hullet mellom avslaget på krav 1 og krav 2 ligger
inne i perioden. **Ikke undersøkt:** om vilkår og underveis gir rett i hullet bare fordi datoene ligger i
rettighetsperioden. Må verifiseres med en flyttest. Stønadsperioden bruker allerede `krav.muligRettFra`.

**Problemer når `muligRettFra` skal erstatte rettighetsperioden:**
- `fom` og `muligRettFra` kan være uenige (punkt 2), og forskjellen blir synlig først når en konsument bytter kilde.
- Rettighetsperioden er én sammenhengende `Periode`. Krav gir flere perioder, kanskje med hull. `kravtidslinje()` har ingen
  slutt per krav: segmentet til krav 1 varer til krav 2 starter, og et avslått krav må ikke telle som rett der.
- Vurderingen må kobles til kravreferansen, ellers må løseren fortsatt gjette hvilket krav den gjelder.
- Valideringene bruker eldste søknad i saken og må bruke søknaden til det aktuelle kravet.

**Retning (ikke gjort, rød sone):**
1. Slå fast invarianten `sak.rettighetsperiode.fom = min(muligRettFra over gjeldende krav)`, og la løseren ta minimum.
2. Koble `RettighetsperiodeVurdering` til `Kravreferanse`. Valider mot søknaden til det kravet.
3. Reverser bare krav som er vurdert i denne behandlingen (`vurdertIBehandling == behandlingId`).
4. Tester (`VurderRettighetsperiodeLøserTest`-stil med in-memory repositories): overstyring og tilbakestilling av krav 2,
   og en test som feiler når `fom` og kravenes `muligRettFra` er uenige. Flyttest for hullet mellom avslag og krav 2.

## Må løses før funksjonen kan brukes bredt

Disse er utsatt fra del 1 (se «Kjente begrensninger» i [`nytt-krav-etter-avslag-11-27.md`](nytt-krav-etter-avslag-11-27.md)):

- **Søknad som kommer under en åpen behandling** blir `Tilleggsopplysning`, og klassifiseres ikke om når avslaget er
  vedtatt. Sannsynligvis løses det med manuelt krav (`KravManuellVurdering`), men det er ikke avklart.
- **Ny kvote etter innvilgelse.** Ny søknad etter et innvilget krav blir `Tilleggsopplysning`. Scenariet med avslag,
  innvilgelse og nytt avslag år senere er ikke støttet. Det krever en egen regel for når en søknad skal bli et nytt krav
  uten at forrige krav er avslått.
- **Vurderinger for nye krav.** Nytt krav får automatisk `StønadsperiodeVurdering`. Det trenger ikke
  automatisk `Avslag11_27Vurdering`: avslaget følger kravets segment, og nytt avslag krever manuelt vurderingsbehov. Når en søknad overtar et krav (1 | 3 | 2), følger ikke en
  manuell vurdering på det nedgraderte kravet med til det nye. Stønadsperiodevurderingen er en forenkling
  (`NY_STØNADSPERIODE`, start lik `muligRettFra`), og kant-i-kant med Arena stopper med `check` når et senere krav
  dekker overgangen og det finnes tidligere krav.

## Åpne spørsmål

Utsatt eller ikke avklart. Ingenting her er gjort.

| # | Spørsmål | Hvorfor det betyr noe | Status |
|---|---|---|---|
| 1 | Skal et krav som overtar et annet (1 \| 3 \| 2) alltid kreve en ny vurdering fra sin startdato, eller er det nok å fylle gapet mellom kravene? | Dagens validering på `periodisert-avklaringsbehov-validering` godtar arvede vurderinger som kravdekning. | Åpent. Berører ikke B1 direkte: 1 \| 3 \| 2-overtakelse er allerede implementert. |
| 2 | Skal `KravKlassifiserer` bare lage nytt krav når alle tidligere krav er avslått på § 11-27? | Uten det kan et nytt krav overskrive beregningstidspunkt og andre statlige ytelser fra et krav som har gitt ytelse. | Utsatt, scopet ut. Består også etter B2, siden et tidligere krav kan ha gitt ytelse før det ble avslått. |
| 3 | Når `periodisert-avklaringsbehov-validering` er merget: oppdatere flyttesten (slå på `HentInnLovvalgRegisterdataForNyesteAktuelleKrav` og `NyttKravPeriodiserteAvklaringsbehov`, fjerne omveien i lovvalg, snu `FUNN 1`-assertionen, legge til en 1 \| 3 \| 2-flyttest drevet til vedtak)? | Testen bruker i dag en omvei i lovvalg og tester ikke fremtidig oppførsel. | Utsatt, scopet ut. |
| 4 | ~~Skal avslag på § 11-27 sperres etter innvilgelse?~~ | Avgjort: avslag etter innvilgelse skal fungere (B2), og omgjøring av avslag skal hindres (B1). | Avgjort. Ikke implementert. |
| 5 | Hvordan skal ny søknad etter innvilgelse (ny kvote) håndteres? | I dag blir den `Tilleggsopplysning`. | Åpent, scopet ut av del 1. |
| 6 | Hvordan skal søknad som kommer under en åpen behandling håndteres? | Blir `Tilleggsopplysning` og klassifiseres ikke om når avslaget er vedtatt. Trolig manuelt krav. | Åpent, scopet ut av del 1. |
| 7 | Skal beregningstidspunkt, refusjon og andre statlige ytelser være per krav, og hvordan skal eksisterende vurderinger bevares? | Er ikke implementert per krav. Trygt i scenarioet vi støtter fordi første krav er avslått. | På sikt. |
| 8 | ~~Skal `RelevantKravType.AVSLAG` implementeres i `erKravDekketAvLøsning`?~~ | Avgjort: kan ignoreres. Typen er ikke det samme som avslag i saken i kravperioden. | Avgjort. |
| 9 | Skal `BehandlingsflytFeature.NyttKravPeriodiserteAvklaringsbehov` slås på for sakene som skal ha funksjonen, før eller etter at den slås på bredt? | Endrer hvilke behov som åpnes og hvilke vurderinger som kreves. | Åpent. |
| 10 | Betyr «merging av krav» (B1) at relevante krav overlapper når et avslått krav gjøres om, og skal 1 \| 3 \| 2-overtakelse beholdes? | Vi har antatt at B1 handler om overlapp, ikke om overtakelse. | Åpent |
| 11 | Hvordan skal guarden mot omgjøring (B1) utformes: hvor, meldingstekst og hvordan saksbehandler kontakter teamet? Skal `VURDER_AVSLAG_11_27` fortsatt åpnes for et allerede avslått krav? Skal en feilregistrert avgjørelse kunne rettes før vedtak? | Administrasjonsgrensesnittet for å endre krav manuelt finnes ikke ennå. | Åpent |
| 12 | Hvilken periode skal avslag etter innvilgelse (B2) gjelde: hele kravets periode fra start (som i dag, også over utbetalt periode), eller bare fra samordningen starter? Skal det utløse tilbakekreving? | Eksperimentet viser avslag fra kravets start. Testscenariet «samordning langt frem i tid» avhenger av svaret. | Åpent |
| 13 | Guarden mot søknad som ville nedgradert et avslått krav (B3) er implementert i `KravKlassifiserer`. Hvordan blir feilen oppdaget (logg, alarm), og hvordan frigjøres behandlingen som blokkeres etter tre forsøk? Skal den på sikt erstattes av manuell kravvurdering? | Unntak i steget blokkerer behandlingen til drift griper inn. | Delvis avklart: hvor og hva er gjort. Resten åpent. |
| 14 | Hva skal valideres for beregningstidspunkt, refusjon og andre statlige ytelser når et nytt krav er lagd og en tidligere vurdering er arvet (B4)? | Løserne lagrer bare det som sendes inn. Vi vet ikke hva som er «forenlig» med det nye kravet. | Åpent |
| 15 | ~~Skal `Kravreferanse` være stabil ved ny kjøring av `KravSteg`?~~ | Mest sannsynlig avgjort: nei. Referansen trenger ikke være stabil. Se «Funn: ustabile kravreferanser». | Avgjort (mest sannsynlig). Ikke implementert. |
| 16 | Hvordan skal `VurderAvslag11_27Steg.erTilstrekkeligVurdert` oppdage utdatert kravreferanse og løfte behovet for nye krav? Skal et videreført avslag fra forrige behandling kreve ny vurdering? | I dag holder det at et grunnlag finnes, så et nytt krav kan slippe vurdering. | Retning valgt, detaljer åpne |
| 17 | Hvilken kilde skal være sannheten for starten på retten: `sak.rettighetsperiode.fom` eller `muligRettFra` per krav? Skal `fom` alltid være minimum over gjeldende krav? | I dag kan de bli uenige når krav 2 overstyres. Se «Funn: rettighetsperiode og overstyring av `muligRettFra`». | Åpent |
| 18 | Skal `RettighetsperiodeVurdering` kobles til `Kravreferanse`, og hva skjer med en eksisterende vurdering når et nytt krav kommer? | Vurderingen kopieres mellom behandlinger uten krav, og løseren gjetter hvilket krav den gjelder. | Åpent |

## Utenfor omfanget

Å fase ut `Sak.rettighetsperiode` til fordel for krav er en egen oppgave. Det er ikke en forutsetning for
utrullingen over, men flere av stegene i punkt 1 blir enklere når det er gjort.
