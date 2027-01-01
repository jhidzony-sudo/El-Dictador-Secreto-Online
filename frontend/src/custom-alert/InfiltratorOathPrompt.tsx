import React, { useEffect, useRef, useState } from "react";
import { SendWSCommand, WSCommandType } from "../types";

type InfiltratorOathPromptProps = {
  sendWSCommand: SendWSCommand;
};

export default function InfiltratorOathPrompt({
  sendWSCommand,
}: InfiltratorOathPromptProps) {
  const [selected, setSelected] = useState<"LIBERAL" | "FASCIST" | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const timerRef = useRef<number | null>(null);

  useEffect(() => {
    return () => {
      if (timerRef.current !== null) {
        window.clearTimeout(timerRef.current);
      }
    };
  }, []);

  const handleConfirm = () => {
    if (!selected || submitting) return;
    setSubmitting(true);
    sendWSCommand({
      command: WSCommandType.SWEAR_OATH,
      alliance: selected,
    });
    timerRef.current = window.setTimeout(() => {
      setSubmitting(false);
    }, 4000);
  };

  return (
    <div style={{ textAlign: "left" }}>
      <h2 id="alert-header" className="left-align">
        🗝️ JURAMENTO SECRETO
      </h2>
      <p className="left-align" style={{ marginTop: "6px" }}>
        Ha llegado el momento decisivo. Como <strong>El Infiltrado</strong>,
        debes jurar lealtad definitiva e <strong>irreversible</strong> a uno de
        los dos bandos.
      </p>
      <p className="highlight left-align" style={{ fontSize: "0.86rem" }}>
        Al sellar el pacto, <strong>tu identidad y bando elegido se revelarán a
        toda la mesa</strong> para equilibrar la balanza. Ganarás con tu bando{" "}
        <strong>incluso si te ejecutan después</strong>.
      </p>

      <div
        style={{
          display: "grid",
          gridTemplateColumns: "1fr 1fr",
          gap: "10px",
          margin: "12px 0",
        }}
      >
        <button
          type="button"
          className={
            "law-card liberal selectable" +
            (selected === "LIBERAL" ? " selected" : "")
          }
          style={{
            maxWidth: "100%",
            cursor: "pointer",
            textAlign: "left",
            outline:
              selected === "LIBERAL" ? "2px solid #7dd3fc" : "1px solid transparent",
          }}
          onClick={() => setSelected("LIBERAL")}
        >
          <div className="law-card-badge">🕊️ DEMÓCRATAS</div>
          <div className="law-card-title" style={{ fontSize: "0.95rem" }}>
            Jurar por la República
          </div>
          <p className="law-decree-text" style={{ fontSize: "0.78rem" }}>
            Recibes 🛡️ Escudo Constitucional automático para protegerte de la
            próxima ejecución.
          </p>
        </button>

        <button
          type="button"
          className={
            "law-card fascist selectable" +
            (selected === "FASCIST" ? " selected" : "")
          }
          style={{
            maxWidth: "100%",
            cursor: "pointer",
            textAlign: "left",
            outline:
              selected === "FASCIST" ? "2px solid #fca5a5" : "1px solid transparent",
          }}
          onClick={() => setSelected("FASCIST")}
        >
          <div className="law-card-badge">☠️ AUTORITARIOS</div>
          <div className="law-card-title" style={{ fontSize: "0.95rem" }}>
            Jurar por el Régimen
          </div>
          <p className="law-decree-text" style={{ fontSize: "0.78rem" }}>
            Para compensar, el mazo suma +2 leyes Azules y los Demócratas ganan
            1 🛡️ Salvaguarda contra el Caos.
          </p>
        </button>
      </div>

      <button
        type="button"
        className="btn-primary"
        style={{ width: "100%" }}
        disabled={!selected || submitting}
        onClick={handleConfirm}
      >
        {submitting ? "Sellando pacto..." : "Sellar Juramento Secreto"}
      </button>
    </div>
  );
}
