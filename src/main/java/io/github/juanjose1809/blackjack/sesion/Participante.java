package io.github.juanjose1809.blackjack.sesion;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;

@Entity
class Participante {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	@ManyToOne
	Sesion sesion;

	@ManyToOne
	Jugador jugador;

	BigDecimal saldoInicial;
	BigDecimal limitePerdida;

	protected Participante() {
	}

	Participante(Sesion sesion, Jugador jugador, BigDecimal saldoInicial, BigDecimal limitePerdida) {
		this.sesion = sesion;
		this.jugador = jugador;
		this.saldoInicial = saldoInicial;
		this.limitePerdida = limitePerdida;
	}
}
