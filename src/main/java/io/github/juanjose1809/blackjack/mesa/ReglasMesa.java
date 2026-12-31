package io.github.juanjose1809.blackjack.mesa;

import java.math.BigDecimal;
import java.util.List;

/** Reglas de la mesa de referencia (sección 1 de la especificación). La v1 solo calcula para esta mesa. */
public record ReglasMesa(String nombre, int mazos, List<String> resumen) {

	/** Pérdida promedio por peso de apuesta inicial jugando lo óptimo: 1 - 0.99285 (sección 4). */
	public static final BigDecimal VENTAJA_CASA = new BigDecimal("0.00715");

	public static final ReglasMesa RUSHBET = new ReglasMesa("Blackjack en vivo de Rushbet", 8, List.of(
			"8 mazos",
			"El crupier siempre se planta en 17",
			"El crupier no mira su carta tapada antes de que juegues, ni con as ni con 10; si tenía blackjack, pierdes también lo doblado o dividido",
			"El blackjack paga 3:2",
			"Se dobla con cualquier mano inicial de dos cartas que no sea 21, nunca después de dividir",
			"Se divide una sola vez; cada as dividido recibe una sola carta",
			"No existe retirarse"));
}
