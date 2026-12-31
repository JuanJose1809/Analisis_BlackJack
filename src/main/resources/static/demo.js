import { api, intentar } from "./comun.js";

document.querySelector("#abrir").addEventListener("click", () => intentar(async () => {
  const { sesion } = await api("demo", "POST");
  location.href = `mesa.html?sesion=${sesion.id}`;
}));

document.querySelector("#ejemplo").addEventListener("click", () => intentar(async () => {
  const { sesion } = await api("ejemplo", "POST");
  location.href = `resumen.html?sesion=${sesion}`;
}));
