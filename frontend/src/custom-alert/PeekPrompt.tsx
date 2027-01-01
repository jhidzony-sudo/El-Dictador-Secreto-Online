import React, { Component } from "react";
import { SERVER_TIMEOUT } from "../constants";
import PolicyDisplay from "../util/PolicyDisplay";
import ButtonPrompt from "./ButtonPrompt";
import { PolicyCard, PolicyType, SendWSCommand, WSCommandType } from "../types";

type PeekPromptProps = {
  policies: PolicyType[];
  policyCards?: PolicyCard[];
  sendWSCommand: SendWSCommand;
};

type PeekPromptState = {
  waitingForServer: boolean;
  selection: number | undefined;
};

class PeekPrompt extends Component<PeekPromptProps, PeekPromptState> {
  timeoutID: NodeJS.Timeout | undefined;

  constructor(props: PeekPromptProps) {
    super(props);
    this.state = {
      waitingForServer: false,
      selection: undefined,
    };
    this.onButtonClick = this.onButtonClick.bind(this);
  }

  onButtonClick() {
    this.setState({ waitingForServer: true });
    this.timeoutID = setTimeout(() => {
      this.setState({ waitingForServer: false });
    }, SERVER_TIMEOUT);

    this.props.sendWSCommand({ command: WSCommandType.REGISTER_PEEK });
  }

  componentWillUnmount() {
    if (this.timeoutID) {
      clearTimeout(this.timeoutID);
    }
  }

  render() {
    return (
      <ButtonPrompt
        label={"ESPIAR LEYES"}
        headerText={"Estas son las próximas tres leyes en la cima del mazo de robo."}
        buttonText={"ENTENDIDO"}
        buttonOnClick={this.onButtonClick}
        buttonDisabled={this.state.waitingForServer}
      >
        <PolicyDisplay
          policies={this.props.policies}
          policyCards={this.props.policyCards}
          onClick={(index: number) => this.setState({ selection: index })}
          allowSelection={false}
          showOrderBadges={true}
        />
      </ButtonPrompt>
    );
  }
}

export default PeekPrompt;

