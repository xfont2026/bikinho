package br.com.bikinho.api.comum;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** Erro de negócio devolvido como Problem Details (RFC 9457) com um "codigo" estável para os clientes. */
public class ApiException extends ErrorResponseException {

    public ApiException(HttpStatus status, String codigo, String detalhe) {
        super(status, problema(status, codigo, detalhe), null);
    }

    private static ProblemDetail problema(HttpStatus status, String codigo, String detalhe) {
        ProblemDetail p = ProblemDetail.forStatusAndDetail(status, detalhe);
        p.setProperty("codigo", codigo);
        return p;
    }

    public static ApiException naoEncontrado(String oque) {
        return new ApiException(HttpStatus.NOT_FOUND, "nao_encontrado", oque + " não encontrado.");
    }

    public static ApiException proibido(String detalhe) {
        return new ApiException(HttpStatus.FORBIDDEN, "proibido", detalhe);
    }

    public static ApiException conflito(String codigo, String detalhe) {
        return new ApiException(HttpStatus.CONFLICT, codigo, detalhe);
    }

    public static ApiException invalido(String codigo, String detalhe) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, codigo, detalhe);
    }
}
