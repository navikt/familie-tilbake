package no.nav.tilbakekreving.brev

import no.nav.familie.tilbake.kontrakter.dokdist.Distribusjonstidspunkt
import no.nav.familie.tilbake.kontrakter.dokdist.Distribusjonstype
import no.nav.familie.tilbake.log.SecureLog
import no.nav.tilbakekreving.behov.DistribuerJournalpostBehov
import no.nav.tilbakekreving.integrasjoner.dokdistfordeling.DokdistClient
import org.springframework.stereotype.Service

@Service
class DistribusjonService(
    private val dokdistClient: DokdistClient,
) {
    fun distribuerJournalpost(
        behov: DistribuerJournalpostBehov,
        forsendelse: DistribuerJournalpostBehov.Forsendelse,
        logContext: SecureLog.Context,
    ): String {
        return dokdistClient.brevTilUtsending(
            behandlingId = behov.behandlingId,
            journalpostId = forsendelse.journalpostId,
            fagsystem = behov.ytelse.tilFagsystemDTO(),
            distribusjonstype = when (behov.brevtype) {
                Brevtype.VEDTAKSBREV -> Distribusjonstype.VEDTAK
                Brevtype.INFORMASJONSBREV -> Distribusjonstype.ANNET
                Brevtype.VARSELBREV -> Distribusjonstype.VIKTIG
            },
            distribusjonstidspunkt = Distribusjonstidspunkt.KJERNETID,
            adresse = null,
            logContext = logContext,
        ).bestillingsId
    }
}
