import React, { ReactElement, useEffect, useRef, useState } from "react";
import PlayerDisplayPrompt from "./PlayerDisplayPrompt";
import { SERVER_TIMEOUT } from "../constants";
import {
  DISABLE_EXECUTED_PLAYERS,
  DISABLE_INVESTIGATED_PLAYERS,
  DISABLE_TERM_LIMITED_PLAYERS,
} from "../player/PlayerDisplay";
import { GameState, SendWSCommand, WSCommandType } from "../types";
import { getMatchDictator } from "../utils";

type AllowedWSCommandTypes =
  | WSCommandType.NOMINATE_CHANCELLOR
  | WSCommandType.REGISTER_EXECUTION
  | WSCommandType.REGISTER_SPECIAL_ELECTION
  | WSCommandType.GET_INVESTIGATION
  | WSCommandType.REGISTER_BAN_CHANCELLOR
  | WSCommandType.REGISTER_BLUE_IMMUNITY;

type SelectPlayerPromptProps = {
  user: string;
  gameState: GameState;
  sendWSCommand: SendWSCommand;
  commandType: AllowedWSCommandTypes;

  disabledFilter: (name: string, state: GameState) => string; // By default, excludes deceased players
  includeUser: boolean;

  label?: string;
  headerText?: string;
  renderHeader?: () => ReactElement;
  buttonText?: string;
};

const defaultProps: Partial<SelectPlayerPromptProps> = {
  disabledFilter: DISABLE_EXECUTED_PLAYERS,
};

/**
 * A PlayerPrompt that sends a specified server command on the button push and automatically locks the button for a set
 * duration.
 */
export default function SelectPlayerPrompt(
  inputProps: SelectPlayerPromptProps
): ReactElement {
  const props = { ...defaultProps, ...inputProps };

  const timeOutID = useRef<NodeJS.Timeout | undefined>(undefined);
  const [isWaitingForServer, setIsWaitingServer] = useState(false);

  const onButtonClick = (selectedItem: string) => {
    setIsWaitingServer(true);
    timeOutID.current = setTimeout(() => {
      setIsWaitingServer(false);
    }, SERVER_TIMEOUT);

    props.sendWSCommand({ command: props.commandType, target: selectedItem });
  };

  useEffect(() => {
    return () => {
      if (timeOutID.current) {
        clearTimeout(timeOutID.current);
      }
    };
  }, []);

  return (
    <PlayerDisplayPrompt
      label={props.label}
      headerText={props.headerText}
      renderHeader={props.renderHeader}
      gameState={props.gameState}
      disabledFilter={props.disabledFilter}
      buttonText={props.buttonText}
      buttonOnClick={onButtonClick}
      buttonDisabled={isWaitingForServer}
      user={props.user}
      includeUser={props.includeUser}
    />
  );
}

export const SelectNominationPrompt = (
  user: string,
  gameState: GameState,
  sendWSCommand: SendWSCommand
): ReactElement => {
  const minForHitlerWin =
    typeof gameState.minPoliciesForHitlerWin === "number"
      ? gameState.minPoliciesForHitlerWin
      : gameState.gameMode === "EPIC"
      ? 5
      : 3;
  const shouldFascistVictoryWarningBeShown =
    gameState.fascistPolicies >= minForHitlerWin;
  const dictatorName = getMatchDictator(
    gameState.playerOrder,
    gameState.dictatorName
  );

  return (
    <SelectPlayerPrompt
      user={user}
      commandType={WSCommandType.NOMINATE_CHANCELLOR}
      label={"NOMINACIÓN"}
      gameState={gameState}
      sendWSCommand={sendWSCommand}
      renderHeader={() => {
        return (
          <div>
            <p className="left-align">
              Nomina a un jugador para que sea el próximo Canciller.
            </p>
            {gameState.activeCrisis === "TERM_AMNESTY" && (
              <p className="left-align" style={{ color: "#fde68a" }}>
                🕊️ Amnistía de Mandato activa: el último Presidente y el último
                Canciller pueden ser nominados esta ronda.
              </p>
            )}
            {gameState.bannedChancellor && (
              <p className="left-align" style={{ color: "#fca5a5" }}>
                🚫 {gameState.bannedChancellor} está inhabilitado como Canciller
                durante esta ronda.
              </p>
            )}
            <p
              className="left-align highlight"
              hidden={!shouldFascistVictoryWarningBeShown}
            >
              {`¡Los autoritarios ganarán si ${dictatorName} es nominado y elegido Canciller!`}
            </p>
          </div>
        );
      }}
      disabledFilter={DISABLE_TERM_LIMITED_PLAYERS}
      includeUser={false}
    />
  );
};

