package io.github.juanjose1809.blackjack.sesion;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.juanjose1809.blackjack.mesa.Jugada;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ResumenServiceTests {

	private static final Instant INICIO = Instant.parse("2026-12-30T20:00:00Z");

	private static Mano mano(long ronda, long apuesta, long resultado) {
		Ronda r = new Ronda(null, (int) ronda);
		r.id = ronda;
		r.iniciadaEn = INICIO.plusSeconds((ronda - 1) * 120);
		r.terminadaEn = INICIO.plusSeconds(ronda * 120);
		Mano mano = new Mano(r, null, null, BigDecimal.valueOf(apuesta));
		mano.resultado = BigDecimal.valueOf(resultado);
		return mano;
	}

	@Test
	void resumeUnaSesionDeEjemplo() {
		// La ronda 2 se dividió: son dos manos, con una sola apuesta inicial.
		Mano primera = mano(1, 10_000, -10_000);
		Decision error = new Decision(primera, 1, Jugada.PLANTARSE);
		error.jugadaOptima = Jugada.PEDIR;
		error.veJugada = -0.6;
		error.veOptimo = -0.5;
		Resumen r = ResumenService.resumir("Ana", List.of(primera, mano(2, 20_000, -20_000),
				mano(2, 20_000, 20_000), mano(3, 10_000, -20_000), mano(4, 10_000, 15_000)), List.of(error));

		assertThat(r.rondas()).isEqualTo(4);
		assertThat(r.manosPorHora()).isEqualTo(30);
		assertThat(r.apuestaInicial()).isEqualByComparingTo("50000");
		assertThat(r.neto()).isEqualByComparingTo("-15000");
		assertThat(r.esperado()).isEqualByComparingTo("-1358");
		assertThat(r.errores()).isEqualTo(1);
		assertThat(r.costoErrores()).isEqualByComparingTo("1000");
		// 2 x raíz(1.3 x (3 x 10000² + 20000²))
		assertThat(r.margenSuerte()).isEqualByComparingTo("60332");
		assertThat(r.trasPerder()).isEqualTo(2);
		assertThat(r.subioTrasPerder()).isEqualTo(1);
		assertThat(r.puntos()).hasSize(4);
		assertThat(r.puntos().getLast().real()).isEqualByComparingTo(r.neto());
		assertThat(r.puntos().getLast().esperado()).isEqualByComparingTo(r.esperado());
	}

	@Test
	void sinRondasNoFalla() {
		Resumen r = ResumenService.resumir("Ana", List.of(), List.of());
		assertThat(r.rondas()).isZero();
		assertThat(r.manosPorHora()).isNull();
		assertThat(r.puntos()).isEmpty();
	}
}
