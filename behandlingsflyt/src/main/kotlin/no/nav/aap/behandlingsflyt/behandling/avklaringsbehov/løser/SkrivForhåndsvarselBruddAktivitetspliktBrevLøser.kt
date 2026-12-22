package no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løser

import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.AvklaringsbehovKontekst
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.SkrivBrevAvklaringsbehovLøsning
import no.nav.aap.behandlingsflyt.behandling.avklaringsbehov.løsning.SkrivForhåndsvarselBruddAktivitetspliktBrevLøsning
import no.nav.aap.behandlingsflyt.behandling.brev.ForhåndsvarselBruddAktivitetsplikt
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingReferanse
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.BrevbestillingService
import no.nav.aap.behandlingsflyt.behandling.brev.bestilling.Status
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.Aktivitetsplikt11_7Repository
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.BekreftetVarselgjenbruk11_7
import no.nav.aap.behandlingsflyt.faktagrunnlag.aktivitetsplikt.GjenbrukAvForhåndsvarsel11_7
import no.nav.aap.behandlingsflyt.kontrakt.avklaringsbehov.Definisjon
import no.nav.aap.komponenter.gateway.GatewayProvider
import no.nav.aap.komponenter.httpklient.exception.UgyldigForespørselException
import no.nav.aap.lookup.repository.RepositoryProvider
import java.time.LocalDate

class SkrivForhåndsvarselBruddAktivitetspliktBrevLøser private constructor(
    private val skrivBrevAvklaringsbehovLøser: SkrivBrevAvklaringsbehovLøser,
    private val aktivitetsplikt11_7Repository: Aktivitetsplikt11_7Repository,
    private val brevbestillingService: BrevbestillingService,
    private val varselgjenbruk: GjenbrukAvForhåndsvarsel11_7
) :
    AvklaringsbehovsLøser<SkrivForhåndsvarselBruddAktivitetspliktBrevLøsning> {

    constructor(repositoryProvider: RepositoryProvider, gatewayProvider: GatewayProvider) : this(
        skrivBrevAvklaringsbehovLøser = SkrivBrevAvklaringsbehovLøser(repositoryProvider, gatewayProvider),
        aktivitetsplikt11_7Repository = repositoryProvider.provide(),
        brevbestillingService = BrevbestillingService(repositoryProvider, gatewayProvider),
        varselgjenbruk = GjenbrukAvForhåndsvarsel11_7(
            repositoryProvider.provide(), repositoryProvider.provide(),
            BrevbestillingService(repositoryProvider, gatewayProvider)
        )
    )

    override fun løs(
        kontekst: AvklaringsbehovKontekst,
        løsning: SkrivForhåndsvarselBruddAktivitetspliktBrevLøsning
    ): LøsningsResultat {
        if (løsning.handling == SkrivBrevAvklaringsbehovLøsning.Handling.AVBRYT) {
            return avbrytOgGjenbrukVarsel(kontekst, løsning)
        }
        val generellLøsning = skrivBrevAvklaringsbehovLøser.løs(
            kontekst,
            SkrivBrevAvklaringsbehovLøsning(løsning.brevbestillingReferanse, løsning.handling, løsning.mottakere)
        )
        val sendtDato = LocalDate.now()
        aktivitetsplikt11_7Repository.lagreFrist(kontekst.behandlingId(), sendtDato, sendtDato.plusWeeks(3))

        return generellLøsning
    }

    private fun avbrytOgGjenbrukVarsel(
        kontekst: AvklaringsbehovKontekst,
        løsning: SkrivForhåndsvarselBruddAktivitetspliktBrevLøsning
    ): LøsningsResultat {
        val behandlingId = kontekst.behandlingId()
        val begrunnelse = løsning.begrunnelse?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw UgyldigForespørselException("Begrunn hvordan det tidligere varslet dekker datorettingen")
        val referanse = BrevbestillingReferanse(løsning.brevbestillingReferanse)
        val utkast = brevbestillingService.hentBestillinger(behandlingId, ForhåndsvarselBruddAktivitetsplikt.typeBrev)
            .maxByOrNull { it.opprettet }
        if (utkast == null || utkast.referanse != referanse || utkast.status != Status.FORHÅNDSVISNING_KLAR) {
            throw UgyldigForespørselException("Fant ikke et usendt forhåndsvarsel på behandlingen")
        }
        val kandidat = varselgjenbruk.finnKandidat(behandlingId)
            ?: throw UgyldigForespørselException("Varslet fra forrige behandling kan ikke gjenbrukes")

        aktivitetsplikt11_7Repository.lagreVarselgjenbruk(
            behandlingId,
            BekreftetVarselgjenbruk11_7(
                kandidat.vurdering.opprettet, kandidat.kildebehandlingId, kandidat.varsel.varselId,
                begrunnelse, kontekst.bruker
            )
        )
        brevbestillingService.avbryt(behandlingId, referanse)
        return LøsningsResultat("Utkastet ble avbrutt. Tidligere forhåndsvarsel gjenbrukes.\n$begrunnelse")
    }

    override fun forBehov(): Definisjon {
        return Definisjon.SKRIV_FORHÅNDSVARSEL_BRUDD_AKTIVITETSPLIKT_BREV
    }
}