export const SelectInvestigationPrompt = (
  user: string,
  gameState: GameState,
  sendWSCommand: SendWSCommand
): ReactElement => {
  const dictatorName = getMatchDictator(
    gameState.playerOrder,
    gameState.dictatorName
  );
  return (
    <SelectPlayerPrompt
      user={user}
      gameState={gameState}
      sendWSCommand={sendWSCommand}
      commandType={WSCommandType.GET_INVESTIGATION}
      disabledFilter={DISABLE_INVESTIGATED_PLAYERS}
      includeUser={false}
      label={"INVESTIGAR LEALTAD"}
      renderHeader={() => {
        return (
          <>
            <p className={"left-align"}>
              {`Elige a un jugador para investigar su afiliación. Sabrás si pertenece al partido Demócrata o Autoritario, pero no su rol específico (por ejemplo, ${dictatorName}).`}
            </p>
            <p className={"left-align"}>
              Los jugadores que ya fueron investigados no pueden volver a ser
              investigados.
            </p>
            <p className={"left-align highlight"}>
              (¡Recuerda que puedes mentir sobre la afiliación del jugador!)
            </p>
          </>
        );
      }}
    />
  );
};

export const SelectSpecialElectionPrompt = (
  user: string,
  gameState: GameState,
  sendWSCommand: SendWSCommand
): ReactElement => {
  return (
    <SelectPlayerPrompt
      user={user}
      gameState={gameState}
      sendWSCommand={sendWSCommand}
      commandType={WSCommandType.REGISTER_SPECIAL_ELECTION}
      disabledFilter={DISABLE_EXECUTED_PLAYERS}
      includeUser={false}
      label={"ELECCIÓN ESPECIAL"}
      headerText={
        "Elige a cualquier jugador para que sea el próximo presidente. Una vez terminado su mandato, el orden continuará con normalidad."
      }
    />
  );
};

export const SelectBanChancellorPrompt = (
  user: string,
  gameState: GameState,
  sendWSCommand: SendWSCommand
): ReactElement => {
  return (
    <SelectPlayerPrompt
      user={user}
      gameState={gameState}
      sendWSCommand={sendWSCommand}
      commandType={WSCommandType.REGISTER_BAN_CHANCELLOR}
      disabledFilter={DISABLE_EXECUTED_PLAYERS}
      includeUser={false}
      label={"🚫 INHABILITAR CANCILLER"}
      headerText={
        "Elige a un jugador vivo para bloquearlo como candidato a Canciller durante toda la próxima ronda."
      }
      buttonText={"INHABILITAR"}
    />
  );
};

export const SelectBlueImmunityPrompt = (
  user: string,
  gameState: GameState,
  sendWSCommand: SendWSCommand
): ReactElement => {
  return (
    <SelectPlayerPrompt
      user={user}
      gameState={gameState}
      sendWSCommand={sendWSCommand}
      commandType={WSCommandType.REGISTER_BLUE_IMMUNITY}
      disabledFilter={DISABLE_EXECUTED_PLAYERS}
      includeUser={true}
      label={"🛡️ ESCUDO CONSTITUCIONAL (PODER AZUL)"}
      headerText={
        "Elige a cualquier jugador vivo (puedes elegirte a ti mismo) para protegerlo contra la próxima ejecución. Si disparan contra esa persona, sobrevivirá y el escudo se consumirá."
      }
      buttonText={"OTORGAR ESCUDO"}
    />
  );
};

export const SelectExecutionPrompt = (
  user: string,
  gameState: GameState,
  sendWSCommand: SendWSCommand
): ReactElement => {
  const dictatorName = getMatchDictator(
    gameState.playerOrder,
    gameState.dictatorName
  );
  return (
    <SelectPlayerPrompt
      user={user}
      gameState={gameState}
      sendWSCommand={sendWSCommand}
      commandType={WSCommandType.REGISTER_EXECUTION}
      disabledFilter={DISABLE_EXECUTED_PLAYERS}
      includeUser={false}
      label={"EJECUCIÓN"}
      renderHeader={() => {
        return (
          <>
            <p className={"left-align"}>
              Elige a un jugador para ejecutar. Ese jugador ya no podrá hablar,
              votar ni postularse para un cargo.
            </p>
            {gameState.protectedPlayer && (
              <p className={"left-align"} style={{ color: "#7dd3fc" }}>
                🛡️ Nota: {gameState.protectedPlayer} tiene Escudo Constitucional;
                si le disparas, sobrevivirá y solo se consumirá el escudo.
              </p>
            )}
            <p className={"left-align highlight"}>
              {`La partida termina y los demócratas ganan si ${dictatorName} es ejecutado.`}
            </p>
          </>
        );
      }}
    />
  );
};

