import { NOMBRES, api, el } from "./comun.js";

const LETRAS = { PEDIR: "P", PLANTARSE: "Q", DOBLAR: "D", DIVIDIR: "S" };
const GRUPOS = [
  { nombre: "Suma de tus cartas", texto: "Sin as y sin pareja. J, Q y K valen 10. Ejemplo: 7 + 5 es 12." },
  { nombre: "Manos con as", texto: "El as vale 11, o 1 si te pasarías de 21. A+6 es un as y un 6." },
  { nombre: "Parejas", texto: "Dos cartas del mismo valor. 8+8 son dos ochos; 10 y K cuentan como 10+10." },
];

const titulo = document.querySelector("#detalle-titulo");
const motivo = document.querySelector("#detalle-motivo");
let elegida = null;

function grupoDe(mano) {
  const [a, b] = mano.split(",")[0].split("+");
  if (b === undefined) return 0;
  return a === b ? 2 : 1;
}

function mostrar(boton, mano, carta, casilla) {
  elegida?.setAttribute("aria-pressed", "false");
  boton.setAttribute("aria-pressed", "true");
  elegida = boton;
  titulo.textContent = `${mano} contra ${carta}: ${NOMBRES[casilla.jugada].toLowerCase()}`;
  motivo.textContent = casilla.motivo;
}

function pintarFila({ mano, casillas }, crupier) {
  return el("tr", {}, el("th", { scope: "row" }, mano), casillas.map((casilla, i) => {
    const boton = el("button", {
      type: "button", class: casilla.jugada, "aria-pressed": "false",
      "aria-label": `${mano} contra ${crupier[i]}: ${NOMBRES[casilla.jugada]}`,
      onclick: () => mostrar(boton, mano, crupier[i], casilla),
    }, LETRAS[casilla.jugada]);
    return el("td", {}, boton);
  }));
}

function pintar({ reglas, crupier, filas }) {
  const tabla = document.querySelector("#tabla");
  tabla.tHead.append(el("tr", {}, ["Tu mano", ...crupier].map((texto) => el("th", { scope: "col" }, texto))));
  GRUPOS.forEach(({ nombre, texto }, i) => tabla.append(el("tbody", {},
    el("tr", {}, el("th", { class: "grupo", colspan: "11", scope: "rowgroup" }, nombre, el("span", {}, texto))),
    filas.filter((fila) => grupoDe(fila.mano) === i).map((fila) => pintarFila(fila, crupier)))));
  document.querySelector("#mesa").textContent = reglas.nombre;
  document.querySelector("#reglas").append(...reglas.resumen.map((regla) => el("li", {}, regla)));
}

api("tabla").then(pintar).catch((error) => {
  titulo.textContent = "No se pudo cargar la tabla";
  motivo.textContent = error.message;
});
