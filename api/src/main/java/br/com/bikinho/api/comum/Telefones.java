package br.com.bikinho.api.comum;

/** Normaliza celulares brasileiros para E.164 sem "+": 55 + DDD + número (12 ou 13 dígitos). */
public final class Telefones {

    private Telefones() {}

    public static String normalizar(String entrada) {
        String d = entrada == null ? "" : entrada.replaceAll("\\D", "");
        if (d.length() == 10 || d.length() == 11) {
            d = "55" + d;
        }
        if (!d.startsWith("55") || (d.length() != 12 && d.length() != 13)) {
            throw ApiException.invalido("telefone_invalido", "Informe um celular com DDD, ex.: (11) 98888-1020.");
        }
        return d;
    }
}
