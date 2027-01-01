import React, { Component } from "react";
import ButtonPrompt from "./ButtonPrompt";
import { SERVER_TIMEOUT } from "../constants";

import "../util/PolicyDisplay.css";
import PolicyDisplay from "../util/PolicyDisplay";
import { PolicyCard, PolicyType, SendWSCommand, WSCommandType } from "../types";

type ChancellorLegislativePromptProps = {
  policyOptions: PolicyType[];
  policyCards?: PolicyCard[];
  sendWSCommand: SendWSCommand;
  fascistPolicies: number;
  vetoUnlockThreshold?: number;
  showError: (message: string) => void;
  enableVeto: boolean;
};

type ChancellorLegislativePromptState = {
  selection: number | undefined;
  waitingForServer: boolean;
};

class ChancellorLegislativePrompt extends Component<
  ChancellorLegislativePromptProps,
  ChancellorLegislativePromptState
> {
  timeoutID: NodeJS.Timeout | undefined;

  constructor(props: ChancellorLegislativePromptProps) {
    super(props);
    this.state = {
      selection: undefined,
      waitingForServer: false,
    };
    this.onEnactButtonClick = this.onEnactButtonClick.bind(this);
    this.onVetoButtonClick = this.onVetoButtonClick.bind(this);
  }

  componentWillUnmount() {
    if (this.timeoutID) {
      clearTimeout(this.timeoutID);
    }
  }

  getVetoThreshold(): number {
    return typeof this.props.vetoUnlockThreshold === "number"
      ? this.props.vetoUnlockThreshold
      : 5;
  }

  onEnactButtonClick() {
    if (this.state.selection === undefined) {
      return;
    }
    this.setState({ waitingForServer: true });
    this.timeoutID = setTimeout(() => {
      this.setState({ waitingForServer: false });
    }, SERVER_TIMEOUT);

    this.props.sendWSCommand({
      command: WSCommandType.REGISTER_CHANCELLOR_CHOICE,
      choice: this.state.selection,
    });
  }

  onVetoButtonClick() {
    const threshold = this.getVetoThreshold();
    if (this.props.fascistPolicies >= threshold) {
      this.setState({ waitingForServer: true });
      this.timeoutID = setTimeout(() => {
        this.setState({ waitingForServer: false });
      }, SERVER_TIMEOUT);

      this.props.sendWSCommand({
        command: WSCommandType.REGISTER_CHANCELLOR_VETO,
      });
    } else {
      this.props.showError(
        `El poder de veto se desbloquea cuando hay ${threshold} leyes autoritarias.`
      );
    }
  }

  render() {
    const props = this.props;
    const threshold = this.getVetoThreshold();
    const vetoUnlocked = props.fascistPolicies >= threshold;

    return (
      <ButtonPrompt
        label={"SESIÓN LEGISLATIVA (CANCILLER)"}
        headerText={
          "Elige una ley para promulgar. La ley restante será descartada."
        }
        renderHeader={() => {
          return (
            <>
              <p className={"left-align"}>
                Elige una ley para promulgar. La ley restante será descartada.
              </p>
              {vetoUnlocked && props.enableVeto && (
                <p className={"left-align highlight"}>
                  Poder de veto desbloqueado ({threshold}+ leyes rojas): si
                  eliges vetar y el Presidente acepta, ambas cartas se
                  descartan.
                </p>
              )}
            </>
          );
        }}
        renderButton={() => {
          return (
            <div id={"legislative-button-container"}>
              {this.props.enableVeto && (
                <button
                  type="button"
                  className="btn-secondary"
                  onClick={this.onVetoButtonClick}
                  disabled={this.state.waitingForServer}
                >
                  SOLICITAR VETO
                </button>
              )}
              <button
                type="button"
                className="btn-primary"
                onClick={this.onEnactButtonClick}
                disabled={
                  this.state.selection === undefined ||
                  this.state.waitingForServer
                }
              >
                PROMULGAR
              </button>
            </div>
          );
        }}
      >
        <PolicyDisplay
          policies={this.props.policyOptions}
          policyCards={this.props.policyCards}
          onClick={(index: number) => this.setState({ selection: index })}
          selection={this.state.selection}
          allowSelection={true}
        />
      </ButtonPrompt>
    );
  }
}

export default ChancellorLegislativePrompt;

