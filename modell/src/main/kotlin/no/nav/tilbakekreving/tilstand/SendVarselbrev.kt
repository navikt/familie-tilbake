package no.nav.tilbakekreving.tilstand

import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.SideeffektContext
import no.nav.tilbakekreving.Tilbakekreving
import no.nav.tilbakekreving.behandling.Behandling
import no.nav.tilbakekreving.behandling.saksbehandling.BehandlingsstatusModell
import no.nav.tilbakekreving.behandlingslogg.Behandlingsloggstype
import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.hendelse.EndretStatusmeldingHendelse
import no.nav.tilbakekreving.hendelse.FagsysteminfoHendelse
import no.nav.tilbakekreving.hendelse.JournalførBrevHendelse
import no.nav.tilbakekreving.hendelse.Påminnelse
import no.nav.tilbakekreving.kontrakter.tilstand.TilbakekrevingTilstand
import java.time.Duration

object SendVarselbrev : Tilstand {
    override val tidTilPåminnelse: Duration? = Duration.ofHours(1)
    override val tilbakekrevingTilstand: TilbakekrevingTilstand = TilbakekrevingTilstand.SEND_VARSELBREV

    override fun behandlingsstatus(behandling: Behandling, klokke: Klokke): BehandlingsstatusModell = BehandlingsstatusModell.TIL_FORHÅNDSVARSEL

    override fun entering(tilbakekreving: Tilbakekreving, sideeffektContext: SideeffektContext) {
        tilbakekreving.trengerVarselbrevJournalføring(sideeffektContext)
    }

    override fun håndter(tilbakekreving: Tilbakekreving, påminnelse: Påminnelse, sideeffektContext: SideeffektContext) {
        tilbakekreving.trengerVarselbrevJournalføring(sideeffektContext)
    }

    override fun håndter(
        tilbakekreving: Tilbakekreving,
        journalførBrevHendelse: JournalførBrevHendelse,
        sideeffektContext: SideeffektContext,
    ) {
        if (journalførBrevHendelse.brevtype != Brevtype.VARSELBREV) {
            throw ModellFeil.UgyldigOperasjonException(
                "Forventet ikke journalføring av ${journalførBrevHendelse.brevtype} i $tilbakekrevingTilstand",
                tilbakekreving.sporingsinformasjon(),
            )
        }
        tilbakekreving.brevHistorikk.entry(journalførBrevHendelse.brevId).brevSendt(
            journalpostId = journalførBrevHendelse.journalpostId,
            dokumentInfoId = journalførBrevHendelse.dokumentInfoId,
        )
        tilbakekreving.byttTilstand(DistribuerVarselbrev, sideeffektContext)
        journalførBrevHendelse.logg(tilbakekreving, sideeffektContext, Behandlingsloggstype.VARSELBREV_JOURNALFØRT)
    }

    override fun håndter(tilbakekreving: Tilbakekreving, fagsysteminfo: FagsysteminfoHendelse, sideeffektContext: SideeffektContext) {
        tilbakekreving.oppdaterFagsysteminfo(fagsysteminfo, sideeffektContext)
    }

    override fun håndter(tilbakekreving: Tilbakekreving, statusmeldingHendelse: EndretStatusmeldingHendelse, sideeffektContext: SideeffektContext) {
    }
}
