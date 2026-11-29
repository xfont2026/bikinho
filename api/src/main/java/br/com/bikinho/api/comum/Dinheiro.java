package br.com.bikinho.api.comum;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Valores em centavos (long); percentuais em BigDecimal. Arredondamento sempre HALF_UP. */
public final class Dinheiro {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private Dinheiro() {}

    public static long percentual(long centavos, BigDecimal pct) {
        return BigDecimal.valueOf(centavos).multiply(pct).divide(CEM, 0, RoundingMode.HALF_UP).longValueExact();
    }

    /**
     * Divide um bico entre contratante, prestador e plataforma.
     * contratante paga = valor + taxa de serviço; prestador recebe = valor − comissão; plataforma fica com a diferença.
     */
    public static Split split(long valorCentavos, BigDecimal comissaoPrestadorPct, BigDecimal taxaContratantePct) {
        long paga = valorCentavos + percentual(valorCentavos, taxaContratantePct);
        long recebe = valorCentavos - percentual(valorCentavos, comissaoPrestadorPct);
        return new Split(paga, recebe, paga - recebe);
    }

    public record Split(long contratantePagaCentavos, long prestadorRecebeCentavos, long plataformaCentavos) {}
}
