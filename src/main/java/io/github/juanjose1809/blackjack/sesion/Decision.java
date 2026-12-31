package io.github.juanjose1809.blackjack.sesion;

import io.github.juanjose1809.blackjack.mesa.Jugada;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
class Decision {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	Long id;

	@ManyToOne
	Mano mano;

	@JdbcTypeCode(SqlTypes.SMALLINT)
	int orden;

	@Enumerated(EnumType.STRING)
	Jugada jugada;

	// Los calcula el motor en el momento de decidir, con las cartas que se veían entonces.
	@Enumerated(EnumType.STRING)
	Jugada jugadaOptima;
	Double veJugada;
	Double veOptimo;

	protected Decision() {
	}

	/** (VE de lo óptimo - VE de lo que hizo) x apuesta original. Vacío si no se registra dinero. */
	BigDecimal costo() {
		if (mano.apuesta == null || veJugada == null) {
			return null;
		}
		return BigDecimal.valueOf(veOptimo - veJugada).multiply(mano.apuesta).setScale(0, RoundingMode.HALF_UP);
	}

	Decision(Mano mano, int orden, Jugada jugada) {
		this.mano = mano;
		this.orden = orden;
		this.jugada = jugada;
	}
}
