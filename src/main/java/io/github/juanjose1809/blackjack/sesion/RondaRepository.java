package io.github.juanjose1809.blackjack.sesion;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface RondaRepository extends JpaRepository<Ronda, Long> {

	Optional<Ronda> findTopByZapatoSesionOrderByIdDesc(Sesion sesion);

	long countByZapatoSesion(Sesion sesion);
}
