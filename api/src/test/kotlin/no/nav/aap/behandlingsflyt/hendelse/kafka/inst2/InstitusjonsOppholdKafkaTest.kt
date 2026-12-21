package no.nav.aap.behandlingsflyt.hendelse.kafka.inst2

import no.nav.aap.behandlingsflyt.behandling.søknad.TrukketSøknadService
import no.nav.aap.behandlingsflyt.faktagrunnlag.Faktagrunnlag
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.ArbeidsGradering
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisÅrsak
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.Underveisperiode
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.RettighetsType
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjonsopphold
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjonstype
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Oppholdstype
import no.nav.aap.behandlingsflyt.help.opprettInMemorySak
import no.nav.aap.behandlingsflyt.help.opprettInMemorySakOgBehandling
import no.nav.aap.behandlingsflyt.hendelse.mottak.MottattHendelseService
import no.nav.aap.behandlingsflyt.kontrakt.behandling.Status
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.InstitusjonsOppholdHendelseKafkaMelding
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.InstitusjonsoppholdKilde
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.InstitusjonsoppholdsType
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Person
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingId
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryBehandlingRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryFlytJobbRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryPersonRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemorySakRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.InMemoryUnderveisRepository
import no.nav.aap.behandlingsflyt.test.inmemoryrepo.inMemoryRepositoryProvider
import no.nav.aap.behandlingsflyt.test.inmemoryservice.InMemoryBehandlingService
import no.nav.aap.behandlingsflyt.test.april
import no.nav.aap.behandlingsflyt.test.desember
import no.nav.aap.behandlingsflyt.test.januar
import no.nav.aap.behandlingsflyt.test.juni
import no.nav.aap.behandlingsflyt.test.mai
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.komponenter.verdityper.Dagsatser
import no.nav.aap.komponenter.verdityper.Prosent
import no.nav.aap.komponenter.verdityper.TimerArbeid
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import java.math.BigDecimal
import java.time.LocalDate

class InstitusjonsOppholdKafkaTest {
    private val institusjonsoppholdGateway = object : InstitusjonsoppholdGateway {
        lateinit var opphold: Institusjonsopphold

        override fun innhent(person: Person): List<Institusjonsopphold> = listOf(opphold)

        override fun hentDataForHendelse(oppholdId: Long): Institusjonsopphold = opphold
    }

    private val oppholdRepository = inMemoryRepositoryProvider.provide<InstitusjonsoppholdRepository>()
    private val service = InstitusjonsOppholdService(
        sakRepository = InMemorySakRepository,
        personRepository = InMemoryPersonRepository,
        hendelseService = MottattHendelseService(inMemoryRepositoryProvider),
        trukketSøknadService = TrukketSøknadService(inMemoryRepositoryProvider),
        behandlingService = InMemoryBehandlingService,
        institusjonsoppholdKlient = institusjonsoppholdGateway,
        institusjonsoppholdRepository = oppholdRepository,
        underveisRepository = InMemoryUnderveisRepository
    )

    @ParameterizedTest
    @NullSource
    @EnumSource(Institusjonstype::class)
    fun `AS ignoreres uavhengig av tidligere registeropphold`(tidligereType: Institusjonstype?) {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2026)
        if (tidligereType != null) {
            oppholdRepository.lagreOpphold(behandling.id, listOf(opphold(tidligereType)))
        }

