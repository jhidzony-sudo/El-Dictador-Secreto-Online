import React, { useEffect, useState } from "react";
import { CrisisType, GameState, LobbyState } from "../types";
import { isVictoryState } from "../utils";

type GuidedCoachOverlayProps = {
  enabled: boolean;
  blockedByModal: boolean;
  gameState: GameState;
  matchKey: string;
  onDisableGuide: () => void;
};

type TipDefinition = {
  id: string;
  badge: string;
  title: string;
  body: string;
};

const TIP_CATALOG: Record<string, TipDefinition> = {
  epic_intro: {
    id: "epic_intro",
    badge: "🧭 GUÍA · MODO ÉPICO",
    title: "Bienvenido a Épico: Conspiración",
    body:
      "Meta: 7 leyes Azules o 8 Rojas (Zona Hitler desde 5 Rojas; Veto en 6). Hitler NO conoce a los autoritarios, la Urna Blindada oculta cada voto individual (salvo en crisis de Voto Abierto), y en 5 jugadores existe El Infiltrado.",
  },
  urna_blindada: {
    id: "urna_blindada",
    badge: "🧭 GUÍA · URNA BLINDADA",
    title: "🔒 Votos secretos en Modo Épico",
    body:
      "En Modo Épico nadie ve quién votó SÍ o NO: solo aparece el marcador total al cerrar la urna. Únicamente cuando se activa la crisis 📢 Voto Abierto se destapan los votos por 1 ronda.",
  },
  infiltrator_oath: {
    id: "infiltrator_oath",
    badge: "🧭 GUÍA · DESTAPE DE INFILTRADO",
    title: "🗝️ El Infiltrado se destapa",
    body:
      "En la 1.ª ejecución o en la 4.ª ley roja, El Infiltrado (5 jugadores) jura lealtad irreversible y se revela públicamente. Si va con Azules recibe 🛡️ Escudo; si va con Rojos entran +2 leyes Azules y 1 Salvaguarda contra el Caos.",
  },
  open_audit: {
    id: "open_audit",
    badge: "🧭 GUÍA · AUDITORÍA ABIERTA",
    title: "🔍 2.ª Ley Azul: conteo público",
    body:
      "Al promulgar la 2.ª ley azul en Modo Épico, el servidor revela públicamente cuántas leyes Azules hay en las próximas 3 cartas del mazo (sin decir el orden).",
  },
  nomination: {
    id: "nomination",
    badge: "🧭 GUÍA · NOMINACIÓN",
    title: "El Presidente nomina Canciller",
    body:
      "El Presidente propone a un candidato a Canciller. No puede elegir al último Canciller ni al último Presidente (con 6+ vivos), ni a un jugador inhabilitado (🚫).",
  },
  voting: {
    id: "voting",
    badge: "🧭 GUÍA · VOTACIÓN",
    title: "Voto secreto por el gobierno",
    body:
      "Todos los jugadores vivos votan ¡SÍ! o ¡NO!. Necesita más del 50% de ¡SÍ! para aprobarse. Si fallan 3 elecciones seguidas (Caos 3/3), se promulga al azar la carta superior del mazo.",
  },
  legislative_president: {
    id: "legislative_president",
    badge: "🧭 GUÍA · LEGISLATIVO",
    title: "Turno secreto del Presidente",
    body:
      "El Presidente roba 3 leyes en secreto (4 en Debate de Emergencia), descarta hasta quedarse con 2 y entrega esas 2 al Canciller. Puedes tocar 'Leer decreto' para conocer el efecto moral de cada ley.",
  },
  legislative_chancellor: {
    id: "legislative_chancellor",
    badge: "🧭 GUÍA · LEGISLATIVO",
    title: "Turno secreto del Canciller",
    body:
      "El Canciller recibe 2 leyes y elige cuál promulgar al tablero. La otra se descarta en secreto. ¡Presta atención a lo que ambos declaren después!",
  },
  post_legislative_acta: {
    id: "post_legislative_acta",
    badge: "🧭 GUÍA · LIBRO DE ACTAS",
    title: "Declara tus cartas (opcional)",
    body:
      "Antes de terminar el mandato, Presidente y Canciller pueden declarar qué cartas vieron en 1 toque. Si las versiones no cuadran, el 📜 Libro de Actas marcará automáticamente una ⚠️ Contradicción.",
  },
  power_investigate: {
    id: "power_investigate",
    badge: "🧭 GUÍA · PODER ROJO",
    title: "🔍 Investigar Lealtad",
    body:
      "El Presidente mira en secreto el partido (Demócrata o Autoritario) de un jugador. No revela si es Hitler, y el Presidente puede decidir si dice la verdad o miente a la mesa.",
  },
  power_peek: {
    id: "power_peek",
    badge: "🧭 GUÍA · PODER ROJO",
    title: "👁️ Espiar Próximas 3 Leyes",
    body:
      "El Presidente inspecciona en secreto las próximas 3 leyes de la cima del mazo sin alterarlas. Es información clave para planear (o manipular) el siguiente gobierno.",
  },
  power_election: {
    id: "power_election",
    badge: "🧭 GUÍA · PODER ROJO",
    title: "⚡ Elección Especial",
    body:
      "El Presidente designa directamente quién será el próximo Presidente para la siguiente ronda. Después de ese turno especial, el orden normal continúa desde el asiento siguiente.",
  },
  power_ban_chancellor: {
    id: "power_ban_chancellor",
    badge: "🧭 GUÍA · PODER ÉPICO",
    title: "🚫 Inhabilitar Canciller",
    body:
      "El Presidente marca a 1 jugador vivo con 🚫: esa persona no podrá ser nominada como Canciller durante toda la próxima ronda (incluso si se activa Amnistía de Mandato).",
  },
  power_execution: {
    id: "power_execution",
    badge: "🧭 GUÍA · PODER ROJO",
    title: "💀 Ejecución Presidencial",
    body:
      "El Presidente elimina a un jugador de la partida. Si ejecuta a Hitler, los Demócratas ganan de inmediato. ¡Ojo: un jugador con 🛡️ Escudo Constitucional sobrevive al disparo!",
  },
  power_blue_audit: {
    id: "power_blue_audit",
    badge: "🧭 GUÍA · PODER AZUL",
    title: "🔍 Auditoría Pública",
    body:
      "Poder democrático desbloqueado con la 3.ª ley azul: el Presidente inspecciona las 2 cartas superiores del mazo y puede quemar 1 al descarte o dejar ambas en su orden.",
  },
  power_blue_immunity: {
    id: "power_blue_immunity",
    badge: "🧭 GUÍA · PODER AZUL",
    title: "🛡️ Escudo Constitucional",
    body:
      "Poder democrático desbloqueado con la 5.ª ley azul: el Presidente otorga un escudo (🛡️) a cualquier jugador vivo (incluso a sí mismo) que bloqueará la próxima ejecución contra él.",
  },
  hitler_zone: {
    id: "hitler_zone",
    badge: "🧭 ALERTA · ZONA HITLER",
    title: "⚠️ ¡Zona Hitler Activa!",
    body:
      "A partir de ahora, si Hitler es elegido Canciller y la votación se aprueba, los Autoritarios ganan al instante. Cada nominación a Canciller es de vida o muerte.",
  },
  veto_unlocked: {
    id: "veto_unlocked",
    badge: "🧭 GUÍA · PODER DE VETO",
    title: "Poder de Veto desbloqueado",
    body:
      "El Canciller puede proponer vetar sus 2 cartas. Si el Presidente acepta el veto, ambas se descartan sin promulgarse, pero el contador de Caos avanza 1 paso.",
  },
  crisis_OPEN_BALLOT: {
    id: "crisis_OPEN_BALLOT",
    badge: "🧭 CRISIS ACTIVA",
    title: "📢 Crisis: Voto Abierto",
    body:
      "Durante esta ronda todos los votos se muestran públicamente en el tablero a medida que cada jugador vota. ¡No hay dónde esconder tu lealtad!",
  },
  crisis_EMERGENCY_DRAW: {
    id: "crisis_EMERGENCY_DRAW",
    badge: "🧭 CRISIS ACTIVA",
    title: "⚡ Crisis: Debate de Emergencia",
    body:
      "En esta sesión legislativa el Presidente roba 4 leyes en lugar de 3 y descarta 2 (una tras otra) antes de pasar 2 al Canciller.",
  },
  crisis_TERM_AMNESTY: {
    id: "crisis_TERM_AMNESTY",
    badge: "🧭 CRISIS ACTIVA",
    title: "🕊️ Crisis: Amnistía de Mandato",
    body:
      "Se levantan las restricciones de reelección: el último Presidente y el último Canciller pueden volver a ser nominados esta ronda (una inhabilitación 🚫 sigue aplicando).",
  },
  crisis_PRESS_LEAK: {
    id: "crisis_PRESS_LEAK",
    badge: "🧭 CRISIS ACTIVA",
    title: "📰 Crisis: Filtración de Prensa",
    body:
      "La prensa reveló la primera carta del mazo de robo. Pulsa la píldora de Crisis en la barra superior o abre 📜 Gaceta para ver exactamente qué decreto viene arriba.",
  },
};

