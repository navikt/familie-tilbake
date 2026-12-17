package no.nav.tilbakekreving

import no.nav.familie.tilbake.common.exceptionhandler.Feil
import no.nav.familie.tilbake.integration.kafka.KafkaProducer
import no.nav.familie.tilbake.integration.pdl.PdlClient
import no.nav.familie.tilbake.integration.pdl.internal.PdlKjønnType
import no.nav.familie.tilbake.log.SecureLog
import no.nav.tilbakekreving.api.v2.fagsystem.behov.FagsysteminfoBehovHendelse
import no.nav.tilbakekreving.behov.Behov
import no.nav.tilbakekreving.behov.BrukerinfoBehov
import no.nav.tilbakekreving.behov.DistribuerJournalpostBehov
import no.nav.tilbakekreving.behov.FagsysteminfoBehov
import no.nav.tilbakekreving.behov.IverksettelseBehov
import no.nav.tilbakekreving.behov.JournalførBrevBehov
import no.nav.tilbakekreving.behov.KorrigertKravgrunnlagBehov
import no.nav.tilbakekreving.behov.KravgrunnlagForRevurderingBehov
import no.nav.tilbakekreving.brev.DistribusjonService
import no.nav.tilbakekreving.brev.JournalførBrevService
import no.nav.tilbakekreving.hendelse.BrukerinfoHendelse
import no.nav.tilbakekreving.hendelse.DistribuerJournalpostHendelse
import no.nav.tilbakekreving.hendelse.Henteårsak
import no.nav.tilbakekreving.hendelse.IverksettelseHendelse
import no.nav.tilbakekreving.hendelse.JournalførBrevHendelse
import no.nav.tilbakekreving.hendelse.KravgrunnlagHendelse
import no.nav.tilbakekreving.integrasjoner.oppdrag.OppdragRestClient
import no.nav.tilbakekreving.integrasjoner.oppdrag.kontrakter.KodeAksjonDto
import no.nav.tilbakekreving.kontrakter.bruker.Kjønn
import no.nav.tilbakekreving.kravgrunnlag.KravgrunnlagMapper
import org.springframework.stereotype.Service
import java.time.LocalDateTime

