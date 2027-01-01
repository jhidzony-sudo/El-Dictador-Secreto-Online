import React, { useState } from "react";
import { SendWSCommand, WSCommandType } from "../types";

type InfiltratorOathPromptProps = {
  sendWSCommand: SendWSCommand;
};

export default function InfiltratorOathPrompt({
  sendWSCommand,
}: InfiltratorOathPromptProps) {
  const [selected, setSelected] = useState<"LIBERAL" | "FASCIST" | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const handleConfirm = () => {
    if (!selected || submitting) return;
    setSubmitting(true);
    sendWSCommand({
      command: WSCommandType.SWEAR_OATH,
      alliance: selected,
    });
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
        Nadie en la mesa sabrá qué elegiste. Desde ahora ganarás junto con tu
        bando elegido, <strong>incluso si te ejecutan después</strong>.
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
            Ganas si se aprueban 7 leyes azules o si ejecutan a Hitler.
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
            Ganas si se aprueban 8 leyes rojas o si Hitler es Canciller (5+ rojas).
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
