package io.github.juanjose1809.blackjack.sesion;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface SesionRepository extends JpaRepository<Sesion, Long> {

	List<Sesion> findByModoNotOrderByIdDesc(Modo modo);

	boolean existsByIdAndModo(long id, Modo modo);

	/** Deja solo las demos más nuevas. La partida de ejemplo no se borra. */
	@Modifying
	@Query(nativeQuery = true, value = """
			delete from sesion where id in (
			  select s.id from sesion s
			  where s.modo = 'DEMO' and not exists (
			    select 1 from participante p join jugador j on j.id = p.jugador_id
			    where p.sesion_id = s.id and j.apodo = :ejemplo)
			  order by s.id desc offset :conservar)""")
	void borrarDemosViejas(int conservar, String ejemplo);
}
