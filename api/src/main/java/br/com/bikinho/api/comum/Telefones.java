package br.com.bikinho.api.comum;

/**
 * Normaliza celulares brasileiros para E.164 sem "+": 55 + DDD + 9 + 8 dígitos (13 dígitos).
 * Só celular: o login é por SMS, e recusar fixo e número estrangeiro evita custo com SMS para destinos caros.
 */
public final class Telefones {

    private Telefones() {}

    public static String normalizar(String entrada) {
        String d = entrada == null ? "" : entrada.replaceAll("\\D", "");
        if (d.length() == 10 || d.length() == 11) {
            d = "55" + d;
        }
        if (!d.matches("55[1-9][1-9]9\\d{8}")) {
            throw ApiException.invalido("telefone_invalido", "Informe um celular com DDD, ex.: (11) 98888-1020.");
        }
        return d;
    }
}
