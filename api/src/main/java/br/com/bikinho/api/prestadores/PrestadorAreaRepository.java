package br.com.bikinho.api.prestadores;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrestadorAreaRepository extends JpaRepository<PrestadorArea, UUID> {}