        håndter(sak.person, opphold(Institusjonstype.AS))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).isEmpty()
    }

    @ParameterizedTest
    @EnumSource(Institusjonstype::class, names = ["HS", "FO"])
    fun `helse og soning registreres fortsatt`(type: Institusjonstype) {
        val (sak, _) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2026)

        håndter(sak.person, opphold(type))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).hasSize(1)
    }

    @Test
    fun `AS ignoreres for sak uten ytelsesbehandling`() {
        val sak = opprettInMemorySak(søknadsdato = 1 januar 2026)

        håndter(sak.person, opphold(Institusjonstype.AS))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).isEmpty()
    }

    @Test
    fun `soningsopphold helt utenfor rettighetsperioden utløser ikke revurdering`() {
        val (sak, _) = opprettInMemorySakOgBehandling(søknadsdato = 1 juni 2026)

        håndter(sak.person, opphold(Institusjonstype.FO, tom = 31 januar 2026))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).isEmpty()
    }

    @Test
    fun `helseopphold før rettighetsperioden sendes videre når en mulig kjede kan påvirke ytelsen`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 mai 2026)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(behandling.id, Status.AVSLUTTET)
        lagreUnderveis(behandling.id)

        håndter(sak.person, opphold(Institusjonstype.HS, tom = 30 april 2026))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).hasSize(1)
    }

    @Test
    fun `opphold etter innvilget periode utløser ikke revurdering når det er avslag under oppholdet`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2026)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(behandling.id, Status.AVSLUTTET)
        lagreUnderveis(behandling.id)

        håndter(sak.person, opphold(Institusjonstype.HS, fom = 1 juni 2026))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).isEmpty()
    }

    @ParameterizedTest
    @ValueSource(booleans = [true, false])
    fun `helseopphold utløser ikke revurdering når hele saken har avslag`(avsluttetFørRettighetsperioden: Boolean) {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 mai 2026)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(behandling.id, Status.AVSLUTTET)
        lagreUnderveis(behandling.id, medTidligereRett = false)

        val sluttdato = if (avsluttetFørRettighetsperioden) 30 april 2026 else null
        håndter(sak.person, opphold(Institusjonstype.HS, tom = sluttdato))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).isEmpty()
    }

    @Test
    fun `korrigering som flytter tidligere opphold ut av rettighetsperioden utløser revurdering`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2026)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(behandling.id, Status.AVSLUTTET)
        lagreUnderveis(behandling.id)
        oppholdRepository.lagreOpphold(behandling.id, listOf(opphold(Institusjonstype.HS)))

        håndter(sak.person, opphold(Institusjonstype.HS, fom = 1 januar 2025, tom = 1 juni 2025))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).hasSize(1)
    }

    @Test
    fun `ugyldig korrigering av lagret helseopphold sendes videre når oppholdet kan ha påvirket ytelsen`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2026)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(behandling.id, Status.AVSLUTTET)
        lagreUnderveis(behandling.id)
        oppholdRepository.lagreOpphold(behandling.id, listOf(opphold(Institusjonstype.HS)))

        håndter(sak.person, opphold(Institusjonstype.HS, tom = 31 desember 2025))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).hasSize(1)
    }

    @Test
    fun `ugyldig opphold uten lagret opphold sendes ikke videre`() {
        val (sak, _) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2026)

        håndter(sak.person, opphold(Institusjonstype.HS, tom = 31 desember 2025))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).isEmpty()
    }

    @Test
    fun `ugyldig korrigering av lagret soningsopphold sendes videre selv ved avslag under soningen`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2026)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(behandling.id, Status.AVSLUTTET)
        lagreUnderveis(behandling.id)
        oppholdRepository.lagreOpphold(behandling.id, listOf(opphold(Institusjonstype.FO, fom = 1 juni 2026)))

        håndter(sak.person, opphold(Institusjonstype.FO, fom = 1 juni 2026, tom = 31 mai 2026))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).hasSize(1)
    }

    @Test
    fun `opphold legges til åpen behandling selv med foreløpig avslag i berørte perioder`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2026)
        lagreUnderveis(behandling.id)

        håndter(sak.person, opphold(Institusjonstype.HS, fom = 1 juni 2026))

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).hasSize(1)
    }

    @Test
    fun `løslatelse utløser ikke revurdering når soningen er avsluttet`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2026)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(behandling.id, Status.AVSLUTTET)
        lagreUnderveis(behandling.id)
        oppholdRepository.lagreOpphold(behandling.id, listOf(opphold(Institusjonstype.FO, fom = 1 juni 2026)))

        håndter(
            sak.person,
            opphold(Institusjonstype.FO, fom = 1 juni 2026, tom = 15 juni 2026),
            InstitusjonsoppholdsType.UTMELDING
        )

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).hasSize(0)
    }

    @Test
    fun `utmelding fra soning sendes videre når ytelsesbehandlingen er åpen`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2026)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(behandling.id, Status.UTREDES)

        håndter(
            sak.person,
            opphold(Institusjonstype.FO, fom = 1 juni 2026, tom = 15 juni 2026),
            InstitusjonsoppholdsType.UTMELDING
        )

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).hasSize(1)
    }

    @Test
    fun `uendret soningsperiode passerer ikke utfallsfilteret ved avslag under soningen`() {
        val (sak, behandling) = opprettInMemorySakOgBehandling(søknadsdato = 1 januar 2026)
        InMemoryBehandlingRepository.oppdaterBehandlingStatus(behandling.id, Status.AVSLUTTET)
        lagreUnderveis(behandling.id)
        val soning = opphold(Institusjonstype.FO, fom = 1 juni 2026)
        oppholdRepository.lagreOpphold(behandling.id, listOf(soning))

        håndter(sak.person, soning)

        assertThat(InMemoryFlytJobbRepository.hentJobberForSak(sak.id.id)).isEmpty()
    }

    private fun lagreUnderveis(behandlingId: BehandlingId, medTidligereRett: Boolean = true) {
        InMemoryUnderveisRepository.lagre(
            behandlingId,
            buildList {
                if (medTidligereRett) add(underveisperiode(Periode(1 mai 2026, 31 mai 2026), Utfall.OPPFYLT))
                add(underveisperiode(Periode(1 juni 2026, 30 juni 2026), Utfall.IKKE_OPPFYLT))
            },
            object : Faktagrunnlag {}
        )
    }

    private fun underveisperiode(periode: Periode, utfall: Utfall) = Underveisperiode(
        periode = periode,
        meldePeriode = periode,
        utfall = utfall,
        rettighetsType = if (utfall == Utfall.OPPFYLT) RettighetsType.BISTANDSBEHOV else null,
        avslagsårsak = if (utfall == Utfall.IKKE_OPPFYLT) UnderveisÅrsak.IKKE_GRUNNLEGGENDE_RETT else null,
        grenseverdi = Prosent.`100_PROSENT`,
        institusjonsoppholdReduksjon = if (utfall == Utfall.OPPFYLT) Prosent.`50_PROSENT` else Prosent.`0_PROSENT`,
        arbeidsgradering = ArbeidsGradering(
            totaltAntallTimer = TimerArbeid(BigDecimal.ZERO),
            andelArbeid = Prosent.`0_PROSENT`,
            fastsattArbeidsevne = Prosent.`100_PROSENT`,
            gradering = Prosent.`100_PROSENT`,
            opplysningerMottatt = null
        ),
        trekk = Dagsatser(0),
        brukerAvKvoter = emptySet(),
        meldepliktStatus = null,
        meldepliktGradering = null
    )

    private fun håndter(
        person: Person,
        endretOpphold: Institusjonsopphold,
        hendelsestype: InstitusjonsoppholdsType = InstitusjonsoppholdsType.OPPDATERING
    ) {
        institusjonsoppholdGateway.opphold = endretOpphold
        service.håndter("melding", melding(person, hendelsestype))
    }

    private fun melding(person: Person, hendelsestype: InstitusjonsoppholdsType) = InstitusjonsOppholdHendelseKafkaMelding(
        hendelseId = 1,
        oppholdId = 1,
        norskident = person.aktivIdent().identifikator,
        type = hendelsestype,
        kilde = InstitusjonsoppholdKilde.INST,
        institusjonsOpphold = null,
    )

    private fun opphold(
        type: Institusjonstype,
        fom: LocalDate = 1 januar 2026,
        tom: LocalDate? = null
    ) = Institusjonsopphold(
        institusjonstype = type,
        kategori = when (type) {
            Institusjonstype.AS -> Oppholdstype.A
            Institusjonstype.HS -> Oppholdstype.H
            Institusjonstype.FO -> Oppholdstype.S
        },
        startdato = fom,
        sluttdato = tom,
        orgnr = "123456789",
        institusjonsnavn = "Institusjon",
    )
}
