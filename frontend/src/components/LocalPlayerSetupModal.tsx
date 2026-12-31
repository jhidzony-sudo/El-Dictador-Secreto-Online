import React, { useEffect, useState } from "react";
import portraits, {
  unlockedPortraits,
  portraitsAltText,
} from "../assets";

type LocalPlayerSetupModalProps = {
  open: boolean;
  existingNames: string[];
  playerToIcon: Record<string, string>;
  onAddPlayer: (name: string, pin: string, icon: string) => void;
  onClose: () => void;
};

type Step = "profile" | "pin" | "confirm";

const getFirstFreeIcon = (playerToIcon: Record<string, string>): string => {
  const used = new Set(Object.values(playerToIcon || {}));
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
    }
  }, [open, playerToIcon]);

  useEffect(() => {
    if (!open) return;
    const used = new Set(Object.values(playerToIcon || {}));
    if (selectedIcon && used.has(selectedIcon)) {
      setSelectedIcon(getFirstFreeIcon(playerToIcon));
    }
  }, [open, playerToIcon, selectedIcon]);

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
          onAddPlayer(name.trim(), next, selectedIcon);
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

  const usedIcons = new Set(Object.values(playerToIcon || {}));
  const trimmedName = name.trim();
  const isDuplicateName = existingNames.some(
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
      setSelectedIcon(getFirstFreeIcon(playerToIcon));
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
      <div className="pin-modal" style={{ maxWidth: step === "profile" ? "560px" : "400px" }}>
        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            gap: "12px",
            marginBottom: "12px",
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

            {error && <p id="errormessage">{error}</p>}

            <div
              style={{
                display: "flex",
                justifyContent: "flex-end",
                gap: "10px",
                marginTop: "14px",
              }}
            >
              <button type="button" className="btn-ghost" onClick={onClose}>
                Cancelar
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
          </div>
        )}
      </div>
    </div>
  );
}
