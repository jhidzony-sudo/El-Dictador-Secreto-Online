import {
  CrisisType,
  GameState,
  LobbyState,
  PolicyCard,
  PolicyType,
  StoredSession,
} from "../types";
import { LIBERAL, STORAGE_SESSION_KEY } from "../constants";

export const isVictoryState = (lobbyState: LobbyState): boolean => {
  return (
    lobbyState === LobbyState.FASCIST_VICTORY_ELECTION ||
    lobbyState === LobbyState.FASCIST_VICTORY_POLICY ||
    lobbyState === LobbyState.LIBERAL_VICTORY_EXECUTION ||
    lobbyState === LobbyState.LIBERAL_VICTORY_POLICY
  );
};

/**
 * Returns true if players with the Hitler role should know which players have
 * the Fascist role. Uses server-provided `hitlerKnowsFascists` first; in EPIC
 * mode Hitler is always blind to fascists even with 5-6 players.
 */
export const doesHitlerKnowFascists = (gameState: GameState): boolean => {
  if (typeof gameState.hitlerKnowsFascists === "boolean") {
    return gameState.hitlerKnowsFascists;
  }
  if (gameState.gameMode === "EPIC") {
    return false;
  }
  return gameState.playerOrder.length <= 6;
};

export const DICTATOR_CHARACTERS = ["Hitler"];

/**
 * Always returns "Hitler" as the sole dictator character for every match.
 */
export const getMatchDictator = (
  _playerOrder?: string[],
  _dictatorName?: string
): string => {
  return "Hitler";
};

export const getPendingActionLabel = (action: string): string => {
  switch (action) {
    case "ROLE_REVEAL":
      return "Ver rol secreto";
    case "NOMINATE":
      return "Nominar Canciller";
    case "VOTE":
      return "Votar";
    case "PRESIDENT_CARDS":
      return "Elegir ley (Presidente)";
    case "CHANCELLOR_CARDS":
      return "Promulgar ley (Canciller)";
    case "PRESIDENT_VETO":
      return "Responder veto";
    case "PEEK":
      return "Espiar 3 leyes";
    case "INVESTIGATE":
      return "Investigar lealtad";
    case "EXECUTION":
      return "Ejecutar jugador";
    case "SPECIAL_ELECTION":
      return "Elección especial";
    case "BAN_CHANCELLOR":
      return "Inhabilitar Canciller";
    case "BLUE_AUDIT":
      return "Auditoría Pública";
    case "BLUE_IMMUNITY":
      return "Escudo Constitucional";
    case "INFILTRATOR_OATH":
      return "Juramento secreto";
    case "DECLARE":
      return "Declarar al Acta";
    case "END_TERM":
      return "Terminar mandato";
    default:
      return "Consultar rol";
  }
};

export type CrisisMeta = {
  icon: string;
  name: string;
  shortLabel: string;
  description: string;
};

export const getCrisisMeta = (crisis?: CrisisType): CrisisMeta | null => {
  switch (crisis) {
    case "OPEN_BALLOT":
      return {
        icon: "📢",
        name: "Voto Abierto",
        shortLabel: "Crisis: Voto Abierto",
        description:
          "En esta ronda todos los votos son públicos en tiempo real mientras se emiten. Nadie puede esconder su postura.",
      };
    case "EMERGENCY_DRAW":
      return {
        icon: "⚡",
        name: "Debate de Emergencia",
        shortLabel: "Crisis: Debate de Emergencia",
        description:
          "El Presidente roba 4 leyes en lugar de 3 y debe descartar 2 antes de entregar 2 cartas al Canciller.",
      };
    case "TERM_AMNESTY":
      return {
        icon: "🕊️",
        name: "Amnistía de Mandato",
        shortLabel: "Crisis: Amnistía de Mandato",
        description:
          "El último Presidente y el último Canciller pueden volver a ser nominados esta ronda. (Una inhabilitación por poder sigue aplicando.)",
      };
    case "PRESS_LEAK":
      return {
        icon: "📰",
        name: "Filtración de Prensa",
        shortLabel: "Crisis: Filtración de Prensa",
        description:
          "La prensa filtró públicamente la carta que está en la cima del mazo de robo.",
      };
    default:
      return null;
  }
};

export const formatClaimLabel = (claim?: string): string => {
  if (!claim || !claim.trim()) {
    return "Sin declarar";
  }
  const clean = claim.trim().toUpperCase();
  const rMatch = clean.match(/(\d+)\s*R/);
  const aMatch = clean.match(/(\d+)\s*A/);
  const parts: string[] = [];
  if (rMatch) {
    const n = parseInt(rMatch[1], 10);
    if (n > 0) parts.push(`${n} ${n === 1 ? "Roja" : "Rojas"}`);
  }
  if (aMatch) {
    const n = parseInt(aMatch[1], 10);
    if (n > 0) parts.push(`${n} ${n === 1 ? "Azul" : "Azules"}`);
  }
  return parts.length > 0 ? parts.join(" · ") : claim;
};

export const normalizePolicyCards = (
  policyCards?: PolicyCard[] | null,
  fallbackTypes?: (PolicyType | string)[] | null
): PolicyCard[] => {
  if (Array.isArray(policyCards) && policyCards.length > 0) {
    return policyCards.map((c, idx) => ({
      id: c.id || `card-${idx}`,
      type: c.type || PolicyType.FASCIST,
      title:
        c.title ||
        (c.type === LIBERAL ? "Ley Democrática" : "Ley Autoritaria"),
      description: c.description || "",
    }));
  }
  if (Array.isArray(fallbackTypes) && fallbackTypes.length > 0) {
    return fallbackTypes.map((t, idx) => {
      const isLib = t === LIBERAL;
      return {
        id: `fallback-${idx}`,
        type: isLib ? PolicyType.LIBERAL : PolicyType.FASCIST,
        title: isLib ? "Ley Democrática" : "Ley Autoritaria",
        description: "",
      };
    });
  }
  return [];
};

export const loadStoredSession = (): StoredSession | null => {
  try {
    const raw = window.localStorage.getItem(STORAGE_SESSION_KEY);
    if (!raw) {
      return null;
    }
    const parsed = JSON.parse(raw) as StoredSession;
    if (!parsed || !parsed.lobby || !parsed.mode) {
      return null;
    }
    return parsed;
  } catch (_e) {
    return null;
  }
};

export const saveStoredSession = (session: StoredSession): void => {
  try {
    window.localStorage.setItem(STORAGE_SESSION_KEY, JSON.stringify(session));
  } catch (_e) {
    // Ignore storage quota / private-mode errors
  }
};

export const clearStoredSession = (): void => {
  try {
    window.localStorage.removeItem(STORAGE_SESSION_KEY);
  } catch (_e) {
    // Ignore storage errors
  }
};


