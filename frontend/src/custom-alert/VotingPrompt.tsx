import React, { Component } from "react";
import ButtonPrompt from "./ButtonPrompt";
import {
  PARAM_CHANCELLOR,
  PARAM_PLAYERS,
  PARAM_PRESIDENT,
  PLAYER_IDENTITY,
  SERVER_TIMEOUT,
} from "../constants";
import "../selectable.css";
import "./VotingPrompt.css";
import YesVote from "../assets/vote-yes.png";
import NoVote from "../assets/vote-no.png";
import Player from "../player/Player";
import { GameState, Role, SendWSCommand, WSCommandType } from "../types";
import { doesHitlerKnowFascists, getMatchDictator } from "../utils";

type VotingPromptProps = {
  gameState: GameState;
  sendWSCommand: SendWSCommand;
  user: string;
};

type VotingPromptState = {
  selection?: string;
  waitingForServer: boolean;
};

class VotingPrompt extends Component<VotingPromptProps, VotingPromptState> {
  timeoutID: NodeJS.Timeout | undefined;

  constructor(props: VotingPromptProps) {
    super(props);
    this.state = {
      selection: undefined,
      waitingForServer: false,
    };
    this.onButtonClick = this.onButtonClick.bind(this);
  }

  shouldChancellorRoleBeShown() {
    const game = this.props.gameState;
    const userData = game[PARAM_PLAYERS][this.props.user];
    const chancellor = game[PARAM_CHANCELLOR];
    const chancellorData = game[PARAM_PLAYERS][chancellor];
    if (!userData || !chancellorData) {
      return false;
    }
    const userRole = userData[PLAYER_IDENTITY];
    const chancellorRole = chancellorData[PLAYER_IDENTITY];
    switch (userRole) {
      case Role.LIBERAL:
        return false;
      case Role.FASCIST:
        if (chancellorRole === Role.HITLER || chancellorRole === Role.FASCIST) {
          return true;
        }
        break;
      case Role.HITLER:
        if (chancellorRole === Role.FASCIST && doesHitlerKnowFascists(game)) {
          return true;
        }
        break;
      default:
    }
    return false;
  }

  onButtonClick() {
    this.timeoutID = setTimeout(() => {
      this.setState({ waitingForServer: false });
    }, SERVER_TIMEOUT);
    this.setState({ waitingForServer: true });

    this.props.sendWSCommand({
      command: WSCommandType.REGISTER_VOTE,
      vote: this.state.selection === "yes",
    });
  }

  componentWillUnmount() {
    if (this.timeoutID) {
      clearTimeout(this.timeoutID);
    }
  }

  render() {
    const gs = this.props.gameState;
    const dictatorName = getMatchDictator(gs.playerOrder, gs.dictatorName);
    const chancellorName = gs[PARAM_CHANCELLOR];
    const shouldShowChancellorRole = this.shouldChancellorRoleBeShown();
    const chancellorData = gs[PARAM_PLAYERS][chancellorName];
    const chancellorRole = chancellorData
      ? chancellorData[PLAYER_IDENTITY]
      : undefined;
    const presidentName = gs[PARAM_PRESIDENT];
    const minForHitlerWin =
      typeof gs.minPoliciesForHitlerWin === "number"
        ? gs.minPoliciesForHitlerWin
        : gs.gameMode === "EPIC"
        ? 5
        : 3;

    return (
      <ButtonPrompt
        label={"VOTACIÓN"}
        renderHeader={() => {
          return (
            <>
              <Player
                id={"voting-player"}
                name={chancellorName}
                showRole={shouldShowChancellorRole}
                role={chancellorRole}
                dictatorName={dictatorName}
                style={{ marginRight: "10px" }}
                icon={(gs.icon && gs.icon[chancellorName]) || "p_default"}
              />

              <p className="left-align">
                {presidentName +
                  " ha nominado a " +
                  chancellorName +
                  " como canciller."}
              </p>
              <p className="left-align">
                {
                  "Vota si deseas que este gobierno avance; la votación se aprueba si más del 50% de los votos son ¡SÍ!."
                }
              </p>

              {gs.activeCrisis === "OPEN_BALLOT" ? (
                <p className="left-align" style={{ color: "#fde68a" }}>
                  📢 Crisis de Voto Abierto: tu voto se mostrará públicamente en
                  el tablero en cuanto lo emitas.
                </p>
              ) : gs.votesSecret ? (
                <p className="left-align" style={{ color: "#93c5fd" }}>
                  🔒 Urna Blindada: nadie verá qué votó cada jugador. Solo se
                  revelará el marcador total al cerrar la votación.
                </p>
              ) : null}

              {gs.fascistPolicies >= minForHitlerWin && (
                <p className="highlight left-align">
                  {`¡Los autoritarios ganarán si ${dictatorName} es elegido canciller!`}
                </p>
              )}
              {gs.electionTracker === 2 && (
                <p className="highlight left-align">
                  {
                    "Si esta votación falla, la próxima ley del mazo se promulgará inmediatamente."
                  }
                </p>
              )}
            </>
          );
        }}
        buttonDisabled={
          this.state.selection === undefined || this.state.waitingForServer
        }
        buttonOnClick={this.onButtonClick}
      >
        <div id={"voting-card-container"}>
          <img
            id={"voting-card"}
            className={
              "selectable " +
              (this.state.selection === "yes" ? "selected " : "")
            }
            src={YesVote}
            alt={"¡SÍ!"}
            onClick={() => this.setState({ selection: "yes" })}
          />
          <img
            id={"voting-card"}
            className={
              "selectable " + (this.state.selection === "no" ? "selected " : "")
            }
            src={NoVote}
            alt={"¡NO!"}
            onClick={() => this.setState({ selection: "no" })}
          />
        </div>
      </ButtonPrompt>
    );
  }
}

export default VotingPrompt;