function getCandidateTipIds(gs: GameState): string[] {
  const candidates: string[] = [];

  // 1. Active crisis (highest priority)
  const crisis: CrisisType | undefined = gs.activeCrisis;
  if (crisis && crisis !== "NONE") {
    candidates.push(`crisis_${crisis}`);
  }

  // 1b. Infiltrator Oath phase & Open Audit
  if (gs.state === LobbyState.INFILTRATOR_OATH) {
    candidates.push("infiltrator_oath");
  }
  if (gs.openAuditDone) {
    candidates.push("open_audit");
  }

  // 2. Presidential powers
  switch (gs.state) {
    case LobbyState.PP_INVESTIGATE:
      candidates.push("power_investigate");
      break;
    case LobbyState.PP_PEEK:
      candidates.push("power_peek");
      break;
    case LobbyState.PP_ELECTION:
      candidates.push("power_election");
      break;
    case LobbyState.PP_BAN_CHANCELLOR:
      candidates.push("power_ban_chancellor");
      break;
    case LobbyState.PP_EXECUTION:
      candidates.push("power_execution");
      break;
    case LobbyState.PP_BLUE_AUDIT:
      candidates.push("power_blue_audit");
      break;
    case LobbyState.PP_BLUE_IMMUNITY:
      candidates.push("power_blue_immunity");
      break;
    default:
      break;
  }

  // 3. Epic intro at start of EPIC match
  if (gs.gameMode === "EPIC") {
    candidates.push("epic_intro");
  }

  // 4. Milestones (Hitler Zone & Veto)
  const minHitler =
    typeof gs.minPoliciesForHitlerWin === "number"
      ? gs.minPoliciesForHitlerWin
      : gs.gameMode === "EPIC"
      ? 5
      : 3;
  const vetoAt =
    typeof gs.vetoUnlockThreshold === "number"
      ? gs.vetoUnlockThreshold
      : gs.gameMode === "EPIC"
      ? 6
      : 5;

  if (gs.fascistPolicies >= vetoAt) {
    candidates.push("veto_unlocked");
  }
  if (gs.fascistPolicies >= minHitler) {
    candidates.push("hitler_zone");
  }

  // 5. Core phase tips
  switch (gs.state) {
    case LobbyState.CHANCELLOR_NOMINATION:
      candidates.push("nomination");
      break;
    case LobbyState.CHANCELLOR_VOTING:
      if (gs.votesSecret) {
        candidates.push("urna_blindada");
      }
      candidates.push("voting");
      break;
    case LobbyState.LEGISLATIVE_PRESIDENT:
      candidates.push("legislative_president");
      break;
    case LobbyState.LEGISLATIVE_CHANCELLOR:
      candidates.push("legislative_chancellor");
      break;
    case LobbyState.POST_LEGISLATIVE:
      candidates.push("post_legislative_acta");
      break;
    default:
      break;
  }

  return candidates;
}

