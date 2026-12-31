package io.github.juanjose1809.blackjack.motor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Valores de la sección 4 de la especificación. */
class CrupierTests {

	private static ResultadosCrupier resultados(int visible, boolean revisa) {
		Zapato zapato = new Zapato(8);
		zapato.descontar(visible);
		ResultadosCrupier r = new Crupier(revisa).resultados(zapato, visible);
		assertEquals(415, zapato.total(), "El cálculo debe dejar el zapato como estaba");
		return r;
	}

	@Test
	void probabilidadDePasarsePorCartaVisible() {
		double[] esperado = { 0.115, 0.354, 0.374, 0.396, 0.418, 0.423, 0.262, 0.244, 0.229, 0.212 };
		for (int visible = 1; visible <= 10; visible++) {
			assertEquals(esperado[visible - 1], resultados(visible, false).sePasa(), 0.001, "Carta visible " + visible);
		}
	}

	@Test
	void losResultadosSuman1() {
		for (int visible = 1; visible <= 10; visible++) {
			assertEquals(1, resultados(visible, false).suma(), 1e-9);
			assertEquals(1, resultados(visible, true).suma(), 1e-9);
		}
	}

	@Test
	void blackjackSoloEsPosibleSiNoReviso() {
		assertEquals(0.308, resultados(1, false).blackjack(), 0.001);
		assertEquals(0, resultados(1, true).blackjack());
		assertEquals(0, resultados(10, true).blackjack());
		assertEquals(0, resultados(9, false).blackjack());
	}
}
