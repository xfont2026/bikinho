package br.com.bikinho.api.catalogo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfissaoRepository extends JpaRepository<Profissao, String> {
    List<Profissao> findAllByOrderByOrdemAscNomeAsc();
}
