# El Dictador Secreto Online

<p align="center">
  <img src="docs/banner.jpg" alt="El Dictador Secreto Online" width="100%" />
</p>

<p align="center">
  <a href="https://dictador-secreto.cloud.run">
    <img src="https://img.shields.io/badge/Jugar%20ahora-dictador--secreto.cloud.run-e05b2b?style=for-the-badge" alt="Jugar ahora" />
  </a>
  <img src="https://img.shields.io/badge/Licencia-CC%20BY--NC--SA%204.0-3b82f6?style=for-the-badge" alt="Licencia CC BY-NC-SA 4.0" />
  <img src="https://img.shields.io/badge/Stack-React%20%7C%20Java%2017%20%7C%20WebSocket-1e293b?style=for-the-badge" alt="Stack" />
</p>

Adaptación en español del juego de deducción social [Secret Hitler Online](https://github.com/ShrimpCryptid/Secret-Hitler-Online/), sin anuncios y con **todos los retratos desbloqueados**, diseñada para jugar tanto en **celulares personales** como en un **dispositivo compartido en el centro de la mesa**.

> **Juega gratis aquí:** [https://dictador-secreto.cloud.run](https://dictador-secreto.cloud.run)

---

## Dos formas de crear una partida

Al pulsar **Crear sala**, el anfitrión elige cómo quiere usar el dispositivo principal:

- **Jugador individual** *(celular personal)*: entras directo como anfitrión **sin contraseña ni PIN**, invitas a tus amigos con código, enlace o **QR**, y cada quien juega desde su propio teléfono.
- **Tablero compartido** *(centro de mesa)*: ideal para un iPad o tablet sobre la mesa. Quienes no tengan celular juegan pasando el dispositivo usando un **PIN numérico de 4 dígitos** (con cortina de privacidad y bloqueo automático), mientras otros jugadores pueden unirse con su celular en **modo mixto**.

Además:
- **1 a 10 jugadores**: si faltan personas para llegar a 5, los lugares se completan automáticamente con **bots históricos latinoamericanos** (*Bolívar, Juárez, San Martín, Martí, Hidalgo, Morelos, Sucre, O'Higgins, Miranda y Artigas*).
- **Persistencia de 15 minutos**: si se cierra la pestaña o recargas, puedes retomar la partida activa.
- **Tablero optimizado para iPad**: diseño compacto en modo horizontal y vertical sin scroll vertical.

---

## Modos de juego

### 1. Clásico
Reglas originales para **5–10 jugadores**:
- **Demócratas** ganan con **5 leyes azules** o ejecutando a **Hitler**.
- **Autoritarios** ganan con **6 leyes rojas** o eligiendo a **Hitler** como Canciller tras la **3.ª ley roja**.
- Votos públicos en cada elección.

### 2. Épico: Conspiración
Modalidad más larga y llena de intriga (**7 leyes azules / 8 leyes rojas**, zona Hitler desde la 5.ª roja, veto desde la 6.ª, Hitler siempre ciego):
- **Urna Blindada**: desde la ronda 1, todos los votos (`SÍ`/`NO`) son **secretos** (filtrados desde el servidor). Al cerrar la votación solo se revela el marcador total (`X SÍ — Y NO`). Únicamente durante la crisis **Voto Abierto** (`OPEN_BALLOT`) se muestran los votos individuales por una ronda.
- **El Infiltrado (5 jugadores)**: sustituye al 3.er Demócrata (*2 Demócratas + 1 Infiltrado + 1 Autoritario + 1 Hitler ciego*). Aparece como Demócrata en investigaciones. En la **1.ª ejecución** o en la **4.ª ley roja**, se destapa públicamente jurando lealtad irreversible a un bando (y gana con ese bando incluso si lo ejecutan después):
  - Si jura por los **Demócratas**: recibe **Escudo Constitucional** automático (si no había otro activo).
  - Si jura por los **Autoritarios**: entran **+2 leyes azules** al mazo y los Demócratas ganan **1 Salvaguarda contra el Caos**.
- **Equilibrio azul (5 jugadores)**: mazo ajustado a **11 azules / 13 rojas** y **Auditoría Abierta** al promulgar la 2.ª ley azul (conteo público de cuántas leyes azules quedan en las próximas 3 cartas).
- **26 leyes morales legibles**: cada decreto tiene título y texto completo para leer (*Gaceta de Leyes*).
- **Poderes azules y rojos**: *Auditoría Pública* (3.ª azul), *Escudo Constitucional* (5.ª azul), *Investigar*, *Espiar*, *Elección Especial*, *Inhabilitar Canciller* (5.ª roja) y *Ejecución* (6.ª y 7.ª roja).
- **Crisis parlamentarias**: *Voto Abierto*, *Debate de Emergencia* (roba 4 cartas), *Amnistía de Mandato* y *Filtración de Prensa*.
- **Libro de Actas**: historial de rondas, votaciones, declaraciones de Presidente/Canciller y detección automática de **contradicciones**.
- **Juego Guiado (`🧭 Guía`)**: explicaciones contextuales paso a paso, activables y desactivables en cualquier momento.

---

## Arquitectura

- **`frontend/`**: React + TypeScript (`react-scripts`), WebSocket en tiempo real, QR integrado, modal de PIN y diseño oscuro Art-Deco.
- **`backend/`**: Java 17 + Gradle 7.4.2 + Javalin + WebSockets, persistencia opcional en Firestore (15 min), seguridad de roles/votos en el servidor (`GameToJSONConverter`), bots (`CpuPlayer`) y suite de **34 pruebas JUnit**.

Consulta [`DEVELOPMENT.md`](DEVELOPMENT.md) para compilar, probar y correr el proyecto en local.

---

## Nota sobre hosting

La instancia pública en [dictador-secreto.cloud.run](https://dictador-secreto.cloud.run) corre sin anuncios en el **plan gratuito (Starter Tier)** de Google Cloud Run (`--max=1`, salas en memoria) y Firestore con cuota gratuita. Si alguna vez hay muchos jugadores simultáneos y se satura temporalmente, el proyecto es abierto para que cualquiera pueda **auto-hospedarlo** desde este repositorio.

---

## English overview

**El Dictador Secreto Online** is a Spanish, ad-free, open-source adaptation of [Secret Hitler Online](https://github.com/ShrimpCryptid/Secret-Hitler-Online/) built with **React + TypeScript** and **Java 17 (Javalin + WebSockets)**.

Key additions over the original:
- **Dual host modes:** *Jugador individual* (personal phone, no PIN, invite via QR/link) and *Tablero compartido* (shared tablet/iPad centerpiece with 4-digit PIN pass-and-play + mixed remote phones).
- **Epic Mode (*Conspiración*):** 7B/8R board, blind Hitler across all player counts, **Urna Blindada** (server-enforced secret ballots except during `OPEN_BALLOT` crises), **El Infiltrado** (5-player swing role with public reveal and dynamic balancing), **26 readable moral decrees**, blue/red presidential powers, parliamentary crises, **Libro de Actas** with contradiction detection, and toggleable guided coach.
- **1–10 players** with historical Latin American bots, 15-minute Firestore session persistence, and compact zero-scroll iPad layout.

---

## Licencia y créditos (CC BY-NC-SA 4.0)

Este proyecto se distribuye bajo la licencia [Creative Commons BY-NC-SA 4.0](LICENSE) (**no comercial**, compartir igual, con atribución), manteniendo la misma licencia del proyecto original.

- Proyecto web original: [ShrimpCryptid/Secret-Hitler-Online](https://github.com/ShrimpCryptid/Secret-Hitler-Online/) (© 2020–2023).
- Juego de mesa original: [Secret Hitler](https://secrethitler.com) por Goat, Wolf & Cabbage (© 2016–2020).

*(Este proyecto no tiene fines comerciales ni está afiliado o respaldado por Goat, Wolf & Cabbage ni por ShrimpCryptid.)*

## Reportar problemas o sugerencias

Abre un issue en la [página de Issues](https://github.com/jhidzony-sudo/El-Dictador-Secreto-Online/issues).
