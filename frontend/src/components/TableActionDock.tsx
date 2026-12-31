import React from "react";
import portraits, { defaultPortrait } from "../assets";
import { GameState } from "../types";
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
  const pendingCount = localPlayers.filter((p) => Boolean(pendingLocalActions[p]))
    .length;

  return (
    <section className="table-dock" aria-label="Acciones de jugadores en la mesa">
      <div className="table-dock-header">
        <div>
          <strong>Mesa compartida · Turnos con PIN</strong>
          <div style={{ fontSize: "0.85rem", opacity: 0.78 }}>
            {localPlayers.length === 0
              ? "Tablero público (todos los jugadores juegan desde sus celulares)."
              : pendingCount > 0
              ? `${pendingCount} ${
                  pendingCount === 1
                    ? "jugador debe levantar el dispositivo"
                    : "jugadores deben levantar el dispositivo"
                } e ingresar su PIN.`
              : "Esperando la jugada de otro jugador en celular o de un bot..."}
          </div>
        </div>

        {localPlayers.length > 0 && (
          <button
            type="button"
            className="btn-ghost"
            onClick={onConsultRole}
          >
            Consultar mi rol secreto
          </button>
        )}
      </div>

      {localPlayers.length > 0 && (
        <div className="table-turn-list">
          {localPlayers.map((player) => {
            const action = pendingLocalActions[player] || "";
            const isUrgent = Boolean(action);
            const playerData = gameState.players && gameState.players[player];
            const isAlive = playerData ? playerData.alive : true;
            const iconKey =
              (gameState.icon && gameState.icon[player]) || defaultPortrait;

            return (
              <button
                key={player}
                type="button"
                className={
                  "table-turn-chip" + (isUrgent ? " urgent" : " done")
                }
                onClick={() => onSelectPlayerAction(player, action)}
              >
                <img
                  src={portraits[iconKey] || portraits[defaultPortrait]}
                  alt={player}
                  style={{
                    width: "30px",
                    height: "30px",
                    borderRadius: "50%",
                    objectFit: "cover",
                  }}
                />
                <span style={{ fontWeight: 700 }}>{player}</span>
                <span style={{ fontSize: "0.82rem", opacity: 0.9 }}>
                  {isUrgent
                    ? `• ${getPendingActionLabel(action)}`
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
