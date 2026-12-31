package io.github.juanjose1809.blackjack.sesion;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Ejemplos de la sección 5. */
class KellyTests {

	private static Kelly.Sugerencia sugerir(String ventaja, long saldo, long minima) {
		return Kelly.sugerir(new BigDecimal(ventaja), BigDecimal.valueOf(saldo), BigDecimal.valueOf(minima));
	}

	@Test
	void sinVentajaNoSeApuesta() {
		assertThat(sugerir("-0.00715", 200_000, 10_000)).isEqualTo(new Kelly.Sugerencia(false, BigDecimal.ZERO, null));
	}

	@Test
	void siLaMinimaSuperaLaFormulaNoSeApuesta() {
		Kelly.Sugerencia s = sugerir("0.01", 200_000, 10_000);
		assertThat(s.apostar()).isFalse();
		assertThat(s.apuesta()).isEqualByComparingTo("1538");
		assertThat(s.saldoNecesario()).isEqualByComparingTo("1300000");
		assertThat(sugerir("0.01", 200_000, 25_000).saldoNecesario()).isEqualByComparingTo("3250000");
	}

	@Test
	void conSaldoSuficienteSeApuesta() {
		assertThat(sugerir("0.01", 1_300_000, 10_000)).satisfies(s -> {
			assertThat(s.apostar()).isTrue();
			assertThat(s.apuesta()).isEqualByComparingTo("10000");
		});
	}
}
