package io.github.juanjose1809.blackjack.sesion;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
class Carta {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	@ManyToOne
	Zapato zapato;

	@ManyToOne
	Ronda ronda;

	@ManyToOne
	Mano mano;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	int orden;

	@Enumerated(EnumType.STRING)
	Destino destino;

	String figura;

	@Enumerated(EnumType.STRING)
	Palo palo;

	protected Carta() {
	}

	Carta(Ronda ronda, Mano mano, int orden, Destino destino, String figura, Palo palo) {
		this.zapato = ronda.zapato;
		this.ronda = ronda;
		this.mano = mano;
		this.orden = orden;
		this.destino = destino;
		this.figura = figura;
		this.palo = palo;
	}
}
