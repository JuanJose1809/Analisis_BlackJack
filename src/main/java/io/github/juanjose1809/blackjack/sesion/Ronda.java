package io.github.juanjose1809.blackjack.sesion;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.time.Instant;

@Entity
class Ronda {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	@ManyToOne
	Zapato zapato;

	int numero;
	Instant iniciadaEn = Instant.now();
	Instant terminadaEn;

	protected Ronda() {
	}

	Ronda(Zapato zapato, int numero) {
		this.zapato = zapato;
		this.numero = numero;
	}
}
