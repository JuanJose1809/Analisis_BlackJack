package io.github.juanjose1809.blackjack.sesion;

import java.math.BigDecimal;
import java.util.List;

/**
 * Cifras de un jugador en una sesión. Solo existe para quien aceptó registrar su dinero.
 *
 * @param manosPorHora vacío si hay menos de dos rondas o de cinco minutos
 * @param apuestaInicial suma de apuestas iniciales, sin contar lo doblado o dividido
 * @param errores jugadas que no fueron la mejor según el cálculo
 * @param costoErrores lo que esos errores cuestan en promedio
 * @param esperado resultado promedio: -(apuesta inicial x ventaja de la casa) - costo de los errores
 * @param margenSuerte cuánto se puede alejar el resultado del esperado por suerte (dos desviaciones, cerca del 95%)
 * @param trasPerder rondas jugadas justo después de perder una
 * @param subioTrasPerder en cuántas de esas subió la apuesta
 */
public record Resumen(String apodo, int rondas, Integer manosPorHora, BigDecimal apuestaInicial, BigDecimal neto,
		int errores, BigDecimal costoErrores, BigDecimal esperado, BigDecimal margenSuerte, int trasPerder, int subioTrasPerder, List<Punto> puntos) {

	/** Acumulado después de cada ronda. */
	public record Punto(int ronda, BigDecimal real, BigDecimal esperado) {
	}
}
