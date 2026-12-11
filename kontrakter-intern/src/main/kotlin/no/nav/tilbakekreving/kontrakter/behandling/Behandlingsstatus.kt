package no.nav.tilbakekreving.kontrakter.behandling

enum class Behandlingsstatus(
    val kode: String,
) {
    AVSLUTTET("AVSLU"),
    AVSLUTTET_KRAVGRUNNLAG_BORTFALT("AVKB"),
    FATTER_VEDTAK("FVED"),
    IVERKSETTER_VEDTAK("IVED"),
    OPPRETTET("OPPRE"),
    UTREDES("UTRED"),
    JOURNALFØR_VEDTAK("JVED"),
    DISTRIUBER_VEDTAK("DVED"),
}
