package io.github.juanjose1809.blackjack.sesion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** Cada prueba se deshace al terminar: no deja datos en la base local. */
@SpringBootTest
@Transactional
@Tag("base-datos")
class MigracionTests {

	@Autowired
	private JdbcClient jdbc;

	private long insertar(String sql, Object... valores) {
		return jdbc.sql(sql + " returning id").params(valores).query(Long.class).single();
	}

	private long crearRonda(long sesion) {
		long zapato = insertar("insert into zapato (sesion_id, numero) values (?, 1)", sesion);
		return insertar("insert into ronda (zapato_id, numero) values (?, 1)", zapato);
	}

	private long crearSesion() {
		return insertar("insert into sesion (modo, apuesta_minima) values ('DEMO', 10000)");
	}

	private long crearMano(long sesion, long ronda) {
		long jugador = insertar("insert into jugador (apodo) values ('prueba-migracion')");
		long participante = insertar("insert into participante (sesion_id, jugador_id) values (?, ?)", sesion, jugador);
		return insertar("insert into mano (ronda_id, participante_id) values (?, ?)", ronda, participante);
	}

	@Test
	void guardaUnaManoCompletaYLaBorraConSuSesion() {
		long sesion = crearSesion();
		long ronda = crearRonda(sesion);
		long mano = crearMano(sesion, ronda);
		insertar("insert into decision (mano_id, orden, jugada) values (?, 1, 'PEDIR')", mano);
		insertar("""
				insert into carta (zapato_id, ronda_id, mano_id, orden, destino, figura, palo)
				select zapato_id, id, ?, 1, 'MANO', 'K', 'TREBOL' from ronda where id = ?""", mano, ronda);

		jdbc.sql("delete from sesion where id = ?").param(sesion).update();

		assertThat(jdbc.sql("select count(*) from carta where mano_id = ?").param(mano).query(Long.class).single()).isZero();
		assertThat(jdbc.sql("select count(*) from decision where mano_id = ?").param(mano).query(Long.class).single()).isZero();
	}

	@Test
	void unaManoSoloSeDivideUnaVez() {
		long sesion = crearSesion();
		long mano = crearMano(sesion, crearRonda(sesion));
		String dividir = "insert into mano (ronda_id, participante_id, dividida_de) select ronda_id, participante_id, id from mano where id = ?";
		insertar(dividir, mano);

		assertThatThrownBy(() -> insertar(dividir, mano)).isInstanceOf(DuplicateKeyException.class);
	}

	@Test
	void unaCartaDeManoNecesitaSuMano() {
		long ronda = crearRonda(crearSesion());

		assertThatThrownBy(() -> insertar("""
				insert into carta (zapato_id, ronda_id, orden, destino, figura)
				select zapato_id, id, 1, 'MANO', '5' from ronda where id = ?""", ronda))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void elApodoNoSeRepiteAunqueCambienLasMayusculas() {
		insertar("insert into jugador (apodo) values ('prueba-apodo')");

		assertThatThrownBy(() -> insertar("insert into jugador (apodo) values ('PRUEBA-Apodo')"))
				.isInstanceOf(DuplicateKeyException.class);
	}
}
