package br.com.bikinho.api.contas;

import br.com.bikinho.api.comum.Telefones;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Conta para a revisão das lojas (App Store / Google Play): o revisor não recebe SMS no nosso número, então um único
 * telefone entra com um código fixo, sem SMS. Fica desligada enquanto BIKINHO_REVISAO_TELEFONE e
 * BIKINHO_REVISAO_CODIGO estiverem vazios; ligue só durante a revisão e desligue depois da aprovação.
 * Os limites de envio e de tentativas do OtpService valem para ela também. Configuração inválida (incompleta, código
 * óbvio, telefone de administrador) deixa a conta desligada com erro no log, sem derrubar a API.
 */
@Component
public class ContaRevisao {

    private static final Logger log = LoggerFactory.getLogger(ContaRevisao.class);

    /** Para testes e para quando a configuração não existe. */
    public static final ContaRevisao DESLIGADA = new ContaRevisao(null, null);

    private final String telefone;
    private final String codigo;

    @Autowired
    ContaRevisao(@Value("${bikinho.otp.revisao.telefone:}") String telefone,
                 @Value("${bikinho.otp.revisao.codigo:}") String codigo,
                 @Value("${bikinho.admin-telefones:}") String telefonesAdmin) {
        String[] ok = validar(telefone, codigo, telefonesAdmin);
        this.telefone = ok == null ? null : ok[0];
        this.codigo = ok == null ? null : ok[1];
        if (this.telefone != null) {
            log.warn("Conta de revisão das lojas LIGADA para {}: entra com código fixo, sem SMS. Desligue depois da aprovação.",
                    OtpService.mascarar(this.telefone));
        }
    }

    /**
     * Devolve {telefone normalizado, código} ou null (desligada). Configuração errada não derruba a API: a conta fica
     * desligada e o motivo vai para o log como erro, sem mostrar os valores.
     */
    private static String[] validar(String telefone, String codigo, String telefonesAdmin) {
        boolean temTelefone = telefone != null && !telefone.isBlank();
        boolean temCodigo = codigo != null && !codigo.isBlank();
        if (!temTelefone && !temCodigo) {
            return null;
        }
        if (temTelefone != temCodigo) {
            return desligada("defina BIKINHO_REVISAO_TELEFONE e BIKINHO_REVISAO_CODIGO juntos (ou nenhum)");
        }
        String c = codigo.trim();
        if (!c.matches("\\d{6}") || c.chars().distinct().count() == 1 || "123456".equals(c) || "654321".equals(c)) {
            return desligada("BIKINHO_REVISAO_CODIGO precisa ter 6 números e não ser óbvio (ex.: 000000, 123456)");
        }
        String t;
        try {
            t = Telefones.normalizar(telefone);
        } catch (RuntimeException e) {
            return desligada("BIKINHO_REVISAO_TELEFONE não é um celular brasileiro com DDD");
        }
        Set<String> admins = Arrays.stream(telefonesAdmin == null ? new String[0] : telefonesAdmin.split(","))
                .map(String::trim).filter(x -> !x.isEmpty()).map(Telefones::normalizar).collect(Collectors.toSet());
        if (admins.contains(t)) {
            return desligada("o telefone não pode ser de administrador");
        }
        return new String[] {t, c};
    }

    private static String[] desligada(String motivo) {
        log.error("Conta de revisão das lojas DESLIGADA, configuração inválida: {}. O login dos outros números segue normal.", motivo);
        return null;
    }

    private ContaRevisao(String telefone, String codigo) {
        this.telefone = telefone;
        this.codigo = codigo;
    }

    /** O telefone (já normalizado) é o da conta de revisão? */
    boolean eh(String telefoneNormalizado) {
        return telefone != null && telefone.equals(telefoneNormalizado);
    }

    String codigo() {
        return codigo;
    }
}
