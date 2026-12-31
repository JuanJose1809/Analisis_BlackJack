package io.github.juanjose1809.blackjack.motor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PuntajeTests {

	@Test
	void elAsVale11MientrasNoTePases() {
		assertEquals(new Puntaje(17, true), Puntaje.de(1, 6));
		assertEquals(new Puntaje(17, false), Puntaje.de(1, 6, 10));
		assertEquals(new Puntaje(12, true), Puntaje.de(1, 1));
		assertEquals(new Puntaje(21, true), Puntaje.de(10, 1));
	}

	@Test
	void sinAsSePasaConMasDe21() {
		assertTrue(Puntaje.de(10, 6, 7).sePaso());
	}
}
