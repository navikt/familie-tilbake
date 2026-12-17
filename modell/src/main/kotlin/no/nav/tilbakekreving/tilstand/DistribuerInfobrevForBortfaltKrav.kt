package no.nav.tilbakekreving.tilstand

import no.nav.tilbakekreving.Klokke
import no.nav.tilbakekreving.SideeffektContext
import no.nav.tilbakekreving.Tilbakekreving
import no.nav.tilbakekreving.UtenforScope
import no.nav.tilbakekreving.behandling.Behandling
import no.nav.tilbakekreving.behandling.saksbehandling.BehandlingsstatusModell
import no.nav.tilbakekreving.behandlingslogg.Behandlingsloggstype
import no.nav.tilbakekreving.brev.Brevtype
import no.nav.tilbakekreving.brev.Informasjonsbrev
import no.nav.tilbakekreving.feil.ModellFeil
import no.nav.tilbakekreving.hendelse.DistribuerJournalpostHendelse
import no.nav.tilbakekreving.hendelse.Påminnelse
import no.nav.tilbakekreving.kontrakter.tilstand.TilbakekrevingTilstand
import java.time.Duration

object DistribuerInfobrevForBortfaltKrav : Tilstand {
    override val tidTilPåminnelse: Duration? = Duration.ofHours(1)
    override val tilbakekrevingTilstand: TilbakekrevingTilstand = TilbakekrevingTilstand.DISTRIBUER_INFOBREV_FOR_BORTFALT_KRAV

    override fun behandlingsstatus(behandling: Behandling, klokke: Klokke): BehandlingsstatusModell = BehandlingsstatusModell.TIL_BEHANDLING

    override fun entering(tilbakekreving: Tilbakekreving, sideeffektContext: SideeffektContext) {
        tilbakekreving.trengerDistribusjon<Informasjonsbrev>(sideeffektContext)
    }

    override fun håndter(tilbakekreving: Tilbakekreving, påminnelse: Påminnelse, sideeffektContext: SideeffektContext) {
        tilbakekreving.trengerDistribusjon<Informasjonsbrev>(sideeffektContext)
    }

    override fun håndter(
        tilbakekreving: Tilbakekreving,
        distribuerJournalpostHendelse: DistribuerJournalpostHendelse,
        sideeffektContext: SideeffektContext,
    ) {
        if (distribuerJournalpostHendelse.brevtype != Brevtype.INFORMASJONSBREV) {
            throw ModellFeil.UgyldigOperasjonException(
                "Forventet ikke distribusjon av ${distribuerJournalpostHendelse.brevtype} i ${DistribuerVarselbrev.tilbakekrevingTilstand}",
                tilbakekreving.sporingsinformasjon(),
            )
        }
        val alleDistribuert = tilbakekreving.brevHistorikk.entry(distribuerJournalpostHendelse.brevId).distribuert(distribuerJournalpostHendelse, tilbakekreving.sporingsinformasjon())
        if (alleDistribuert) {
            tilbakekreving.byttTilstand(AvsluttetUtenVedtak, sideeffektContext)
        }
        distribuerJournalpostHendelse.logg(tilbakekreving, Behandlingsloggstype.INFORMASJONSBREV_SENDT, sideeffektContext)
    }

    override fun validerInnenforScope(tilbakekreving: Tilbakekreving) {
        throw ModellFeil.UtenforScopeException(UtenforScope.KravgrunnlagBortfalt, tilbakekreving.sporingsinformasjon())
    }
}
