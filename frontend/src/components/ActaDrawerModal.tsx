import React, { useEffect, useState } from "react";
import { LIBERAL } from "../constants";
import { CrisisType, PolicyCard, RoundRecord } from "../types";
import { formatClaimLabel } from "../utils";

type ActaTab = "gaceta" | "acta";

type ActaDrawerModalProps = {
  open: boolean;
  initialTab?: ActaTab;
  enactedLiberalPolicies: PolicyCard[];
  enactedFascistPolicies: PolicyCard[];
  roundHistory: RoundRecord[];
  activeCrisis?: CrisisType;
  leakedTopPolicy?: PolicyCard | null;
  onClose: () => void;
};

export default function ActaDrawerModal({
  open,
  initialTab = "gaceta",
  enactedLiberalPolicies,
  enactedFascistPolicies,
  roundHistory,
  activeCrisis,
  leakedTopPolicy,
  onClose,
}: ActaDrawerModalProps) {
  const [activeTab, setActiveTab] = useState<ActaTab>(initialTab);

  useEffect(() => {
    if (open) {
      setActiveTab(initialTab);
    }
  }, [open, initialTab]);

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        onClose();
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [open, onClose]);

  if (!open) {
    return null;
  }

  const totalEnacted =
    enactedLiberalPolicies.length + enactedFascistPolicies.length;
  const contradictionCount = roundHistory.filter((r) => r.contradiction).length;

  return (
    <div
      className="privacy-curtain"
      role="dialog"
      aria-modal="true"
      aria-label="Gaceta de Leyes y Libro de Actas"
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          onClose();
        }
      }}
    >
      <div className="acta-modal">
        <div
          style={{
            display: "flex",
            alignItems: "center",
            justifyContent: "space-between",
            gap: "12px",
            marginBottom: "10px",
          }}
        >
          <div>
            <h2 style={{ margin: 0 }}>📜 Gaceta y Libro de Actas</h2>
            <p style={{ margin: "3px 0 0", opacity: 0.78, fontSize: "0.86rem" }}>
              Archivo oficial de leyes promulgadas, votaciones y declaraciones
            </p>
          </div>
          <button
            type="button"
            className="btn-ghost"
            onClick={onClose}
            aria-label="Cerrar Gaceta y Acta"
          >
            ✕
          </button>
        </div>

        <div className="guide-tabs" role="tablist">
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === "gaceta"}
            className={"guide-tab" + (activeTab === "gaceta" ? " active" : "")}
            onClick={() => setActiveTab("gaceta")}
          >
            Gaceta de Leyes ({totalEnacted})
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={activeTab === "acta"}
            className={"guide-tab" + (activeTab === "acta" ? " active" : "")}
            onClick={() => setActiveTab("acta")}
          >
            Libro de Actas ({roundHistory.length})
            {contradictionCount > 0 ? ` · ⚠️ ${contradictionCount}` : ""}
          </button>
        </div>

        <div className="acta-list">
          {activeTab === "gaceta" ? (
            <>
              {activeCrisis === "PRESS_LEAK" && leakedTopPolicy && (
                <div className="acta-entry" style={{ borderColor: "rgba(230, 180, 80, 0.55)" }}>
                  <div style={{ fontWeight: 700, color: "#fde68a", marginBottom: "6px", fontSize: "0.84rem" }}>
                    📰 FILTRACIÓN DE PRENSA · Próxima carta en la cima del mazo
                  </div>
                  <div
                    className={
                      "law-card " +
                      (leakedTopPolicy.type === LIBERAL ? "liberal" : "fascist")
                    }
                    style={{ maxWidth: "100%" }}
                  >
                    <div className="law-card-badge">
                      {leakedTopPolicy.type === LIBERAL
                        ? "🕊️ LEY DEMOCRÁTICA"
                        : "☠️ LEY AUTORITARIA"}
                    </div>
                    <div className="law-card-title">{leakedTopPolicy.title}</div>
                    {leakedTopPolicy.description && (
                      <p className="law-decree-text">
                        {leakedTopPolicy.description}
                      </p>
                    )}
                  </div>
                </div>
              )}

              {totalEnacted === 0 ? (
                <div className="acta-entry">
                  <p style={{ margin: 0, opacity: 0.78 }}>
                    Todavía no se ha promulgado ninguna ley en esta partida.
                    Cada decreto aprobado aparecerá aquí con su texto completo.
                  </p>
                </div>
              ) : (
                <>
                  {enactedLiberalPolicies.length > 0 && (
                    <div>
                      <h3
                        style={{
                          margin: "4px 0 8px",
                          fontSize: "0.84rem",
                          letterSpacing: "0.08em",
                          color: "#7dd3fc",
                          textTransform: "uppercase",
                        }}
                      >
                        🕊️ Leyes Democráticas promulgadas ({enactedLiberalPolicies.length})
                      </h3>
                      <div
                        style={{
                          display: "grid",
                          gridTemplateColumns:
                            "repeat(auto-fill, minmax(220px, 1fr))",
                          gap: "10px",
                        }}
                      >
                        {enactedLiberalPolicies.map((card, i) => (
                          <div
                            key={`${card.id}-${i}`}
                            className="law-card liberal"
                            style={{ maxWidth: "100%" }}
                          >
                            <div className="law-card-badge">
                              #{i + 1} · LEY DEMOCRÁTICA
                            </div>
                            <div className="law-card-title">{card.title}</div>
                            {card.description && (
                              <p className="law-decree-text">
                                {card.description}
                              </p>
                            )}
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  {enactedFascistPolicies.length > 0 && (
                    <div style={{ marginTop: "10px" }}>
                      <h3
                        style={{
                          margin: "4px 0 8px",
                          fontSize: "0.84rem",
                          letterSpacing: "0.08em",
                          color: "#fca5a5",
                          textTransform: "uppercase",
                        }}
                      >
                        ☠️ Leyes Autoritarias promulgadas ({enactedFascistPolicies.length})
                      </h3>
                      <div
                        style={{
                          display: "grid",
                          gridTemplateColumns:
                            "repeat(auto-fill, minmax(220px, 1fr))",
                          gap: "10px",
                        }}
                      >
                        {enactedFascistPolicies.map((card, i) => (
                          <div
                            key={`${card.id}-${i}`}
                            className="law-card fascist"
                            style={{ maxWidth: "100%" }}
                          >
                            <div className="law-card-badge">
                              #{i + 1} · LEY AUTORITARIA
                            </div>
                            <div className="law-card-title">{card.title}</div>
                            {card.description && (
                              <p className="law-decree-text">
                                {card.description}
                              </p>
                            )}
                          </div>
                        ))}
                      </div>
                    </div>
                  )}
                </>
              )}
            </>
          ) : roundHistory.length === 0 ? (
            <div className="acta-entry">
              <p style={{ margin: 0, opacity: 0.78 }}>
                El Libro de Actas registra cada ronda: gobierno elegido, votos,
                decreto promulgado y las declaraciones de Presidente y Canciller
                (alertando automáticamente si sus versiones se contradicen).
              </p>
            </div>
          ) : (
            roundHistory.map((entry, idx) => {
              const isLib = entry.enactedPolicy?.type === LIBERAL;
              const voteEntries = Object.entries(entry.votes || {});
              const yesVoters = voteEntries
                .filter(([, v]) => Boolean(v))
                .map(([p]) => p);
              const noVoters = voteEntries
                .filter(([, v]) => !v)
                .map(([p]) => p);

              return (
                <article
                  key={`round-${entry.round}-${idx}`}
                  className={
                    "acta-entry " +
                    (isLib ? "liberal" : "fascist") +
                    (entry.contradiction ? " contradiction" : "")
                  }
                >
                  <div
                    style={{
                      display: "flex",
                      alignItems: "center",
                      justifyContent: "space-between",
                      gap: "8px",
                      flexWrap: "wrap",
                      marginBottom: "6px",
                    }}
                  >
                    <div
                      style={{
                        display: "flex",
                        alignItems: "center",
                        gap: "8px",
                        flexWrap: "wrap",
                      }}
                    >
                      <span className="code-pill">Ronda {entry.round}</span>
                      <span
                        className={
                          isLib ? "badge-remote" : "badge-offline"
                        }
                      >
                        {isLib ? "🕊️" : "☠️"}{" "}
                        {entry.enactedPolicy?.title ||
                          (isLib ? "Ley Democrática" : "Ley Autoritaria")}
                      </span>
                      {entry.byChaos && (
                        <span className="crisis-pill">⚡ Caos</span>
                      )}
                    </div>
                    {entry.contradiction && (
                      <span className="acta-contradiction">
                        ⚠️ Contradicción
                      </span>
                    )}
                  </div>

                  <div
                    style={{
                      fontSize: "0.86rem",
                      opacity: 0.9,
                      marginBottom: "4px",
                    }}
                  >
                    {entry.byChaos ? (
                      <span>
                        <strong>Gobierno por Caos:</strong> 3 elecciones
                        fallidas promulgaron la carta superior del mazo.
                      </span>
                    ) : (
                      <span>
                        <strong>Presidente:</strong> {entry.president} ·{" "}
                        <strong>Canciller:</strong> {entry.chancellor || "—"}
                        {entry.presidentDrawSize === 4
                          ? " · (⚡ Robó 4 cartas)"
                          : ""}
                      </span>
                    )}
                  </div>

                  {entry.votesSecret ? (
                    <div
                      style={{
                        fontSize: "0.8rem",
                        opacity: 0.85,
                        marginBottom: "6px",
                      }}
                    >
                      <strong>🔒 Urna Blindada:</strong>{" "}
                      <span style={{ color: "#86efac" }}>
                        {entry.yesCount ?? 0} SÍ
                      </span>{" "}
                      —{" "}
                      <span style={{ color: "#fca5a5" }}>
                        {entry.noCount ?? 0} NO
                      </span>{" "}
                      <span style={{ opacity: 0.65 }}>(votos secretos)</span>
                    </div>
                  ) : (
                    voteEntries.length > 0 && (
                      <div
                        style={{
                          fontSize: "0.8rem",
                          opacity: 0.78,
                          marginBottom: "6px",
                        }}
                      >
                        <strong>Votos:</strong>{" "}
                        <span style={{ color: "#86efac" }}>
                          {yesVoters.length} SÍ
                        </span>
                        {yesVoters.length > 0 ? ` (${yesVoters.join(", ")})` : ""}{" "}
                        ·{" "}
                        <span style={{ color: "#fca5a5" }}>
                          {noVoters.length} NO
                        </span>
                        {noVoters.length > 0 ? ` (${noVoters.join(", ")})` : ""}
                      </div>
                    )
                  )}

                  {!entry.byChaos && (
                    <div
                      style={{
                        display: "flex",
                        flexWrap: "wrap",
                        gap: "12px",
                        fontSize: "0.82rem",
                        paddingTop: "6px",
                        borderTop: "1px solid rgba(255,255,255,0.08)",
                      }}
                    >
                      <span>
                        <strong>Declaración Pres.:</strong>{" "}
                        {formatClaimLabel(entry.presidentClaim || undefined)}
                      </span>
                      <span>
                        <strong>Declaración Canc.:</strong>{" "}
                        {formatClaimLabel(entry.chancellorClaim || undefined)}
                      </span>
                    </div>
                  )}
                </article>
              );
            })
          )}
        </div>
      </div>
    </div>
  );
}

type DeclarationBarProps = {
  roleInGov: "PRESIDENT" | "CHANCELLOR";
  presidentDrawSize?: number;
  selectedClaim?: string | null;
  disabled?: boolean;
  onDeclare: (claim: string) => void;
};

const PRES_3_PRESETS = [
  { code: "3R", label: "3R" },
  { code: "2R1A", label: "2R 1A" },
  { code: "1R2A", label: "1R 2A" },
  { code: "3A", label: "3A" },
];

const PRES_4_PRESETS = [
  { code: "4R", label: "4R" },
  { code: "3R1A", label: "3R 1A" },
  { code: "2R2A", label: "2R 2A" },
  { code: "1R3A", label: "1R 3A" },
  { code: "4A", label: "4A" },
];

const CHAN_2_PRESETS = [
  { code: "2R", label: "2R" },
  { code: "1R1A", label: "1R 1A" },
  { code: "2A", label: "2A" },
];

export function DeclarationBar({
  roleInGov,
  presidentDrawSize = 3,
  selectedClaim,
  disabled = false,
  onDeclare,
}: DeclarationBarProps) {
  const presets =
    roleInGov === "CHANCELLOR"
      ? CHAN_2_PRESETS
      : presidentDrawSize === 4
      ? PRES_4_PRESETS
      : PRES_3_PRESETS;

  const title =
    roleInGov === "PRESIDENT"
      ? `Declarar al Acta (opcional — qué ${presidentDrawSize} cartas robaste):`
      : "Declarar al Acta (opcional — qué 2 cartas recibiste):";

  return (
    <div className="declare-bar" role="group" aria-label="Declarar cartas al Acta">
      <span style={{ fontSize: "0.78rem", fontWeight: 700, opacity: 0.9 }}>
        📜 {title}
      </span>
      {presets.map((preset) => {
        const isSelected = selectedClaim === preset.code;
        return (
          <button
            key={preset.code}
            type="button"
            className={"declare-chip" + (isSelected ? " selected" : "")}
            disabled={disabled || Boolean(selectedClaim)}
            onClick={() => onDeclare(preset.code)}
          >
            {preset.label}
          </button>
        );
      })}
      {selectedClaim && (
        <span style={{ fontSize: "0.76rem", color: "#86efac", fontWeight: 700 }}>
          ✓ Declarado ({formatClaimLabel(selectedClaim)})
        </span>
      )}
    </div>
  );
}

type DecreeViewerModalProps = {
  card: PolicyCard | null;
  onClose: () => void;
};

export function DecreeViewerModal({ card, onClose }: DecreeViewerModalProps) {
  useEffect(() => {
    if (!card) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        onClose();
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [card, onClose]);

  if (!card) {
    return null;
  }

  const isLib = card.type === LIBERAL;

  return (
    <div
      className="privacy-curtain"
      role="dialog"
      aria-modal="true"
      aria-label={`Decreto: ${card.title}`}
      onClick={(e) => {
        if (e.target === e.currentTarget) {
          onClose();
        }
      }}
    >
      <div
        className={
          "decree-viewer-modal " + (isLib ? "liberal" : "fascist")
        }
      >
        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            marginBottom: "10px",
          }}
        >
          <span className={isLib ? "badge-remote" : "badge-offline"}>
            {isLib ? "🕊️ LEY DEMOCRÁTICA" : "☠️ LEY AUTORITARIA"}
          </span>
          <button
            type="button"
            className="btn-ghost"
            onClick={onClose}
            aria-label="Cerrar decreto"
          >
            ✕
          </button>
        </div>

        <div
          className={"law-card " + (isLib ? "liberal" : "fascist")}
          style={{ maxWidth: "100%", marginBottom: "14px" }}
        >
          <div className="law-card-title" style={{ fontSize: "1.1rem" }}>
            {card.title}
          </div>
          {card.description && (
            <p className="law-decree-text">{card.description}</p>
          )}
        </div>

        <button
          type="button"
          className="btn-primary"
          style={{ width: "100%" }}
          onClick={onClose}
        >
          Cerrar
        </button>
      </div>
    </div>
  );
}
