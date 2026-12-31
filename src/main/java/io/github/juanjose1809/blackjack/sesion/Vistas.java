package io.github.juanjose1809.blackjack.sesion;

import io.github.juanjose1809.blackjack.mesa.Jugada;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Lo que se le entrega a la pantalla. */
public final class Vistas {

	private Vistas() {
	}

	public record JugadorVista(long id, String apodo, boolean aceptaDinero) {
	}

	/** Los montos quedan vacíos si el jugador no aceptó registrar su dinero. */
	public record ParticipanteVista(long id, String apodo, boolean aceptaDinero, int manos, BigDecimal saldoInicial,
			BigDecimal saldoActual, BigDecimal apostado, BigDecimal neto, BigDecimal limitePerdida, Integer avisoLimite) {
	}

	public record SesionVista(long id, Modo modo, BigDecimal apuestaMinima, Instant iniciadaEn, Instant terminadaEn,
			List<ParticipanteVista> participantes) {
	}

	/** {@code corteEstimado} es el promedio de los zapatos cerrados que se vieron completos (dos o más). */
	public record ZapatoVista(int numero, boolean incompleto, int cartasVistas, int mazosConfigurados, int mazosMinimos,
			Integer corteEstimado, int zapatosMedidos) {
	}

	public record CartaVista(String figura, Palo palo, int orden) {
	}

	public record TablaVista(Jugada jugada, String motivo) {
	}

	/** Una jugada que ya se hizo. Lo calculado queda vacío mientras el análisis esté oculto. */
	public record DecisionVista(Jugada jugada, Jugada optima, Double veJugada, Double veOptimo, BigDecimal costo) {
	}

	public record OpcionVista(Jugada jugada, double ve) {
	}

	/** Lo que vale cada opción en la decisión pendiente, de mejor a peor. */
	public record CalculoVista(Jugada mejor, List<OpcionVista> opciones) {
	}

	public record CobrarVista(double veCobrar, double veMejor, boolean conviene) {
	}

	/** Ventaja en porcentaje: -0.7 quiere decir que se pierden 70 centavos por cada 100 pesos. */
	public record VentajaVista(double porcentaje, boolean incompleto) {
	}

	/** {@code deducido}: el resultado que muestran las cartas, si ya se sabe. */
	public record ManoVista(long id, long participanteId, String apodo, boolean dividida, BigDecimal apuesta,
			BigDecimal resultado, List<CartaVista> cartas, List<DecisionVista> decisiones, TablaVista tabla, CalculoVista calculo,
			Desenlace deducido) {
	}

	/** {@code analisisOculto}: con dinero real no se entrega nada hasta que la ronda termina. */
	public record RondaVista(int numero, boolean terminada, boolean analisisOculto, List<CartaVista> crupier,
			List<CartaVista> otros, List<ManoVista> manos) {
	}

	/** {@code calcularVentaja}: si aquí se puede pedir la ventaja de la próxima ronda. */
	public record MesaVista(SesionVista sesion, ZapatoVista zapato, RondaVista ronda, boolean calcularVentaja) {
	}

	/** {@code error}: por qué no se pudo la última acción. Vacío si se hicieron todas. */
	public record AccionesVista(MesaVista mesa, String error) {
	}
}
