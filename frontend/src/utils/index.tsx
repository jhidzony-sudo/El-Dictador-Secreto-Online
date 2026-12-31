import { GameState, LobbyState, StoredSession } from "../types";
import { STORAGE_SESSION_KEY } from "../constants";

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
 * the Fascist role.
 */
export const doesHitlerKnowFascists = (gameState: GameState): boolean => {
  return gameState.playerOrder.length <= 6;
};

export const DICTATOR_CHARACTERS = [
  "Hitler",
  "Pinochet",
  "Trujillo",
  "Somoza",
  "Videla",
  "Stroessner",
  "Porfirio Díaz",
];

/**
 * Returns the server-selected dictator name when provided, or a consistent
 * fallback based on playerOrder so all devices stay in sync.
 */
export const getMatchDictator = (
  playerOrder?: string[],
  dictatorName?: string
): string => {
  if (dictatorName && dictatorName.trim().length > 0) {
    return dictatorName;
  }
  if (!playerOrder || playerOrder.length === 0) {
    return "El Dictador";
  }
  const seed = playerOrder.join("|");
  let hash = 0;
  for (let i = 0; i < seed.length; i++) {
    hash = (hash * 31 + seed.charCodeAt(i)) >>> 0;
  }
  return DICTATOR_CHARACTERS[hash % DICTATOR_CHARACTERS.length];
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
    case "END_TERM":
      return "Terminar mandato";
    default:
      return "Consultar rol";
  }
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

