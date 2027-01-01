import React, { Component } from "react";
import ButtonPrompt from "./ButtonPrompt";
import { SERVER_TIMEOUT } from "../constants";

import "../util/PolicyDisplay.css";
import PolicyDisplay from "../util/PolicyDisplay";
import {
  CrisisType,
  PolicyCard,
  PolicyType,
  SendWSCommand,
  WSCommandType,
} from "../types";

type PresidentLegislativePromptProps = {
  policyOptions: PolicyType[];
  policyCards?: PolicyCard[];
  discardsRemaining?: number;
  activeCrisis?: CrisisType;
  sendWSCommand: SendWSCommand;
};

type PresidentLegislativePromptState = {
  selection: number | undefined;
  waitingForServer: boolean;
};

class PresidentLegislativePrompt extends Component<
  PresidentLegislativePromptProps,
  PresidentLegislativePromptState
> {
  timeoutID: NodeJS.Timeout | undefined;

  constructor(props: PresidentLegislativePromptProps) {
    super(props);
    this.state = {
      selection: undefined,
      waitingForServer: false,
    };
    this.onButtonClick = this.onButtonClick.bind(this);
  }

  componentDidUpdate(prevProps: PresidentLegislativePromptProps) {
    const prevCount =
      (prevProps.policyCards && prevProps.policyCards.length) ||
      prevProps.policyOptions.length;
    const currCount =
      (this.props.policyCards && this.props.policyCards.length) ||
      this.props.policyOptions.length;

    if (
      prevCount !== currCount ||
      prevProps.policyCards !== this.props.policyCards
    ) {
      if (this.timeoutID) {
        clearTimeout(this.timeoutID);
      }
      this.setState({ selection: undefined, waitingForServer: false });
    }
  }

  componentWillUnmount() {
    if (this.timeoutID) {
      clearTimeout(this.timeoutID);
    }
  }

  onButtonClick() {
    if (this.state.selection === undefined) {
      return;
    }
    this.setState({ waitingForServer: true });
    this.timeoutID = setTimeout(() => {
      this.setState({ waitingForServer: false });
    }, SERVER_TIMEOUT);

    this.props.sendWSCommand({
      command: WSCommandType.REGISTER_PRESIDENT_CHOICE,
      choice: this.state.selection,
    });
  }

  render() {
    const cardCount =
      (this.props.policyCards && this.props.policyCards.length) ||
      this.props.policyOptions.length;
    const discardsRemaining =
      typeof this.props.discardsRemaining === "number" &&
      this.props.discardsRemaining > 0
        ? this.props.discardsRemaining
        : Math.max(1, cardCount - 2);
    const isEmergency =
      cardCount > 3 ||
      discardsRemaining > 1 ||
      this.props.activeCrisis === "EMERGENCY_DRAW";

    const headerText = isEmergency
      ? `⚡ Debate de Emergencia: descarta 1 ley (faltan ${discardsRemaining} ${
          discardsRemaining === 1 ? "descarte" : "descartes"
        }). Al final entregarás 2 leyes al Canciller.`
      : "Elige una ley para descartar. Las 2 leyes restantes se entregarán al Canciller.";

    return (
      <ButtonPrompt
        label={"SESIÓN LEGISLATIVA (PRESIDENTE)"}
        headerText={headerText}
        buttonText={"DESCARTAR"}
        buttonOnClick={this.onButtonClick}
        buttonDisabled={
          this.state.selection === undefined || this.state.waitingForServer
        }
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

export default PresidentLegislativePrompt;

