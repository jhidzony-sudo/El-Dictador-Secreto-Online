import React, { useEffect, useState } from "react";
import portraits, {
  unlockedPortraits,
  portraitsAltText,
} from "../assets";
import { MAX_PLAYERS } from "../constants";

type LocalPlayerSetupModalProps = {
  open: boolean;
  existingNames: string[];
  playerToIcon: Record<string, string>;
  onAddPlayer: (
    name: string,
    pin: string,
    icon: string,
    keepOpen?: boolean
  ) => void;
  onClose: () => void;
};

type Step = "profile" | "pin" | "confirm";

const getFirstFreeIcon = (
  playerToIcon: Record<string, string>,
  extraExcluded?: Set<string>
): string => {
  const used = new Set(Object.values(playerToIcon || {}));
  if (extraExcluded) {
    extraExcluded.forEach((id) => used.add(id));
  }
  for (let i = 0; i < unlockedPortraits.length; i++) {
    if (!used.has(unlockedPortraits[i])) {
      return unlockedPortraits[i];
    }
  }
  return unlockedPortraits[0];
};

export default function LocalPlayerSetupModal({
  open,
  existingNames,
  playerToIcon,
  onAddPlayer,
  onClose,
}: LocalPlayerSetupModalProps) {
  const [step, setStep] = useState<Step>("profile");
  const [name, setName] = useState("");
  const [selectedIcon, setSelectedIcon] = useState<string>(
    getFirstFreeIcon(playerToIcon)
  );
  const [pin, setPin] = useState("");
  const [confirmPin, setConfirmPin] = useState("");
  const [error, setError] = useState("");
  const [pinErrorFlash, setPinErrorFlash] = useState(false);
  const [addAnother, setAddAnother] = useState<boolean>(
    existingNames.length < 4
  );
  const [addedBanner, setAddedBanner] = useState<string>("");
  const [recentlyAddedNames, setRecentlyAddedNames] = useState<string[]>([]);
  const [recentlyUsedIcons, setRecentlyUsedIcons] = useState<string[]>([]);

  const prevOpenRef = React.useRef(false);

  useEffect(() => {
    const justOpened = open && !prevOpenRef.current;
    prevOpenRef.current = open;
    if (justOpened) {
      setStep("profile");
      setName("");
      setSelectedIcon(getFirstFreeIcon(playerToIcon));
      setPin("");
      setConfirmPin("");
      setError("");
      setPinErrorFlash(false);
      setAddedBanner("");
      setRecentlyAddedNames([]);
      setRecentlyUsedIcons([]);
      // ON by default when fewer than 5 players total
      setAddAnother(existingNames.length < 4);
    }
  }, [open, playerToIcon, existingNames.length]);

  useEffect(() => {
    if (!open) return;
    const used = new Set([
      ...Object.values(playerToIcon || {}),
      ...recentlyUsedIcons,
    ]);
    if (selectedIcon && used.has(selectedIcon)) {
      setSelectedIcon(getFirstFreeIcon(playerToIcon, new Set(recentlyUsedIcons)));
    }
  }, [open, playerToIcon, selectedIcon, recentlyUsedIcons]);

  const totalAfterAdd =
    new Set([
      ...existingNames.map((n) => n.toLowerCase()),
      ...recentlyAddedNames.map((n) => n.toLowerCase()),
    ]).size + 1;
  const canAddMoreAfterThis = totalAfterAdd < MAX_PLAYERS;

  const finishAddPlayer = (confirmedPin: string, keepOpenFlag: boolean) => {
    const cleanName = name.trim();
    const shouldKeepOpen = keepOpenFlag && canAddMoreAfterThis;
    onAddPlayer(cleanName, confirmedPin, selectedIcon, shouldKeepOpen);

    if (shouldKeepOpen) {
      const nextUsed = [...recentlyUsedIcons, selectedIcon];
      const nextAdded = [...recentlyAddedNames, cleanName];
      setRecentlyUsedIcons(nextUsed);
      setRecentlyAddedNames(nextAdded);
      setAddedBanner(
        `✓ ${cleanName} agregado (${totalAfterAdd}/${MAX_PLAYERS}). Registra al siguiente jugador.`
      );
      setStep("profile");
      setName("");
      setPin("");
      setConfirmPin("");
      setError("");
      setPinErrorFlash(false);
      setSelectedIcon(getFirstFreeIcon(playerToIcon, new Set(nextUsed)));
      // Automatically turn off once we hit 5 players (still togglable!)
      if (totalAfterAdd >= 5) {
        setAddAnother(false);
      }
    }
  };

  const handleDigit = (digit: string) => {
    setError("");
    setPinErrorFlash(false);
    if (step === "pin") {
      if (pin.length >= 4) return;
      const next = pin + digit;
      setPin(next);
      if (next.length === 4) {
        setStep("confirm");
      }
    } else if (step === "confirm") {
      if (confirmPin.length >= 4) return;
      const next = confirmPin + digit;
      setConfirmPin(next);
      if (next.length === 4) {
        if (next === pin) {
          finishAddPlayer(next, addAnother);
        } else {
          setError("Los PIN no coinciden. Vuelve a confirmarlo.");
          setPinErrorFlash(true);
          setTimeout(() => {
            setConfirmPin("");
            setPinErrorFlash(false);
          }, 420);
        }
      }
    }
  };

  const handleBackspace = () => {
    setError("");
    if (step === "pin") {
      setPin((prev) => prev.slice(0, -1));
    } else if (step === "confirm") {
      setConfirmPin((prev) => prev.slice(0, -1));
    }
  };

  useEffect(() => {
    if (!open) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        onClose();
        return;
      }
      if (step === "pin" || step === "confirm") {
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

  const usedIcons = new Set([
    ...Object.values(playerToIcon || {}),
    ...recentlyUsedIcons,
  ]);
  const allExistingNames = [...existingNames, ...recentlyAddedNames];
  const trimmedName = name.trim();
  const isDuplicateName = allExistingNames.some(
    (n) => n.toLowerCase() === trimmedName.toLowerCase()
  );

  const goToPinStep = () => {
    if (!trimmedName) {
      setError("Escribe un nombre para este jugador.");
      return;
    }
    if (isDuplicateName) {
      setError(`Ya existe un jugador llamado "${trimmedName}" en la sala.`);
      return;
    }
    if (!selectedIcon || usedIcons.has(selectedIcon)) {
      setSelectedIcon(getFirstFreeIcon(playerToIcon, new Set(recentlyUsedIcons)));
    }
    setError("");
    setPin("");
    setConfirmPin("");
    setStep("pin");
  };

  const activePinValue = step === "pin" ? pin : confirmPin;

  return (
    <div
      className="privacy-curtain"
      role="dialog"
      aria-modal="true"
      aria-label="Agregar jugador en esta mesa"
    >
      <div
        className="pin-modal"
        style={{ maxWidth: step === "profile" ? "560px" : "400px" }}
      >
        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            gap: "12px",
            marginBottom: "10px",
          }}
        >
          <h2 style={{ margin: 0 }}>
            {step === "profile"
              ? "Agregar jugador en la mesa"
              : step === "pin"
              ? `PIN secreto para ${trimmedName}`
              : `Confirma el PIN de ${trimmedName}`}
          </h2>
          <button
            type="button"
            className="btn-ghost"
            onClick={onClose}
            aria-label="Cancelar"
          >
            ✕
          </button>
        </div>

        {step === "profile" ? (
          <div>
            {addedBanner && (
              <div
                className="guide-example-box"
                style={{
                  marginBottom: "10px",
                  padding: "8px 12px",
                  borderColor: "rgba(34, 197, 94, 0.45)",
                  color: "#bbf7d0",
                  fontSize: "0.86rem",
                }}
              >
                {addedBanner}
              </div>
            )}

            <div className="form-group">
              <label htmlFor="local-player-name-input">
                Nombre del jugador ({12 - name.length})
              </label>
              <input
                id="local-player-name-input"
                type="text"
                maxLength={12}
                value={name}
                placeholder="Ej. María"
                autoComplete="off"
                autoFocus
                onChange={(e) => {
                  const val = e.target.value
                    .replace(/\s\s+/g, " ")
                    .replace(/^\s+/, "")
                    .slice(0, 12);
                  setName(val);
                  setError("");
                }}
                onKeyDown={(e) => {
                  if (e.key === "Enter") {
                    e.preventDefault();
                    goToPinStep();
                  }
                }}
              />
            </div>

            <div className="form-group">
              <label>Elige un retrato (20 disponibles)</label>
              <div className="icons-grid">
                {unlockedPortraits.map((iconId) => {
                  const isUsed = usedIcons.has(iconId);
                  const isSelected = selectedIcon === iconId && !isUsed;
                  return (
                    <button
                      type="button"
                      key={iconId}
                      className={
                        "icon-tile" +
                        (isSelected ? " selected" : "") +
                        (isUsed ? " disabled" : "")
                      }
                      disabled={isUsed}
                      onClick={() => setSelectedIcon(iconId)}
                      title={
                        isUsed
                          ? "En uso por otro jugador"
                          : portraitsAltText[iconId]
                      }
                    >
                      <img
                        src={portraits[iconId]}
                        alt={portraitsAltText[iconId]}
                        draggable={false}
                      />
                    </button>
                  );
                })}
              </div>
            </div>

            {canAddMoreAfterThis && (
              <label
                className="toggle-row"
                style={{ marginBottom: "10px", padding: "9px 12px" }}
              >
                <input
                  type="checkbox"
                  checked={addAnother}
                  onChange={(e) => setAddAnother(e.target.checked)}
                />
                <span>
                  Guardar y agregar otro jugador al terminar (registro rápido)
                </span>
              </label>
            )}

            {error && <p id="errormessage">{error}</p>}

            <div
              style={{
                display: "flex",
                justifyContent: "flex-end",
                gap: "10px",
                marginTop: "10px",
                flexWrap: "wrap",
              }}
            >
              <button type="button" className="btn-ghost" onClick={onClose}>
                {recentlyAddedNames.length > 0 ? "Listo" : "Cancelar"}
              </button>
              <button
                type="button"
                className="btn-primary"
                onClick={goToPinStep}
                disabled={!trimmedName || isDuplicateName}
              >
                Siguiente: crear PIN →
              </button>
            </div>
          </div>
        ) : (
          <div style={{ textAlign: "center" }}>
            <p style={{ marginTop: 0, opacity: 0.85, fontSize: "0.95rem" }}>
              {step === "pin"
                ? "Pasa el dispositivo a este jugador para que elija su PIN secreto de 4 dígitos."
                : "Vuelve a escribir los mismos 4 dígitos para confirmar."}
            </p>

            <div className="pin-dots" aria-label="PIN de 4 dígitos">
              {[0, 1, 2, 3].map((idx) => (
                <span
                  key={idx}
                  className={
                    "pin-dot" +
                    (idx < activePinValue.length ? " filled" : "") +
                    (pinErrorFlash ? " error" : "")
                  }
                />
              ))}
            </div>

            {error && <p id="errormessage">{error}</p>}

            <div className="pin-keypad">
              {["1", "2", "3", "4", "5", "6", "7", "8", "9"].map((d) => (
                <button
                  key={d}
                  type="button"
                  className="pin-key"
                  onClick={() => handleDigit(d)}
                >
                  {d}
                </button>
              ))}
              <button
                type="button"
                className="pin-key"
                onClick={() => {
                  setError("");
                  if (step === "confirm") {
                    setConfirmPin("");
                    setPin("");
                    setStep("pin");
                  } else {
                    setStep("profile");
                  }
                }}
              >
                ←
              </button>
              <button
                type="button"
                className="pin-key"
                onClick={() => handleDigit("0")}
              >
                0
              </button>
              <button
                type="button"
                className="pin-key"
                onClick={handleBackspace}
                aria-label="Borrar dígito"
              >
                ⌫
              </button>
            </div>

            {step === "confirm" && canAddMoreAfterThis && (
              <div style={{ marginTop: "12px" }}>
                <button
                  type="button"
                  className="btn-secondary"
                  style={{ width: "100%", minHeight: "38px", fontSize: "0.84rem" }}
                  onClick={() => setAddAnother((prev) => !prev)}
                >
                  {addAnother
                    ? "✓ Guardar y agregar otro al confirmar"
                    : "Al confirmar: cerrar ventana (toca para agregar otro)"}
                </button>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
}

