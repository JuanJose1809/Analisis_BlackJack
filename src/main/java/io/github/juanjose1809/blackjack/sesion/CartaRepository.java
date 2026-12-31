package io.github.juanjose1809.blackjack.sesion;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface CartaRepository extends JpaRepository<Carta, Long> {

	interface Conteo {

		long getZapato();

		String getFigura();

		Palo getPalo();

		long getVeces();
	}

	List<Carta> findByRondaOrderByOrden(Ronda ronda);

	@Query("""
			select c.zapato.id as zapato, c.figura as figura, c.palo as palo, count(c) as veces
			from Carta c where c.zapato.sesion = :sesion group by c.zapato.id, c.figura, c.palo""")
	List<Conteo> contar(Sesion sesion);
}
