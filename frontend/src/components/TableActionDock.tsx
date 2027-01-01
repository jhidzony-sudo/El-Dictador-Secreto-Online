import React from "react";
import portraits, { defaultPortrait } from "../assets";
import { GameState, LobbyState } from "../types";
import { getPendingActionLabel } from "../utils";

type TableActionDockProps = {
  gameState: GameState;
  localPlayers: string[];
  pendingLocalActions: Record<string, string>;
  onSelectPlayerAction: (playerName: string, action: string) => void;
  onConsultRole: () => void;
};

export default function TableActionDock({
  gameState,
  localPlayers,
  pendingLocalActions,
  onSelectPlayerAction,
  onConsultRole,
}: TableActionDockProps) {
  const pendingCount = localPlayers.filter((p) =>
    Boolean(pendingLocalActions[p])
  ).length;

  const latestRecord =
    gameState.roundHistory && gameState.roundHistory.length > 0
      ? gameState.roundHistory[gameState.roundHistory.length - 1]
      : undefined;
  const chancellorCanOptionallyDeclare =
    gameState.state === LobbyState.POST_LEGISLATIVE &&
    Boolean(gameState.canDeclare) &&
    Boolean(latestRecord) &&
    !latestRecord?.byChaos &&
    !latestRecord?.chancellorClaim;

  return (
    <section
      className="table-dock"
      aria-label="Acciones de jugadores en la mesa"
    >
      <div className="table-dock-header">
        <div>
          <strong>Turnos con PIN</strong>
          <div style={{ fontSize: "0.76rem", opacity: 0.78 }}>
            {localPlayers.length === 0
              ? "Tablero público (todos juegan en celular)."
              : gameState.infiltratorOathPending
              ? "🗝️ Pacto secreto pendiente: cada jugador vivo puede revisar con su PIN."
              : pendingCount > 0
              ? `${pendingCount} ${
                  pendingCount === 1
                    ? "jugador pendiente"
                    : "jugadores pendientes"
                }`
              : "Esperando jugada externa o bot..."}
          </div>
        </div>

        {localPlayers.length > 0 && (
          <div style={{ display: "flex", gap: "6px", flexWrap: "wrap" }}>
            {gameState.infiltratorOathPending && (
              <button
                type="button"
                className="btn-primary"
                onClick={() => onSelectPlayerAction("", "INFILTRATOR_OATH")}
                style={{ minHeight: "34px", padding: "5px 10px", fontSize: "0.78rem" }}
              >
                🗝️ Destape de Infiltrado
              </button>
            )}
            <button
              type="button"
              className="btn-ghost"
              onClick={onConsultRole}
              style={{ minHeight: "34px", padding: "5px 10px", fontSize: "0.78rem" }}
            >
              Ver mi rol
            </button>
          </div>
        )}
      </div>

      {localPlayers.length > 0 && (
        <div className="table-turn-list">
          {localPlayers.map((player) => {
            const action = pendingLocalActions[player] || "";
            const isUrgent = Boolean(action);
            const isOathPhase = Boolean(gameState.infiltratorOathPending);
            const isChanOptionalDeclare =
              !isUrgent &&
              !isOathPhase &&
              chancellorCanOptionallyDeclare &&
              player === gameState.chancellor;
            const playerData = gameState.players && gameState.players[player];
            const isAlive = playerData ? playerData.alive : true;
            const iconKey =
              (gameState.icon && gameState.icon[player]) || defaultPortrait;

            return (
              <button
                key={player}
                type="button"
                className={
                  "table-turn-chip" +
                  (isUrgent || (isOathPhase && isAlive) ? " urgent" : " done")
                }
                onClick={() =>
                  onSelectPlayerAction(
                    player,
                    action ||
                      (isOathPhase && isAlive
                        ? "INFILTRATOR_OATH"
                        : isChanOptionalDeclare
                        ? "DECLARE"
                        : "")
                  )
                }
              >
                <img
                  src={portraits[iconKey] || portraits[defaultPortrait]}
                  alt={player}
                  style={{
                    width: "24px",
                    height: "24px",
                    borderRadius: "50%",
                    objectFit: "cover",
                  }}
                />
                <span style={{ fontWeight: 700 }}>{player}</span>
                <span style={{ fontSize: "0.76rem", opacity: 0.9 }}>
                  {isUrgent
                    ? `• ${getPendingActionLabel(action)}`
                    : isOathPhase && isAlive
                    ? "• Revisar PIN"
                    : isChanOptionalDeclare
                    ? "• Declarar (opc.)"
                    : isAlive
                    ? "• Listo"
                    : "• Ejecutado"}
                </span>
              </button>
            );
          })}
        </div>
      )}
    </section>
  );
}

