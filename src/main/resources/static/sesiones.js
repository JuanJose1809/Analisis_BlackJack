import { MODOS, api, el, intentar, resumenJugador } from "./comun.js";

const elegir = document.querySelector("#elegir");
const formJugador = document.querySelector("#form-jugador");
const formSesion = document.querySelector("#form-sesion");
const numero = (campo) => (campo?.value ? Number(campo.value) : null);

function opcionJugador(jugador) {
  const montos = jugador.aceptaDinero && el("div", { class: "montos", hidden: true },
    el("label", {}, "Saldo inicial ", el("input", { type: "number", min: "0", step: "any", name: "saldo" })),
    el("label", {}, "Límite de pérdida (opcional) ", el("input", { type: "number", min: "1", step: "any", name: "limite" })));
  const casilla = el("input", { type: "checkbox", name: "jugador", value: jugador.id, onchange: () => {
    if (!montos) return;
    montos.hidden = !casilla.checked;
    montos.querySelector("[name=saldo]").required = casilla.checked;
  } });
  return el("div", { class: "elegible" }, el("label", { class: "opcion" }, casilla, ` ${jugador.apodo}`), montos);
}

async function cargarJugadores() {
  const jugadores = await api("jugadores");
  elegir.replaceChildren(...(jugadores.length ? jugadores.map(opcionJugador) : [el("p", { class: "suave" }, "Guarda primero un jugador.")]));
}

async function cargarSesiones() {
  const sesiones = await api("sesiones");
  const caja = document.querySelector("#sesiones");
  if (!sesiones.length) return caja.replaceChildren(el("p", { class: "suave" }, "Todavía no hay sesiones."));
  caja.replaceChildren(...sesiones.map((s) => el("article", { class: "panel sesion" },
    el("h3", {}, el("a", { href: `mesa.html?sesion=${s.id}` }, new Date(s.iniciadaEn).toLocaleString("es-CO", { dateStyle: "medium", timeStyle: "short" }))),
    el("p", { class: "suave" }, `${MODOS[s.modo]}. ${s.terminadaEn ? "Terminada" : "En curso"}.`),
    el("div", { class: "jugadores" }, s.participantes.map(resumenJugador)),
    el("a", { href: `resumen.html?sesion=${s.id}` }, "Ver resumen y gráfica"))));
}

formJugador.addEventListener("submit", (evento) => {
  evento.preventDefault();
  intentar(async () => {
    await api("jugadores", "POST", { apodo: formJugador.apodo.value, aceptaDinero: formJugador.aceptaDinero.checked });
    formJugador.reset();
    await cargarJugadores();
  });
});

formSesion.addEventListener("submit", (evento) => {
  evento.preventDefault();
  intentar(async () => {
    const participantes = [...elegir.querySelectorAll(".elegible")].filter((div) => div.querySelector("[name=jugador]").checked)
      .map((div) => ({
        jugadorId: Number(div.querySelector("[name=jugador]").value),
        saldoInicial: numero(div.querySelector("[name=saldo]")),
        limitePerdida: numero(div.querySelector("[name=limite]")),
      }));
    const { sesion } = await api("sesiones", "POST", {
      modo: formSesion.modo.value, apuestaMinima: numero(formSesion.apuestaMinima),
      zapatoEmpezado: formSesion.zapatoEmpezado.checked, participantes,
    });
    location.href = `mesa.html?sesion=${sesion.id}`;
  });
});

intentar(() => Promise.all([cargarJugadores(), cargarSesiones()]));
