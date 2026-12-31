import { GameState, LobbyState } from "../types";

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
 * Returns a consistent dictator name for the current match based on playerOrder
 * so every player in the same lobby sees the same random dictator.
 */
export const getMatchDictator = (playerOrder?: string[]): string => {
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

