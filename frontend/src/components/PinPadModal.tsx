import React, { useEffect, useState } from "react";
import portraits, { defaultPortrait } from "../assets";
import {
  LobbyState,
  PrivateViewPacket,
  SendWSCommand,
  WSCommandType,
} from "../types";
import { getPendingActionLabel } from "../utils";
import RoleAlert from "../custom-alert/RoleAlert";
import VotingPrompt from "../custom-alert/VotingPrompt";
import PresidentLegislativePrompt from "../custom-alert/PresidentLegislativePrompt";
import ChancellorLegislativePrompt from "../custom-alert/ChancellorLegislativePrompt";
import VetoPrompt from "../custom-alert/VetoPrompt";
import PeekPrompt from "../custom-alert/PeekPrompt";
import BlueAuditPrompt from "../custom-alert/BlueAuditPrompt";
import InfiltratorOathPrompt from "../custom-alert/InfiltratorOathPrompt";
import InvestigationAlert from "../custom-alert/InvestigationAlert";
import { DeclarationBar } from "./ActaDrawerModal";
import {
  SelectBanChancellorPrompt,
  SelectBlueImmunityPrompt,
  SelectExecutionPrompt,
  SelectInvestigationPrompt,
  SelectNominationPrompt,
  SelectSpecialElectionPrompt,
} from "../custom-alert/SelectPlayerPrompt";

export type TableInvestigationResult = {
  target: string;
  party: string;
  actor?: string;
};

type PinPadModalProps = {
  open: boolean;
  target: string;
  actionHint: string;
  viewIntent: "ACTION" | "VIEW_ROLE";
  localPlayers: string[];
  icons: Record<string, string>;
  privateView: PrivateViewPacket | null;
  investigationResult: TableInvestigationResult | null;
  awaitingInvestigation?: boolean;
  pinError: string;
  pinErrorSeq: number;
  unlocking: boolean;
  onChooseTarget: (playerName: string) => void;
  onSubmitPin: (target: string, pin: string) => void;
  onAckRoleReveal: (actor: string, unlockToken: string) => void;
  onDelegatedAction: SendWSCommand;
  onShowError: (msg: string) => void;
  onLock: () => void;
};

const AUTO_LOCK_SECONDS = 30;

