import React from "react";
import { LobbyStatusResponse, StoredSession } from "../types";

type SessionResumeCardProps = {
  session: StoredSession;
  status: LobbyStatusResponse;
  onResume: () => void;
  onDiscard: () => void;
  resuming?: boolean;
};

export default function SessionResumeCard({
  session,
  status,
  onResume,
  onDiscard,
  resuming = false,
}: SessionResumeCardProps) {
  const remainingMs =
    typeof status.remainingMs === "number"
      ? status.remainingMs
      : Math.max(0, (status.expiresAt || session.expiresAt) - Date.now());
  const remainingMin = Math.max(1, Math.round(remainingMs / 60000));
  const modeLabel =
    session.mode === "table"
      ? "Modo Mesa (centro de mesa)"
      : `Celular (${session.name || "Jugador"})`;
  const phaseLabel = status.inGame ? "Partida en curso" : "En sala de espera";

  return (
    <div className="resume-card" role="region" aria-label="Reanudar partida">
      <div>
        <div
          style={{
            display: "flex",
            alignItems: "center",
            gap: "8px",
            flexWrap: "wrap",
            marginBottom: "4px",
          }}
        >
          <strong>Partida activa detectada</strong>
          <span className="code-pill">{session.lobby}</span>
          {status.gameMode && (
            <span
              className={
                "mode-badge " +
                (status.gameMode === "EPIC" ? "epic" : "classic")
              }
            >
              {status.gameMode === "EPIC" ? "Épico" : "Clásico"}
            </span>
          )}
          <span className="countdown-pill">~{remainingMin} min</span>
        </div>
        <p style={{ margin: 0, fontSize: "0.9rem", opacity: 0.88 }}>
          {modeLabel} · {phaseLabel}
          {typeof status.playerCount === "number"
            ? ` · ${status.playerCount} ${
                status.playerCount === 1 ? "jugador" : "jugadores"
              }`
            : ""}
        </p>
      </div>
      <div className="resume-actions">
        <button
          type="button"
          className="btn-primary"
          onClick={onResume}
          disabled={resuming}
        >
          {resuming ? "Reconectando..." : "Continuar partida"}
        </button>
        <button
          type="button"
          className="btn-ghost"
          onClick={onDiscard}
          disabled={resuming}
        >
          Descartar
        </button>
      </div>
    </div>
  );
}
