package no.nav.tilbakekreving.tilstand

import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.SideeffektContext
import no.nav.tilbakekreving.Tilbakekreving
import no.nav.tilbakekreving.behandling.Behandling
import no.nav.tilbakekreving.behandling.saksbehandling.BehandlingsstatusModell
import no.nav.tilbakekreving.behandlingslogg.Behandlingsloggstype
import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.brev.Vedtaksbrev
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.hendelse.DistribuerJournalpostHendelse
import no.nav.tilbakekreving.hendelse.Påminnelse
import no.nav.tilbakekreving.kontrakter.tilstand.TilbakekrevingTilstand
import java.time.Duration

object DistribuerVedtak : Tilstand {
    override val tidTilPåminnelse: Duration? = Duration.ofHours(1)
    override val tilbakekrevingTilstand: TilbakekrevingTilstand = TilbakekrevingTilstand.DISTRIUBER_VEDTAK

    override fun behandlingsstatus(behandling: Behandling, klokke: Klokke): BehandlingsstatusModell = BehandlingsstatusModell.DISTRIUBERER_VEDTAK

    override fun entering(tilbakekreving: Tilbakekreving, sideeffektContext: SideeffektContext) {
        tilbakekreving.trengerDistribusjon<Vedtaksbrev>(sideeffektContext)
    }

    override fun håndter(tilbakekreving: Tilbakekreving, påminnelse: Påminnelse, sideeffektContext: SideeffektContext) {
        tilbakekreving.trengerDistribusjon<Vedtaksbrev>(sideeffektContext)
    }

    override fun håndter(
        tilbakekreving: Tilbakekreving,
        distribuerJournalpostHendelse: DistribuerJournalpostHendelse,
        sideeffektContext: SideeffektContext,
    ) {
        if (distribuerJournalpostHendelse.brevtype != Brevtype.VEDTAKSBREV) {
            throw ModellFeil.UgyldigOperasjonException(
                "Forventet ikke distribusjon av ${distribuerJournalpostHendelse.brevtype} i ${DistribuerVarselbrev.tilbakekrevingTilstand}",
                tilbakekreving.sporingsinformasjon(),
            )
        }
        val alleDistribuert = tilbakekreving.brevHistorikk.entry(distribuerJournalpostHendelse.brevId).distribuert(distribuerJournalpostHendelse, tilbakekreving.sporingsinformasjon())
        if (alleDistribuert) {
            tilbakekreving.byttTilstand(Avsluttet, sideeffektContext)
        }
        distribuerJournalpostHendelse.logg(tilbakekreving, Behandlingsloggstype.VEDTAKSBREV_SENDT, sideeffektContext)
    }
}