export default function PinPadModal({
  open,
  target,
  actionHint,
  viewIntent,
  localPlayers,
  icons,
  privateView,
  investigationResult,
  awaitingInvestigation = false,
  pinError,
  pinErrorSeq,
  unlocking,
  onChooseTarget,
  onSubmitPin,
  onAckRoleReveal,
  onDelegatedAction,
  onShowError,
  onLock,
}: PinPadModalProps) {
  const [pin, setPin] = useState("");
  const [shakeError, setShakeError] = useState(false);
  const [secondsLeft, setSecondsLeft] = useState(AUTO_LOCK_SECONDS);
  const [peekRole, setPeekRole] = useState(false);
  const [localDeclaredClaim, setLocalDeclaredClaim] = useState<string | null>(
    null
  );

  // Reset PIN input whenever target or modal open state changes
  useEffect(() => {
    if (open) {
      setPin("");
      setShakeError(false);
      setPeekRole(false);
      setLocalDeclaredClaim(null);
      setSecondsLeft(AUTO_LOCK_SECONDS);
    }
  }, [open, target]);

  // Shake dots and clear PIN whenever server reports a PIN error
  useEffect(() => {
    if (pinErrorSeq > 0) {
      setShakeError(true);
      const timer = setTimeout(() => {
        setPin("");
        setShakeError(false);
      }, 450);
      return () => clearTimeout(timer);
    }
  }, [pinErrorSeq]);

  // 30-second auto-lock countdown while private view or investigation result is visible
  const isUnlocked = Boolean(
    privateView || investigationResult || awaitingInvestigation
  );
  useEffect(() => {
    if (!open || !isUnlocked) {
      return;
    }
    setSecondsLeft(AUTO_LOCK_SECONDS);
    const interval = setInterval(() => {
      setSecondsLeft((prev) => (prev > 0 ? prev - 1 : 0));
    }, 1000);
    return () => clearInterval(interval);
  }, [open, isUnlocked, privateView, investigationResult]);

  useEffect(() => {
    if (open && isUnlocked && secondsLeft === 0) {
      onLock();
    }
  }, [open, isUnlocked, secondsLeft, onLock]);

  const handleDigit = (digit: string) => {
    if (!target || unlocking || isUnlocked) return;
    if (pin.length >= 4) return;
    const next = pin + digit;
    setPin(next);
    if (next.length === 4) {
      onSubmitPin(target, next);
    }
  };

  const handleBackspace = () => {
    if (unlocking || isUnlocked) return;
    setPin((prev) => prev.slice(0, -1));
  };

  // Physical keyboard support for PIN pad + Escape to lock/close
  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        e.preventDefault();
        onLock();
        return;
      }
      if (!isUnlocked && target) {
        if (/^[0-9]$/.test(e.key)) {
          e.preventDefault();
          handleDigit(e.key);
        } else if (e.key === "Backspace") {
          e.preventDefault();
          handleBackspace();
        }
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  });

  if (!open) {
    return null;
  }

  // Case 1: Unlocked Private View or Investigation Result
  if (isUnlocked) {
    const activePlayer =
      (privateView && privateView.target) ||
      (investigationResult && investigationResult.actor) ||
      target;

    const renderPrivateBody = () => {
      if (investigationResult) {
        return (
          <InvestigationAlert
            party={investigationResult.party}
            target={investigationResult.target}
            hideAlert={onLock}
          />
        );
      }

      if (awaitingInvestigation) {
        return (
          <div style={{ padding: "24px 0" }}>
            <h2>CONSULTANDO LEALTAD...</h2>
            <p style={{ opacity: 0.8 }}>
              Mantén la pantalla en privado mientras llega el informe.
            </p>
          </div>
        );
      }

      if (!privateView) {
        return null;
      }

      const gs = privateView.gameState;
      const actor = privateView.target;
      const action = privateView.pendingAction;
      const canDeclare = Boolean(
        (typeof privateView.canDeclare === "boolean"
          ? privateView.canDeclare
          : gs.canDeclare) && gs.state === LobbyState.POST_LEGISLATIVE
      );
      const latestRecord =
        gs.roundHistory && gs.roundHistory.length > 0
          ? gs.roundHistory[gs.roundHistory.length - 1]
          : undefined;
      const drawSizeForRecord =
        (latestRecord && latestRecord.presidentDrawSize) ||
        (gs.activeCrisis === "EMERGENCY_DRAW" ? 4 : 3);
      const isChancellorDeclaring =
        !action &&
        viewIntent !== "VIEW_ROLE" &&
        canDeclare &&
        actor === gs.chancellor;

      const isMandatoryOath = action === "INFILTRATOR_OATH";
      const showingRole =
        (!isMandatoryOath &&
          (privateView.needsRoleReveal ||
            viewIntent === "VIEW_ROLE" ||
            (!action && !isChancellorDeclaring) ||
            action === "ROLE_REVEAL")) ||
        peekRole;

      if (showingRole) {
        const buttonLabel = privateView.needsRoleReveal
          ? "ENTENDIDO — OCULTAR Y DEVOLVER A LA MESA"
          : peekRole
          ? "VOLVER A MI JUGADA"
          : "OCULTAR Y DEVOLVER A LA MESA";

        return (
          <>
            {gs.state === LobbyState.INFILTRATOR_OATH &&
              !privateView.needsRoleReveal &&
              !peekRole && (
                <div
                  className="guide-example-box"
                  style={{
                    marginBottom: "10px",
                    textAlign: "left",
                    borderColor: "rgba(96, 165, 250, 0.55)",
                  }}
                >
                  <strong>🗝️ Destape de Infiltrado en curso:</strong> tú no eres
                  El Infiltrado. Oculta esta pantalla y devuelve el dispositivo a
                  la mesa.
                </div>
              )}
            {canDeclare && !privateView.needsRoleReveal && !peekRole && (
              <div style={{ marginBottom: "12px" }}>
                <DeclarationBar
                  roleInGov={
                    actor === gs.president ? "PRESIDENT" : "CHANCELLOR"
                  }
                  presidentDrawSize={drawSizeForRecord}
                  selectedClaim={
                    localDeclaredClaim ||
                    (actor === gs.president
                      ? latestRecord?.presidentClaim
                      : latestRecord?.chancellorClaim)
                  }
                  onDeclare={(claim) => {
                    setLocalDeclaredClaim(claim);
                    onDelegatedAction({
                      command: WSCommandType.REGISTER_DECLARATION,
                      claim,
                    });
                  }}
                />
              </div>
            )}
            <RoleAlert
              role={privateView.role}
              gameState={gs}
              name={actor}
              dictatorName={privateView.dictatorName}
              buttonText={buttonLabel}
              onClick={() => {
                if (privateView.needsRoleReveal) {
                  onAckRoleReveal(actor, privateView.unlockToken);
                } else if (peekRole) {
                  setPeekRole(false);
                } else {
                  onLock();
                }
              }}
            />
          </>
        );
      }

      const presChoiceCards =
        gs.presidentChoiceCards || privateView.presidentChoiceCards;
      const chanChoiceCards =
        gs.chancellorChoiceCards || privateView.chancellorChoiceCards;
      const peekCards = gs.peekCards || privateView.peekCards;
      const auditCards = gs.auditCards || privateView.auditCards || [];
      const discardsRemaining =
        typeof gs.presidentDiscardsRemaining === "number"
          ? gs.presidentDiscardsRemaining
          : privateView.presidentDiscardsRemaining;
      const vetoThreshold =
        typeof gs.vetoUnlockThreshold === "number"
          ? gs.vetoUnlockThreshold
          : gs.gameMode === "EPIC"
          ? 6
          : 5;

      let promptNode: React.ReactNode = null;
      if (isChancellorDeclaring) {
        promptNode = (
          <div style={{ textAlign: "center", padding: "10px 0" }}>
            <h2>DECLARAR AL LIBRO DE ACTAS</h2>
            <p style={{ opacity: 0.85 }}>
              Como Canciller de esta ronda, puedes declarar qué 2 cartas
              recibiste del Presidente (es totalmente opcional).
            </p>
            <DeclarationBar
              roleInGov="CHANCELLOR"
              selectedClaim={
                localDeclaredClaim || latestRecord?.chancellorClaim
              }
              onDeclare={(claim) => {
                setLocalDeclaredClaim(claim);
                onDelegatedAction({
                  command: WSCommandType.REGISTER_DECLARATION,
                  claim,
                });
              }}
            />
          </div>
        );
      } else {
        switch (action) {
          case "NOMINATE":
            promptNode = SelectNominationPrompt(actor, gs, onDelegatedAction);
            break;
          case "VOTE":
            promptNode = (
              <VotingPrompt
                gameState={gs}
                sendWSCommand={onDelegatedAction}
                user={actor}
              />
            );
            break;
          case "PRESIDENT_CARDS":
            promptNode = (
              <PresidentLegislativePrompt
                policyOptions={gs.presidentChoices || []}
                policyCards={presChoiceCards}
                discardsRemaining={discardsRemaining}
                activeCrisis={gs.activeCrisis}
                sendWSCommand={onDelegatedAction}
              />
            );
            break;
          case "CHANCELLOR_CARDS":
            promptNode = (
              <ChancellorLegislativePrompt
                fascistPolicies={gs.fascistPolicies}
                vetoUnlockThreshold={vetoThreshold}
                showError={onShowError}
                policyOptions={gs.chancellorChoices || []}
                policyCards={chanChoiceCards}
                sendWSCommand={onDelegatedAction}
                enableVeto={
                  typeof gs.canVeto === "boolean"
                    ? gs.canVeto
                    : privateView.canVeto
                }
              />
            );
            break;
          case "PRESIDENT_VETO":
            promptNode = (
              <VetoPrompt
                sendWSCommand={onDelegatedAction}
                electionTracker={gs.electionTracker}
              />
            );
            break;
          case "PEEK":
            promptNode = (
              <PeekPrompt
                policies={gs.peek || []}
                policyCards={peekCards}
                sendWSCommand={onDelegatedAction}
              />
            );
            break;
          case "INVESTIGATE":
            promptNode = SelectInvestigationPrompt(
              actor,
              gs,
              onDelegatedAction
            );
            break;
          case "EXECUTION":
            promptNode = SelectExecutionPrompt(actor, gs, onDelegatedAction);
            break;
          case "SPECIAL_ELECTION":
            promptNode = SelectSpecialElectionPrompt(
              actor,
              gs,
              onDelegatedAction
            );
            break;
          case "BAN_CHANCELLOR":
            promptNode = SelectBanChancellorPrompt(
              actor,
              gs,
              onDelegatedAction
            );
            break;
          case "BLUE_AUDIT":
            promptNode = (
              <BlueAuditPrompt
                auditCards={auditCards}
                sendWSCommand={onDelegatedAction}
              />
            );
            break;
          case "BLUE_IMMUNITY":
            promptNode = SelectBlueImmunityPrompt(
              actor,
              gs,
              onDelegatedAction
            );
            break;
          case "INFILTRATOR_OATH":
            promptNode = (
              <InfiltratorOathPrompt sendWSCommand={onDelegatedAction} />
            );
            break;
          case "END_TERM":
            promptNode = (
              <div style={{ textAlign: "center", padding: "10px 0" }}>
                <h2>FIN DE MANDATO</h2>
                <p>
                  Has completado tu turno como Presidente. Opcionalmente puedes
                  declarar al Libro de Actas qué cartas robaste antes de pasar
                  la presidencia.
                </p>
                {canDeclare && (
                  <div style={{ marginBottom: "14px" }}>
                    <DeclarationBar
                      roleInGov="PRESIDENT"
                      presidentDrawSize={drawSizeForRecord}
                      selectedClaim={
                        localDeclaredClaim || latestRecord?.presidentClaim
                      }
                      onDeclare={(claim) => {
                        setLocalDeclaredClaim(claim);
                        onDelegatedAction({
                          command: WSCommandType.REGISTER_DECLARATION,
                          claim,
                        });
                      }}
                    />
                  </div>
                )}
                <button
                  type="button"
                  className="btn-primary"
                  onClick={() =>
                    onDelegatedAction({ command: WSCommandType.END_TERM })
                  }
                >
                  TERMINAR MANDATO
                </button>
              </div>
            );
            break;
          default:
            promptNode = (
              <RoleAlert
                role={privateView.role}
                gameState={gs}
                name={actor}
                dictatorName={privateView.dictatorName}
                buttonText="OCULTAR Y DEVOLVER A LA MESA"
                onClick={onLock}
              />
            );
        }
      }

      return (
        <div>
          <div
            style={{
              display: "flex",
              justifyContent: "flex-end",
              marginBottom: "8px",
            }}
          >
            <button
              type="button"
              className="btn-ghost"
              onClick={() => setPeekRole(true)}
            >
              Ver mi rol secreto
            </button>
          </div>
          {promptNode}
        </div>
      );
    };

    return (
      <div
        className="privacy-curtain"
        role="dialog"
        aria-modal="true"
        aria-label={`Vista privada de ${activePlayer}`}
      >
        <div className="private-panel">
          <div className="private-banner">
            <strong>Vista privada de {activePlayer}</strong>
            <span className="countdown-pill">Auto-bloqueo: {secondsLeft}s</span>
          </div>

          <div style={{ padding: "8px 0" }}>{renderPrivateBody()}</div>

          <button
            type="button"
            className="private-lock-btn"
            onClick={onLock}
          >
            Ocultar y devolver a la mesa
          </button>
        </div>
      </div>
    );
  }

  // Case 2: Player selector (when clicking "Consultar mi rol secreto" without pre-chosen player)
  if (!target) {
    return (
      <div
        className="privacy-curtain"
        role="dialog"
        aria-modal="true"
        aria-label="Seleccionar jugador para consultar rol"
      >
        <div className="pin-modal">
          <h2 style={{ marginTop: 0 }}>¿Quién levanta el dispositivo?</h2>
          <p style={{ opacity: 0.82 }}>
            Elige tu nombre para ingresar tu PIN secreto y consultar tu rol.
          </p>
          <div
            className="table-turn-list"
            style={{ justifyContent: "center", margin: "16px 0" }}
          >
            {localPlayers.map((player) => {
              const iconKey = icons[player] || defaultPortrait;
              return (
                <button
                  key={player}
                  type="button"
                  className="table-turn-chip"
                  onClick={() => onChooseTarget(player)}
                >
                  <img
                    src={portraits[iconKey] || portraits[defaultPortrait]}
                    alt={player}
                    style={{
                      width: "28px",
                      height: "28px",
                      borderRadius: "50%",
                      objectFit: "cover",
                    }}
                  />
                  <span>{player}</span>
                </button>
              );
            })}
          </div>
          <button type="button" className="btn-ghost" onClick={onLock}>
            Cancelar
          </button>
        </div>
      </div>
    );
  }

  // Case 3: PIN entry curtain for target player
  const iconKey = icons[target] || defaultPortrait;
  const actionLabel =
    viewIntent === "VIEW_ROLE"
      ? "Consultar rol secreto"
      : getPendingActionLabel(actionHint);

  return (
    <div
      className="privacy-curtain"
      role="dialog"
      aria-modal="true"
      aria-label={`Ingresar PIN de ${target}`}
    >
      <div className="pin-modal">
        <div
          style={{
            display: "flex",
            flexDirection: "column",
            alignItems: "center",
            gap: "8px",
          }}
        >
          <img
            src={portraits[iconKey] || portraits[defaultPortrait]}
            alt={target}
            style={{
              width: "60px",
              height: "60px",
              borderRadius: "50%",
              objectFit: "cover",
            }}
          />
          <h2 style={{ margin: 0 }}>Levanta el dispositivo</h2>
          <p style={{ margin: 0, fontSize: "1.05rem", fontWeight: 700 }}>
            Solo para {target}
          </p>
          <span className="code-pill">{actionLabel}</span>
        </div>

        <div className="pin-dots" aria-label="PIN de 4 dígitos">
          {[0, 1, 2, 3].map((idx) => (
            <span
              key={idx}
              className={
                "pin-dot" +
                (idx < pin.length ? " filled" : "") +
                (shakeError ? " error" : "")
              }
            />
          ))}
        </div>

        {pinError ? (
          <p id="errormessage" style={{ margin: "4px 0 8px" }}>
            {pinError}
          </p>
        ) : (
          <p style={{ margin: "4px 0 8px", opacity: 0.72, fontSize: "0.88rem" }}>
            {unlocking ? "Verificando PIN..." : "Ingresa tu PIN de 4 dígitos"}
          </p>
        )}

        <div className="pin-keypad">
          {["1", "2", "3", "4", "5", "6", "7", "8", "9"].map((d) => (
            <button
              key={d}
              type="button"
              className="pin-key"
              disabled={unlocking}
              onClick={() => handleDigit(d)}
            >
              {d}
            </button>
          ))}
          <button
            type="button"
            className="pin-key"
            disabled={unlocking}
            onClick={onLock}
            aria-label="Cancelar"
          >
            ✕
          </button>
          <button
            type="button"
            className="pin-key"
            disabled={unlocking}
            onClick={() => handleDigit("0")}
          >
            0
          </button>
          <button
            type="button"
            className="pin-key"
            disabled={unlocking}
            onClick={handleBackspace}
            aria-label="Borrar dígito"
          >
            ⌫
          </button>
        </div>

        <button
          type="button"
          className="btn-ghost"
          style={{ marginTop: "12px", width: "100%" }}
          onClick={onLock}
        >
          Cancelar y volver a la mesa
        </button>
      </div>
    </div>
  );
}
