package io.github.juanjose1809.blackjack.sesion;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Tamaño de apuesta (sección 5): fracción del saldo = ventaja / varianza. */
public final class Kelly {

	private static final BigDecimal MAXIMO = new BigDecimal("1e12");
	static final BigDecimal VARIANZA = new BigDecimal("1.3");

	/**
	 * {@code apuesta} es lo que da la fórmula, en pesos enteros. {@code saldoNecesario} es el saldo con el que la mínima
	 * sería la apuesta correcta; queda vacío si no hay ventaja, porque ningún saldo alcanza.
	 */
	public record Sugerencia(boolean apostar, BigDecimal apuesta, BigDecimal saldoNecesario) {
	}

	private Kelly() {
	}

	/** La ventaja va como fracción: 1% es 0.01. */
	public static Sugerencia sugerir(BigDecimal ventaja, BigDecimal saldo, BigDecimal minima) {
		// Números con exponentes enormes (1e999999999) dejarían el servidor calculando sin parar.
		if (Math.max(saldo.scale(), Math.max(minima.scale(), ventaja.scale())) > 20 || saldo.compareTo(MAXIMO) > 0 || minima.compareTo(MAXIMO) > 0) {
			throw new ReglaIncumplidaException("Esos números son demasiado grandes o tienen demasiados decimales.");
		}
		if (saldo.signum() < 0 || minima.signum() <= 0 || ventaja.abs().compareTo(BigDecimal.ONE) > 0) {
			throw new ReglaIncumplidaException("Revisa los datos: saldo desde 0, mínima mayor que 0 y ventaja entre -100% y 100%.");
		}
		if (ventaja.signum() <= 0) {
			return new Sugerencia(false, BigDecimal.ZERO, null);
		}
		BigDecimal apuesta = saldo.multiply(ventaja).divide(VARIANZA, 0, RoundingMode.DOWN).min(saldo);
		BigDecimal necesario = minima.multiply(VARIANZA).divide(ventaja, 0, RoundingMode.UP);
		return new Sugerencia(apuesta.compareTo(minima) >= 0, apuesta, necesario);
	}
}
