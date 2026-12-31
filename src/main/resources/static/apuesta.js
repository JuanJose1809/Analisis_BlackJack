import { api, dinero, el, intentar } from "./comun.js";

const form = document.querySelector("#form");
const respuesta = document.querySelector("#respuesta");

// La mesa manda aquí la ventaja calculada, el saldo y la mínima.
new URLSearchParams(location.search).forEach((valor, nombre) => { if (form.elements[nombre]) form.elements[nombre].value = valor; });

form.addEventListener("submit", (evento) => {
  evento.preventDefault();
  intentar(async () => {
    const r = await api(`apuesta?${new URLSearchParams(new FormData(form))}`);
    const minima = Number(form.minima.value);
    let motivo = "Sin ventaja, cualquier apuesta pierde en promedio. La apuesta óptima es 0.";
    if (r.saldoNecesario != null) {
      motivo = r.apostar
        ? "Es lo que da la fórmula y supera la mínima de la mesa."
        : `La fórmula da ${dinero(r.apuesta)}, menos que la mínima. Para apostar ${dinero(minima)} necesitarías un saldo de ${dinero(r.saldoNecesario)}.`;
    }
    respuesta.replaceChildren(el("h2", {}, r.apostar ? `Hasta ${dinero(r.apuesta)}` : "No apostar"), el("p", {}, motivo));
    respuesta.hidden = false;
  });
});

if (location.search) form.requestSubmit();
