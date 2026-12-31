package io.github.juanjose1809.blackjack.motor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ZapatoTests {

    @Test
    void unZapatoNuevoTieneTodasLasCartas() {
        Zapato zapato = new Zapato(8);

        assertEquals(416, zapato.total());
        assertEquals(32, zapato.cuantasQuedan(1));     // ases
        assertEquals(32, zapato.cuantasQuedan(5));     // las que dicen 5
        assertEquals(128, zapato.cuantasQuedan(10));   // 10, J, Q y K
    }

    @Test
    void noSePuedeCrearSinMazos() {
        assertThrows(IllegalArgumentException.class, () -> new Zapato(0));
    }

    @Test
    void descontarBajaEseValorYElTotal() {
        Zapato zapato = new Zapato(8);
        zapato.descontar(6);

        assertEquals(31, zapato.cuantasQuedan(6));
        assertEquals(32, zapato.cuantasQuedan(7));
        assertEquals(415, zapato.total());
    }

    @Test
    void noSePuedeDescontarUnaCartaQueYaNoQueda() {
        Zapato zapato = new Zapato(1);
        for (int i = 0; i < 4; i++) {
            zapato.descontar(1);
        }

        assertThrows(IllegalStateException.class, () -> zapato.descontar(1));
        assertEquals(0, zapato.cuantasQuedan(1));
        assertEquals(48, zapato.total());
    }

    @Test
    void devolverDejaElZapatoComoEstaba() {
        Zapato zapato = new Zapato(8);
        zapato.descontar(6);
        zapato.devolver(6);

        assertEquals(32, zapato.cuantasQuedan(6));
        assertEquals(416, zapato.total());
    }

    @Test
    void noSePuedeDevolverDeMas() {
        Zapato zapato = new Zapato(8);

        assertThrows(IllegalStateException.class, () -> zapato.devolver(6));
        assertThrows(IllegalStateException.class, () -> zapato.devolver(10));
        assertEquals(416, zapato.total());
    }

    @Test
    void calculaLaProbabilidadDeUnValor() {
        Zapato zapato = new Zapato(8);

        assertEquals(0.0769, zapato.probabilidad(1), 0.001);
        assertEquals(0.3077, zapato.probabilidad(10), 0.001);
    }

    @Test
    void lasProbabilidadesSuman1() {
        Zapato zapato = new Zapato(8);
        zapato.descontar(1);
        zapato.descontar(5);
        zapato.descontar(10);

        double suma = 0;
        for (int valor = 1; valor <= 10; valor++) {
            suma += zapato.probabilidad(valor);
        }
        assertEquals(1, suma, 0.001);
    }

    @Test
    void unValorQueNoExisteEsUnError() {
        Zapato zapato = new Zapato(8);

        assertThrows(IllegalArgumentException.class, () -> zapato.descontar(0));
        assertThrows(IllegalArgumentException.class, () -> zapato.devolver(11));
        assertThrows(IllegalArgumentException.class, () -> zapato.probabilidad(11));
    }
}
