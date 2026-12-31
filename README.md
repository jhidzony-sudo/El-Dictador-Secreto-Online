# El Dictador Secreto Online

![](https://i.postimg.cc/zvnLRbqq/place-policy.gif)

Adaptación en español del juego web [Secret Hitler Online](https://github.com/ShrimpCryptid/Secret-Hitler-Online/), reimaginada con temática y personajes históricos de Latinoamérica.

### El juego

Los jugadores se dividen en **Demócratas**, **Autoritarios** y un **Dictador Secreto**. Los Demócratas deben colaborar para promulgar 5 leyes democráticas o descubrir y ejecutar a **El Dictador**. Los Autoritarios intentarán aprobar 6 leyes autoritarias o llevar a El Dictador al poder como Canciller tras la tercera ley autoritaria.

Cuando la sala tiene entre 1 y 4 jugadores humanos, los espacios restantes se completan automáticamente con **bots de personajes históricos de Latinoamérica**:
- Bolívar
- Juárez
- San Martín
- Martí
- Hidalgo
- Morelos
- Sucre
- O'Higgins
- Miranda
- Artigas

### Qué cambió respecto al original

- **Interfaz 100% en español**: pantallas de inicio, sala, votación, sesiones legislativas, poderes presidenciales, investigaciones, ejecuciones, alertas de victoria, metadatos HTML y `manifest.json`.
- **Nuevos nombres de roles y facciones** (manteniendo compatibilidad total con el protocolo cliente-servidor):
  - `LIBERAL` → **Demócrata**
  - `FASCIST` → **Autoritario**
  - `HITLER` → **El Dictador**
  - `PRESIDENT` / `CHANCELLOR` → **Presidente** / **Canciller**
  - `Ja!` / `Nein` → **¡SÍ!** / **¡NO!**
- **Bots con nombres de personajes históricos latinoamericanos** en [`Lobby.java`](backend/src/main/java/server/util/Lobby.java).
- **Enlace de invitación dinámico** (`window.location.origin`) para que funcione al desplegarlo en tu propio dominio.

### Cómo ejecutarlo en local

Consulta [`DEVELOPMENT.md`](DEVELOPMENT.md) para ver los comandos de compilación y ejecución del frontend (`React`) y del backend (`Java` / `Gradle` / `Javalin`).

### Licencia y créditos (CC BY-NC-SA 4.0)

Este proyecto se distribuye bajo la licencia [Creative Commons BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/), manteniendo la misma licencia del proyecto original.

- Proyecto web original: [ShrimpCryptid/Secret-Hitler-Online](https://github.com/ShrimpCryptid/Secret-Hitler-Online/) (© 2020-2023).
- Juego de mesa original: [Secret Hitler](https://secrethitler.com) por Goat, Wolf & Cabbage (© 2016-2020).

*(Este proyecto no está afiliado ni respaldado por Goat, Wolf & Cabbage ni por ShrimpCryptid.)*

### Reportar problemas o sugerencias

Puedes abrir un issue en la [página de Issues](https://github.com/jhidzony-sudo/El-Dictador-Secreto-Online/issues).
