package no.nav.aap.behandlingsflyt.hendelse.kafka.inst2

import no.nav.aap.behandlingsflyt.behandling.institusjonsopphold.berørteInstitusjonsperioder
import no.nav.aap.behandlingsflyt.behandling.søknad.TrukketSøknadService
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjon
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjonsopphold
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjonstype
import no.nav.aap.behandlingsflyt.hendelse.mottak.MottattHendelseService
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.Inst2KafkaDto
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.InstitusjonsOppholdHendelseKafkaMelding
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingService
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.Person
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.komponenter.tidslinje.Segment
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.lookup.repository.RepositoryProvider
import org.slf4j.LoggerFactory

class InstitusjonsOppholdService(
    private val sakRepository: SakRepository,
    private val hendelseService: MottattHendelseService,
    private val trukketSøknadService: TrukketSøknadService,
    private val behandlingService: BehandlingService,
    private val institusjonsoppholdRepository: InstitusjonsoppholdRepository,
    private val underveisRepository: UnderveisRepository
) {
    constructor(
        repositoryProvider: RepositoryProvider,
        gatewayProvider: GatewayProvider,
    ) : this(
        sakRepository = repositoryProvider.provide(),
        hendelseService = MottattHendelseService(repositoryProvider),
        trukketSøknadService = TrukketSøknadService(repositoryProvider),
        behandlingService = BehandlingService(repositoryProvider, gatewayProvider),
        institusjonsoppholdRepository = repositoryProvider.provide(),
        underveisRepository = repositoryProvider.provide()
    )

    private val log = LoggerFactory.getLogger(javaClass)
    fun håndter(
        meldingKey: String,
        meldingVerdi: InstitusjonsOppholdHendelseKafkaMelding,
        person: Person,
        endretOpphold: Institusjonsopphold,
        registeropphold: List<Segment<Institusjon>>
    ) {
        if (!endretOpphold.institusjonstype.erRelevantForAap()) {
            log.info("Ignorerer hendelse som ikke er helseinstitusjon eller soningsopphold")
            return
        }
        for (sak in sakRepository.finnSakerFor(person.id)) {
            val siste = behandlingService.finnSisteGjeldendeEllerÅpneYtelsesbehandling(sak.id)
            if (siste != null && trukketSøknadService.søknadErTrukket(siste.id)) {
                log.info("Institusjonsopphold oppdateres ikke, da sak med ${sak.id} er trukket")
                continue
            }

            val tidligere = siste?.let { institusjonsoppholdRepository.hentHvisEksisterer(it.id) }
                ?.oppholdene?.opphold.orEmpty().filter { it.verdi.type.erRelevantForAap() }
            val berørtePerioder = berørteInstitusjonsperioder(tidligere, registeropphold, sak.rettighetsperiode)
            if (berørtePerioder.isEmpty()) {
                log.info("Ingen relevante endringer i institusjonsopphold for sak ${sak.id}")
                continue
            }
            if (siste != null && siste.status().erVedtatt()) {
                val underveis = underveisRepository.hentHvisEksisterer(siste.id)?.perioder
                if (!underveis.isNullOrEmpty() && underveis.none { periode ->
                        periode.utfall != Utfall.IKKE_OPPFYLT &&
                            berørtePerioder.any { it.overlapper(periode.periode) }
                    }) {
                    log.info("Institusjonsopphold utløser ikke revurdering: ingen rett i berørte perioder for sak ${sak.id}")
                    continue
                }
            }

            val beriketMelding = meldingVerdi.copy(
                institusjonsOpphold = Inst2KafkaDto(endretOpphold.startdato, endretOpphold.sluttdato)
            )
            hendelseService.registrerMottattHendelse(beriketMelding.tilInnsending(meldingKey, sak.saksnummer))
            log.info("Sendt institusjonsoppholdhendelse for saksnummer: ${sak.saksnummer}")
        }

        internal fun Institusjonstype.erRelevantForAap() = this == Institusjonstype.HS || this == Institusjonstype.FO
    }
}