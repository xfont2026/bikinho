package br.com.bikinho.api.catalogo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, String> {
    List<Categoria> findByAtivaTrueOrderByOrdemAscNomeAsc();
    List<Categoria> findAllByOrderByOrdemAscNomeAsc();
}
