import React, { useEffect, useRef, useState } from "react";
import ButtonPrompt from "./ButtonPrompt";
import PolicyDisplay from "../util/PolicyDisplay";
import { SERVER_TIMEOUT } from "../constants";
import { PolicyCard, SendWSCommand, WSCommandType } from "../types";

type BlueAuditPromptProps = {
  auditCards: PolicyCard[];
  sendWSCommand: SendWSCommand;
};

export default function BlueAuditPrompt({
  auditCards,
  sendWSCommand,
}: BlueAuditPromptProps) {
  const [selection, setSelection] = useState<number | undefined>(undefined);
  const [waitingForServer, setWaitingForServer] = useState(false);
  const timeoutRef = useRef<NodeJS.Timeout | undefined>(undefined);

  useEffect(() => {
    return () => {
      if (timeoutRef.current) {
        clearTimeout(timeoutRef.current);
      }
    };
  }, []);

  const submitChoice = (choice: number) => {
    setWaitingForServer(true);
    timeoutRef.current = setTimeout(() => {
      setWaitingForServer(false);
    }, SERVER_TIMEOUT);
    sendWSCommand({
      command: WSCommandType.REGISTER_BLUE_AUDIT,
      choice,
    });
  };

  return (
    <ButtonPrompt
      label={"🔍 AUDITORÍA PÚBLICA (PODER AZUL)"}
      renderHeader={() => (
        <>
          <p className="left-align">
            Inspeccionas las <strong>próximas 2 leyes</strong> de la cima del
            mazo. Puedes seleccionar una para <strong>quemarla al descarte</strong>{" "}
            o dejar ambas en su orden actual.
          </p>
        </>
      )}
      renderButton={() => (
        <div id="legislative-button-container">
          <button
            type="button"
            className="btn-secondary"
            disabled={waitingForServer}
            onClick={() => submitChoice(-1)}
          >
            Dejar ambas en el mazo
          </button>
          <button
            type="button"
            className="btn-primary"
            disabled={selection === undefined || waitingForServer}
            onClick={() => {
              if (selection !== undefined) {
                submitChoice(selection);
              }
            }}
          >
            Quemar al descarte
          </button>
        </div>
      )}
    >
      <PolicyDisplay
        policyCards={auditCards}
        onClick={(index: number) => setSelection(index)}
        selection={selection}
        allowSelection={true}
        showOrderBadges={true}
      />
    </ButtonPrompt>
  );
}