export default function GuidedCoachOverlay({
  enabled,
  blockedByModal,
  gameState,
  matchKey,
  onDisableGuide,
}: GuidedCoachOverlayProps) {
  const [seenTips, setSeenTips] = useState<Set<string>>(() => new Set());
  const [dismissedStateKey, setDismissedStateKey] = useState<string>("");

  // Reset seen tips whenever a new match begins
  useEffect(() => {
    setSeenTips(new Set());
    setDismissedStateKey("");
  }, [matchKey]);

  if (
    !enabled ||
    blockedByModal ||
    gameState.state === LobbyState.SETUP ||
    isVictoryState(gameState.state)
  ) {
    return null;
  }

  const currentStateKey = `${gameState.state}|${gameState.activeCrisis || "NONE"}|${gameState.liberalPolicies}|${gameState.fascistPolicies}`;

  // Avoid chaining two popups in the exact same state immediately after user clicks "Entendido"
  if (dismissedStateKey === currentStateKey) {
    return null;
  }

  const candidates = getCandidateTipIds(gameState);
  const nextTipId = candidates.find((id) => !seenTips.has(id) && Boolean(TIP_CATALOG[id]));

  if (!nextTipId) {
    return null;
  }

  const tip = TIP_CATALOG[nextTipId];

  const handleDismiss = () => {
    setSeenTips((prev) => {
      const next = new Set(prev);
      next.add(tip.id);
      return next;
    });
    setDismissedStateKey(currentStateKey);
  };

  return (
    <aside
      className="guided-coach-card"
      role="status"
      aria-live="polite"
      aria-label={tip.title}
    >
      <div className="guided-coach-badge">{tip.badge}</div>
      <h3 className="guided-coach-title">{tip.title}</h3>
      <p className="guided-coach-body">{tip.body}</p>
      <div className="guided-coach-actions">
        <button
          type="button"
          className="btn-primary"
          onClick={handleDismiss}
        >
          Entendido
        </button>
        <button
          type="button"
          className="btn-ghost"
          onClick={onDisableGuide}
        >
          Ya lo entendí · Desactivar guía
        </button>
      </div>
    </aside>
  );
}
