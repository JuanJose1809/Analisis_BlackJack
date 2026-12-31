# Analizador de blackjack

App web para registrar manos de blackjack y compararlas con la mejor jugada posible. Calcula el valor esperado de cada opción con las cartas que quedan en el zapato, guarda las sesiones y separa los errores de la suerte.

Con dinero real, el análisis solo aparece cuando la ronda termina.

**Hecho con:** Java 21, Spring Boot, PostgreSQL, Flyway y HTML, CSS y JavaScript sin librerías.

## Correrla en tu computador
Necesitas Java 21 y Docker.
```
docker compose up -d
./gradlew bootRun
```
Abre http://localhost:8080. Para correr las pruebas: `./gradlew check`.

## Publicarla
La base de datos va en Neon y la app en Render. La tabla, la demo y el cálculo de apuesta son públicos. Los jugadores, las sesiones y el dinero piden una clave.

**Neon:** crea un proyecto en la misma región que Render. Abre "Connect", apaga la conexión agrupada (pooled) y copia los datos. El servidor no debe llevar `-pooler`.

**Render:** crea un Web Service desde este repositorio con Docker y estas variables:

| Variable | Valor |
|---|---|
| `DB_URL` | `jdbc:postgresql://SERVIDOR/BASE?sslmode=require`, sin usuario ni contraseña |
| `DB_USER` | El usuario de Neon |
| `DB_PASSWORD` | La contraseña de Neon |
| `CLAVE` | 16 caracteres o más: letras sin tilde, números, guion o guion bajo. Se puede crear con `openssl rand -hex 16` |

En "Health Check Path" pon `/api/tabla`. Render define `PORT`. Las tablas se crean solas la primera vez.

**Nunca subas las contraseñas al repositorio.** Solo van en Render.

### Límites del plan gratis
- La app se apaga tras 15 minutos sin visitas. La primera visita después tarda cerca de un minuto o más.
- "Calcular la ventaja de la próxima ronda" está apagado (`CALCULAR_VENTAJA=false` en el `Dockerfile`), porque tarda más de un minuto con ese procesador.
- Se guardan las 200 mesas de práctica más nuevas. Las sesiones propias no se borran.

## Documentos
- [Especificación](docs/especificacion-blackjack.md)
- [Plan de tareas](docs/tareas.md)