@Service
class BehovMediator(
    private val pdlClient: PdlClient,
    private val iverksettService: IverksettService,
    private val kafkaProducer: KafkaProducer,
    private val distribusjonService: DistribusjonService,
    private val journalførBrevService: JournalførBrevService,
    private val oppdragRestClient: OppdragRestClient,
) {
    fun håndterBehov(
        tilbakekreving: Tilbakekreving,
        sideeffektContext: SideeffektContext,
        behov: Behov,
        logContext: SecureLog.Context,
    ) {
        when (behov) {
            is BrukerinfoBehov -> {
                val personinfo = pdlClient.hentPersoninfo(
                    ident = behov.ident,
                    fagsystem = behov.ytelse.tilFagsystemDTO(),
                    logContext = SecureLog.Context.fra(tilbakekreving),
                )
                tilbakekreving.håndter(
                    BrukerinfoHendelse(
                        ident = personinfo.ident,
                        fødselsdato = personinfo.fødselsdato,
                        navn = personinfo.navn,
                        kjønn = when (personinfo.kjønn) {
                            PdlKjønnType.MANN -> Kjønn.MANN
                            PdlKjønnType.KVINNE -> Kjønn.KVINNE
                            PdlKjønnType.UKJENT -> Kjønn.UKJENT
                        },
                        dødsdato = personinfo.dødsdato,
                    ),
                    sideeffektContext,
                )
            }

            is FagsysteminfoBehov -> {
                val logContext = SecureLog.Context.utenBehandling(behov.eksternFagsakId)
                kafkaProducer.sendKafkaEvent(
                    kafkamelding = FagsysteminfoBehovHendelse(
                        eksternFagsakId = behov.eksternFagsakId,
                        kravgrunnlagReferanse = behov.eksternBehandlingId,
                        hendelseOpprettet = LocalDateTime.now(),
                    ),
                    metadata = FagsysteminfoBehovHendelse.METADATA,
                    vedtakGjelderId = behov.vedtakGjelderId,
                    ytelse = behov.ytelse,
                    logContext = logContext,
                )
            }

            is IverksettelseBehov -> {
                val iverksattVedtak = iverksettService.iverksett(behov, logContext)

                tilbakekreving.håndter(
                    IverksettelseHendelse(
                        iverksattVedtakId = iverksattVedtak.id,
                        behandlingId = iverksattVedtak.behandlingId,
                        vedtakId = iverksattVedtak.vedtakId,
                    ),
                    sideeffektContext,
                )
            }

            is JournalførBrevBehov<*> -> {
                require(behov.forsendelser.size == 1) { "Prøvde å sende brev med flere mottakere før full støtte er klart" }
                val journalførteForsendelser = behov.forsendelser.map { forsendelse ->
                    val journalpost = journalførBrevService.journalfør(behov)
                    if (journalpost.journalpostId == null) {
                        throw Feil(
                            message = "journalføring av ${behov.brevtype} til behandlingId ${behov.behandlingId} misslykket med denne meldingen: ${journalpost.melding}",
                            frontendFeilmelding = "journalføring av ${behov.brevtype} til behandlingId ${behov.behandlingId} misslykket med denne meldingen: ${journalpost.melding}",
                            logContext = SecureLog.Context.fra(tilbakekreving),
                        )
                    }
                    if (journalpost.dokumenter.isNullOrEmpty()) {
                        throw Feil(
                            message = "Response fra journalføring av ${behov.brevtype} til behandlingId ${behov.behandlingId} mangler dokumenter. Dokumenter er enten null eller tom. ${journalpost.melding}",
                            frontendFeilmelding = "Response fra journalføring av ${behov.brevtype} til behandlingId ${behov.behandlingId} mangler dokumenter. Dokumenter er enten null eller tom. ${journalpost.melding}",
                            logContext = SecureLog.Context.fra(tilbakekreving),
                        )
                    }
                    JournalførBrevHendelse.Forsendelse(
                        forsendelseId = forsendelse.forsendelseId,
                        journalpostId = journalpost.journalpostId,
                        dokumentInfoId = journalpost.dokumenter[0].dokumentInfoId!!,
                    )
                }

                tilbakekreving.håndter(
                    JournalførBrevHendelse(
                        behandlingId = behov.behandlingId,
                        brevId = behov.brevId,
                        brevtype = behov.brevtype,
                        forsendelser = journalførteForsendelser,
                    ),
                    sideeffektContext,
                )
            }

            is KorrigertKravgrunnlagBehov -> korrigerKravgrunnlag(behov, tilbakekreving, sideeffektContext)

            is DistribuerJournalpostBehov -> {
                require(behov.forsendelser.size == 1) { "Prøvde å sende brev med flere mottakere før full støtte er klart" }
                val distribuerteForsendelser = behov.forsendelser.map { forsendelse ->
                    distribusjonService.distribuerJournalpost(behov, forsendelse, logContext)
                    DistribuerJournalpostHendelse.Forsendelse(
                        forsendelseId = forsendelse.forsendelseId,
                        journalpostId = forsendelse.journalpostId,
                        dokumentInfoId = forsendelse.dokumentInfoId,
                    )
                }
                tilbakekreving.håndter(
                    DistribuerJournalpostHendelse(
                        brevId = behov.brevId,
                        brevtype = behov.brevtype,
                        forsendelser = distribuerteForsendelser,
                    ),
                    sideeffektContext,
                )
            }
            is KravgrunnlagForRevurderingBehov -> tilbakekreving.håndter(hentKravgrunnlagForRevurdering(behov), behov.revurderingsårsak, sideeffektContext)
        }
    }

    internal fun hentKorrigertKravgrunnlag(behov: KorrigertKravgrunnlagBehov): KravgrunnlagHendelse {
        val oppdatertKravgrunnlag = oppdragRestClient.hentKravgrunnlag(
            kravgrunnlagId = behov.kravgrunnlagId.toBigInteger(),
            kodeAksjon = KodeAksjonDto.HENT_KRAVGRUNNLAG_FOR_DANNING_AV_NYTT_TILBAKEKREVINGSVEDTAK,
        )
        return KravgrunnlagMapper.tilKravgrunnlagHendelse(oppdatertKravgrunnlag, SystemKlokke, henteårsak = Henteårsak.KORRIGERING_AV_KRAV)
    }

    internal fun korrigerKravgrunnlag(
        behov: KorrigertKravgrunnlagBehov,
        tilbakekreving: Tilbakekreving,
        sideeffektContext: SideeffektContext,
    ) {
        tilbakekreving.håndter(hentKorrigertKravgrunnlag(behov), sideeffektContext)
    }

    internal fun hentKravgrunnlagForRevurdering(behov: KravgrunnlagForRevurderingBehov): KravgrunnlagHendelse {
        val oppdatertKravgrunnlag = oppdragRestClient.hentKravgrunnlag(
            kravgrunnlagId = behov.kravgrunnlagId.toBigInteger(),
            kodeAksjon = KodeAksjonDto.HENT_KRAVGRUNNLAG_FOR_OMGJORING_AV_TILBAKEKREVINGSVEDTAK,
        )
        return KravgrunnlagMapper.tilKravgrunnlagHendelse(oppdatertKravgrunnlag, SystemKlokke, henteårsak = Henteårsak.OMGJØRING_AV_VEDTAK)
    }
}
