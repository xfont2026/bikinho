package br.com.bikinho.api.contas;

import br.com.bikinho.api.comum.Telefones;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Conta para a revisão das lojas (App Store / Google Play): o revisor não recebe SMS no nosso número, então um único
 * telefone entra com um código fixo, sem SMS. Fica desligada enquanto BIKINHO_REVISAO_TELEFONE e
 * BIKINHO_REVISAO_CODIGO estiverem vazios; ligue só durante a revisão e desligue depois da aprovação.
 * Os limites de envio e de tentativas do OtpService valem para ela também. Telefone de administrador é recusado.
 */
@Component
public class ContaRevisao {

    /** Para testes e para quando a configuração não existe. */
    public static final ContaRevisao DESLIGADA = new ContaRevisao(null, null);

    private final String telefone;
    private final String codigo;

    @Autowired
    ContaRevisao(@Value("${bikinho.otp.revisao.telefone:}") String telefone,
                 @Value("${bikinho.otp.revisao.codigo:}") String codigo,
                 @Value("${bikinho.admin-telefones:}") String telefonesAdmin) {
        boolean temTelefone = telefone != null && !telefone.isBlank();
        boolean temCodigo = codigo != null && !codigo.isBlank();
        if (temTelefone != temCodigo) {
            throw new IllegalStateException("Conta de revisão: defina BIKINHO_REVISAO_TELEFONE e BIKINHO_REVISAO_CODIGO juntos (ou nenhum).");
        }
        if (!temTelefone) {
            this.telefone = null;
            this.codigo = null;
            return;
        }
        String c = codigo.trim();
        if (!c.matches("\\d{6}") || c.chars().distinct().count() == 1 || "123456".equals(c) || "654321".equals(c)) {
            throw new IllegalStateException("Conta de revisão: BIKINHO_REVISAO_CODIGO precisa ter 6 números e não ser óbvio (ex.: 000000, 123456).");
        }
        String t = Telefones.normalizar(telefone);
        Set<String> admins = Arrays.stream(telefonesAdmin == null ? new String[0] : telefonesAdmin.split(","))
                .map(String::trim).filter(s -> !s.isEmpty()).map(Telefones::normalizar).collect(Collectors.toSet());
        if (admins.contains(t)) {
            throw new IllegalStateException("Conta de revisão: o telefone não pode ser de administrador.");
        }
        this.telefone = t;
        this.codigo = c;
        LoggerFactory.getLogger(ContaRevisao.class).warn(
                "Conta de revisão das lojas LIGADA para {}: entra com código fixo, sem SMS. Desligue depois da aprovação.",
                OtpService.mascarar(t));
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
