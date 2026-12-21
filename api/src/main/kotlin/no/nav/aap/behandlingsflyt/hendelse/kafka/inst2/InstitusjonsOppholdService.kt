package no.nav.aap.behandlingsflyt.hendelse.kafka.inst2

import no.nav.aap.behandlingsflyt.behandling.søknad.TrukketSøknadService
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.underveis.UnderveisRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.delvurdering.vilkårsresultat.Utfall
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjonsopphold
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdGateway
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.InstitusjonsoppholdRepository
import no.nav.aap.behandlingsflyt.faktagrunnlag.register.institusjonsopphold.Institusjonstype
import no.nav.aap.behandlingsflyt.hendelse.mottak.MottattHendelseService
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.Inst2KafkaDto
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.InstitusjonsOppholdHendelseKafkaMelding
import no.nav.aap.behandlingsflyt.kontrakt.hendelse.dokumenter.InstitusjonsoppholdsType
import no.nav.aap.behandlingsflyt.sakogbehandling.Ident
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.Behandling
import no.nav.aap.behandlingsflyt.sakogbehandling.behandling.BehandlingService
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.SakRepository
import no.nav.aap.behandlingsflyt.sakogbehandling.sak.db.PersonRepository
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.type.Periode
import no.nav.aap.lookup.repository.RepositoryProvider
import org.slf4j.LoggerFactory

class InstitusjonsOppholdService(
    private val sakRepository: SakRepository,
    private val personRepository: PersonRepository,
    private val hendelseService: MottattHendelseService,
    private val trukketSøknadService: TrukketSøknadService,
    private val behandlingService: BehandlingService,
    private val institusjonsoppholdKlient: InstitusjonsoppholdGateway,
    private val institusjonsoppholdRepository: InstitusjonsoppholdRepository,
    private val underveisRepository: UnderveisRepository
) {
    constructor(
        repositoryProvider: RepositoryProvider,
        gatewayProvider: GatewayProvider,
    ) : this(
        sakRepository = repositoryProvider.provide(),
        personRepository = repositoryProvider.provide(),
        hendelseService = MottattHendelseService(repositoryProvider),
        trukketSøknadService = TrukketSøknadService(repositoryProvider),
        behandlingService = BehandlingService(repositoryProvider, gatewayProvider),
        institusjonsoppholdKlient = gatewayProvider.provide(),
        institusjonsoppholdRepository = repositoryProvider.provide(),
        underveisRepository = repositoryProvider.provide()
    )

    private val log = LoggerFactory.getLogger(javaClass)
    private val secureLogger = LoggerFactory.getLogger("team-logs")

    fun håndter(meldingKey: String, meldingVerdi: InstitusjonsOppholdHendelseKafkaMelding) {
        val person = personRepository.finn(Ident(meldingVerdi.norskident))
        secureLogger.info("Prøver å finne person for ${meldingVerdi.norskident} $person")

        if (person != null) {
            val saker = sakRepository.finnSakerFor(person.id)
            for (saken in saker) {
                val sisteYtelsesBehandling = behandlingService.finnSisteGjeldendeEllerÅpneYtelsesbehandling(saken.id)
                if (sisteYtelsesBehandling != null) {
                    val søknadErTrukket = trukketSøknadService.søknadErTrukket(sisteYtelsesBehandling.id)
                    if (søknadErTrukket) {
                        log.info("Institusjonsopphold oppdateres ikke, da sak med ${saken.id} er trukket")
                        continue
                    }
                }
                val institusjonsopphold = institusjonsoppholdKlient.hentDataForHendelse(meldingVerdi.oppholdId)
                if (institusjonsopphold.institusjonstype == Institusjonstype.FO &&
                    meldingVerdi.type == InstitusjonsoppholdsType.UTMELDING && sisteYtelsesBehandling?.status()?.erÅpen() != true
                ) {
                    log.info("Utmelding fra soning utløser ikke revurdering for sak ${saken.id}")
                    continue
                }
                if (institusjonsopphold.institusjonstype != Institusjonstype.HS && institusjonsopphold.institusjonstype != Institusjonstype.FO) {
                    log.info("Ignorerer hendelse som ikke er helseinstitusjon eller soningsopphold")
                    continue
                }
                if (!erRelevant(institusjonsopphold, saken.rettighetsperiode, sisteYtelsesBehandling)) {
                    log.info("Institusjonsopphold utløser ikke vurderingsbehov for sak ${saken.id}")
                    continue
                }
                val beriketInstitusjonsopphold = Inst2KafkaDto(
                    startdato = institusjonsopphold.startdato,
                    sluttdato = institusjonsopphold.sluttdato,
                )
                meldingVerdi.institusjonsOpphold = beriketInstitusjonsopphold

                hendelseService.registrerMottattHendelse(
                    dto = meldingVerdi.tilInnsending(
                        meldingKey,
                        saken.saksnummer
                    )
                )
                log.info("Sendt institusjonsoppholdhendelse for saksnummer: ${saken.saksnummer}")
            }
        }
    }

    private fun erRelevant(
        opphold: Institusjonsopphold,
        rettighetsperiode: Periode,
        behandling: Behandling?
    ): Boolean {
        val nyPeriode = if (opphold.sluttdato?.isBefore(opphold.startdato) == true) {
            log.warn("Utelater oppholdsperioden fra relevanssjekken fordi sluttdato er før startdato")
            null
        } else {
            opphold.periode()
        }

        // Lagrede opphold har ikke registerets oppholdId. Behold mulige korrigeringer av tidligere opphold.
        val lagredeOpphold = behandling?.let { institusjonsoppholdRepository.hentHvisEksisterer(it.id) }
            ?.oppholdene?.opphold.orEmpty()
            .filter { it.verdi.type == Institusjonstype.HS || it.verdi.type == Institusjonstype.FO }
        val relevantePerioder = if (
            opphold.institusjonstype == Institusjonstype.HS &&
            nyPeriode != null && !nyPeriode.overlapper(rettighetsperiode)
        ) {
            // Oppholdet kan inngå i en kjede som overlapper rettighetsperioden, selv om resten ikke er lagret.
            listOf(rettighetsperiode)
        } else {
            (lagredeOpphold.map { it.periode } + listOfNotNull(nyPeriode))
                .filter { it.overlapper(rettighetsperiode) }
        }
        if (relevantePerioder.isEmpty()) return false

        if (behandling == null || !behandling.status().erVedtatt()) return true

        // Soningen kan selv ha stanset ytelsen. Å forkorte eller fjerne oppholdet kan derfor gi rett igjen.
        if (opphold.institusjonstype == Institusjonstype.FO && lagredeOpphold.any {
                it.verdi.type == Institusjonstype.FO &&
                    it.periode.fom == opphold.startdato &&
                    (nyPeriode == null || it.periode.tom.isAfter(nyPeriode.tom)) &&
                    it.periode.overlapper(rettighetsperiode)
            }) return true

        val underveis = underveisRepository.hentHvisEksisterer(behandling.id)?.perioder
        return underveis.isNullOrEmpty() || underveis.any { periode ->
            periode.utfall != Utfall.IKKE_OPPFYLT &&
                periode.periode.overlapper(rettighetsperiode) &&
                relevantePerioder.any { it.overlapper(periode.periode) }
        }
    }
}