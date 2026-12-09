package no.nav.tilbakekreving.tilstand

import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.SideeffektContext
import no.nav.tilbakekreving.Tilbakekreving
import no.nav.tilbakekreving.behandling.Behandling
import no.nav.tilbakekreving.behandling.saksbehandling.BehandlingsstatusModell
import no.nav.tilbakekreving.behandlingslogg.Behandlingsloggstype
import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.hendelse.JournalførBrevHendelse
import no.nav.tilbakekreving.hendelse.Påminnelse
import no.nav.tilbakekreving.kontrakter.tilstand.TilbakekrevingTilstand
import java.time.Duration

object JournalførInfobrevForBortfaltKrav : Tilstand {
    override val tidTilPåminnelse: Duration? = Duration.ofHours(1)
    override val tilbakekrevingTilstand: TilbakekrevingTilstand = TilbakekrevingTilstand.JOURNALFØR_INFOBREV_FOR_BORTFALT_KRAV

    override fun behandlingsstatus(behandling: Behandling, klokke: Klokke): BehandlingsstatusModell = BehandlingsstatusModell.TIL_BEHANDLING

    override fun entering(tilbakekreving: Tilbakekreving, sideeffektContext: SideeffektContext) {
        tilbakekreving.opprettInfobrev(sideeffektContext.klokke)
        tilbakekreving.trengerInfobrevJournalføring(sideeffektContext)
    }

    override fun håndter(tilbakekreving: Tilbakekreving, påminnelse: Påminnelse, sideeffektContext: SideeffektContext) {
        tilbakekreving.trengerInfobrevJournalføring(sideeffektContext)
    }

    override fun håndter(
        tilbakekreving: Tilbakekreving,
        journalførBrevHendelse: JournalførBrevHendelse,
        sideeffektContext: SideeffektContext,
    ) {
        if (journalførBrevHendelse.brevtype != Brevtype.INFORMASJONSBREV) {
            throw ModellFeil.UgyldigOperasjonException(
                "Forventet ikke journalføring av ${journalførBrevHendelse.brevtype} i $tilbakekrevingTilstand",
                tilbakekreving.sporingsinformasjon(),
            )
        }
        tilbakekreving.brevHistorikk.entry(journalførBrevHendelse.brevId).brevSendt(
            journalpostId = journalførBrevHendelse.journalpostId,
            dokumentInfoId = journalførBrevHendelse.dokumentInfoId,
        )
        tilbakekreving.byttTilstand(DistribuerInfobrevForBortfaltKrav, sideeffektContext)
        journalførBrevHendelse.logg(tilbakekreving, sideeffektContext, Behandlingsloggstype.INFORMASJONSBREV_JOURNALFØRT)
    }
}
